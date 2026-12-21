package com.recrutement.service;

import com.recrutement.dto.Dtos.CreateUserRequest;
import com.recrutement.dto.Dtos.UserDto;
import com.recrutement.entity.User;
import com.recrutement.exception.ApiException;
import com.recrutement.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserAdminService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final Mappers mappers;

    @Transactional(readOnly = true)
    public List<UserDto> list() {
        return users.findAllByOrderByCreatedAtDesc().stream().map(mappers::toUserDto).toList();
    }

    @Transactional
    public UserDto create(CreateUserRequest req) {
        String email = req.email().trim().toLowerCase();
        if (users.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "Un compte existe déjà avec cet email");
        }
        User u = new User();
        u.setFullName(req.fullName().trim());
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(req.password()));
        u.setRole(req.role());
        return mappers.toUserDto(users.save(u));
    }

    @Transactional
    public UserDto setEnabled(User current, Long id, boolean enabled) {
        if (current.getId().equals(id) && !enabled) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Vous ne pouvez pas désactiver votre propre compte");
        }
        User u = users.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Utilisateur introuvable"));
        u.setEnabled(enabled);
        return mappers.toUserDto(u);
    }
}
