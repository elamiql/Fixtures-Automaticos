package com.calendarsync.auth;

import com.calendarsync.user.User;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    public record UserMeResponse(
            UUID id,
            String email,
            String name,
            String avatarUrl,
            String role,
            boolean googleConnected
    ) {}

    @GetMapping("/me")
    public UserMeResponse me(@AuthenticationPrincipal User user) {
        return new UserMeResponse(
                user.getId(),
                user.getEmail(),
                user.getName(),
                user.getAvatarUrl(),
                user.getRole(),
                user.getGoogleRefreshTokenEnc() != null && !user.getGoogleRefreshTokenEnc().isBlank()
        );
    }
}
