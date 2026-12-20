package com.cryptolabs.feed.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class JwtSecretTest {

    // 32 bytes whose base64 contains '+' and '/', so the URL-safe form contains '-' and '_'
    private static final byte[] KEY = new byte[32];

    static {
        for (int i = 0; i < KEY.length; i++) {
            KEY[i] = (byte) (0xF8 + i * 7);
        }
    }

    @Test
    void standardBase64() {
        String b64 = Base64.getEncoder().encodeToString(KEY);
        assertThat(b64).containsAnyOf("+", "/");
        assertThat(JwtSecret.decode(b64)).isEqualTo(KEY);
        assertThat(JwtSecret.decode("  " + b64 + "\n")).isEqualTo(KEY);
    }

    @Test
    void urlSafeBase64WithAndWithoutPadding() {
        String url = Base64.getUrlEncoder().encodeToString(KEY);
        assertThat(url).containsAnyOf("-", "_"); // the Render case: '_' broke the standard decoder
        assertThat(JwtSecret.decode(url)).isEqualTo(KEY);
        assertThat(JwtSecret.decode(Base64.getUrlEncoder().withoutPadding().encodeToString(KEY))).isEqualTo(KEY);
    }

    @Test
    void longPlainTextIsUsedAsIs() {
        String text = "my_render_secret!with symbols & spaces 123";
        assertThat(JwtSecret.decode(text)).isEqualTo(text.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void tooShortOrEmptyFailsWithoutRevealingTheSecret() {
        assertThatThrownBy(() -> JwtSecret.decode("short_secret"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("too short")
                .hasMessageNotContaining("short_secret");
        assertThatThrownBy(() -> JwtSecret.decode(Base64.getEncoder().encodeToString(new byte[16])))
                .hasMessageContaining("too short");
        assertThatThrownBy(() -> JwtSecret.decode(" ")).hasMessageContaining("empty");
    }
}
