package com.recrutement.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import java.nio.file.Files;

@Service @Slf4j
public class DocumentIndexer {
    private final JdbcTemplate jdbc;
    private final DocumentStorageService storage;
    private final RestClient client;
    public DocumentIndexer(JdbcTemplate jdbc, DocumentStorageService storage,
        @Value("${app.ai.url}") String url, @Value("${app.chat.internal-token}") String token) {
        this.jdbc = jdbc; this.storage = storage;
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000); factory.setReadTimeout(180000);
        client = RestClient.builder().baseUrl(url).requestFactory(factory).defaultHeader("X-Internal-Token", token).build();
    }
    @Async @TransactionalEventListener(phase=TransactionPhase.AFTER_COMMIT)
    public void onDocument(DocumentIndexEvent event) { index(event); }
    @Async @EventListener(ApplicationReadyEvent.class)
    public void recover() {
        jdbc.update("UPDATE company_documents SET status='EN_ATTENTE' WHERE status='EN_COURS'");
        var pending = jdbc.query("SELECT id, version, file_path FROM company_documents WHERE status IN ('EN_ATTENTE','EN_COURS')",
            (rs,n) -> new DocumentIndexEvent(rs.getLong(1), rs.getInt(2), rs.getString(3)));
        pending.forEach(this::index);
    }
    private void index(DocumentIndexEvent e) {
        int changed = jdbc.update("UPDATE company_documents SET status='EN_COURS', updated_at=now() WHERE id=? AND version=? AND status='EN_ATTENTE'", e.id(), e.version());
        if (changed == 0) return;
        try {
            byte[] bytes = Files.readAllBytes(storage.resolve(e.path()));
            var parts = new LinkedMultiValueMap<String,Object>();
            parts.add("document_id", e.id().toString()); parts.add("version", Integer.toString(e.version()));
            parts.add("file", new ByteArrayResource(bytes) { @Override public String getFilename() { return e.path(); } });
            client.post().uri("/documents/index").contentType(MediaType.MULTIPART_FORM_DATA).body(parts).retrieve().toBodilessEntity();
            jdbc.update("UPDATE company_documents SET status='INDEXE', error_message=NULL, updated_at=now() WHERE id=? AND version=?", e.id(), e.version());
        } catch (Exception ex) {
            log.warn("Indexation du document {} échouée : {}", e.id(), ex.getClass().getSimpleName());
            jdbc.update("UPDATE company_documents SET status='ERREUR', error_message='Extraction ou indexation impossible', updated_at=now() WHERE id=? AND version=?", e.id(), e.version());
        }
    }
}

