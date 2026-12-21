package com.recrutement.controller;

import com.recrutement.dto.Dtos.ApplicationDto;
import com.recrutement.dto.Dtos.MessageResponse;
import com.recrutement.dto.Dtos.StatusUpdateRequest;
import com.recrutement.entity.User;
import com.recrutement.service.ApplicationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class ApplicationController {

    private final ApplicationService applications;

    /** Tableau de bord du candidat : toutes ses candidatures avec statut et historique. */
    @GetMapping("/api/candidate/applications")
    @PreAuthorize("hasRole('CANDIDATE')")
    public List<ApplicationDto> mine(@AuthenticationPrincipal User user) {
        return applications.listMine(user);
    }

    @GetMapping("/api/applications/{id}")
    public ApplicationDto get(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return applications.get(user, id);
    }

    @GetMapping("/api/applications/{id}/resume")
    public ResponseEntity<Resource> resume(@AuthenticationPrincipal User user, @PathVariable Long id) {
        ApplicationService.ResumeFile file = applications.resume(user, id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(file.name(), StandardCharsets.UTF_8).build().toString())
                .body(file.resource());
    }

    @PatchMapping("/api/applications/{id}/status")
    @PreAuthorize("hasAnyRole('RECRUITER','ADMIN')")
    public ApplicationDto updateStatus(@AuthenticationPrincipal User user, @PathVariable Long id,
                                       @Valid @RequestBody StatusUpdateRequest req) {
        return applications.updateStatus(user, id, req);
    }

    @PostMapping("/api/applications/{id}/analyze")
    @PreAuthorize("hasAnyRole('RECRUITER','ADMIN')")
    public MessageResponse analyze(@AuthenticationPrincipal User user, @PathVariable Long id) {
        applications.requestAnalysis(user, id);
        return new MessageResponse("Analyse relancée");
    }
}
