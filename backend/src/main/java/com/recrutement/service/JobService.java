package com.recrutement.service;

import com.recrutement.dto.Dtos.JobDto;
import com.recrutement.dto.Dtos.JobRequest;
import com.recrutement.entity.JobOffer;
import com.recrutement.entity.JobStatus;
import com.recrutement.entity.Role;
import com.recrutement.entity.User;
import com.recrutement.entity.Company;
import com.recrutement.repository.CompanyRepository;
import com.recrutement.exception.ApiException;
import com.recrutement.repository.ApplicationRepository;
import com.recrutement.repository.JobOfferRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Service
@RequiredArgsConstructor
public class JobService {

    private final JobOfferRepository jobs;
    private final ApplicationRepository applications;
    private final Mappers mappers;
    private final CompetencyService competencyService;
    private final CompanyRepository companies;

    // ---------- Consultation publique ----------
    @Transactional(readOnly = true)
    public Page<JobDto> searchPublished(String q, String location, String contractType,
                                        Double maxExperience, String skill, Pageable pageable) {
        String qq = q == null ? "" : q.trim().toLowerCase();
        String ll = location == null ? "" : location.trim().toLowerCase();
        String cc = contractType == null ? "" : contractType.trim().toLowerCase();
        String ss = skill == null ? "" : skill.trim().toLowerCase();
        return jobs.searchPublished(qq, ll, cc, maxExperience, ss, pageable)
                .map(j -> mappers.toJobDto(j, null));
    }

    @Transactional(readOnly = true)
    public JobDto getPublished(Long id) {
        JobOffer j = jobs.findById(id)
                .filter(x -> x.getStatus() == JobStatus.PUBLISHED)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Offre introuvable"));
        return mappers.toJobDto(j, null);
    }

    // ---------- Espace recruteur ----------
    /** Retourne l'offre si elle appartient au recruteur (ou si l'utilisateur est administrateur). */
    public JobOffer getOwned(User user, Long id) {
        JobOffer j = jobs.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Offre introuvable"));
        if (user.getRole() != Role.ADMIN && !sameCompanyOrOwner(user, j)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Offre introuvable");
        }
        return j;
    }

    public static boolean sameCompanyOrOwner(User user, JobOffer job) {
        if (user.getCompany() != null && job.getCompany() != null) {
            return user.getCompany().getId().equals(job.getCompany().getId());
        }
        return job.getCompany() == null && job.getRecruiter().getId().equals(user.getId());
    }

    @Transactional(readOnly = true)
    public List<JobDto> listMine(User user) {
        List<JobOffer> list = user.getRole() == Role.ADMIN
                ? jobs.findAll()
                : user.getCompany() != null ? jobs.findByCompanyIdOrderByCreatedAtDesc(user.getCompany().getId())
                : jobs.findByRecruiterIdOrderByCreatedAtDesc(user.getId());
        return list.stream()
                .map(j -> mappers.toJobDto(j, applications.countByJobOfferId(j.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public JobDto getMine(User user, Long id) {
        JobOffer j = getOwned(user, id);
        return mappers.toJobDto(j, applications.countByJobOfferId(j.getId()));
    }

    @Transactional
    public JobDto create(User recruiter, JobRequest req) {
        JobOffer j = new JobOffer();
        j.setRecruiter(recruiter);
        Company company = recruiter.getRole() == Role.ADMIN && req.companyId() != null
                ? companies.findById(req.companyId()).filter(c -> !c.isArchived()).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Entreprise introuvable"))
                : recruiter.getCompany();
        if (company == null) throw new ApiException(HttpStatus.BAD_REQUEST, "Associez une entreprise au recruteur avant de créer une offre");
        j.setCompany(company);
        j.setStatus(JobStatus.DRAFT);
        fill(j, req);
        return mappers.toJobDto(jobs.save(j), 0L);
    }

    @Transactional
    public JobDto update(User user, Long id, JobRequest req) {
        JobOffer j = getOwned(user, id);
        if (j.getStatus() == JobStatus.CLOSED) {
            throw new ApiException(HttpStatus.CONFLICT, "Une offre clôturée ne peut plus être modifiée");
        }
        fill(j, req);
        return mappers.toJobDto(j, applications.countByJobOfferId(j.getId()));
    }

    @Transactional
    public JobDto publish(User user, Long id) {
        JobOffer j = getOwned(user, id);
        if (j.getCompany() == null) throw new ApiException(HttpStatus.CONFLICT, "Associez une entreprise à cette offre avant publication");
        if (j.getStatus() != JobStatus.DRAFT) {
            throw new ApiException(HttpStatus.CONFLICT, "Seule une offre en brouillon peut être publiée");
        }
        j.setStatus(JobStatus.PUBLISHED);
        j.setPublishedAt(Instant.now());
        return mappers.toJobDto(j, applications.countByJobOfferId(j.getId()));
    }

    @Transactional
    public JobDto close(User user, Long id) {
        JobOffer j = getOwned(user, id);
        if (j.getStatus() != JobStatus.PUBLISHED) {
            throw new ApiException(HttpStatus.CONFLICT, "Seule une offre publiée peut être clôturée");
        }
        j.setStatus(JobStatus.CLOSED);
        j.setClosedAt(Instant.now());
        return mappers.toJobDto(j, applications.countByJobOfferId(j.getId()));
    }

    private void fill(JobOffer j, JobRequest r) {
        j.setTitle(r.title().trim());
        j.setDescription(r.description().trim());
        j.setMinExperienceYears(r.minExperienceYears() == null ? 0 : r.minExperienceYears());
        j.setLocation(r.location());
        j.setContractType(r.contractType());
        j.getRequiredCompetencies().clear();
        j.getRequiredCompetencies().addAll(competencyService.resolveNames(r.requiredSkills()));
    }
}
