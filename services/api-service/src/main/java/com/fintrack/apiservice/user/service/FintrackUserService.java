package com.fintrack.apiservice.user.service;

import com.fintrack.apiservice.auth.dto.FintrackUserProfileUpdateRequest;
import com.fintrack.apiservice.auth.refresh.repository.RefreshTokenRepository;
import com.fintrack.apiservice.auth.security.UserSessionStateService;
import com.fintrack.apiservice.user.exception.EmailAlreadyExistsException;
import com.fintrack.apiservice.user.exception.FintrackUserNotFoundException;
import com.fintrack.apiservice.user.entity.FintrackUser;
import com.fintrack.apiservice.user.dto.FintrackUserResponse;
import com.fintrack.apiservice.user.dto.FintrackUserUpdateRequest;
import com.fintrack.apiservice.user.exception.UsernameAlreadyExistsException;
import com.fintrack.apiservice.user.mapper.FintrackUserMapper;
import com.fintrack.apiservice.user.repository.FintrackUserRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class FintrackUserService {

    private final FintrackUserRepository repository;
    private final FintrackUserMapper mapper;
    private final RefreshTokenRepository refreshTokenRepository;
    private final UserSessionStateService userSessionStateService;

    public FintrackUserService(
            FintrackUserRepository repository,
            FintrackUserMapper mapper,
            RefreshTokenRepository refreshTokenRepository,
            UserSessionStateService userSessionStateService
    ) {
        this.repository = repository;
        this.mapper = mapper;
        this.refreshTokenRepository = refreshTokenRepository;
        this.userSessionStateService = userSessionStateService;
    }

    @PreAuthorize("hasRole('ADMIN')")
    public List<FintrackUserResponse> getAllUsers() {
        return repository.findAll()
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @PreAuthorize("hasRole('ADMIN')")
    public FintrackUserResponse getUserById(Long id) {

        FintrackUser user = repository.findById(id)
                .orElseThrow(() -> new FintrackUserNotFoundException(id));

        return mapper.toResponse(user);
    }

    public FintrackUserResponse getUserByUsername(String username) {
        FintrackUser user = repository.findByUsername(username)
                .orElseThrow(() ->
                        new FintrackUserNotFoundException(username)
                );

        return mapper.toResponse(user);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public FintrackUserResponse updateUser(
            Long id,
            FintrackUserUpdateRequest request
    ) {
        FintrackUser user = repository.findById(id)
                .orElseThrow(() ->
                        new FintrackUserNotFoundException(id)
                );

        Optional<FintrackUser> optionalUser = repository.findByUsernameIgnoreCase(request.getUsername());
        if (optionalUser.isPresent() && !optionalUser.get().getId().equals(id)) {
            throw new UsernameAlreadyExistsException(request.getUsername());
        }

        repository.findByEmailIgnoreCase(request.getEmail())
                .filter(existingUser -> !existingUser.getId().equals(id))
                .ifPresent(existingUser -> {
                    throw new EmailAlreadyExistsException(request.getEmail());
                });

        user.setUsername(request.getUsername());
        user.setEmail(request.getEmail());
        if (request.getRole() != null && request.getRole() != user.getRole()) {
            user.setRole(request.getRole());
            user.incrementTokenVersion();
        }
        userSessionStateService.evict(id);

        return mapper.toResponse(user);
    }

    @Transactional
    public FintrackUserResponse updateCurrentUser(
            String currentUsername,
            FintrackUserProfileUpdateRequest request
    ) {
        FintrackUser user = repository.findByUsername(currentUsername)
                .orElseThrow(() ->
                        new FintrackUserNotFoundException(currentUsername)
                );

        repository.findByEmailIgnoreCase(request.getEmail())
                .filter(existingUser ->
                        !existingUser.getId().equals(user.getId())
                )
                .ifPresent(existingUser -> {
                    throw new EmailAlreadyExistsException(
                            request.getEmail()
                    );
                });

        user.setEmail(request.getEmail());

        return mapper.toResponse(user);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public void deleteUser(Long id) {
        FintrackUser user = repository.findById(id)
                .orElseThrow(() -> new FintrackUserNotFoundException(id));

        Instant now = Instant.now();
        user.deactivate(now);
        refreshTokenRepository.revokeAllActiveByUserId(id, now);
        userSessionStateService.evict(id);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public FintrackUserResponse eraseUser(Long id) {
        FintrackUser user = repository.findById(id)
                .orElseThrow(() -> new FintrackUserNotFoundException(id));

        Instant now = Instant.now();
        refreshTokenRepository.revokeAllActiveByUserId(id, now);
        user.erase(now);
        userSessionStateService.evict(id);

        return mapper.toResponse(user);
    }
}