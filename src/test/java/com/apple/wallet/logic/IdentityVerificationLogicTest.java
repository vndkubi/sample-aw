package com.apple.wallet.logic;

import com.apple.wallet.exception.IdentityVerificationException;
import com.apple.wallet.exception.ValidationException;
import com.apple.wallet.model.dto.IdentityVerificationRequestDto;
import com.apple.wallet.model.dto.IdentityVerificationResponseDto;
import com.apple.wallet.testdata.AppleSampleData;
import com.apple.wallet.util.HpkeUtils;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;

/**
 * Unit tests for {@link IdentityVerificationLogic}.
 *
 * <p><b>Testing philosophy:</b> only mock what we cannot supply.
 * <ul>
 *   <li>{@code HpkeUtils.decrypt} is the <em>only</em> mocked utility — it requires the
 *       server's PKCS#8 private key, which is <b>not</b> included in Apple's sample data.</li>
 *   <li>All other utilities ({@code HexUtils}, {@code CborUtils}, {@code SessionTranscriptBuilder},
 *       {@code SignatureVerifier}) run with <b>real implementations</b> against real Apple test vectors.</li>
 * </ul>
 *
 * <p>This approach catches real integration bugs that fully-mocked tests would miss.
 *
 * <p><b>Apple sample data source:</b>
 * {@code docs/identity_verification_sample/identity_verification_sample/sample/}
 *
 * <p><b>GWT scenarios covered:</b>
 * <ol>
 *   <li>Happy path — all 8 steps pass → verified response with Jane Doe identity</li>
 *   <li>Invalid envelope hex → IdentityVerificationException</li>
 *   <li>Malformed CBOR envelope → IdentityVerificationException</li>
 *   <li>Info hash mismatch (wrong nonce / merchantId / teamId) → ValidationException</li>
 *   <li>HPKE decryption failure → IdentityVerificationException</li>
 *   <li>Issuer signature failure (bad IACA cert) → IdentityVerificationException</li>
 *   <li>Device signature failure → IdentityVerificationException</li>
 * </ol>
 */
@DisplayName("IdentityVerificationLogic Tests")
class IdentityVerificationLogicTest {

    private IdentityVerificationLogic logic;

    /** Dummy private key — value doesn't matter because HpkeUtils.decrypt is mocked. */
    private static final byte[] DUMMY_PRIVATE_KEY = new byte[]{0x01, 0x02, 0x03};

    @BeforeEach
    void setUp() {
        logic = new IdentityVerificationLogic();
        logic.setServerPrivateKey(DUMMY_PRIVATE_KEY);
        // null iacaCertificate → skips cert chain validation, COSE sig still verified
        logic.setIacaCertificate(null);
    }

    // ═══════════════════════════════════════════════════
    //  Happy path
    // ═══════════════════════════════════════════════════

    @Nested
    @DisplayName("Happy path — all steps pass")
    class HappyPathTests {

        @Test
        @DisplayName("Given valid Apple request, When verifyIdentity, Then returns verified=true with elements")
        void verifyIdentity_validAppleRequest_returnsVerifiedWithElements() {
            // Arrange
            var request = createAppleRequest();
            byte[] plaintextBytes = AppleSampleData.loadPlaintextTopicsBytes();

            try (MockedStatic<HpkeUtils> hpkeMock = mockStatic(HpkeUtils.class)) {
                // Only mock: HpkeUtils.decrypt → returns real plaintext from Apple sample
                hpkeMock.when(() -> HpkeUtils.decrypt(any(), any(), any(), any()))
                        .thenReturn(plaintextBytes);

                // Act
                IdentityVerificationResponseDto response = logic.verifyIdentity(request);

                // Assert
                assertTrue(response.isVerified(), "Response should be verified");
                assertEquals(AppleSampleData.EXPECTED_DOC_TYPE, response.getDocType());
                assertFalse(response.getElements().isEmpty(), "Should have extracted elements");
            }
        }

