package com.cryptolabs.feed.security;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Pattern;

/**
 * Turns the JWT_SECRET setting into HMAC key bytes. Accepts, in this order:
 * standard base64 ({@code openssl rand -base64 32}), URL-safe base64 with or without padding
 * (what Render's "Generate" button and many tools produce), or else the text itself.
 * Whichever is used, the key must be at least 32 bytes (256 bits) for HS256.
 */
final class JwtSecret {

    static final int MIN_BYTES = 32;
    private static final Pattern BASE64 = Pattern.compile("[A-Za-z0-9+/]+={0,2}");
    private static final Pattern BASE64_URL = Pattern.compile("[A-Za-z0-9_-]+={0,2}");

    private JwtSecret() {
    }

    static byte[] decode(String value) {
        String secret = value == null ? "" : value.trim();
        if (secret.isEmpty()) {
            throw new IllegalStateException("JWT_SECRET is empty. Set it to at least 32 random bytes, "
                    + "e.g. the output of `openssl rand -base64 32`");
        }
        byte[] decoded = null;
        try {
            if (BASE64.matcher(secret).matches()) {
                decoded = Base64.getDecoder().decode(secret);
            } else if (BASE64_URL.matcher(secret).matches()) {
                decoded = Base64.getUrlDecoder().decode(secret);
            }
        } catch (IllegalArgumentException notBase64) {
            // e.g. wrong length for base64: fall through and use the text itself
        }
        if (decoded != null && decoded.length >= MIN_BYTES) {
            return decoded;
        }
        byte[] raw = secret.getBytes(StandardCharsets.UTF_8);
        if (raw.length >= MIN_BYTES) {
            return raw;
        }
        // never log the secret itself
        throw new IllegalStateException("JWT_SECRET is too short: it needs at least " + MIN_BYTES
                + " bytes (base64-encoded) or " + MIN_BYTES + " characters. Generate one with `openssl rand -base64 32`");
    }
}
