package com.fintrack.apiservice.user.bootstrap;

import com.fintrack.apiservice.user.entity.FintrackUser;
import com.fintrack.apiservice.user.entity.Role;
import com.fintrack.apiservice.user.entity.SupportedCurrency;
import com.fintrack.apiservice.user.repository.FintrackUserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Slf4j
@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private final FintrackUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminUsername;
    private final String adminEmail;
    private final String adminPassword;

    public AdminBootstrapRunner(
            FintrackUserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${fintrack.bootstrap.admin.username:}") String adminUsername,
            @Value("${fintrack.bootstrap.admin.email:}") String adminEmail,
            @Value("${fintrack.bootstrap.admin.password:}") String adminPassword
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminUsername = adminUsername;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (isBlank(adminUsername) || isBlank(adminEmail) || isBlank(adminPassword)) {
            return;
        }
        if (userRepository.existsByRole(Role.ADMIN)) {
            return;
        }
        String normalizedUsername = adminUsername.trim();
        String normalizedEmail = adminEmail.trim();
        if (userRepository.existsByUsernameIgnoreCase(normalizedUsername)
                || userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            log.warn("Skipping admin bootstrap because username or email already exists");
            return;
        }

        FintrackUser admin = new FintrackUser();
        admin.setUsername(normalizedUsername);
        admin.setEmail(normalizedEmail);
        admin.setPasswordHash(passwordEncoder.encode(adminPassword));
        admin.setCurrency(SupportedCurrency.USD);
        admin.setRole(Role.ADMIN);
        admin.setActive(true);
        admin.setCreatedAt(LocalDateTime.now());
        userRepository.save(admin);

        log.info("Bootstrapped initial admin account: username={}", normalizedUsername);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
