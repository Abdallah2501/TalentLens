package com.recrutement.controller;

import com.recrutement.service.CompanyService;
import com.recrutement.dto.Dtos.UserDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.recrutement.entity.User;
import com.recrutement.entity.Role;
import com.recrutement.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController @RequiredArgsConstructor
public class CompanyController {
    private final CompanyService service;
    @GetMapping("/api/entreprises")
    public List<CompanyService.View> list() { return service.list(); }
    @GetMapping("/api/entreprises/{id}")
    public CompanyService.View get(@PathVariable Long id) { return service.get(id); }
    @GetMapping("/api/entreprises/{id}/offres")
    public List<com.recrutement.dto.Dtos.JobDto> offers(@PathVariable Long id) { return service.offers(id); }
    @GetMapping("/api/admin/offres-sans-entreprise") @PreAuthorize("hasRole('ADMIN')")
    public List<com.recrutement.dto.Dtos.JobDto> unassigned() { return service.unassignedOffers(); }
    @PutMapping("/api/admin/entreprises/{id}/offres/{jobId}") @PreAuthorize("hasRole('ADMIN')")
    public void assignOffer(@PathVariable Long id, @PathVariable Long jobId) { service.assignOffer(id, jobId); }
    @GetMapping("/api/recruiter/entreprise")
    @PreAuthorize("hasRole('RECRUITER')")
    public CompanyService.View mine(@AuthenticationPrincipal User u) {
        if (u.getCompany() == null) throw new ApiException(HttpStatus.CONFLICT, "Aucune entreprise associée");
        return service.get(u.getCompany().getId());
    }
    @PostMapping("/api/admin/entreprises") @PreAuthorize("hasRole('ADMIN')")
    public CompanyService.View create(@Valid @RequestBody CompanyService.Request r) { return service.save(null, r); }
    @PutMapping("/api/admin/entreprises/{id}") @PreAuthorize("hasRole('ADMIN')")
    public CompanyService.View update(@PathVariable Long id, @Valid @RequestBody CompanyService.Request r) { return service.save(id, r); }
    @DeleteMapping("/api/admin/entreprises/{id}") @PreAuthorize("hasRole('ADMIN')")
    public void delete(@PathVariable Long id) { service.delete(id); }
    @GetMapping("/api/admin/entreprises/{id}/recruteurs") @PreAuthorize("hasRole('ADMIN')")
    public List<UserDto> recruiters(@PathVariable Long id) { return service.recruiters(id); }
    @PutMapping("/api/admin/entreprises/{id}/recruteurs/{userId}") @PreAuthorize("hasRole('ADMIN')")
    public void assign(@PathVariable Long id, @PathVariable Long userId) { service.assignRecruiter(userId, id); }
}

