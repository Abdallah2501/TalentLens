package com.recrutement.service;

import com.recrutement.dto.Dtos.InterviewDto;
import com.recrutement.dto.Dtos.InterviewRequest;
import com.recrutement.entity.*;
import com.recrutement.exception.ApiException;
import com.recrutement.repository.ApplicationRepository;
import com.recrutement.repository.InterviewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service @RequiredArgsConstructor
public class InterviewService {
    private final InterviewRepository interviews;
    private final ApplicationRepository applications;
    private final NotificationService notifications;

    @Transactional
    public InterviewDto plan(User user, Long applicationId, InterviewRequest request) {
        Application application = manageable(user, applicationId);
        Interview interview = new Interview();
        interview.setApplication(application);
        fill(interview, request);
        interview = interviews.save(interview);
        notifications.send(application.getCandidate(), "Un entretien " + label(request.type()) +
                " est planifié le " + request.scheduledAt() + " pour « " + application.getJobOffer().getTitle() + " »", application);
        return dto(interview);
    }

    @Transactional
    public InterviewDto update(User user, Long id, InterviewRequest request) {
        Interview interview = loadOwned(user, id);
        if (interview.isCancelled()) throw new ApiException(HttpStatus.CONFLICT, "Cet entretien est annulé");
        fill(interview, request);
        return dto(interview);
    }

    @Transactional
    public void cancel(User user, Long id) {
        Interview interview = loadOwned(user, id);
        interview.setCancelled(true);
        notifications.send(interview.getApplication().getCandidate(), "Un entretien pour « " +
                interview.getApplication().getJobOffer().getTitle() + " » a été annulé", interview.getApplication());
    }

    @Transactional(readOnly = true)
    public List<InterviewDto> mine(User candidate) {
        return interviews.findByApplicationCandidateIdOrderByScheduledAtAsc(candidate.getId()).stream().map(this::dto).toList();
    }

    private Application manageable(User user, Long id) {
        Application application = applications.findWithJobById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Candidature introuvable"));
        if (user.getRole() != Role.ADMIN && !application.getJobOffer().getRecruiter().getId().equals(user.getId()))
            throw new ApiException(HttpStatus.NOT_FOUND, "Candidature introuvable");
        return application;
    }
    private Interview loadOwned(User user, Long id) {
        Interview interview = interviews.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Entretien introuvable"));
        if (user.getRole() != Role.ADMIN && !interview.getApplication().getJobOffer().getRecruiter().getId().equals(user.getId()))
            throw new ApiException(HttpStatus.NOT_FOUND, "Entretien introuvable");
        return interview;
    }
    private void fill(Interview interview, InterviewRequest request) {
        interview.setScheduledAt(request.scheduledAt()); interview.setType(request.type());
        interview.setLocationOrLink(request.locationOrLink().trim());
    }
    private InterviewDto dto(Interview interview) {
        return new InterviewDto(interview.getId(), interview.getApplication().getId(),
                interview.getApplication().getJobOffer().getTitle(), interview.getScheduledAt(),
                interview.getType(), interview.getLocationOrLink(), interview.isCancelled());
    }
    private String label(InterviewType type) { return type == InterviewType.HR ? "RH" : "technique"; }
}
