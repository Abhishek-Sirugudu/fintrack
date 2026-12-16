package com.fintrack.apiservice.auth.service;

import com.fintrack.apiservice.auth.dto.AuthResponse;
import com.fintrack.apiservice.auth.dto.ChangePasswordRequest;
import com.fintrack.apiservice.auth.dto.ForgotPasswordRequest;
import com.fintrack.apiservice.auth.dto.LoginRequest;
import com.fintrack.apiservice.auth.dto.RegisterRequest;
import com.fintrack.apiservice.auth.dto.ResetPasswordRequest;
import com.fintrack.apiservice.auth.dto.TotpCodeRequest;
import com.fintrack.apiservice.auth.dto.TotpDisableRequest;
import com.fintrack.apiservice.auth.dto.TotpSetupResponse;
import com.fintrack.apiservice.auth.dto.VerifyEmailRequest;
import com.fintrack.apiservice.auth.exception.AccountLockedException;
import com.fintrack.apiservice.auth.exception.EmailNotVerifiedException;
import com.fintrack.apiservice.auth.exception.InvalidCurrentPasswordException;
import com.fintrack.apiservice.auth.exception.InvalidTotpCodeException;
import com.fintrack.apiservice.auth.mail.EmailSender;
import com.fintrack.apiservice.auth.refresh.dto.RefreshTokenCreationResult;
import com.fintrack.apiservice.auth.refresh.dto.RefreshTokenRequest;
import com.fintrack.apiservice.auth.refresh.dto.RefreshTokenRotationResult;
import com.fintrack.apiservice.auth.refresh.service.RefreshTokenService;
import com.fintrack.apiservice.auth.security.JwtService;
import com.fintrack.apiservice.auth.security.LoginAttemptService;
import com.fintrack.apiservice.auth.security.TotpService;
import com.fintrack.apiservice.auth.security.UserSessionStateService;
import com.fintrack.apiservice.auth.security.token.AccountSecurityTokenService;
import com.fintrack.apiservice.auth.security.token.AccountSecurityTokenType;
import com.fintrack.apiservice.user.entity.FintrackUser;
import com.fintrack.apiservice.user.entity.Role;
import com.fintrack.apiservice.user.exception.EmailAlreadyExistsException;
import com.fintrack.apiservice.user.exception.UsernameAlreadyExistsException;
import com.fintrack.apiservice.user.mapper.FintrackUserMapper;
import com.fintrack.apiservice.user.repository.FintrackUserRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.Locale;

@Service
public class AuthService {

    private static final Duration PASSWORD_RESET_TTL = Duration.ofMinutes(30);
    private static final Duration EMAIL_VERIFICATION_TTL = Duration.ofHours(24);
    private static final String TOTP_ISSUER = "FinTrack";

    private final FintrackUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final FintrackUserMapper mapper;
    private final AuthenticationManager authenticationManager;
    public final JwtService jwtService;
    public final RefreshTokenService refreshTokenService;
    private final UserSessionStateService userSessionStateService;
    private final AccountSecurityTokenService securityTokenService;
    private final EmailSender emailSender;
    private final LoginAttemptService loginAttemptService;
    private final TotpService totpService;
    private final String frontendBaseUrl;
    private final boolean requireEmailVerification;

    public AuthService(
            FintrackUserRepository userRepository,
            PasswordEncoder passwordEncoder,
            FintrackUserMapper mapper,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            RefreshTokenService refreshTokenService,
            UserSessionStateService userSessionStateService,
            AccountSecurityTokenService securityTokenService,
            EmailSender emailSender,
            LoginAttemptService loginAttemptService,
            TotpService totpService,
            @Value("${fintrack.frontend.base-url:http://localhost:5173}") String frontendBaseUrl,
            @Value("${fintrack.auth.require-email-verification:true}") boolean requireEmailVerification
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.mapper = mapper;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.userSessionStateService = userSessionStateService;
        this.securityTokenService = securityTokenService;
        this.emailSender = emailSender;
        this.loginAttemptService = loginAttemptService;
        this.totpService = totpService;
        this.frontendBaseUrl = frontendBaseUrl != null ? frontendBaseUrl : "http://localhost:5173";
        this.requireEmailVerification = requireEmailVerification;
    }

