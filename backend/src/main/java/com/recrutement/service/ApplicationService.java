package com.recrutement.service;

import com.recrutement.dto.Dtos.ApplicationDto;
import com.recrutement.dto.Dtos.StatusUpdateRequest;
import com.recrutement.entity.*;
import com.recrutement.exception.ApiException;
import com.recrutement.repository.ApplicationRepository;
import com.recrutement.repository.JobOfferRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Service
@RequiredArgsConstructor
public class ApplicationService {

    public record ResumeFile(Resource resource, String name) {
    }

    private final ApplicationRepository applications;
    private final JobOfferRepository jobs;
    private final JobService jobService;
    private final FileStorageService storage;
    private final NotificationService notifications;
    private final AiAnalysisService aiAnalysis;
    private final ApplicationEventPublisher events;
    private final Mappers mappers;

    // ---------- Candidat ----------
    @Transactional
    public ApplicationDto apply(User candidate, Long jobId, MultipartFile file, String coverLetter) {
        JobOffer job = jobs.findById(jobId)
                .filter(j -> j.getStatus() == JobStatus.PUBLISHED)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Offre introuvable ou clôturée"));
        if (applications.existsByJobOfferIdAndCandidateId(jobId, candidate.getId())) {
            throw new ApiException(HttpStatus.CONFLICT, "Vous avez déjà postulé à cette offre");
        }
        FileStorageService.StoredFile stored = storage.storePdf(file);

        Application a = new Application();
        a.setJobOffer(job);
        a.setCandidate(candidate);
        a.setResumePath(stored.storedName());
        a.setResumeOriginalName(stored.originalName());
        a.setCoverLetter(coverLetter);
        a.setStatus(ApplicationStatus.PENDING);
        a.addHistory(ApplicationStatus.PENDING, "Candidature déposée");
        a = applications.save(a);

        notifications.send(job.getRecruiter(),
                "Nouvelle candidature de " + candidate.getFullName() + " pour « " + job.getTitle() + " »", a);
        events.publishEvent(new ApplicationSubmittedEvent(a.getId())); // analyse IA après le commit
        return mappers.toApplicationDto(a, false);
    }

    /** Tableau de bord du candidat : ses candidatures et leur avancement (sans les infos IA). */
    @Transactional(readOnly = true)
    public List<ApplicationDto> listMine(User candidate) {
        return applications.findByCandidateIdOrderByAppliedAtDesc(candidate.getId()).stream()
                .map(a -> mappers.toApplicationDto(a, false)).toList();
    }

    // ---------- Recruteur ----------
    /** Candidatures d'une offre, classées par score décroissant (non analysées en dernier). */
    @Transactional(readOnly = true)
    public Page<ApplicationDto> listForJob(User user, Long jobId, Double minScore, Pageable pageable) {
        jobService.getOwned(user, jobId);
        return applications.findPageForJob(jobId, minScore, pageable).map(a -> mappers.toApplicationDto(a, true));
    }

    @Transactional
    public ApplicationDto updateStatus(User user, Long id, StatusUpdateRequest req) {
        Application a = loadManageable(user, id);
        ApplicationStatus newStatus = req.status();
        if (a.getStatus() == newStatus) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "La candidature a déjà ce statut");
        }
        a.setStatus(newStatus);
        a.setDecidedAt(Set.of(ApplicationStatus.ACCEPTED, ApplicationStatus.REJECTED).contains(newStatus)
                ? Instant.now() : null);
        a.addHistory(newStatus, req.comment());
        notifications.send(a.getCandidate(),
                "Votre candidature pour « " + a.getJobOffer().getTitle() + " » est passée au statut : "
                        + newStatus.getLabel(), a);
        return mappers.toApplicationDto(a, true);
    }

    @Transactional(readOnly = true)
    public void requestAnalysis(User user, Long id) {
        Application a = loadManageable(user, id);
        aiAnalysis.analyzeAsync(a.getId());
    }

    @Transactional(readOnly = true)
    public int requestAnalysisForJob(User user, Long jobId) {
        jobService.getOwned(user, jobId);
        List<Application> list = applications.findByJobOfferId(jobId);
        list.forEach(a -> aiAnalysis.analyzeAsync(a.getId()));
        return list.size();
    }

    // ---------- Accès commun ----------
    @Transactional(readOnly = true)
    public ApplicationDto get(User user, Long id) {
        Application a = loadAccessible(user, id);
        return mappers.toApplicationDto(a, user.getRole() != Role.CANDIDATE);
    }

    @Transactional(readOnly = true)
    public ResumeFile resume(User user, Long id) {
        Application a = loadAccessible(user, id);
        return new ResumeFile(storage.asResource(a.getResumePath()), a.getResumeOriginalName());
    }

    private Application loadAccessible(User user, Long id) {
        Application a = applications.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Candidature introuvable"));
        boolean admin = user.getRole() == Role.ADMIN;
        boolean owner = a.getCandidate().getId().equals(user.getId());
        boolean recruiter = user.getRole() == Role.RECRUITER && JobService.sameCompanyOrOwner(user, a.getJobOffer());
        if (!(admin || owner || recruiter)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Candidature introuvable");
        }
        return a;
    }

    private Application loadManageable(User user, Long id) {
        Application a = applications.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Candidature introuvable"));
        boolean admin = user.getRole() == Role.ADMIN;
        boolean recruiter = user.getRole() == Role.RECRUITER && JobService.sameCompanyOrOwner(user, a.getJobOffer());
        if (!(admin || recruiter)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Candidature introuvable");
        }
        return a;
    }
}
