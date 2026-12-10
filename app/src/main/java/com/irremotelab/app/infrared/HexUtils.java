package com.irremotelab.app.infrared;

import java.util.ArrayList;
import java.util.List;

public final class HexUtils {
    private HexUtils() {
    }

    /**
     * Accepts "01 FE 03 FC", "0x01,0xFE", "01FE03FC" and newlines.
     */
    public static byte[] parseHexBytes(String input) {
        if (input == null) {
            throw new IllegalArgumentException("HEX 数据为空");
        }
        String cleaned = input.replaceAll("(?i)0x", "")
                .replaceAll("[\\s,;:\\-]", "");
        if (cleaned.isEmpty()) {
            throw new IllegalArgumentException("HEX 数据为空");
        }
        if (!cleaned.matches("[0-9a-fA-F]+")) {
            throw new IllegalArgumentException("HEX 含有非法字符");
        }
        if ((cleaned.length() & 1) == 1) {
            throw new IllegalArgumentException("HEX 字符数必须为偶数");
        }
        byte[] result = new byte[cleaned.length() / 2];
        for (int i = 0; i < result.length; i++) {
            result[i] = (byte) Integer.parseInt(cleaned.substring(i * 2, i * 2 + 2), 16);
        }
        return result;
    }

    public static int[] parseHexToUnsignedBytes(String input) {
        byte[] bytes = parseHexBytes(input);
        int[] values = new int[bytes.length];
        for (int i = 0; i < bytes.length; i++) {
            values[i] = bytes[i] & 0xFF;
        }
        return values;
    }

    public static String formatHexBytes(byte[] bytes) {
        if (bytes == null) {
            return "";
        }
        StringBuilder builder = new StringBuilder(bytes.length * 3);
        for (int i = 0; i < bytes.length; i++) {
            if (i > 0) {
                builder.append(' ');
            }
            builder.append(String.format(java.util.Locale.US, "%02X", bytes[i] & 0xFF));
        }
        return builder.toString();
    }

    public static String formatHexBytes(int[] bytes) {
        if (bytes == null) {
            return "";
        }
        StringBuilder builder = new StringBuilder(bytes.length * 3);
        for (int i = 0; i < bytes.length; i++) {
            if (i > 0) {
                builder.append(' ');
            }
            builder.append(String.format(java.util.Locale.US, "%02X", bytes[i] & 0xFF));
        }
        return builder.toString();
    }

    public static byte[] unsignedBytesToByteArray(int[] values) {
        if (values == null) {
            throw new IllegalArgumentException("字节数组为空");
        }
        byte[] bytes = new byte[values.length];
        for (int i = 0; i < values.length; i++) {
            if (values[i] < 0 || values[i] > 255) {
                throw new IllegalArgumentException("字节值超出 0..255");
            }
            bytes[i] = (byte) values[i];
        }
        return bytes;
    }

    /**
     * Parses decimal or 0x-prefixed hex values used by address/command fields.
     */
    public static int parseInteger(String text) {
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("数值为空");
        }
        String value = text.trim();
        try {
            if (value.startsWith("0x") || value.startsWith("0X")) {
                return Integer.parseInt(value.substring(2), 16);
            }
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("无法解析数值：" + text);
        }
    }

    public static int parseIntegerOrZero(String text) {
        if (text == null || text.trim().isEmpty()) {
            return 0;
        }
        return parseInteger(text);
    }

    public static String toHex16(int value) {
        return String.format(java.util.Locale.US, "0x%04X", value & 0xFFFF);
    }

    public static String toHex8(int value) {
        return String.format(java.util.Locale.US, "0x%02X", value & 0xFF);
    }

    public static String bytesToBitString(byte[] bytes, int bitCount, boolean lsbFirst) {
        StringBuilder builder = new StringBuilder(bitCount);
        for (int i = 0; i < bitCount; i++) {
            int b = bytes[i / 8] & 0xFF;
            int shift = lsbFirst ? (i % 8) : (7 - (i % 8));
            builder.append((b >> shift) & 1);
        }
        return builder.toString();
    }

    public static List<String> splitTokens(String text) {
        List<String> tokens = new ArrayList<>();
        if (text == null) {
            return tokens;
        }
        for (String token : text.trim().split("[\\s,;]+")) {
            if (!token.isEmpty()) {
                tokens.add(token);
            }
        }
        return tokens;
    }
}
