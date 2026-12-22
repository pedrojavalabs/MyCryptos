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
        String mail = normaliseEmail(email);

        if (!USERNAME.matcher(name).matches()) {
            throw new RegistrationException("Username must be 3–50 characters: letters, digits, '.', '_' or '-'");
        }
        try {
            checkEmail(mail);
            checkPassword(password);
        } catch (AccountException e) {
            throw new RegistrationException(e.getMessage());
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

    /** The signed-in user's account, for the profile page. */
    @Transactional(readOnly = true)
    public User profile(String username) {
        return account(username);
    }

    /**
     * Changes the account's email after checking the current password.
     *
     * @throws AccountException with a message that is safe to show to the user
     */
    @Transactional
    public User changeEmail(String username, String currentPassword, String newEmail) {
        User user = account(username);
        checkCurrentPassword(user, currentPassword);
        String mail = normaliseEmail(newEmail);
        checkEmail(mail);
        if (mail.equals(user.getEmail())) {
            throw new AccountException("That is already your email");
        }
        if (users.existsByEmailIgnoreCase(mail)) {
            throw new AccountException("An account with that email already exists");
        }
        user.setEmail(mail);
        try {
            return users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw new AccountException("An account with that email already exists");
        }
    }

    /**
     * Changes the account's password after checking the current one.
     *
     * @throws AccountException with a message that is safe to show to the user
     */
    @Transactional
    public void changePassword(String username, String currentPassword, String newPassword) {
        User user = account(username);
        checkCurrentPassword(user, currentPassword);
        checkPassword(newPassword);
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new AccountException("Choose a password different from your current one");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        users.saveAndFlush(user);
    }

    private User account(String username) {
        return users.findByUsernameIgnoreCase(username == null ? "" : username)
                .orElseThrow(() -> new AccountException("Account not found"));
    }

    private void checkCurrentPassword(User user, String password) {
        if (password == null || password.isEmpty() || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new AccountException("Your current password is not correct");
        }
    }

    private static String normaliseEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private static void checkEmail(String mail) {
        if (!EMAIL.matcher(mail).matches() || mail.length() > 254) {
            throw new AccountException("Enter a valid email address");
        }
    }

    private static void checkPassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new AccountException("Password must be at least " + MIN_PASSWORD_LENGTH + " characters");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            // BCrypt's input limit is 72 bytes
            throw new AccountException("Password is too long (max 72 bytes)");
        }
    }

    /** A problem with the user's input; the message is safe to show to the user. */
    public static class AccountException extends RuntimeException {
        public AccountException(String message) {
            super(message);
        }
    }

    public static class RegistrationException extends AccountException {
        public RegistrationException(String message) {
            super(message);
        }
    }
}
