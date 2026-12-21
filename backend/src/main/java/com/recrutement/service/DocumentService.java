package com.recrutement.service;

import com.recrutement.entity.*;
import com.recrutement.repository.CompanyDocumentRepository;
import com.recrutement.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import java.time.Instant;
import java.util.List;

@Service @RequiredArgsConstructor
public class DocumentService {
    public record View(Long id, Long companyId, String name, String fileType, long sizeBytes, String sha256,
        DocumentStatus status, boolean publicAccess, int version, Instant importedAt, Instant updatedAt, String errorMessage) {}
    private final CompanyDocumentRepository documents;
    private final CompanyService companies;
    private final DocumentStorageService storage;
    private final ApplicationEventPublisher events;
    private final JdbcTemplate jdbc;
    public CompanyDocument require(Long id) {
        return documents.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Document introuvable"));
    }
    public View view(CompanyDocument d) {
        return new View(d.getId(), d.getCompany().getId(), d.getName(), d.getFileType(), d.getSizeBytes(),
            d.getSha256(), d.getStatus(), d.isPublicAccess(), d.getVersion(), d.getImportedAt(), d.getUpdatedAt(), d.getErrorMessage());
    }
    @Transactional(readOnly=true)
    public List<View> list(Long companyId) {
        companies.require(companyId);
        return documents.findByCompanyIdOrderByImportedAtDesc(companyId).stream().map(this::view).toList();
    }
    private void cleanupAfterCommit(String path) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() { storage.delete(path); }
        });
    }
    private void rollbackNewFile(String path) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCompletion(int status) {
                if (status != TransactionSynchronization.STATUS_COMMITTED) storage.delete(path);
            }
        });
    }
    @Transactional
    public View upload(Long companyId, MultipartFile file, boolean publicAccess) {
        Company c = companies.require(companyId);
        var stored = storage.store(file);
        rollbackNewFile(stored.path());
        if (documents.existsByCompanyIdAndSha256(companyId, stored.hash()))
            throw new ApiException(HttpStatus.CONFLICT, "Ce document est déjà importé dans cette entreprise");
        CompanyDocument d = new CompanyDocument();
        d.setCompany(c); d.setPublicAccess(publicAccess); fill(d, stored);
        d = documents.saveAndFlush(d);
        events.publishEvent(new DocumentIndexEvent(d.getId(), d.getVersion(), d.getFilePath()));
        return view(d);
    }
    private void fill(CompanyDocument d, DocumentStorageService.Stored s) {
        d.setName(s.name()); d.setFileType(s.type()); d.setFilePath(s.path());
        d.setSizeBytes(s.size()); d.setSha256(s.hash()); d.setStatus(DocumentStatus.EN_ATTENTE);
        d.setErrorMessage(null); d.setUpdatedAt(Instant.now());
    }
    @Transactional
    public View replace(Long id, MultipartFile file, boolean publicAccess) {
        CompanyDocument d = require(id);
        var stored = storage.store(file);
        rollbackNewFile(stored.path());
        if (stored.hash().equals(d.getSha256()))
            throw new ApiException(HttpStatus.CONFLICT, "Le contenu du document est identique");
        if (documents.existsByCompanyIdAndSha256(d.getCompany().getId(), stored.hash()))
            throw new ApiException(HttpStatus.CONFLICT, "Ce document existe déjà dans cette entreprise");
        String previous = d.getFilePath();
        d.setVersion(d.getVersion() + 1); d.setPublicAccess(publicAccess); fill(d, stored);
        documents.saveAndFlush(d);
        jdbc.update("DELETE FROM company_document_chunks WHERE document_id=?", id);
        cleanupAfterCommit(previous);
        events.publishEvent(new DocumentIndexEvent(id, d.getVersion(), d.getFilePath()));
        return view(d);
    }
    @Transactional
    public View reindex(Long id) {
        CompanyDocument d = require(id);
        d.setVersion(d.getVersion() + 1); d.setStatus(DocumentStatus.EN_ATTENTE);
        d.setErrorMessage(null); d.setUpdatedAt(Instant.now());
        documents.saveAndFlush(d);
        jdbc.update("DELETE FROM company_document_chunks WHERE document_id=?", id);
        events.publishEvent(new DocumentIndexEvent(id, d.getVersion(), d.getFilePath()));
        return view(d);
    }
    @Transactional
    public void delete(Long id) {
        CompanyDocument d = require(id);
        String path = d.getFilePath();
        documents.delete(d); cleanupAfterCommit(path);
    }
}

