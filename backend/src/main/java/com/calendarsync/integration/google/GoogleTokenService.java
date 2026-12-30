package com.calendarsync.integration.google;

import com.calendarsync.user.TokenCryptoService;
import com.calendarsync.user.User;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Service
public class GoogleTokenService {

    private static final String TOKEN_URL = "https://oauth2.googleapis.com/token";

    private final TokenCryptoService tokenCryptoService;
    private final String clientId;
    private final String clientSecret;
    private final RestClient restClient;

    public GoogleTokenService(
            TokenCryptoService tokenCryptoService,
            @Value("${spring.security.oauth2.client.registration.google.client-id}") String clientId,
            @Value("${spring.security.oauth2.client.registration.google.client-secret}") String clientSecret
    ) {
        this.tokenCryptoService = tokenCryptoService;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(15));
        this.restClient = RestClient.builder()
                .requestFactory(factory)
                .build();
    }

    public String getFreshAccessToken(User user) {
        String encrypted = user.getGoogleRefreshTokenEnc();
        if (encrypted == null || encrypted.isBlank()) {
            throw new IllegalStateException("Tu cuenta no tiene refresh token de Google guardado. Vuelve a iniciar sesión con Google.");
        }

        String refreshToken = tokenCryptoService.decrypt(encrypted);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        form.add("refresh_token", refreshToken);
        form.add("grant_type", "refresh_token");

        TokenResponse response = restClient.post()
                .uri(TOKEN_URL)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(TokenResponse.class);

        if (response == null || response.accessToken() == null || response.accessToken().isBlank()) {
            throw new IllegalStateException("Google no devolvió un access_token válido.");
        }
        return response.accessToken();
    }

    private record TokenResponse(
            @JsonProperty("access_token") String accessToken,
            @JsonProperty("expires_in") Long expiresIn
    ) {}
}
