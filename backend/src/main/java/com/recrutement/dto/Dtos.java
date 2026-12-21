package com.recrutement.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.recrutement.entity.AiStatus;
import com.recrutement.entity.ApplicationStatus;
import com.recrutement.entity.JobStatus;
import com.recrutement.entity.Role;
import com.recrutement.entity.InterviewType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class Dtos {

    private Dtos() {
    }

    // ---------- Auth / utilisateurs ----------
    public record RegisterRequest(
            @NotBlank @Size(max = 120) String fullName,
            @NotBlank @Email String email,
            @NotBlank @Size(min = 8, message = "Le mot de passe doit contenir au moins 8 caractères") String password) {
    }

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {
    }

    public record UserDto(Long id, String fullName, String email, Role role, boolean enabled, Long companyId) {
    }

    public record AuthResponse(String token, UserDto user) {
    }

    public record CreateUserRequest(
            @NotBlank @Size(max = 120) String fullName,
            @NotBlank @Email String email,
            @NotBlank @Size(min = 8, message = "Le mot de passe doit contenir au moins 8 caractères") String password,
            @NotNull Role role) {
    }

    public record ForgotPasswordRequest(@NotBlank @Email String email) {
    }

    public record ResetPasswordRequest(
            @NotBlank String token,
            @NotBlank @Size(min = 8, message = "Le mot de passe doit contenir au moins 8 caractères") String newPassword) {
    }

    public record MessageResponse(String message) {
    }

    // ---------- Offres ----------
    public record JobRequest(
            @NotBlank @Size(max = 200) String title,
            @NotBlank String description,
            List<String> requiredSkills,
            @PositiveOrZero Double minExperienceYears,
            @Size(max = 120) String location,
            @Size(max = 60) String contractType, Long companyId) {
    }

    public record JobDto(
            Long id, String title, String description, List<String> requiredSkills,
            double minExperienceYears, String location, String contractType, JobStatus status,
            String recruiterName, Instant createdAt, Instant publishedAt, Instant closedAt,
            Long applicationsCount, Long companyId, String companyName) {
    }

    // ---------- Candidatures ----------
    public record HistoryDto(ApplicationStatus status, String statusLabel, String comment, Instant changedAt) {
    }

    /** Les champs IA (aiStatus, matchScore, matchExplanation, matchDetails) sont null pour un candidat. */
    public record ApplicationDto(
            Long id, Long jobId, String jobTitle, String jobLocation,
            Long candidateId, String candidateName, String candidateEmail,
            ApplicationStatus status, String statusLabel,
            AiStatus aiStatus, Double matchScore, String matchExplanation, JsonNode matchDetails,
            Instant appliedAt, Instant updatedAt, String resumeName, List<HistoryDto> history) {
    }

    public record StatusUpdateRequest(
            @NotNull ApplicationStatus status,
            @Size(max = 500) String comment) {
    }

    // ---------- Notifications / statistiques ----------
    public record NotificationDto(Long id, String message, Long applicationId, boolean seen, Instant createdAt) {
    }

    public record InterviewRequest(@NotNull Instant scheduledAt, @NotNull InterviewType type,
                                   @NotBlank @Size(max = 500) String locationOrLink) { }
    public record InterviewDto(Long id, Long applicationId, String jobTitle, Instant scheduledAt,
                               InterviewType type, String locationOrLink, boolean cancelled) { }

    public record RecruiterStats(
            long totalJobs, long publishedJobs, long totalApplications,
            long shortlisted, long accepted, long rejected,
            double hireRatePercent, Double avgHiringDays,
            Map<String, Long> applicationsByStatus) {
    }

    // ---------- Profil professionnel candidat ----------
    public record ExperienceRequest(@NotBlank @Size(max = 200) String position,
                                    @Size(max = 200) String company, String description,
                                    LocalDate startDate, LocalDate endDate, boolean current) { }
    public record ExperienceDto(Long id, String position, String company, String description,
                                LocalDate startDate, LocalDate endDate, boolean current) { }

    public record DiplomaRequest(@NotBlank @Size(max = 240) String title,
                                 @Size(max = 240) String institution, @Size(max = 160) String field,
                                 @Size(max = 120) String level, Integer graduationYear) { }
    public record DiplomaDto(Long id, String title, String institution, String field,
                             String level, Integer graduationYear) { }

    public record TrainingRequest(@NotBlank @Size(max = 240) String title,
                                  @Size(max = 240) String provider, String description,
                                  LocalDate startDate, LocalDate endDate) { }
    public record TrainingDto(Long id, String title, String provider, String description,
                              LocalDate startDate, LocalDate endDate) { }

    public record CompetencyRequest(@NotBlank @Size(max = 200) String name, @Size(max = 80) String level) { }
    public record CompetencyDto(Long id, String name, String level) { }
      public record CandidateProfileRequest(List<@Valid ExperienceRequest> experiences, List<@Valid DiplomaRequest> diplomas,
                                            List<@Valid TrainingRequest> trainings, List<@Valid CompetencyRequest> competencies) { }
    public record CandidateProfileDto(Long id, List<ExperienceDto> experiences, List<DiplomaDto> diplomas,
                                      List<TrainingDto> trainings, List<CompetencyDto> competencies,
                                      Instant extractedAt) { }

    // Réponse structurée du service IA. Les annotations gardent le JSON Python en snake_case.
    public record ExtractedExperience(String position, String company, String description,
                                      @JsonProperty("start_date") LocalDate startDate,
                                      @JsonProperty("end_date") LocalDate endDate,
                                      @JsonProperty("current") boolean current) { }
    public record ExtractedDiploma(String title, String institution, String field, String level,
                                   @JsonProperty("graduation_year") Integer graduationYear) { }
    public record ExtractedTraining(String title, String provider, String description,
                                    @JsonProperty("start_date") LocalDate startDate,
                                    @JsonProperty("end_date") LocalDate endDate) { }
    public record ResumeIndexResponse(@JsonProperty("resume_id") long resumeId,
                                      @JsonProperty("resume_hash") String resumeHash,
                                      int chunks, List<String> emails, List<String> phones,
                                      List<String> skills,
                                      @JsonProperty("experience_years") Double experienceYears,
                                      @JsonProperty("text_preview") String textPreview,
                                      List<ExtractedExperience> experiences,
                                      List<ExtractedDiploma> diplomas,
                                      List<ExtractedTraining> trainings) { }
}
