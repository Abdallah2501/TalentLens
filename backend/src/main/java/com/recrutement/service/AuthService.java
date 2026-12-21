package com.recrutement.service;

import com.recrutement.dto.Dtos.*;
import com.recrutement.entity.Role;
import com.recrutement.entity.User;
import com.recrutement.exception.ApiException;
import com.recrutement.repository.UserRepository;
import com.recrutement.security.JwtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private static final int MAX_LOGIN_FAILURES = 5;
    private static final long LOGIN_WINDOW_MS = 5 * 60 * 1000L;
    private final ConcurrentHashMap<String, LoginFailures> loginFailures = new ConcurrentHashMap<>();

    private static final class LoginFailures {
        final AtomicInteger count = new AtomicInteger();
        volatile long expiresAt;
    }

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final Mappers mappers;

    private static String normalize(String email) {
        return email.trim().toLowerCase();
    }

    /** Inscription publique : uniquement des comptes CANDIDAT. Les recruteurs sont créés par l'administrateur. */
    @Transactional
    public AuthResponse register(RegisterRequest req) {
        String email = normalize(req.email());
        if (users.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "Un compte existe déjà avec cet email");
        }
        User u = new User();
        u.setFullName(req.fullName().trim());
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(req.password()));
        u.setRole(Role.CANDIDATE);
        u = users.save(u);
        return new AuthResponse(jwt.generate(u), mappers.toUserDto(u));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        String email = normalize(req.email());
        long now = System.currentTimeMillis();
        LoginFailures failures = loginFailures.compute(email, (key, current) ->
                current == null || current.expiresAt <= now ? new LoginFailures() : current);
        if (failures.count.get() >= MAX_LOGIN_FAILURES) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Trop de tentatives. Réessayez dans quelques minutes.");
        }
        User u = users.findByEmail(email).filter(x -> encoder.matches(req.password(), x.getPasswordHash())).orElse(null);
        if (u == null) {
            failures.expiresAt = now + LOGIN_WINDOW_MS;
            failures.count.incrementAndGet();
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Email ou mot de passe incorrect");
        }
        loginFailures.remove(email);
        if (!u.isEnabled()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Compte désactivé");
        }
        return new AuthResponse(jwt.generate(u), mappers.toUserDto(u));
    }

    /**
     * Génère un jeton de réinitialisation valable 1 h. Pas de serveur SMTP dans ce projet :
     * le jeton est affiché dans les logs du backend (à remplacer par un envoi d'email en production).
     * La réponse est identique que l'email existe ou non (pas de fuite d'information).
     */
    @Transactional
    public MessageResponse forgotPassword(ForgotPasswordRequest req) {
        users.findByEmail(normalize(req.email())).ifPresent(u -> {
            u.setResetToken(UUID.randomUUID().toString());
            u.setResetTokenExpiry(Instant.now().plus(1, ChronoUnit.HOURS));
            log.info("Jeton de réinitialisation pour {} : {}", u.getEmail(), u.getResetToken());
        });
        return new MessageResponse("Si un compte existe avec cet email, un lien de réinitialisation a été envoyé.");
    }

    @Transactional
    public MessageResponse resetPassword(ResetPasswordRequest req) {
        User u = users.findByResetToken(req.token())
                .filter(x -> x.getResetTokenExpiry() != null && x.getResetTokenExpiry().isAfter(Instant.now()))
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Jeton invalide ou expiré"));
        u.setPasswordHash(encoder.encode(req.newPassword()));
        u.setResetToken(null);
        u.setResetTokenExpiry(null);
        return new MessageResponse("Mot de passe modifié");
    }
}
