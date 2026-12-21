package com.recrutement.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.recrutement.dto.Dtos.*;
import com.recrutement.entity.Application;
import com.recrutement.entity.JobOffer;
import com.recrutement.entity.Notification;
import com.recrutement.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/** À appeler à l'intérieur d'une transaction (accès aux relations lazy). */
@Component
@RequiredArgsConstructor
public class Mappers {

    private final ObjectMapper objectMapper;

    public UserDto toUserDto(User u) {
        return new UserDto(u.getId(), u.getFullName(), u.getEmail(), u.getRole(), u.isEnabled(),
                u.getCompany() == null ? null : u.getCompany().getId());
    }

    public JobDto toJobDto(JobOffer j, Long applicationsCount) {
        return new JobDto(j.getId(), j.getTitle(), j.getDescription(), List.copyOf(j.getRequiredSkills()),
                j.getMinExperienceYears(), j.getLocation(), j.getContractType(), j.getStatus(),
                j.getRecruiter().getFullName(), j.getCreatedAt(), j.getPublishedAt(), j.getClosedAt(),
                applicationsCount, j.getCompany() == null ? null : j.getCompany().getId(),
                j.getCompany() == null ? null : j.getCompany().getName());
    }

    /**
     * @param includeAi false pour un candidat : il ne voit ni le score, ni l'explication, ni les détails IA.
     */
    public ApplicationDto toApplicationDto(Application a, boolean includeAi) {
        JsonNode details = null;
        if (includeAi && a.getMatchDetails() != null) {
            try {
                details = objectMapper.readTree(a.getMatchDetails());
            } catch (Exception ignored) {
                // détails illisibles : on les omet
            }
        }
        List<HistoryDto> history = a.getHistory().stream()
                .map(h -> new HistoryDto(h.getStatus(), h.getStatus().getLabel(), h.getComment(), h.getChangedAt()))
                .toList();
        return new ApplicationDto(
                a.getId(),
                a.getJobOffer().getId(), a.getJobOffer().getTitle(), a.getJobOffer().getLocation(),
                a.getCandidate().getId(), a.getCandidate().getFullName(), a.getCandidate().getEmail(),
                a.getStatus(), a.getStatus().getLabel(),
                includeAi ? a.getAiStatus() : null,
                includeAi ? a.getMatchScore() : null,
                includeAi ? a.getMatchExplanation() : null,
                details,
                a.getAppliedAt(), a.getUpdatedAt(), a.getResumeOriginalName(), history);
    }

    public NotificationDto toNotificationDto(Notification n) {
        return new NotificationDto(n.getId(), n.getMessage(),
                n.getApplication() == null ? null : n.getApplication().getId(), n.isSeen(), n.getCreatedAt());
    }
}
