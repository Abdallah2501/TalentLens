package com.recrutement.service;

import com.recrutement.entity.*;
import com.recrutement.repository.*;
import com.recrutement.exception.ApiException;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.List;

@Service @RequiredArgsConstructor
public class CompanyService {
    public record Request(@NotBlank @Size(max=200) String name, String description,
        @Size(max=200) String sector, @Size(max=300) String address, @Size(max=120) String city,
        @Size(max=120) String country, @Size(max=500) String website, String logo,
        @Email @Size(max=254) String contactEmail, @Size(max=60) String phone) {}
    public record View(Long id, String name, String description, String sector, String address,
        String city, String country, String website, String logo, String contactEmail, String phone, Instant createdAt) {}
    private final CompanyRepository companies;
    private final UserRepository users;
    private final CompanyDocumentRepository documents;
    private final JobOfferRepository jobs;
    private final Mappers mappers;
    public Company require(Long id) {
        return companies.findById(id).filter(c -> !c.isArchived()).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Entreprise introuvable"));
    }
    public View view(Company c) {
        return new View(c.getId(), c.getName(), c.getDescription(), c.getSector(), c.getAddress(), c.getCity(),
            c.getCountry(), c.getWebsite(), c.getLogo(), c.getContactEmail(), c.getPhone(), c.getCreatedAt());
    }
    @Transactional(readOnly=true)
    public List<View> list() { return companies.findByArchivedFalse().stream().map(this::view).toList(); }
    @Transactional(readOnly=true)
    public View get(Long id) { return view(require(id)); }
    @Transactional(readOnly=true)
    public List<com.recrutement.dto.Dtos.JobDto> offers(Long id) {
        require(id);
        return jobs.findByCompanyIdAndStatusOrderByPublishedAtDesc(id, JobStatus.PUBLISHED).stream()
            .map(j -> mappers.toJobDto(j, null)).toList();
    }
    @Transactional(readOnly=true)
    public List<com.recrutement.dto.Dtos.JobDto> unassignedOffers() {
        return jobs.findByCompanyIsNull().stream().map(j -> mappers.toJobDto(j, null)).toList();
    }
    @Transactional
    public void assignOffer(Long companyId, Long jobId) {
        Company company = require(companyId);
        JobOffer job = jobs.findById(jobId).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Offre introuvable"));
        if (job.getCompany() != null) throw new ApiException(HttpStatus.CONFLICT, "Offre déjà associée");
        User creator = job.getRecruiter();
        if (creator.getRole() == Role.RECRUITER && (creator.getCompany() == null || !creator.getCompany().getId().equals(companyId)))
            throw new ApiException(HttpStatus.CONFLICT, "Associez d’abord le recruteur à cette entreprise");
        job.setCompany(company);
    }
    @Transactional
    public View save(Long id, Request r) {
        Company c = id == null ? new Company() : require(id);
        c.setName(r.name().trim()); c.setDescription(r.description()); c.setSector(r.sector());
        c.setAddress(r.address()); c.setCity(r.city()); c.setCountry(r.country()); c.setWebsite(r.website());
        c.setLogo(r.logo()); c.setContactEmail(r.contactEmail()); c.setPhone(r.phone());
        return view(companies.save(c));
    }
    @Transactional(readOnly=true)
    public List<com.recrutement.dto.Dtos.UserDto> recruiters(Long id) {
        require(id);
        return users.findByCompanyId(id).stream().filter(u -> u.getRole() == Role.RECRUITER)
            .map(u -> new com.recrutement.dto.Dtos.UserDto(u.getId(), u.getFullName(), u.getEmail(), u.getRole(), u.isEnabled(), id)).toList();
    }
    @Transactional
    public void assignRecruiter(Long userId, Long companyId) {
        User u = users.findById(userId).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Utilisateur introuvable"));
        if (u.getRole() != Role.RECRUITER) throw new ApiException(HttpStatus.BAD_REQUEST, "Un recruteur est requis");
        Company c = require(companyId);
        if (u.getCompany() != null && !u.getCompany().getId().equals(companyId))
            throw new ApiException(HttpStatus.CONFLICT, "Le recruteur appartient déjà à une entreprise");
        List<JobOffer> legacy = jobs.findByRecruiterIdOrderByCreatedAtDesc(userId);
        if (legacy.stream().anyMatch(j -> j.getCompany() != null && !j.getCompany().getId().equals(companyId)))
            throw new ApiException(HttpStatus.CONFLICT, "Des offres sont associées à une autre entreprise");
        u.setCompany(c);
        legacy.stream().filter(j -> j.getCompany() == null).forEach(j -> j.setCompany(c));
    }
    @Transactional
    public void delete(Long id) {
        Company c = require(id);
        if (documents.countByCompanyId(id) > 0)
            throw new ApiException(HttpStatus.CONFLICT, "Supprimez les documents associés avant suppression");
        users.findByCompanyId(id).forEach(u -> u.setCompany(null));
        jobs.findByCompanyIdOrderByCreatedAtDesc(id).forEach(j -> {
            if (j.getStatus() != JobStatus.CLOSED) {
                j.setStatus(JobStatus.CLOSED); j.setClosedAt(Instant.now());
            }
        });
        c.setArchived(true);
    }
}

