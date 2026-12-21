package com.recrutement.service;

import com.recrutement.dto.Dtos.*;
import com.recrutement.entity.*;
import com.recrutement.exception.ApiException;
import com.recrutement.repository.CandidateProfileRepository;
import com.recrutement.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CandidateProfileService {
    private final CandidateProfileRepository profiles;
    private final UserRepository users;
    private final CompetencyService competencyService;

    @Transactional
    public CandidateProfileDto getMine(User user) {
        return toDto(getOrCreate(user));
    }

    @Transactional
    public CandidateProfileDto replaceMine(User user, CandidateProfileRequest request) {
        CandidateProfile profile = getOrCreate(user);
        apply(profile, request);
        return toDto(profile);
    }

    @Transactional
    public void saveExtraction(Long userId, ResumeIndexResponse extraction) {
        if (extraction == null || extraction.resumeHash() == null || extraction.resumeHash().isBlank()) return;
        User candidate = users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Candidat introuvable"));
        CandidateProfile profile = getOrCreate(candidate);
        if (extraction.resumeHash().equals(profile.getResumeSha256())) return;

        boolean hasStructuredData = safe(extraction.experiences()).stream().anyMatch(e -> e != null)
                || safe(extraction.diplomas()).stream().anyMatch(d -> d != null)
                || safe(extraction.trainings()).stream().anyMatch(t -> t != null)
                || safe(extraction.skills()).stream().anyMatch(s -> s != null && !s.isBlank());
        if (!hasStructuredData) {
            // Un CV scanné ou atypique ne doit pas effacer un profil déjà renseigné manuellement.
            profile.setResumeSha256(extraction.resumeHash());
            profile.setExtractedAt(Instant.now());
            return;
        }

        CandidateProfileRequest request = new CandidateProfileRequest(
                safe(extraction.experiences()).stream().map(e -> new ExperienceRequest(
                        e.position(), e.company(), e.description(), e.startDate(), e.endDate(), e.current())).toList(),
                safe(extraction.diplomas()).stream().map(d -> new DiplomaRequest(
                        d.title(), d.institution(), d.field(), d.level(), d.graduationYear())).toList(),
                safe(extraction.trainings()).stream().map(t -> new TrainingRequest(
                        t.title(), t.provider(), t.description(), t.startDate(), t.endDate())).toList(),
                safe(extraction.skills()).stream().filter(s -> s != null && !s.isBlank())
                        .map(s -> new CompetencyRequest(s.trim(), null)).toList());
        apply(profile, request);
        profile.setResumeSha256(extraction.resumeHash());
        profile.setExtractedAt(Instant.now());
    }

    private CandidateProfile getOrCreate(User user) {
        if (user.getRole() != Role.CANDIDATE)
            throw new ApiException(HttpStatus.FORBIDDEN, "Seul un candidat possède un profil professionnel");
        return profiles.findByUserId(user.getId()).orElseGet(() -> {
            CandidateProfile profile = new CandidateProfile();
            profile.setUser(user);
            return profiles.save(profile);
        });
    }

    private void apply(CandidateProfile profile, CandidateProfileRequest request) {
        profile.clearProfessionalData();
        if (request.experiences() != null) for (ExperienceRequest item : request.experiences()) {
            if (item == null) continue;
            ProfessionalExperience entity = new ProfessionalExperience();
            entity.setProfile(profile);
            if (item.position() == null || item.position().isBlank()) continue;
            entity.setPosition(item.position().trim());
            entity.setCompany(clean(item.company()));
            entity.setDescription(clean(item.description()));
            entity.setStartDate(item.startDate());
            entity.setEndDate(item.current() ? null : item.endDate());
            entity.setCurrent(item.current());
            profile.getExperiences().add(entity);
        }
        if (request.diplomas() != null) for (DiplomaRequest item : request.diplomas()) {
            if (item == null) continue;
            Diploma entity = new Diploma();
            entity.setProfile(profile);
            if (item.title() == null || item.title().isBlank()) continue;
            entity.setTitle(item.title().trim());
            entity.setInstitution(clean(item.institution()));
            entity.setField(clean(item.field()));
            entity.setLevel(clean(item.level()));
            entity.setGraduationYear(item.graduationYear());
            profile.getDiplomas().add(entity);
        }
        if (request.trainings() != null) for (TrainingRequest item : request.trainings()) {
            if (item == null) continue;
            Training entity = new Training();
            entity.setProfile(profile);
            if (item.title() == null || item.title().isBlank()) continue;
            entity.setTitle(item.title().trim());
            entity.setProvider(clean(item.provider()));
            entity.setDescription(clean(item.description()));
            entity.setStartDate(item.startDate());
            entity.setEndDate(item.endDate());
            profile.getTrainings().add(entity);
        }
        if (request.competencies() != null) {
            var resolved = competencyService.resolveNames(request.competencies().stream()
                    .filter(c -> c != null && c.name() != null && !c.name().isBlank())
                    .map(CompetencyRequest::name).toList());
            for (Competency competency : resolved) {
                String level = request.competencies().stream()
                        .filter(c -> c != null && c.name() != null && c.name().equalsIgnoreCase(competency.getName()))
                        .map(CompetencyRequest::level).filter(l -> l != null && !l.isBlank()).findFirst().orElse(null);
                CandidateCompetency link = new CandidateCompetency();
                link.setProfile(profile);
                link.setCompetency(competency);
                link.setLevel(clean(level));
                profile.getCompetencies().add(link);
            }
        }
    }

    private CandidateProfileDto toDto(CandidateProfile profile) {
        return new CandidateProfileDto(profile.getId(),
                profile.getExperiences().stream().map(e -> new ExperienceDto(e.getId(), e.getPosition(), e.getCompany(),
                        e.getDescription(), e.getStartDate(), e.getEndDate(), e.isCurrent())).toList(),
                profile.getDiplomas().stream().map(d -> new DiplomaDto(d.getId(), d.getTitle(), d.getInstitution(),
                        d.getField(), d.getLevel(), d.getGraduationYear())).toList(),
                profile.getTrainings().stream().map(t -> new TrainingDto(t.getId(), t.getTitle(), t.getProvider(),
                        t.getDescription(), t.getStartDate(), t.getEndDate())).toList(),
                profile.getCompetencies().stream().map(c -> new CompetencyDto(c.getCompetency().getId(),
                        c.getCompetency().getName(), c.getLevel())).toList(), profile.getExtractedAt());
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static <T> List<T> safe(List<T> values) {
        return values == null ? List.of() : values;
    }
}
