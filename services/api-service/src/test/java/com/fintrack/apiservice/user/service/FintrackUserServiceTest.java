package com.fintrack.apiservice.user.service;

import com.fintrack.apiservice.user.dto.FintrackUserResponse;
import com.fintrack.apiservice.user.dto.FintrackUserUpdateRequest;
import com.fintrack.apiservice.user.entity.FintrackUser;
import com.fintrack.apiservice.user.exception.EmailAlreadyExistsException;
import com.fintrack.apiservice.user.exception.UsernameAlreadyExistsException;
import com.fintrack.apiservice.user.mapper.FintrackUserMapper;
import com.fintrack.apiservice.user.repository.FintrackUserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FintrackUserServiceTest {

    @Mock
    private FintrackUserRepository repository;

    @Mock
    private FintrackUserMapper mapper;

    @InjectMocks
    private FintrackUserService userService;

    @Test
    void updateUserRejectsDuplicateEmailCaseInsensitively() {
        FintrackUser targetUser = user(1L, "alice", "alice@example.com");
        FintrackUser otherUser = user(2L, "bob", "Bob@Example.com");

        FintrackUserUpdateRequest request = new FintrackUserUpdateRequest();
        request.setUsername("alice");
        request.setEmail("bob@example.com");

        when(repository.findById(1L)).thenReturn(Optional.of(targetUser));
        when(repository.findByUsernameIgnoreCase("alice")).thenReturn(Optional.of(targetUser));
        when(repository.findByEmailIgnoreCase("bob@example.com")).thenReturn(Optional.of(otherUser));

        assertThatThrownBy(() -> userService.updateUser(1L, request))
                .isInstanceOf(EmailAlreadyExistsException.class);
    }

    @Test
    void updateUserRejectsDuplicateUsernameCaseInsensitively() {
        FintrackUser targetUser = user(1L, "alice", "alice@example.com");
        FintrackUser otherUser = user(2L, "Bob", "bob@example.com");

        FintrackUserUpdateRequest request = new FintrackUserUpdateRequest();
        request.setUsername("bob");
        request.setEmail("alice@example.com");

        when(repository.findById(1L)).thenReturn(Optional.of(targetUser));
        when(repository.findByUsernameIgnoreCase("bob")).thenReturn(Optional.of(otherUser));

        assertThatThrownBy(() -> userService.updateUser(1L, request))
                .isInstanceOf(UsernameAlreadyExistsException.class);
    }

    @Test
    void updateUserSucceedsWhenUsernameAndEmailBelongToSameUser() {
        FintrackUser targetUser = user(1L, "alice", "alice@example.com");
        FintrackUserResponse expected = org.mockito.Mockito.mock(FintrackUserResponse.class);

        FintrackUserUpdateRequest request = new FintrackUserUpdateRequest();
        request.setUsername("Alice");
        request.setEmail("Alice@example.com");

        when(repository.findById(1L)).thenReturn(Optional.of(targetUser));
        when(repository.findByUsernameIgnoreCase("Alice")).thenReturn(Optional.of(targetUser));
        when(repository.findByEmailIgnoreCase("Alice@example.com")).thenReturn(Optional.of(targetUser));
        when(mapper.toResponse(targetUser)).thenReturn(expected);

        FintrackUserResponse actual = userService.updateUser(1L, request);

        assertThat(actual).isSameAs(expected);
        assertThat(targetUser.getUsername()).isEqualTo("Alice");
        assertThat(targetUser.getEmail()).isEqualTo("Alice@example.com");
    }

    private FintrackUser user(Long id, String username, String email) {
        FintrackUser user = new FintrackUser();
        user.setId(id);
        user.setUsername(username);
        user.setEmail(email);
        return user;
    }
}
