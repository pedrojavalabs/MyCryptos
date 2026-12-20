package com.cryptolabs.feed.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class AdminUserInitializerTest {

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final UserRepository repo = mock(UserRepository.class);
    private final AdminUserInitializer init =
            new AdminUserInitializer(repo, encoder, "admin", "Admin@Mail.com", "password");

    @Test
    void createsAdminWhenMissing() {
        when(repo.existsByUsernameIgnoreCase("admin")).thenReturn(false);

        init.run(null);

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(repo).saveAndFlush(saved.capture());
        User admin = saved.getValue();
        assertThat(admin.getUsername()).isEqualTo("admin");
        assertThat(admin.getEmail()).isEqualTo("admin@mail.com");
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(encoder.matches("password", admin.getPasswordHash())).isTrue();
    }

    @Test
    void leavesExistingAdminAlone() {
        when(repo.existsByUsernameIgnoreCase("admin")).thenReturn(true);

        init.run(null);

        verify(repo, never()).saveAndFlush(any());
    }
}
