package com.recrutement.controller;

import com.recrutement.dto.Dtos.InterviewDto;
import com.recrutement.dto.Dtos.InterviewRequest;
import com.recrutement.entity.User;
import com.recrutement.service.InterviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController @RequiredArgsConstructor
public class InterviewController {
    private final InterviewService interviews;
    @GetMapping("/api/candidate/interviews") @PreAuthorize("hasRole('CANDIDATE')")
    public List<InterviewDto> mine(@AuthenticationPrincipal User user) { return interviews.mine(user); }
    @PostMapping("/api/applications/{id}/interviews") @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('RECRUITER','ADMIN')")
    public InterviewDto plan(@AuthenticationPrincipal User user, @PathVariable Long id, @Valid @RequestBody InterviewRequest request) { return interviews.plan(user, id, request); }
    @PutMapping("/api/interviews/{id}") @PreAuthorize("hasAnyRole('RECRUITER','ADMIN')")
    public InterviewDto update(@AuthenticationPrincipal User user, @PathVariable Long id, @Valid @RequestBody InterviewRequest request) { return interviews.update(user, id, request); }
    @DeleteMapping("/api/interviews/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('RECRUITER','ADMIN')")
    public void cancel(@AuthenticationPrincipal User user, @PathVariable Long id) { interviews.cancel(user, id); }
}
