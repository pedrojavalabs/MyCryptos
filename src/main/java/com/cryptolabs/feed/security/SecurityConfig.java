package com.cryptolabs.feed.security;

import com.cryptolabs.feed.ui.LoginView;
import com.vaadin.flow.spring.security.VaadinSecurityConfigurer;
import com.vaadin.flow.spring.security.stateless.VaadinStatelessSecurityConfigurer;
import java.time.Duration;
import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Form login backed by the app_user table. Authentication is stateless: after login the
 * user's identity travels in a signed JWT (HS256) cookie that stays valid for 7 days, so
 * logins survive server restarts and work across several server instances.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    static final Duration TOKEN_VALIDITY = Duration.ofDays(7);
    static final String ISSUER = "com.cryptolabs.feed";

    private final SecretKey jwtKey;

    public SecurityConfig(@Value("${app.jwt.secret}") String base64Secret) {
        byte[] secret = Base64.getDecoder().decode(base64Secret.trim());
        if (secret.length < 32) {
            throw new IllegalStateException("app.jwt.secret (JWT_SECRET) must be at least 32 bytes, base64-encoded");
        }
        this.jwtKey = new SecretKeySpec(secret, "HmacSHA256");
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        // Public resources: coin icons, the footer logo and the health probe for Render/Docker
        http.authorizeHttpRequests(auth -> auth
                .requestMatchers("/coins/**", "/images/**", "/actuator/health").permitAll());

        // After sign-in Vaadin returns to the page that asked for it, or else to "/" (the live
        // feed). Sign-out also lands on the feed, which is public.
        http.with(VaadinSecurityConfigurer.vaadin(), vaadin -> vaadin.loginView(LoginView.class, "/"));

        VaadinStatelessSecurityConfigurer.apply(http, jwt -> jwt
                .withSecretKey().secretKey(jwtKey).algorithm(MacAlgorithm.HS256).and()
                .issuer(ISSUER)
                .expiresIn(TOKEN_VALIDITY.toSeconds()));

        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
