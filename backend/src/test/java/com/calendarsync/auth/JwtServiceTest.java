package com.calendarsync.auth;

import com.calendarsync.user.User;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String TEST_SECRET = "Y2FsZW5kYXItc3luYy1kZXYtand0LXNlY3JldC1rZXktMzItYnl0ZXMtbWlu";
    private final JwtService jwtService = new JwtService(TEST_SECRET, 3_600_000L);

    @Test
    void generateAndExtractUserId() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        ReflectionTestUtils.setField(user, "id", userId);
        user.setEmail("test@example.com");
        user.setRole("USER");

        String token = jwtService.generateToken(user);

        assertThat(token).isNotBlank();
        assertThat(jwtService.extractUserId(token)).isEqualTo(userId);
    }

    @Test
    void rejectsTamperedToken() {
        assertThatThrownBy(() -> jwtService.extractUserId("eyJhbGciOiJIUzI1NiJ9.invalido.firma"))
                .isInstanceOf(JwtException.class);
    }
}