    @Transactional
    public void register(RegisterRequest request) {
        if (userRepository.existsByUsernameIgnoreCase(request.getUsername())) {
            throw new UsernameAlreadyExistsException(request.getUsername());
        }

        if (userRepository.existsByEmailIgnoreCase(request.getEmail())) {
            throw new EmailAlreadyExistsException(request.getEmail());
        }

        FintrackUser user = mapper.toEntity(request);
        user.setRole(Role.USER);
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setEmailVerified(!requireEmailVerification);

        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            if (isUsernameUniqueViolation(exception)) {
                throw new UsernameAlreadyExistsException(request.getUsername());
            }

            if (isEmailUniqueViolation(exception)) {
                throw new EmailAlreadyExistsException(request.getEmail());
            }

            throw exception;
        }

        if (requireEmailVerification) {
            sendVerificationEmail(user);
        }
    }

    public AuthResponse login(LoginRequest request) {
        if (loginAttemptService.isBlocked(request.getUsername())) {
            throw new AccountLockedException();
        }

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            request.getUsername(),
                            request.getPassword()
                    )
            );
        } catch (AuthenticationException exception) {
            loginAttemptService.recordFailure(request.getUsername());
            throw exception;
        }

        String username = authentication.getName();
        FintrackUser user = userRepository
                .findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException(username));

        if (requireEmailVerification && !user.isEmailVerified()) {
            throw new EmailNotVerifiedException();
        }

        if (user.isTotpEnabled() && !totpService.verifyCode(user.getTotpSecret(), request.getTotpCode())) {
            loginAttemptService.recordFailure(request.getUsername());
            throw new InvalidTotpCodeException();
        }

        loginAttemptService.clearFailures(request.getUsername());

        String accessToken = jwtService.generateToken(user.getId(), user.getUsername(), user.getRole(), user.getTokenVersion());
        RefreshTokenCreationResult refreshToken = refreshTokenService.createRefreshToken(user);

        return new AuthResponse(
                accessToken,
                refreshToken.getToken(),
                "Bearer",
                jwtService.getExpiration(),
                refreshToken.getExpiresAt()
        );
    }

    public AuthResponse refresh(RefreshTokenRequest request) {
        RefreshTokenRotationResult rotationResult = refreshTokenService.rotateRefreshToken(request.getRefreshToken());

        String accessToken = jwtService.generateToken(
                rotationResult.getUserId(),
                rotationResult.getUsername(),
                rotationResult.getRole(),
                rotationResult.getTokenVersion()
        );

        return new AuthResponse(
                accessToken,
                rotationResult.getToken(),
                "Bearer",
                jwtService.getExpiration(),
                rotationResult.getExpiresAt()
        );
    }

    public void logout(RefreshTokenRequest request) {
        refreshTokenService.revokeRefreshToken(request.getRefreshToken());
    }

    @Transactional
    public void logoutEverywhere(Long userId) {
        FintrackUser user = userRepository.findById(userId)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        user.incrementTokenVersion();
        refreshTokenService.revokeAllForUser(userId);
        userSessionStateService.evict(userId);
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        FintrackUser user = userRepository.findById(userId)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new InvalidCurrentPasswordException();
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        user.incrementTokenVersion();
        refreshTokenService.revokeAllForUser(userId);
        userSessionStateService.evict(userId);
    }

    @Transactional
    public void forgotPassword(ForgotPasswordRequest request) {
        userRepository.findByEmailIgnoreCase(request.getEmail().trim())
                .filter(user -> user.isActive() && user.getErasedAt() == null)
                .ifPresent(user -> {
                    String token = securityTokenService.issueToken(
                            user,
                            AccountSecurityTokenType.PASSWORD_RESET,
                            PASSWORD_RESET_TTL
                    );
                    String resetLink = frontendBaseUrl + "/reset-password?token=" + token;
                    emailSender.send(
                            user.getEmail(),
                            "Reset your FinTrack password",
                            "Use the following link to reset your password (valid for 30 minutes):\n" + resetLink
                    );
                });
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        FintrackUser user = securityTokenService.consumeToken(
                request.getToken(),
                AccountSecurityTokenType.PASSWORD_RESET
        );
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        user.incrementTokenVersion();
        refreshTokenService.revokeAllForUser(user.getId());
        userSessionStateService.evict(user.getId());
    }

    @Transactional
    public void verifyEmail(VerifyEmailRequest request) {
        FintrackUser user = securityTokenService.consumeToken(
                request.getToken(),
                AccountSecurityTokenType.EMAIL_VERIFICATION
        );
        user.setEmailVerified(true);
    }

    @Transactional
    public void resendVerificationEmail(ForgotPasswordRequest request) {
        userRepository.findByEmailIgnoreCase(request.getEmail().trim())
                .filter(user -> user.isActive() && user.getErasedAt() == null && !user.isEmailVerified())
                .ifPresent(this::sendVerificationEmail);
    }

    @Transactional
    public TotpSetupResponse setupTotp(Long userId) {
        FintrackUser user = userRepository.findById(userId)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        String secret = totpService.generateSecret();
        user.setTotpSecret(secret);
        user.setTotpEnabled(false);
        return new TotpSetupResponse(
                secret,
                totpService.buildOtpAuthUri(TOTP_ISSUER, user.getUsername(), secret)
        );
    }

    @Transactional
    public void enableTotp(Long userId, TotpCodeRequest request) {
        FintrackUser user = userRepository.findById(userId)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        if (!totpService.verifyCode(user.getTotpSecret(), request.getCode())) {
            throw new InvalidTotpCodeException();
        }
        user.setTotpEnabled(true);
    }

    @Transactional
    public void disableTotp(Long userId, TotpDisableRequest request) {
        FintrackUser user = userRepository.findById(userId)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new BadCredentialsException("Invalid password");
        }
        if (user.isTotpEnabled() && request.getCode() != null
                && !totpService.verifyCode(user.getTotpSecret(), request.getCode())) {
            throw new InvalidTotpCodeException();
        }
        user.setTotpEnabled(false);
        user.setTotpSecret(null);
    }

    private void sendVerificationEmail(FintrackUser user) {
        String token = securityTokenService.issueToken(
                user,
                AccountSecurityTokenType.EMAIL_VERIFICATION,
                EMAIL_VERIFICATION_TTL
        );
        String verifyLink = frontendBaseUrl + "/verify-email?token=" + token;
        emailSender.send(
                user.getEmail(),
                "Verify your FinTrack email address",
                "Welcome to FinTrack! Verify your email address using the link below:\n" + verifyLink
        );
    }

    private boolean isUsernameUniqueViolation(Throwable exception) {
        return isUniqueViolationFor(exception, "username");
    }

    private boolean isEmailUniqueViolation(Throwable exception) {
        return isUniqueViolationFor(exception, "email");
    }

    private boolean isUniqueViolationFor(Throwable exception, String fieldName) {
        String constraintName = findConstraintName(exception);

        if (constraintName != null && constraintName.toLowerCase(Locale.ROOT).contains(fieldName)) {
            return true;
        }

        Throwable rootCause = findRootCause(exception);
        String rootMessage = rootCause.getMessage();

        if (rootMessage == null) {
            return false;
        }

        String normalizedMessage = rootMessage.toLowerCase(Locale.ROOT);

        return normalizedMessage.contains("duplicate key")
                && normalizedMessage.contains("key (")
                && normalizedMessage.contains(fieldName)
                && normalizedMessage.contains("already exists");
    }

    private String findConstraintName(Throwable exception) {
        Throwable current = exception;

        while (current != null) {
            if (current instanceof ConstraintViolationException constraintViolationException) {
                return constraintViolationException.getConstraintName();
            }

            current = current.getCause();
        }

        return null;
    }

    private Throwable findRootCause(Throwable exception) {
        Throwable current = exception;

        while (current.getCause() != null) {
            current = current.getCause();
        }

        return current;
    }
}
