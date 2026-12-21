package com.recrutement.service;

import com.recrutement.dto.Dtos.RecruiterStats;
import com.recrutement.entity.Application;
import com.recrutement.entity.ApplicationStatus;
import com.recrutement.entity.JobOffer;
import com.recrutement.entity.JobStatus;
import com.recrutement.entity.Role;
import com.recrutement.entity.User;
import com.recrutement.repository.ApplicationRepository;
import com.recrutement.repository.JobOfferRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class StatsService {

    private static final Set<ApplicationStatus> SHORTLISTED_OR_BEYOND = EnumSet.of(
            ApplicationStatus.SHORTLISTED, ApplicationStatus.HR_INTERVIEW,
            ApplicationStatus.TECH_INTERVIEW, ApplicationStatus.ACCEPTED);

    private final JobOfferRepository jobs;
    private final ApplicationRepository applications;

    @Transactional(readOnly = true)
    public RecruiterStats recruiterStats(User user) {
        boolean admin = user.getRole() == Role.ADMIN;
        List<JobOffer> myJobs = admin ? jobs.findAll() : jobs.findByRecruiterIdOrderByCreatedAtDesc(user.getId());
        List<Application> apps = admin ? applications.findAll() : applications.findByJobOfferRecruiterId(user.getId());

        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (ApplicationStatus s : ApplicationStatus.values()) {
            byStatus.put(s.name(), apps.stream().filter(a -> a.getStatus() == s).count());
        }
        long total = apps.size();
        long accepted = byStatus.get(ApplicationStatus.ACCEPTED.name());
        long rejected = byStatus.get(ApplicationStatus.REJECTED.name());
        long shortlisted = apps.stream().filter(a -> SHORTLISTED_OR_BEYOND.contains(a.getStatus())).count();

        Double avgDays = apps.stream()
                .filter(a -> a.getStatus() == ApplicationStatus.ACCEPTED && a.getDecidedAt() != null)
                .mapToDouble(a -> Duration.between(a.getAppliedAt(), a.getDecidedAt()).toSeconds() / 86400.0)
                .average().stream().boxed().findFirst().orElse(null);

        double hireRate = total == 0 ? 0 : Math.round(accepted * 1000.0 / total) / 10.0;
        long published = myJobs.stream().filter(j -> j.getStatus() == JobStatus.PUBLISHED).count();
        return new RecruiterStats(myJobs.size(), published, total, shortlisted, accepted, rejected,
                hireRate, avgDays == null ? null : Math.round(avgDays * 10.0) / 10.0, byStatus);
    }
}
