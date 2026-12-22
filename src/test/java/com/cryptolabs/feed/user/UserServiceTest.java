package com.cryptolabs.feed.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.cryptolabs.feed.user.UserService.AccountException;
import com.cryptolabs.feed.user.UserService.RegistrationException;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class UserServiceTest {

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4); // low cost: fast tests
    private UserRepository repo;
    private UserService service;

    @BeforeEach
    void setUp() {
        repo = mock(UserRepository.class);
        when(repo.saveAndFlush(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        service = new UserService(repo, encoder);
    }

    @Test
    void registerHashesPasswordAndNormalisesEmail() {
        User user = service.register(" alice ", " Alice@Example.COM ", "correct horse");

        assertThat(user.getUsername()).isEqualTo("alice");
        assertThat(user.getEmail()).isEqualTo("alice@example.com");
        assertThat(user.getRole()).isEqualTo(Role.USER);
        assertThat(user.getPasswordHash()).isNotEqualTo("correct horse").startsWith("$2");
        assertThat(encoder.matches("correct horse", user.getPasswordHash())).isTrue();
    }

    @Test
    void rejectsInvalidInput() {
        assertThatThrownBy(() -> service.register("al", "a@b.co", "longenough"))
                .isInstanceOf(RegistrationException.class).hasMessageContaining("Username");
        assertThatThrownBy(() -> service.register("alice", "not-an-email", "longenough"))
                .isInstanceOf(RegistrationException.class).hasMessageContaining("email");
        assertThatThrownBy(() -> service.register("alice", "a@b.co", "short"))
                .isInstanceOf(RegistrationException.class).hasMessageContaining("at least 8");
        assertThatThrownBy(() -> service.register("alice", "a@b.co", "x".repeat(73)))
                .isInstanceOf(RegistrationException.class).hasMessageContaining("too long");
        verify(repo, never()).saveAndFlush(any());
    }

    @Test
    void rejectsDuplicates() {
        when(repo.existsByUsernameIgnoreCase("alice")).thenReturn(true);
        assertThatThrownBy(() -> service.register("alice", "a@b.co", "longenough"))
                .hasMessageContaining("username is taken");

        when(repo.existsByEmailIgnoreCase("bob@b.co")).thenReturn(true);
        assertThatThrownBy(() -> service.register("bob", "bob@b.co", "longenough"))
                .hasMessageContaining("email already exists");
    }

    @Test
    void concurrentDuplicateBecomesFriendlyError() {
        when(repo.saveAndFlush(any(User.class))).thenThrow(new DataIntegrityViolationException("uk"));
        assertThatThrownBy(() -> service.register("carol", "c@b.co", "longenough"))
                .isInstanceOf(RegistrationException.class).hasMessageContaining("already registered");
    }

    @Test
    void loadUserByUsernameMapsRoleAndEnabled() {
        User stored = new User("Dave", "d@b.co", "$2a$hash");
        stored.setRole(Role.ADMIN);
        stored.setEnabled(false);
        when(repo.findByUsernameIgnoreCase("dave")).thenReturn(Optional.of(stored));

        UserDetails details = service.loadUserByUsername("dave");

        assertThat(details.getUsername()).isEqualTo("Dave");
        assertThat(details.getPassword()).isEqualTo("$2a$hash");
        assertThat(details.getAuthorities()).extracting("authority").containsExactly("ROLE_ADMIN");
        assertThat(details.isEnabled()).isFalse();
    }

    @Test
    void unknownUserFails() {
        when(repo.findByUsernameIgnoreCase("ghost")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.loadUserByUsername("ghost")).isInstanceOf(UsernameNotFoundException.class);
    }

    private User storedUser(String password) {
        User user = new User("erin", "erin@b.co", encoder.encode(password));
        when(repo.findByUsernameIgnoreCase("erin")).thenReturn(Optional.of(user));
        return user;
    }

    @Test
    void changeEmailNeedsCurrentPasswordAndNormalises() {
        User user = storedUser("old password");

        assertThatThrownBy(() -> service.changeEmail("erin", "wrong", "new@b.co"))
                .isInstanceOf(AccountException.class).hasMessageContaining("current password");
        assertThat(user.getEmail()).isEqualTo("erin@b.co");

        service.changeEmail("erin", "old password", "  New@B.co ");
        assertThat(user.getEmail()).isEqualTo("new@b.co");
    }

    @Test
    void changeEmailRejectsInvalidSameAndTaken() {
        storedUser("old password");
        when(repo.existsByEmailIgnoreCase("taken@b.co")).thenReturn(true);

        assertThatThrownBy(() -> service.changeEmail("erin", "old password", "nope"))
                .isInstanceOf(AccountException.class).hasMessageContaining("valid email");
        assertThatThrownBy(() -> service.changeEmail("erin", "old password", "ERIN@b.co"))
                .isInstanceOf(AccountException.class).hasMessageContaining("already your email");
        assertThatThrownBy(() -> service.changeEmail("erin", "old password", "taken@b.co"))
                .isInstanceOf(AccountException.class).hasMessageContaining("already exists");
        verify(repo, never()).saveAndFlush(any());
    }

    @Test
    void changePasswordChecksCurrentAndRules() {
        User user = storedUser("old password");

        assertThatThrownBy(() -> service.changePassword("erin", "wrong", "new password"))
                .isInstanceOf(AccountException.class).hasMessageContaining("current password");
        assertThatThrownBy(() -> service.changePassword("erin", "old password", "short"))
                .isInstanceOf(AccountException.class).hasMessageContaining("at least 8");
        assertThatThrownBy(() -> service.changePassword("erin", "old password", "old password"))
                .isInstanceOf(AccountException.class).hasMessageContaining("different");
        verify(repo, never()).saveAndFlush(any());

        service.changePassword("erin", "old password", "new password");
        assertThat(encoder.matches("new password", user.getPasswordHash())).isTrue();
        assertThat(encoder.matches("old password", user.getPasswordHash())).isFalse();
    }

    @Test
    void profileOfUnknownUserFails() {
        when(repo.findByUsernameIgnoreCase("ghost")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.profile("ghost")).isInstanceOf(AccountException.class);
    }
}