        @Test
        @DisplayName("Given valid Apple request, When verifyIdentity, Then elements contain Jane Doe identity")
        void verifyIdentity_validAppleRequest_elementsContainJaneDoeIdentity() {
            // Arrange
            var request = createAppleRequest();
            byte[] plaintextBytes = AppleSampleData.loadPlaintextTopicsBytes();

            try (MockedStatic<HpkeUtils> hpkeMock = mockStatic(HpkeUtils.class)) {
                hpkeMock.when(() -> HpkeUtils.decrypt(any(), any(), any(), any()))
                        .thenReturn(plaintextBytes);

                // Act
                IdentityVerificationResponseDto response = logic.verifyIdentity(request);

                // Assert — Apple sample data contains Jane Doe's identity
                Map<String, Object> elements = response.getElements();
                assertTrue(elements.containsKey("org.iso.18013.5.1:given_name"),
                        "Elements should contain given_name");
                assertTrue(elements.containsKey("org.iso.18013.5.1:family_name"),
                        "Elements should contain family_name");
                assertEquals(AppleSampleData.EXPECTED_GIVEN_NAME,
                        elements.get("org.iso.18013.5.1:given_name"));
                assertEquals(AppleSampleData.EXPECTED_FAMILY_NAME,
                        elements.get("org.iso.18013.5.1:family_name"));
            }
        }

        @Test
        @DisplayName("Given valid Apple request, When verifyIdentity, Then docType is org.iso.18013.5.1.mDL")
        void verifyIdentity_validAppleRequest_docTypeIsMdl() {
            // Arrange
            var request = createAppleRequest();
            byte[] plaintextBytes = AppleSampleData.loadPlaintextTopicsBytes();

            try (MockedStatic<HpkeUtils> hpkeMock = mockStatic(HpkeUtils.class)) {
                hpkeMock.when(() -> HpkeUtils.decrypt(any(), any(), any(), any()))
                        .thenReturn(plaintextBytes);

                // Act
                IdentityVerificationResponseDto response = logic.verifyIdentity(request);

                // Assert
                assertEquals("org.iso.18013.5.1.mDL", response.getDocType());
            }
        }
    }

    // ═══════════════════════════════════════════════════
    //  Error: Invalid envelope hex
    // ═══════════════════════════════════════════════════

    @Nested
    @DisplayName("Error — invalid envelope")
    class InvalidEnvelopeTests {

        @Test
        @DisplayName("Given non-hex envelope string, When verifyIdentity, Then throws exception")
        void verifyIdentity_nonHexEnvelope_throwsException() {
            // Arrange — "ZZZZ" is not valid hex, so HexUtils.decode will fail
            var request = new IdentityVerificationRequestDto(
                    AppleSampleData.NONCE_HEX,
                    "ZZZZ_NOT_HEX",
                    AppleSampleData.MERCHANT_ID,
                    AppleSampleData.TEAM_ID
            );

            // Act & Assert — no mocking needed, real HexUtils throws
            assertThrows(Exception.class, () -> logic.verifyIdentity(request));
        }

        @Test
        @DisplayName("Given valid hex but bad CBOR, When verifyIdentity, Then throws IdentityVerificationException")
        void verifyIdentity_validHexBadCbor_throwsIdentityVerificationException() {
            // Arrange — "0102" is valid hex but not a valid HPKE envelope CBOR
            var request = new IdentityVerificationRequestDto(
                    AppleSampleData.NONCE_HEX,
                    "0102030405",
                    AppleSampleData.MERCHANT_ID,
                    AppleSampleData.TEAM_ID
            );

            // Act & Assert
            IdentityVerificationException ex = assertThrows(
                    IdentityVerificationException.class,
                    () -> logic.verifyIdentity(request));
            assertTrue(ex.getMessage().contains("Invalid HPKE envelope format"));
        }
    }

