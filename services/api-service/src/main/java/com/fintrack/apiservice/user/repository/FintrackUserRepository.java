package com.fintrack.apiservice.user.repository;

import com.fintrack.apiservice.user.entity.FintrackUser;
import com.fintrack.apiservice.user.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FintrackUserRepository extends JpaRepository<FintrackUser, Long> {
    boolean existsByUsername(String username);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByEmail(String email);

    boolean existsByEmailIgnoreCase(String email);

    Optional<FintrackUser> findByEmail(String email);

    Optional<FintrackUser> findByEmailIgnoreCase(String email);

    Optional<FintrackUser> findByUsername(String username);

    Optional<FintrackUser> findByUsernameIgnoreCase(String username);

    boolean existsByRole(Role role);
}