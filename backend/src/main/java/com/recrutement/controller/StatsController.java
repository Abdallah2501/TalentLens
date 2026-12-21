package com.recrutement.controller;

import com.recrutement.dto.Dtos.RecruiterStats;
import com.recrutement.entity.User;
import com.recrutement.service.StatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class StatsController {

    private final StatsService stats;

    @GetMapping("/api/recruiter/stats")
    @PreAuthorize("hasAnyRole('RECRUITER','ADMIN')")
    public RecruiterStats recruiterStats(@AuthenticationPrincipal User user) {
        return stats.recruiterStats(user);
    }
}
