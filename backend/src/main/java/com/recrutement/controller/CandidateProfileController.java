package com.recrutement.controller;

import com.recrutement.dto.Dtos.CandidateProfileDto;
import com.recrutement.dto.Dtos.CandidateProfileRequest;
import com.recrutement.entity.User;
import com.recrutement.service.CandidateProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/candidate/profile")
@RequiredArgsConstructor
@PreAuthorize("hasRole('CANDIDATE')")
public class CandidateProfileController {
    private final CandidateProfileService profiles;

    @GetMapping
    public CandidateProfileDto mine(@AuthenticationPrincipal User user) {
        return profiles.getMine(user);
    }

    @PutMapping
    public CandidateProfileDto update(@AuthenticationPrincipal User user,
                                      @Valid @RequestBody CandidateProfileRequest request) {
        return profiles.replaceMine(user, request);
    }
}
