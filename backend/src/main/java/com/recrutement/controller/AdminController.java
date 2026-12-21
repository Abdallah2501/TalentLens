package com.recrutement.controller;

import com.recrutement.dto.Dtos.CreateUserRequest;
import com.recrutement.dto.Dtos.UserDto;
import com.recrutement.entity.User;
import com.recrutement.service.UserAdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminController {

    private final UserAdminService users;

    @GetMapping
    public List<UserDto> list() {
        return users.list();
    }

    /** Création d'un compte (typiquement un recruteur) par l'administrateur. */
    @PostMapping
    public ResponseEntity<UserDto> create(@Valid @RequestBody CreateUserRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(users.create(req));
    }

    @PatchMapping("/{id}/enabled")
    public UserDto setEnabled(@AuthenticationPrincipal User current, @PathVariable Long id,
                              @RequestParam boolean value) {
        return users.setEnabled(current, id, value);
    }
}
