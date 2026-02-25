package com.apple.wallet.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link HexUtils}.
 */
@DisplayName("HexUtils Tests")
class HexUtilsTest {

    // ──────────────────────────────────────────────
    //  decode() tests
    // ──────────────────────────────────────────────

    @Test
    @DisplayName("decode - valid hex string - returns correct byte array")
    void decode_validHexString_returnsCorrectByteArray() {
        // Arrange
        String hex = "48656c6c6f"; // "Hello" in ASCII

        // Act
        byte[] result = HexUtils.decode(hex);

        // Assert
        assertArrayEquals(new byte[]{0x48, 0x65, 0x6c, 0x6c, 0x6f}, result);
    }

    @Test
    @DisplayName("decode - uppercase hex - returns correct byte array")
    void decode_uppercaseHex_returnsCorrectByteArray() {
        // Arrange
        String hex = "ABCDEF";

        // Act
        byte[] result = HexUtils.decode(hex);

        // Assert
        assertArrayEquals(new byte[]{(byte) 0xAB, (byte) 0xCD, (byte) 0xEF}, result);
    }

    @Test
    @DisplayName("decode - empty string - returns empty array")
    void decode_emptyString_returnsEmptyArray() {
        // Arrange & Act
        byte[] result = HexUtils.decode("");

        // Assert
        assertEquals(0, result.length);
    }

    @Test
    @DisplayName("decode - null string - returns empty array")
    void decode_nullString_returnsEmptyArray() {
        // Arrange & Act
        byte[] result = HexUtils.decode(null);

        // Assert
        assertEquals(0, result.length);
    }

    @Test
    @DisplayName("decode - odd length string - throws IllegalArgumentException")
    void decode_oddLengthString_throwsIllegalArgumentException() {
        // Arrange
        String hex = "abc";

        // Act & Assert
        assertThrows(IllegalArgumentException.class, () -> HexUtils.decode(hex));
    }

    @Test
    @DisplayName("decode - invalid hex characters - throws IllegalArgumentException")
    void decode_invalidHexCharacters_throwsIllegalArgumentException() {
        // Arrange
        String hex = "zzzz";

        // Act & Assert
        assertThrows(IllegalArgumentException.class, () -> HexUtils.decode(hex));
    }

    // ──────────────────────────────────────────────
    //  encode() tests
    // ──────────────────────────────────────────────

    @Test
    @DisplayName("encode - valid byte array - returns lowercase hex string")
    void encode_validByteArray_returnsLowercaseHexString() {
        // Arrange
        byte[] bytes = {0x48, 0x65, 0x6c, 0x6c, 0x6f};

        // Act
        String result = HexUtils.encode(bytes);

        // Assert
        assertEquals("48656c6c6f", result);
    }

    @Test
    @DisplayName("encode - byte values 0x00 and 0xFF - handles edge values")
    void encode_edgeByteValues_handlesCorrectly() {
        // Arrange
        byte[] bytes = {0x00, (byte) 0xFF};

        // Act
        String result = HexUtils.encode(bytes);

        // Assert
        assertEquals("00ff", result);
    }

    @Test
    @DisplayName("encode - empty array - returns empty string")
    void encode_emptyArray_returnsEmptyString() {
        // Arrange & Act
        String result = HexUtils.encode(new byte[0]);

        // Assert
        assertEquals("", result);
    }

    @Test
    @DisplayName("encode - null array - returns empty string")
    void encode_nullArray_returnsEmptyString() {
        // Arrange & Act
        String result = HexUtils.encode(null);

        // Assert
        assertEquals("", result);
    }

    // ──────────────────────────────────────────────
    //  Round-trip tests
    // ──────────────────────────────────────────────

    @Test
    @DisplayName("roundTrip - decode then encode - returns original hex string")
    void roundTrip_decodeThenEncode_returnsOriginalHexString() {
        // Arrange
        String originalHex = "964c3e56a06061fa213fce2ba73217a6";

        // Act
        byte[] decoded = HexUtils.decode(originalHex);
        String reEncoded = HexUtils.encode(decoded);

        // Assert
        assertEquals(originalHex, reEncoded);
    }
}
