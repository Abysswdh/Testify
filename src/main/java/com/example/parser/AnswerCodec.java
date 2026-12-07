package com.example.parser;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Two-way anti-spoiler codec for Testify answers.
 * Supports {@code lock:} (XOR + Base64), {@code b64:}, {@code rev:}, and {@code caesar:<shift>:}.
 */
public final class AnswerCodec {

    private static final byte[] XOR_KEY = "Testify-OOP-G8".getBytes(StandardCharsets.UTF_8);

    private AnswerCodec() {
    }

    public static String encodeLocked(String plain) {
        if (plain == null) {
            return "";
        }
        byte[] encrypted = xor(plain.getBytes(StandardCharsets.UTF_8));
        return "lock:" + Base64.getEncoder().encodeToString(encrypted);
    }

    public static String encodeReverse(String plain) {
        if (plain == null) {
            return "";
        }
        return "rev:" + new StringBuilder(plain).reverse();
    }

    public static String encodeCaesar(String plain, int shift) {
        if (plain == null) {
            return "";
        }
        return "caesar:" + shift + ":" + shiftLetters(plain, shift);
    }

    public static String decode(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("lock:")) {
            try {
                byte[] bytes = Base64.getDecoder().decode(trimmed.substring("lock:".length()).trim());
                return new String(xor(bytes), StandardCharsets.UTF_8);
            } catch (IllegalArgumentException ignored) {
                return trimmed;
            }
        }
        if (trimmed.startsWith("b64:")) {
            try {
                byte[] bytes = Base64.getDecoder().decode(trimmed.substring("b64:".length()).trim());
                return new String(bytes, StandardCharsets.UTF_8);
            } catch (IllegalArgumentException ignored) {
                return trimmed;
            }
        }
        if (trimmed.startsWith("rev:")) {
            return new StringBuilder(trimmed.substring("rev:".length())).reverse().toString().trim();
        }
        if (trimmed.startsWith("caesar:")) {
            int secondColon = trimmed.indexOf(':', "caesar:".length());
            if (secondColon > "caesar:".length()) {
                try {
                    int shift = Integer.parseInt(trimmed.substring("caesar:".length(), secondColon).trim());
                    return shiftLetters(trimmed.substring(secondColon + 1), -shift).trim();
                } catch (NumberFormatException ignored) {
                    return trimmed;
                }
            }
        }
        return trimmed;
    }

    private static byte[] xor(byte[] input) {
        byte[] output = new byte[input.length];
        for (int i = 0; i < input.length; i++) {
            output[i] = (byte) (input[i] ^ XOR_KEY[i % XOR_KEY.length]);
        }
        return output;
    }

    private static String shiftLetters(String text, int shift) {
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 'a' && c <= 'z') {
                sb.append((char) ('a' + Math.floorMod((c - 'a') + shift, 26)));
            } else if (c >= 'A' && c <= 'Z') {
                sb.append((char) ('A' + Math.floorMod((c - 'A') + shift, 26)));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
