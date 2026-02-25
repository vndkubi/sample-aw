package com.apple.wallet.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link SessionTranscriptBuilder}.
 *
 * <p>Uses sample data from:
 * docs/identity_verification_sample/identity_verification_sample/sample/
 */
@DisplayName("SessionTranscriptBuilder Tests")
class SessionTranscriptBuilderTest {

    // ════════════════════════════════════════════════════════
    //  Sample data from Apple's test vectors
    // ════════════════════════════════════════════════════════

    /** Nonce from session_transcript_parameters.txt */
    private static final String SAMPLE_NONCE_HEX =
            "964c3e56a06061fa213fce2ba73217a6d359c2e65d44ec6b5b94f9c57eeeb3c0"
          + "45906344c7032e2609eb60533c35a98a75d0d2444ef9057c55cbb2d05d672a25";

    /** Merchant ID from session_transcript_parameters.txt */
    private static final String SAMPLE_MERCHANT_ID = "PassKit_Identity_Test_Merchant_ID";

    /** Team ID from session_transcript_parameters.txt */
    private static final String SAMPLE_TEAM_ID = "PassKit_Identity_Test_Team_ID";

    /** Encryption key hash (pkRHash) from session_transcript_parameters.txt */
    private static final String SAMPLE_PK_R_HASH_HEX =
            "b2c00f06b2df645691174f1331ade35141f17e19b3021d07560b4a71fc61818c";

    /** Expected session transcript hex from session_transcript.txt */
    private static final String EXPECTED_TRANSCRIPT_HEX =
            "83f6f685781c4170706c654964656e7469747950726573656e746d656e745f312e30"
          + "5840964c3e56a06061fa213fce2ba73217a6d359c2e65d44ec6b5b94f9c57eeeb3c0"
          + "45906344c7032e2609eb60533c35a98a75d0d2444ef9057c55cbb2d05d672a25"
          + "7821506173734b69745f4964656e746974795f546573745f4d65726368616e745f4944"
          + "781d506173734b69745f4964656e746974795f546573745f5465616d5f4944"
          + "5820b2c00f06b2df645691174f1331ade35141f17e19b3021d07560b4a71fc61818c";

    /** Expected info hash from info_hash.txt */
    private static final String EXPECTED_INFO_HASH_HEX =
            "59a47fc9fa2402cfefa5e889183d4222cb15bb10807e53d90b4eef5eb9ff1d96";

    // ──────────────────────────────────────────────
    //  build() tests
    // ──────────────────────────────────────────────

    @Test
    @DisplayName("build - sample parameters - matches expected session transcript")
    void build_sampleParameters_matchesExpectedSessionTranscript() {
        // Arrange
        byte[] nonce = HexUtils.decode(SAMPLE_NONCE_HEX);
        byte[] pkRHash = HexUtils.decode(SAMPLE_PK_R_HASH_HEX);

        // Act
        byte[] transcript = SessionTranscriptBuilder.build(
                nonce, SAMPLE_MERCHANT_ID, SAMPLE_TEAM_ID, pkRHash);

        // Assert
        String transcriptHex = HexUtils.encode(transcript);
        assertEquals(EXPECTED_TRANSCRIPT_HEX, transcriptHex,
                "Session transcript should match Apple's sample data");
    }

    @Test
    @DisplayName("build - non-empty result - returns valid CBOR bytes")
    void build_validInput_returnsNonEmptyResult() {
        // Arrange
        byte[] nonce = new byte[]{0x01, 0x02, 0x03};
        byte[] pkRHash = new byte[32]; // zero-filled

        // Act
        byte[] transcript = SessionTranscriptBuilder.build(
                nonce, "merchant", "team", pkRHash);

        // Assert
        assertNotNull(transcript);
        assertTrue(transcript.length > 0, "Transcript should not be empty");
    }

    // ──────────────────────────────────────────────
    //  computeHash() tests
    // ──────────────────────────────────────────────

    @Test
    @DisplayName("computeHash - sample transcript - matches expected info hash")
    void computeHash_sampleTranscript_matchesExpectedInfoHash() {
        // Arrange
        byte[] nonce = HexUtils.decode(SAMPLE_NONCE_HEX);
        byte[] pkRHash = HexUtils.decode(SAMPLE_PK_R_HASH_HEX);
        byte[] transcript = SessionTranscriptBuilder.build(
                nonce, SAMPLE_MERCHANT_ID, SAMPLE_TEAM_ID, pkRHash);

        // Act
        byte[] hash = SessionTranscriptBuilder.computeHash(transcript);

        // Assert
        String hashHex = HexUtils.encode(hash);
        assertEquals(EXPECTED_INFO_HASH_HEX, hashHex,
                "Info hash should match Apple's sample data (SHA-256 of session transcript)");
    }

    @Test
    @DisplayName("computeHash - returns 32 bytes - SHA-256 output length")
    void computeHash_anyInput_returns32Bytes() {
        // Arrange
        byte[] input = new byte[]{0x01, 0x02, 0x03};

        // Act
        byte[] hash = SessionTranscriptBuilder.computeHash(input);

        // Assert
        assertNotNull(hash);
        assertEquals(32, hash.length, "SHA-256 hash should be 32 bytes");
    }
}
