package com.cryptolabs.feed.user;

import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the admin account at startup if it does not exist yet. An existing account is never
 * modified, so a password changed later is not reset on the next restart.
 */
@Component
public class AdminUserInitializer implements ApplicationRunner {

    static final String DEFAULT_PASSWORD = "password";
    private static final Logger log = LoggerFactory.getLogger(AdminUserInitializer.class);

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String email;
    private final String password;

    public AdminUserInitializer(UserRepository users, PasswordEncoder passwordEncoder,
                                @Value("${app.admin.username}") String username,
                                @Value("${app.admin.email}") String email,
                                @Value("${app.admin.password}") String password) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.username = username.trim();
        this.email = email.trim().toLowerCase(Locale.ROOT);
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.existsByUsernameIgnoreCase(username)) {
            return;
        }
        User admin = new User(username, email, passwordEncoder.encode(password));
        admin.setRole(Role.ADMIN);
        try {
            users.saveAndFlush(admin);
        } catch (DataIntegrityViolationException e) {
            // another instance created it at the same moment, or the email is taken by another account
            log.warn("Admin user '{}' was not created: {}", username, e.getMostSpecificCause().getMessage());
            return;
        }
        log.info("Created admin user '{}'", username);
        if (DEFAULT_PASSWORD.equals(password)) {
            log.warn("Admin user '{}' has the default password. Change it, or set ADMIN_PASSWORD before first start.",
                    username);
        }
    }
}
