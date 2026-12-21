package com.recrutement.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.recrutement.entity.*;
import com.recrutement.repository.*;
import com.recrutement.exception.ApiException;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;
import java.time.Instant;
import java.util.*;

@Service @RequiredArgsConstructor
public class ChatService {
    public record Create(@Size(max=200) String title, Long companyId, Long offerId) {}
    public record Rename(@NotBlank @Size(max=200) String title) {}
    public record Ask(@NotBlank @Size(max=4000) String question, @NotBlank String mode) {}
    public record ConversationView(Long id, String title, Long companyId, Long offerId, Instant createdAt, Instant updatedAt) {}
    public record Source(String label, String type, Long id, String name, Integer page, Integer version) {}
    public record MessageView(Long id, String content, String messageType, String mode, Instant createdAt, List<Source> sources) {}
    private final ChatConversationRepository conversations;
    private final ChatMessageRepository messages;
    private final CompanyRepository companies;
    private final CompanyDocumentRepository documents;
    private final JobOfferRepository jobs;
    private final ChatAiClient ai;
    private final ObjectMapper json;
    private final JdbcTemplate jdbc;

    private ApiException missing() { return new ApiException(HttpStatus.NOT_FOUND, "Conversation introuvable"); }
    private Long scope(User u, Long requested) {
        if (u.getRole() == Role.RECRUITER) {
            if (u.getCompany() == null) throw new ApiException(HttpStatus.CONFLICT, "Aucune entreprise associée");
            Long own = u.getCompany().getId();
            if (requested != null && !own.equals(requested)) throw new ApiException(HttpStatus.FORBIDDEN, "Entreprise inaccessible");
            return own;
        }
        if (requested != null && !companies.existsByIdAndArchivedFalse(requested)) throw new ApiException(HttpStatus.NOT_FOUND, "Entreprise introuvable");
        return requested;
    }
    private ChatConversation owned(User u, Long id) {
        ChatConversation c = conversations.findByIdAndUserId(id, u.getId()).orElseThrow(this::missing);
        if (u.getRole() == Role.RECRUITER && c.getCompany() == null) throw missing();
        scope(u, c.getCompany() == null ? null : c.getCompany().getId());
        return c;
    }
    private ConversationView view(ChatConversation c) {
        return new ConversationView(c.getId(), c.getTitle(), c.getCompany() == null ? null : c.getCompany().getId(),
            c.getOffer() == null ? null : c.getOffer().getId(),
            c.getCreatedAt(), c.getUpdatedAt());
    }
    @Transactional(readOnly=true)
    public List<ConversationView> list(User u) {
        return conversations.findByUserIdOrderByUpdatedAtDesc(u.getId()).stream().map(this::view).toList();
    }
    @Transactional
    public ConversationView create(User u, Create r) {
        Long companyId = scope(u, r.companyId());
        ChatConversation c = new ChatConversation(); c.setUser(u);
        if (r.offerId() != null) {
            JobOffer offer = jobs.findById(r.offerId()).filter(j -> j.getStatus() == JobStatus.PUBLISHED)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Offre introuvable"));
            Long offerCompany = offer.getCompany() == null ? null : offer.getCompany().getId();
            if (companyId != null && !companyId.equals(offerCompany)
                || u.getRole() == Role.RECRUITER && !Objects.equals(companyId, offerCompany))
                throw new ApiException(HttpStatus.FORBIDDEN, "Offre inaccessible");
            companyId = scope(u, offerCompany);
            c.setOffer(offer);
        }
        if (companyId != null) c.setCompany(companies.findById(companyId).orElseThrow());
        c.setTitle(r.title() == null || r.title().isBlank() ? "Nouvelle conversation" : r.title().trim());
        return view(conversations.save(c));
    }
    @Transactional
    public ConversationView rename(User u, Long id, Rename r) {
        ChatConversation c = owned(u,id); c.setTitle(r.title().trim()); c.setUpdatedAt(Instant.now()); return view(c);
    }
    @Transactional
    public void delete(User u, Long id) {
        ChatConversation c = owned(u,id);
        jdbc.update("DELETE FROM chat_messages WHERE conversation_id=?", id);
        conversations.delete(c);
    }
    private List<Source> sources(String value) {
        try { return json.readValue(value, new TypeReference<List<Source>>() {}); }
        catch (Exception e) { return List.of(); }
    }
    private boolean allowed(User u, Long companyId, Source s) {
        if ("DOCUMENT".equals(s.type())) {
            var doc = documents.findById(s.id()).orElse(null);
            if (doc == null || doc.getStatus() != DocumentStatus.INDEXE || doc.getVersion() != s.version()
                || companyId == null || !doc.getCompany().getId().equals(companyId)) return false;
            return u.getRole() == Role.ADMIN || (u.getRole() == Role.CANDIDATE && doc.isPublicAccess())
                || (u.getRole() == Role.RECRUITER && u.getCompany() != null
                    && u.getCompany().getId().equals(doc.getCompany().getId()));
        }
        if ("OFFER".equals(s.type())) {
            var job = jobs.findById(s.id()).orElse(null);
            return job != null && job.getStatus() == JobStatus.PUBLISHED
                && (companyId == null || (job.getCompany() != null && companyId.equals(job.getCompany().getId())));
        }
        return false;
    }
    private MessageView messageView(User u, Long companyId, ChatMessage m) {
        List<Source> refs = sources(m.getSources());
        if (!refs.stream().allMatch(s -> allowed(u, companyId, s)))
            return new MessageView(m.getId(), "Cette réponse n'est plus accessible car ses sources ont changé.",
                m.getMessageType(), m.getMode(), m.getCreatedAt(), List.of());
        return new MessageView(m.getId(), m.getContent(), m.getMessageType(), m.getMode(), m.getCreatedAt(), refs);
    }
    @Transactional(readOnly=true)
    public List<MessageView> history(User u, Long id) {
        ChatConversation c = owned(u,id);
        Long companyId = c.getCompany() == null ? null : c.getCompany().getId();
        return messages.findByConversationIdOrderByIdAsc(id).stream().map(m -> messageView(u, companyId, m)).toList();
    }
    private ChatMessage save(ChatConversation c, String type, String mode, String content, List<Source> refs) {
        ChatMessage m = new ChatMessage(); m.setConversation(c); m.setMessageType(type); m.setMode(mode); m.setContent(content);
        try { m.setSources(json.writeValueAsString(refs)); } catch (Exception e) { throw new IllegalStateException(e); }
        return messages.save(m);
    }
    private String noEvidence(String question) {
        if (question.matches("(?s).*[\u0600-\u06FF].*")) return "لا تتضمن الوثائق المتاحة معلومات كافية للإجابة عن هذا السؤال.";
        if (question.toLowerCase(Locale.ROOT).matches("(?s).*\\b(what|which|who|how|tell|does|is|are)\\b.*"))
            return "The available documents do not contain enough information to answer this question.";
        return "Les documents disponibles ne contiennent pas suffisamment d’informations pour répondre à cette question.";
    }
    private String resolveMode(String requested, String question, Long companyId) {
        if (!requested.equals("AUTO")) return requested;
        String q = question.toLowerCase(Locale.ROOT);
        if (q.matches("(?s).*(offres?\\s+(d['’]emploi|de\\s+stage|disponibles?|publiées?)|quelles?\\s+offres?|jobs?|job openings|وظائف|فرص العمل).*"))
            return "OFFRES";
        if (q.matches("(?s).*(comment\\s+(préparer|fonctionne)|différence\\s+entre|pour\\s+devenir|how\\s+(to|does)|difference\\s+between|كيف|ما الفرق).*"))
            return "GENERAL";
        return "DOCUMENTS";
    }
    @Transactional
    public MessageView ask(User u, Long id, Ask req) {
        ChatConversation c = owned(u,id);
        Long companyId = c.getCompany() == null ? null : c.getCompany().getId();
        String question = req.question().trim();
        String mode = resolveMode(req.mode().toUpperCase(Locale.ROOT), question, companyId);
        if (!Set.of("DOCUMENTS","OFFRES","GENERAL").contains(mode))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Mode de conversation invalide");
        if (mode.equals("DOCUMENTS") && companyId == null)
            throw new ApiException(HttpStatus.BAD_REQUEST, "Sélectionnez une entreprise");
        List<Source> refs = new ArrayList<>();
        List<Map<String,Object>> context = new ArrayList<>();
        try {
            if (mode.equals("DOCUMENTS")) {
                String query = question;
                if (question.length() < 120 && question.toLowerCase(Locale.ROOT).matches("(?s).*\\b(ses|son|sa|ces|elle|il|their|its|they)\\b.*")) {
                    var previous = messages.findByConversationIdOrderByIdAsc(id);
                    for (int i = previous.size()-1; i >= 0; i--) {
                        var m = previous.get(i);
                        if ("USER".equals(m.getMessageType()) && mode.equals(m.getMode())) {
                            query = question + " " + m.getContent().substring(0, Math.min(1000, m.getContent().length())); break;
                        }
                    }
                }
                JsonNode chunks = ai.search(companyId, query, u.getRole() == Role.CANDIDATE).path("chunks");
                Map<String,String> labels = new LinkedHashMap<>();
                for (JsonNode chunk : chunks) {
                    long docId = chunk.path("documentId").asLong();
                    String label = labels.computeIfAbsent(docId + ":" + chunk.path("page").asText(""), k -> "S" + (labels.size()+1));
                    Source source = new Source(label, "DOCUMENT", docId, chunk.path("name").asText(),
                        chunk.path("page").isNull() ? null : chunk.path("page").asInt(), chunk.path("version").asInt());
                    if (!allowed(u, companyId, source)) continue;
                    if (refs.stream().noneMatch(s -> s.id().equals(docId) && Objects.equals(s.page(), source.page()))) refs.add(source);
                    Map<String,Object> item = new LinkedHashMap<>();
                    item.put("source", label); item.put("document", source.name()); item.put("page", source.page());
                    item.put("text", chunk.path("content").asText()); context.add(item);
                }
            } else if (mode.equals("OFFRES")) {
                String sql = "SELECT j.id,j.title,j.description,j.location,j.contract_type,j.min_experience_years,"
                    + "COALESCE((SELECT string_agg(c.name, ', ') FROM job_offer_competencies jc JOIN competencies c ON c.id=jc.competency_id WHERE jc.job_offer_id=j.id),'') AS skills FROM job_offers j "
                    + "WHERE j.status='PUBLISHED' " + (companyId == null ? "" : "AND j.company_id=? ")
                    + (c.getOffer() == null ? "" : "AND j.id=? ")
                    + "ORDER BY j.published_at DESC NULLS LAST LIMIT 100";
                List<Object> args = new ArrayList<>();
                if (companyId != null) args.add(companyId);
                if (c.getOffer() != null) args.add(c.getOffer().getId());
                var rows = jdbc.queryForList(sql, args.toArray());
                for (var row : rows) {
                    Long jobId = ((Number)row.get("id")).longValue();
                    String label = "S" + (refs.size()+1);
                    refs.add(new Source(label, "OFFER", jobId, (String)row.get("title"), null, null));
                    Map<String,Object> item = new LinkedHashMap<>();
                    item.put("source", label);
                    for (var e : row.entrySet()) item.put(e.getKey(), e.getValue() == null ? "" : e.getValue().toString());
                    item.put("description", item.get("description").toString().substring(0, Math.min(2000, item.get("description").toString().length())));
                    context.add(item);
                }
            }
            List<Map<String,Object>> history = new ArrayList<>();
            if (mode.equals("GENERAL")) {
                // General questions receive no documentary history.
            } else {
                var previous = messages.findByConversationIdOrderByIdAsc(id).stream()
                    .filter(m -> mode.equals(m.getMode())).toList();
                for (var m : previous.subList(Math.max(0, previous.size()-6), previous.size())) {
                    var v = messageView(u, companyId, m);
                    // Les questions précédentes facilitent les relances sans transmettre des réponses privées anciennes.
                    if (v.messageType().equals("USER"))
                        history.add(Map.of("role", "USER", "text", v.content().substring(0, Math.min(1500, v.content().length()))));
                }
            }
            String answer = mode.equals("DOCUMENTS") && context.isEmpty() ? noEvidence(question)
                : ai.generate(question, mode, context, history);
            save(c, "USER", mode, question, List.of());
            ChatMessage reply = save(c, "ASSISTANT", mode, answer, refs);
            if ("Nouvelle conversation".equals(c.getTitle())) c.setTitle(question.substring(0, Math.min(80, question.length())));
            c.setUpdatedAt(Instant.now());
            return messageView(u, companyId, reply);
        } catch (RestClientException e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Service IA indisponible. Vérifiez la configuration Gemini et réessayez.");
        }
    }
    @Transactional(readOnly=true)
    public CompanyDocument document(User u, Long id) {
        var d = documents.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Document introuvable"));
        boolean permitted = u.getRole() == Role.ADMIN || (u.getRole() == Role.CANDIDATE && d.isPublicAccess())
            || (u.getRole() == Role.RECRUITER && u.getCompany() != null && u.getCompany().getId().equals(d.getCompany().getId()));
        if (!permitted) throw new ApiException(HttpStatus.NOT_FOUND, "Document introuvable");
        return d;
    }
}

