package com.recrutement.controller;

import com.recrutement.dto.Dtos.*;
import com.recrutement.entity.User;
import com.recrutement.service.ApplicationService;
import com.recrutement.service.JobService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;

@RestController
@RequiredArgsConstructor
public class JobController {

    private final JobService jobs;
    private final ApplicationService applications;

    // ---------- Public : consultation des offres publiées ----------
    @GetMapping("/api/jobs")
    public Page<JobDto> list(@RequestParam(required = false) String q,
                             @RequestParam(required = false) String location,
                             @RequestParam(required = false) String contractType,
                             @RequestParam(required = false) Double maxExperience,
                             @RequestParam(required = false) String skill,
                             @PageableDefault(size = 12) Pageable pageable) {
        return jobs.searchPublished(q, location, contractType, maxExperience, skill, pageable);
    }

    @GetMapping("/api/jobs/{id}")
    public JobDto get(@PathVariable Long id) {
        return jobs.getPublished(id);
    }

    // ---------- Candidat : postuler ----------
    @PostMapping(value = "/api/jobs/{id}/apply", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<ApplicationDto> apply(@AuthenticationPrincipal User user,
                                                @PathVariable Long id,
                                                @RequestPart("file") MultipartFile file,
                                                @RequestParam(required = false) String coverLetter) {
        return ResponseEntity.status(HttpStatus.CREATED).body(applications.apply(user, id, file, coverLetter));
    }

    // ---------- Recruteur : gestion des offres ----------
    @GetMapping("/api/recruiter/jobs")
    @PreAuthorize("hasAnyRole('RECRUITER','ADMIN')")
    public List<JobDto> mine(@AuthenticationPrincipal User user) {
        return jobs.listMine(user);
    }

    @GetMapping("/api/recruiter/jobs/{id}")
    @PreAuthorize("hasAnyRole('RECRUITER','ADMIN')")
    public JobDto getMine(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return jobs.getMine(user, id);
    }

    @PostMapping("/api/recruiter/jobs")
    @PreAuthorize("hasAnyRole('RECRUITER','ADMIN')")
    public ResponseEntity<JobDto> create(@AuthenticationPrincipal User user, @Valid @RequestBody JobRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(jobs.create(user, req));
    }

    @PutMapping("/api/recruiter/jobs/{id}")
    @PreAuthorize("hasAnyRole('RECRUITER','ADMIN')")
    public JobDto update(@AuthenticationPrincipal User user, @PathVariable Long id,
                         @Valid @RequestBody JobRequest req) {
        return jobs.update(user, id, req);
    }

    @PostMapping("/api/recruiter/jobs/{id}/publish")
    @PreAuthorize("hasAnyRole('RECRUITER','ADMIN')")
    public JobDto publish(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return jobs.publish(user, id);
    }

    @PostMapping("/api/recruiter/jobs/{id}/close")
    @PreAuthorize("hasAnyRole('RECRUITER','ADMIN')")
    public JobDto close(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return jobs.close(user, id);
    }

    /** Candidatures d'une offre, classées par score IA décroissant. Filtre optionnel : ?minScore=60 */
    @GetMapping("/api/recruiter/jobs/{id}/applications")
    @PreAuthorize("hasAnyRole('RECRUITER','ADMIN')")
    public Page<ApplicationDto> applicationsOfJob(@AuthenticationPrincipal User user, @PathVariable Long id,
                                                  @RequestParam(required = false) Double minScore,
                                                  @PageableDefault(size = 20) Pageable pageable) {
        return applications.listForJob(user, id, minScore, pageable);
    }

    /** Relance l'analyse IA de toutes les candidatures d'une offre (ex. après modification de l'offre). */
    @PostMapping("/api/recruiter/jobs/{id}/analyze-all")
    @PreAuthorize("hasAnyRole('RECRUITER','ADMIN')")
    public Map<String, Integer> analyzeAll(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return Map.of("queued", applications.requestAnalysisForJob(user, id));
    }
}
