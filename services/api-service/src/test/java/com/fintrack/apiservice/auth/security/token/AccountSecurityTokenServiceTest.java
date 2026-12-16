package com.fintrack.apiservice.auth.security.token;

import com.fintrack.apiservice.auth.exception.InvalidSecurityTokenException;
import com.fintrack.apiservice.user.entity.FintrackUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountSecurityTokenServiceTest {

    @Mock
    private AccountSecurityTokenRepository tokenRepository;

    @InjectMocks
    private AccountSecurityTokenService service;

    @Test
    void issueTokenStoresHashAndInvalidatesPreviousUnusedTokens() {
        FintrackUser user = new FintrackUser();
        user.setId(7L);

        String rawToken = service.issueToken(user, AccountSecurityTokenType.PASSWORD_RESET, Duration.ofMinutes(30));

        assertThat(rawToken).isNotBlank();
        verify(tokenRepository).invalidateUnusedByUserIdAndType(eq(7L), eq(AccountSecurityTokenType.PASSWORD_RESET), any());
        ArgumentCaptor<AccountSecurityToken> captor = ArgumentCaptor.forClass(AccountSecurityToken.class);
        verify(tokenRepository).save(captor.capture());
        assertThat(captor.getValue().getTokenHash()).hasSize(64).isNotEqualTo(rawToken);
    }

    @Test
    void consumeTokenRejectsExpiredToken() {
        AccountSecurityToken token = new AccountSecurityToken();
        token.setExpiresAt(Instant.now().minusSeconds(60));
        when(tokenRepository.findByTokenHashAndTypeForUpdate(any(), eq(AccountSecurityTokenType.PASSWORD_RESET)))
                .thenReturn(Optional.of(token));

        assertThatThrownBy(() -> service.consumeToken("expired-token", AccountSecurityTokenType.PASSWORD_RESET))
                .isInstanceOf(InvalidSecurityTokenException.class);
    }

    @Test
    void consumeTokenRejectsAlreadyUsedToken() {
        AccountSecurityToken token = new AccountSecurityToken();
        token.setExpiresAt(Instant.now().plusSeconds(600));
        token.setUsedAt(Instant.now().minusSeconds(10));
        when(tokenRepository.findByTokenHashAndTypeForUpdate(any(), eq(AccountSecurityTokenType.PASSWORD_RESET)))
                .thenReturn(Optional.of(token));

        assertThatThrownBy(() -> service.consumeToken("used-token", AccountSecurityTokenType.PASSWORD_RESET))
                .isInstanceOf(InvalidSecurityTokenException.class);
    }

    @Test
    void consumeTokenMarksSingleUseTokenUsed() {
        FintrackUser user = new FintrackUser();
        user.setId(7L);
        AccountSecurityToken token = new AccountSecurityToken();
        token.setUser(user);
        token.setExpiresAt(Instant.now().plusSeconds(600));
        when(tokenRepository.findByTokenHashAndTypeForUpdate(any(), eq(AccountSecurityTokenType.EMAIL_VERIFICATION)))
                .thenReturn(Optional.of(token));

        FintrackUser resolved = service.consumeToken("valid-token", AccountSecurityTokenType.EMAIL_VERIFICATION);

        assertThat(resolved).isSameAs(user);
        assertThat(token.getUsedAt()).isNotNull();
    }
}
