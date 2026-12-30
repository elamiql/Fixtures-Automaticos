package com.calendarsync.calendar;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

@Component
public class CalendarColorGenerator {

    /**
     * Genera un color hexadecimal determinístico (#RRGGBB) a partir del hash SHA-256
     * del nombre del calendario, asegurando contraste legible con texto blanco.
     */
    public String colorForName(String calendarName) {
        String normalized = (calendarName == null ? "" : calendarName.trim().toLowerCase(Locale.ROOT));
        byte[] hash = sha256(normalized);

        // Usamos los primeros bytes del hash (en base 16 / RGB) acotando luminosidad
        // para evitar colores demasiado claros o casi negros.
        int r = 45 + (Byte.toUnsignedInt(hash[0]) % 155);
        int g = 45 + (Byte.toUnsignedInt(hash[1]) % 155);
        int b = 45 + (Byte.toUnsignedInt(hash[2]) % 155);

        return String.format("#%02x%02x%02x", r, g, b);
    }

    public String contentHash(String payload) {
        byte[] hash = sha256(payload == null ? "" : payload);
        StringBuilder sb = new StringBuilder(hash.length * 2);
        for (byte b : hash) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    private byte[] sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return digest.digest(input.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Algoritmo SHA-256 no disponible", e);
        }
    }
}
