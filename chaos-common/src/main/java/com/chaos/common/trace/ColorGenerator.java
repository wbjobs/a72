package com.chaos.common.trace;

import java.security.SecureRandom;

public class ColorGenerator {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String HEX_CHARS = "0123456789ABCDEF";

    private ColorGenerator() {
    }

    public static String generateHexColor() {
        StringBuilder sb = new StringBuilder("#");
        for (int i = 0; i < 6; i++) {
            sb.append(HEX_CHARS.charAt(RANDOM.nextInt(16)));
        }
        return sb.toString();
    }

    public static String generateTraceId() {
        StringBuilder sb = new StringBuilder("TRACE-");
        for (int i = 0; i < 16; i++) {
            sb.append(HEX_CHARS.charAt(RANDOM.nextInt(16)));
        }
        return sb.toString();
    }

    public static boolean isValidHexColor(String color) {
        return color != null && color.matches("^#[0-9A-Fa-f]{6}$");
    }
}
