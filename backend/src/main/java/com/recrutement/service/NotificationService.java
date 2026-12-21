package com.recrutement.service;

import com.recrutement.dto.Dtos.NotificationDto;
import com.recrutement.entity.Notification;
import com.recrutement.entity.Application;
import com.recrutement.entity.User;
import com.recrutement.exception.ApiException;
import com.recrutement.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository repo;
    private final Mappers mappers;

    @Transactional
    public void send(User user, String message, Application application) {
        Notification n = new Notification();
        n.setUser(user);
        n.setMessage(message.length() > 500 ? message.substring(0, 500) : message);
        n.setApplication(application);
        repo.save(n);
    }

    @Transactional(readOnly = true)
    public List<NotificationDto> list(User user) {
        return repo.findTop50ByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(mappers::toNotificationDto).toList();
    }

    @Transactional
    public NotificationDto markSeen(User user, Long id) {
        Notification n = repo.findById(id)
                .filter(x -> x.getUser().getId().equals(user.getId()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Notification introuvable"));
        n.setSeen(true);
        return mappers.toNotificationDto(n);
    }
}
