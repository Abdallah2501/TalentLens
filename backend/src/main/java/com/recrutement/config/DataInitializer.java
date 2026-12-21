package com.recrutement.config;

import com.recrutement.entity.Role;
import com.recrutement.entity.User;
import com.recrutement.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Crée un administrateur et un recruteur de démonstration au premier démarrage. */
@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final UserRepository users;
    private final PasswordEncoder encoder;

    @Value("${app.seed.admin-email}")
    private String adminEmail;
    @Value("${app.seed.admin-password}")
    private String adminPassword;
    @Value("${app.seed.recruiter-email}")
    private String recruiterEmail;
    @Value("${app.seed.recruiter-password}")
    private String recruiterPassword;

    @Override
    public void run(String... args) {
        seed("Administrateur", adminEmail, adminPassword, Role.ADMIN);
        seed("Recruteur Démo", recruiterEmail, recruiterPassword, Role.RECRUITER);
    }

    private void seed(String name, String email, String password, Role role) {
        if (users.existsByEmail(email)) {
            return;
        }
        User u = new User();
        u.setFullName(name);
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(password));
        u.setRole(role);
        users.save(u);
        log.info("Compte {} créé : {}", role, email);
    }
}
