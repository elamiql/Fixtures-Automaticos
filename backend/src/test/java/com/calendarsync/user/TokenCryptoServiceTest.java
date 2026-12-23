package com.calendarsync.user;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TokenCryptoServiceTest {

    private static final String TEST_KEY_BASE64 = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";
    private final TokenCryptoService cryptoService = new TokenCryptoService(TEST_KEY_BASE64);

    @Test
    void encryptAndDecryptRoundTrip() {
        String original = "1//0g-refresh-token-ejemplo-google";
        String encrypted = cryptoService.encrypt(original);

        assertThat(encrypted).isNotBlank().isNotEqualTo(original);
        assertThat(cryptoService.decrypt(encrypted)).isEqualTo(original);
    }

    @Test
    void encryptGeneratesDifferentCiphertextEachTime() {
        String original = "mismo-refresh-token";
        String first = cryptoService.encrypt(original);
        String second = cryptoService.encrypt(original);

        assertThat(first).isNotEqualTo(second);
        assertThat(cryptoService.decrypt(first)).isEqualTo(original);
        assertThat(cryptoService.decrypt(second)).isEqualTo(original);
    }

    @Test
    void handlesNullAndBlankSafely() {
        assertThat(cryptoService.encrypt(null)).isNull();
        assertThat(cryptoService.encrypt("   ")).isNull();
        assertThat(cryptoService.decrypt(null)).isNull();
        assertThat(cryptoService.decrypt("")).isNull();
    }
}