    // ═══════════════════════════════════════════════════
    //  Error: Info hash mismatch
    // ═══════════════════════════════════════════════════

    @Nested
    @DisplayName("Error — info hash mismatch")
    class InfoHashMismatchTests {

        @Test
        @DisplayName("Given wrong nonce, When verifyIdentity, Then throws ValidationException with hash mismatch")
        void verifyIdentity_wrongNonce_throwsValidationException() {
            // Arrange — use the REAL envelope (with real infoHash) but a DIFFERENT nonce.
            // This causes the computed session transcript hash to differ from envelope's infoHash.
            String wrongNonce = "0000000000000000000000000000000000000000000000000000000000000000"
                              + "0000000000000000000000000000000000000000000000000000000000000000";

            var request = new IdentityVerificationRequestDto(
                    wrongNonce,
                    AppleSampleData.HPKE_ENVELOPE_HEX,
                    AppleSampleData.MERCHANT_ID,
                    AppleSampleData.TEAM_ID
            );

            // Act & Assert — no mocking needed, real implementations detect the mismatch
            ValidationException ex = assertThrows(
                    ValidationException.class,
                    () -> logic.verifyIdentity(request));
            assertTrue(ex.getMessage().contains("Session transcript hash mismatch"));
        }

        @Test
        @DisplayName("Given wrong merchantId, When verifyIdentity, Then throws ValidationException")
        void verifyIdentity_wrongMerchantId_throwsValidationException() {
            // Arrange — real envelope, real nonce, but WRONG merchantId
            var request = new IdentityVerificationRequestDto(
                    AppleSampleData.NONCE_HEX,
                    AppleSampleData.HPKE_ENVELOPE_HEX,
                    "Wrong_Merchant_ID",
                    AppleSampleData.TEAM_ID
            );

            // Act & Assert
            ValidationException ex = assertThrows(
                    ValidationException.class,
                    () -> logic.verifyIdentity(request));
            assertTrue(ex.getMessage().contains("Session transcript hash mismatch"));
        }

        @Test
        @DisplayName("Given wrong teamId, When verifyIdentity, Then throws ValidationException")
        void verifyIdentity_wrongTeamId_throwsValidationException() {
            // Arrange
            var request = new IdentityVerificationRequestDto(
                    AppleSampleData.NONCE_HEX,
                    AppleSampleData.HPKE_ENVELOPE_HEX,
                    AppleSampleData.MERCHANT_ID,
                    "Wrong_Team_ID"
            );

            // Act & Assert
            ValidationException ex = assertThrows(
                    ValidationException.class,
                    () -> logic.verifyIdentity(request));
            assertTrue(ex.getMessage().contains("Session transcript hash mismatch"));
        }
    }

    // ═══════════════════════════════════════════════════
    //  Error: HPKE decryption failure
    // ═══════════════════════════════════════════════════

    @Nested
    @DisplayName("Error — HPKE decryption failure")
    class DecryptionFailureTests {

        @Test
        @DisplayName("Given HPKE decrypt throws exception, When verifyIdentity, Then throws IdentityVerificationException")
        void verifyIdentity_hpkeDecryptFails_throwsIdentityVerificationException() {
            // Arrange
            var request = createAppleRequest();

            try (MockedStatic<HpkeUtils> hpkeMock = mockStatic(HpkeUtils.class)) {
                hpkeMock.when(() -> HpkeUtils.decrypt(any(), any(), any(), any()))
                        .thenThrow(new RuntimeException("HPKE decryption error"));

                // Act & Assert
                IdentityVerificationException ex = assertThrows(
                        IdentityVerificationException.class,
                        () -> logic.verifyIdentity(request));
                assertTrue(ex.getMessage().contains("Failed to decrypt HPKE envelope"));
            }
        }
    }

    // ═══════════════════════════════════════════════════
    //  Error: Issuer signature failure
    // ═══════════════════════════════════════════════════

