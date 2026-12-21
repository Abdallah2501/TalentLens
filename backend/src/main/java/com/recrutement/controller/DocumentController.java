package com.recrutement.controller;

import com.recrutement.service.DocumentService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;

@RestController @RequiredArgsConstructor @PreAuthorize("hasRole('ADMIN')")
public class DocumentController {
    private final DocumentService documents;
    @GetMapping("/api/admin/entreprises/{id}/documents")
    public List<DocumentService.View> list(@PathVariable Long id) { return documents.list(id); }
    @PostMapping("/api/admin/entreprises/{id}/documents")
    public DocumentService.View upload(@PathVariable Long id, @RequestPart("file") MultipartFile file,
        @RequestParam(defaultValue="false") boolean publicAccess) { return documents.upload(id, file, publicAccess); }
    @PutMapping("/api/admin/documents/{id}")
    public DocumentService.View replace(@PathVariable Long id, @RequestPart("file") MultipartFile file,
        @RequestParam(defaultValue="false") boolean publicAccess) { return documents.replace(id, file, publicAccess); }
    @DeleteMapping("/api/admin/documents/{id}")
    public void delete(@PathVariable Long id) { documents.delete(id); }
    @PostMapping("/api/admin/documents/{id}/reindexer")
    public DocumentService.View reindex(@PathVariable Long id) { return documents.reindex(id); }
}

