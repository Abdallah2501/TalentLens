package com.recrutement.service;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.recrutement.entity.AiStatus;
import com.recrutement.entity.Application;
import com.recrutement.entity.ApplicationStatus;
import com.recrutement.entity.JobOffer;
import com.recrutement.dto.Dtos.ResumeIndexResponse;
import com.recrutement.repository.ApplicationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Orchestration de l'agent IA : indexation du CV (extraction + embeddings) puis calcul du score RAG.
 * Exécuté en arrière-plan pour ne pas bloquer le dépôt de candidature.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AiAnalysisService {

    private final ApplicationRepository applications;
    private final FileStorageService storage;
    private final AiClient aiClient;
    private final TransactionTemplate tx;
    private final CandidateProfileService profiles;

    /** Déclenché automatiquement après le commit du dépôt de candidature. */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onSubmitted(ApplicationSubmittedEvent event) {
        analyze(event.applicationId());
    }

    /** Ré-analyse manuelle (recruteur). */
    @Async
    public void analyzeAsync(Long applicationId) {
        analyze(applicationId);
    }

    private void analyze(Long id) {
        Application app = applications.findWithJobById(id).orElse(null);
        if (app == null) {
            return;
        }
        tx.executeWithoutResult(s -> applications.findById(id).ifPresent(a -> {
            a.setAiStatus(AiStatus.PROCESSING);
            if (a.getStatus() == ApplicationStatus.PENDING) {
                a.setStatus(ApplicationStatus.IN_ANALYSIS);
                a.addHistory(ApplicationStatus.IN_ANALYSIS, "Analyse automatique du CV en cours");
            }
        }));

        try {
            JobOffer job = app.getJobOffer();
            byte[] pdf = storage.read(app.getResumePath());
            String resumeHash = sha256(pdf);
            ResumeIndexResponse extracted = aiClient.indexResume(id, resumeHash, pdf, app.getResumeOriginalName());
            profiles.saveExtraction(app.getCandidate().getId(), extracted);
            ObjectNode result = aiClient.match(id, resumeHash, job.getTitle(), job.getDescription(),
                    List.copyOf(job.getRequiredSkills()), job.getMinExperienceYears());

            double score = result.get("score").asDouble();
            String explanation = result.hasNonNull("explanation") ? result.get("explanation").asText() : null;
            String json = result.toString();
            tx.executeWithoutResult(s -> applications.findById(id).ifPresent(a -> {
                a.setMatchScore(score);
                a.setMatchExplanation(explanation);
                a.setMatchDetails(json);
                a.setAiStatus(AiStatus.DONE);
            }));
            log.info("Candidature {} analysée : score {}", id, score);
        } catch (Exception e) {
            log.error("Échec de l'analyse IA de la candidature {} : {}", id, e.getMessage());
            tx.executeWithoutResult(s -> applications.findById(id).ifPresent(a -> a.setAiStatus(AiStatus.FAILED)));
        }
    }

    private static String sha256(byte[] content) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
    }
}
