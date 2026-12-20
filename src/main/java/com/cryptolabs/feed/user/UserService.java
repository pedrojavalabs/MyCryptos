package com.cryptolabs.feed.user;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService implements UserDetailsService {

    static final int MIN_PASSWORD_LENGTH = 8;
    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9._-]{3,50}");
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    /** Used by Spring Security at login. */
    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) {
        User user = users.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new UsernameNotFoundException("Unknown user"));
        return org.springframework.security.core.userdetails.User.withUsername(user.getUsername())
                .password(user.getPasswordHash())
                .roles(user.getRole().name())
                .disabled(!user.isEnabled())
                .build();
    }

    /**
     * Creates a new account with the USER role.
     *
     * @throws RegistrationException with a message that is safe to show to the user
     */
    @Transactional
    public User register(String username, String email, String password) {
        String name = username == null ? "" : username.trim();
        String mail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);

        if (!USERNAME.matcher(name).matches()) {
            throw new RegistrationException("Username must be 3–50 characters: letters, digits, '.', '_' or '-'");
        }
        if (!EMAIL.matcher(mail).matches() || mail.length() > 254) {
            throw new RegistrationException("Enter a valid email address");
        }
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new RegistrationException("Password must be at least " + MIN_PASSWORD_LENGTH + " characters");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            // BCrypt's input limit is 72 bytes
            throw new RegistrationException("Password is too long (max 72 bytes)");
        }
        if (users.existsByUsernameIgnoreCase(name)) {
            throw new RegistrationException("That username is taken");
        }
        if (users.existsByEmailIgnoreCase(mail)) {
            throw new RegistrationException("An account with that email already exists");
        }
        try {
            // flush now so a concurrent duplicate trips the unique index here, not at commit
            return users.saveAndFlush(new User(name, mail, passwordEncoder.encode(password)));
        } catch (DataIntegrityViolationException e) {
            throw new RegistrationException("That username or email is already registered");
        }
    }

    public static class RegistrationException extends RuntimeException {
        public RegistrationException(String message) {
            super(message);
        }
    }
}
