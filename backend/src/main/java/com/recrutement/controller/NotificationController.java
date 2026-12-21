package com.recrutement.controller;

import com.recrutement.dto.Dtos.NotificationDto;
import com.recrutement.entity.User;
import com.recrutement.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notifications;

    @GetMapping
    public List<NotificationDto> list(@AuthenticationPrincipal User user) {
        return notifications.list(user);
    }

    @PostMapping("/{id}/read")
    public NotificationDto markRead(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return notifications.markSeen(user, id);
    }
}
