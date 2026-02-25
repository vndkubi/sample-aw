package com.apple.wallet.util;

/**
 * Utility class for hex encoding and decoding.
 *
 * <p>All values from the Apple Wallet identity verification API
 * are hex-encoded when stored or transmitted as strings.
 */
public final class HexUtils {

    private static final char[] HEX_CHARS = "0123456789abcdef".toCharArray();

    private HexUtils() {
        // Utility class — no instances allowed
    }

    /**
     * Converts a hex string to a byte array.
     *
     * <p>Example: "48656c6c6f" → [0x48, 0x65, 0x6c, 0x6c, 0x6f]
     *
     * @param hex the hex-encoded string
     * @return the decoded byte array
     * @throws IllegalArgumentException if the string has an odd length or invalid hex characters
     */
    public static byte[] decode(String hex) {
        if (hex == null || hex.isEmpty()) {
            return new byte[0];
        }
        if (hex.length() % 2 != 0) {
            throw new IllegalArgumentException("Hex string must have even length, got: " + hex.length());
        }

        int length = hex.length() / 2;
        byte[] bytes = new byte[length];
        for (int i = 0; i < length; i++) {
            int high = Character.digit(hex.charAt(i * 2), 16);
            int low = Character.digit(hex.charAt(i * 2 + 1), 16);
            if (high == -1 || low == -1) {
                throw new IllegalArgumentException(
                        "Invalid hex character at position " + (i * 2));
            }
            bytes[i] = (byte) ((high << 4) | low);
        }
        return bytes;
    }

    /**
     * Converts a byte array to a lowercase hex string.
     *
     * <p>Example: [0x48, 0x65, 0x6c, 0x6c, 0x6f] → "48656c6c6f"
     *
     * @param bytes the byte array
     * @return the hex-encoded string
     */
    public static String encode(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            return "";
        }

        char[] hexString = new char[bytes.length * 2];
        for (int i = 0; i < bytes.length; i++) {
            int value = bytes[i] & 0xFF;
            hexString[i * 2] = HEX_CHARS[value >>> 4];
            hexString[i * 2 + 1] = HEX_CHARS[value & 0x0F];
        }
        return new String(hexString);
    }
}