    @Nested
    @DisplayName("Error — issuer signature failure")
    class IssuerSignatureFailureTests {

        @Test
        @DisplayName("Given garbage IACA cert, When verifyIdentity, Then throws IdentityVerificationException")
        void verifyIdentity_garbageIacaCert_throwsIdentityVerificationException() {
            // Arrange — set garbage iacaCertificate so cert chain validation fails
            // The COSE signature itself is valid, but the cert chain check against
            // this invalid root certificate will cause verifyIssuerSignature → false
            logic.setIacaCertificate(new byte[]{0x30, 0x00}); // invalid DER cert

            var request = createAppleRequest();
            byte[] plaintextBytes = AppleSampleData.loadPlaintextTopicsBytes();

            try (MockedStatic<HpkeUtils> hpkeMock = mockStatic(HpkeUtils.class)) {
                hpkeMock.when(() -> HpkeUtils.decrypt(any(), any(), any(), any()))
                        .thenReturn(plaintextBytes);

                // Act & Assert
                IdentityVerificationException ex = assertThrows(
                        IdentityVerificationException.class,
                        () -> logic.verifyIdentity(request));
                assertTrue(ex.getMessage().contains("Issuer signature verification failed"));
            }
        }
    }

    // ═══════════════════════════════════════════════════
    //  Error: Device signature failure
    // ═══════════════════════════════════════════════════

    @Nested
    @DisplayName("Error — device signature failure")
    class DeviceSignatureFailureTests {

        @Test
        @DisplayName("Given device sig verification returns false, When verifyIdentity, Then throws IdentityVerificationException")
        void verifyIdentity_deviceSignatureFails_throwsIdentityVerificationException() {
            // Arrange — For device sig failure, we need to mock SignatureVerifier minimally.
            // This is the only test that mocks SignatureVerifier, because we cannot easily
            // corrupt the device signature from the real data without breaking CBOR parsing.
            var request = createAppleRequest();
            byte[] plaintextBytes = AppleSampleData.loadPlaintextTopicsBytes();

            try (
                MockedStatic<HpkeUtils> hpkeMock = mockStatic(HpkeUtils.class);
                MockedStatic<com.apple.wallet.util.SignatureVerifier> sigMock =
                        mockStatic(com.apple.wallet.util.SignatureVerifier.class)
            ) {
                hpkeMock.when(() -> HpkeUtils.decrypt(any(), any(), any(), any()))
                        .thenReturn(plaintextBytes);

                // Let issuer sig pass, extractDeviceKey use real logic
                sigMock.when(() -> com.apple.wallet.util.SignatureVerifier
                        .verifyIssuerSignature(any(), any())).thenReturn(true);
                sigMock.when(() -> com.apple.wallet.util.SignatureVerifier
                        .extractDeviceKey(any())).thenCallRealMethod();

                // Device signature verification FAILS
                sigMock.when(() -> com.apple.wallet.util.SignatureVerifier
                        .verifyDeviceSignature(any(), any(), any(), any())).thenReturn(false);

                // Act & Assert
                IdentityVerificationException ex = assertThrows(
                        IdentityVerificationException.class,
                        () -> logic.verifyIdentity(request));
                assertTrue(ex.getMessage().contains("Device signature verification failed"));
            }
        }
    }

    // ═══════════════════════════════════════════════════
    //  Helper methods
    // ═══════════════════════════════════════════════════

    /**
     * Creates a request with real Apple test vector data.
     * Uses the exact nonce, envelope, merchantId, and teamId from sample data.
     */
    private IdentityVerificationRequestDto createAppleRequest() {
        return new IdentityVerificationRequestDto(
                AppleSampleData.NONCE_HEX,
                AppleSampleData.HPKE_ENVELOPE_HEX,
                AppleSampleData.MERCHANT_ID,
                AppleSampleData.TEAM_ID
        );
    }
}
