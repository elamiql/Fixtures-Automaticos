package com.calendarsync.auth;

import com.calendarsync.user.TokenCryptoService;
import com.calendarsync.user.User;
import com.calendarsync.user.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.time.Duration;

@Component
public class OAuth2SuccessHandler implements AuthenticationSuccessHandler {

    private final UserRepository userRepository;
    private final TokenCryptoService tokenCryptoService;
    private final JwtService jwtService;
    private final OAuth2AuthorizedClientService authorizedClientService;
    private final String frontendUrl;
    private final String cookieName;
    private final boolean cookieSecure;
    private final String cookieSameSite;
    private final long jwtExpirationMs;

    public OAuth2SuccessHandler(
            UserRepository userRepository,
            TokenCryptoService tokenCryptoService,
            JwtService jwtService,
            OAuth2AuthorizedClientService authorizedClientService,
            @Value("${app.frontend-url}") String frontendUrl,
            @Value("${app.jwt.cookie-name:calendar_sync_session}") String cookieName,
            @Value("${app.jwt.cookie-secure:false}") boolean cookieSecure,
            @Value("${app.jwt.cookie-same-site:Lax}") String cookieSameSite,
            @Value("${app.jwt.expiration-ms}") long jwtExpirationMs
    ) {
        this.userRepository = userRepository;
        this.tokenCryptoService = tokenCryptoService;
        this.jwtService = jwtService;
        this.authorizedClientService = authorizedClientService;
        this.frontendUrl = frontendUrl;
        this.cookieName = cookieName;
        this.cookieSecure = cookieSecure;
        this.cookieSameSite = cookieSameSite;
        this.jwtExpirationMs = jwtExpirationMs;
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) throws IOException {
        OAuth2AuthenticationToken oauthToken = (OAuth2AuthenticationToken) authentication;
        OAuth2User oauthUser = oauthToken.getPrincipal();

        String sub = oauthUser.getAttribute("sub");
        String email = oauthUser.getAttribute("email");
        String name = oauthUser.getAttribute("name");
        String picture = oauthUser.getAttribute("picture");

        User user = userRepository.findByGoogleSub(sub).orElseGet(User::new);
        user.setGoogleSub(sub);
        user.setEmail(email);
        user.setName(name != null ? name : email);
        user.setAvatarUrl(picture);

        OAuth2AuthorizedClient client = authorizedClientService.loadAuthorizedClient(
                oauthToken.getAuthorizedClientRegistrationId(),
                oauthToken.getName()
        );
        if (client != null && client.getRefreshToken() != null) {
            user.setGoogleRefreshTokenEnc(
                    tokenCryptoService.encrypt(client.getRefreshToken().getTokenValue())
            );
        }

        user = userRepository.save(user);
        String jwt = jwtService.generateToken(user);

        ResponseCookie cookie = ResponseCookie.from(cookieName, jwt)
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite(cookieSameSite)
                .path("/")
                .maxAge(Duration.ofMillis(jwtExpirationMs))
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());

        String redirectUrl = UriComponentsBuilder.fromUriString(frontendUrl)
                .path("/dashboard")
                .build()
                .toUriString();

        response.sendRedirect(redirectUrl);
    }
}
