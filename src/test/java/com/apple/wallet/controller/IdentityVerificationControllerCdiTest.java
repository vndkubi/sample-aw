package com.apple.wallet.controller;

import com.apple.wallet.config.IdentityVerificationConfig;
import com.apple.wallet.exception.IdentityVerificationException;
import com.apple.wallet.exception.ValidationException;
import com.apple.wallet.logic.IdentityVerificationLogic;
import com.apple.wallet.model.dto.IdentityVerificationRequestDto;
import com.apple.wallet.model.dto.IdentityVerificationResponseDto;
import com.apple.wallet.testdata.AppleSampleData;
import com.apple.wallet.util.HpkeUtils;

import org.jboss.weld.environment.se.Weld;
import org.jboss.weld.environment.se.WeldContainer;
import org.junit.jupiter.api.*;
import org.mockito.MockedStatic;

import javax.ws.rs.core.Response;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;

/**
 * CDI integration tests for {@link IdentityVerificationController}.
 *
 * <p><b>Strategy:</b> Bootstrap a real CDI container (Weld SE) so the controller
 * receives its {@link IdentityVerificationLogic} dependency via {@code @Inject} —
 * exactly as it would in a Jakarta EE runtime. The logic layer is <b>never mocked</b>.
 *
 * <p><b>Only mock:</b> {@code HpkeUtils.decrypt} — because the server's PKCS#8
 * private key is <em>not</em> included in Apple's sample data.
 *
 * <p><b>Real Apple data used:</b> nonce, HPKE envelope, merchantId, teamId,
 * and decrypted plaintext topics from
 * {@code docs/identity_verification_sample/.../sample/}
 *
 * <p>GWT scenarios:
 * <ol>
 *   <li>Happy path — real envelope + nonce → 200 OK with Jane Doe elements</li>
 *   <li>Wrong nonce → ValidationException (hash mismatch)</li>
 *   <li>Wrong merchantId → ValidationException (hash mismatch)</li>
 *   <li>Wrong teamId → ValidationException (hash mismatch)</li>
 *   <li>Non-hex envelope → exception</li>
 *   <li>Bad CBOR envelope → IdentityVerificationException</li>
 *   <li>HPKE decrypt failure → IdentityVerificationException</li>
 *   <li>Bad IACA cert → IdentityVerificationException (issuer sig fails)</li>
 *   <li>Null / empty / blank request fields → ValidationException</li>
 * </ol>
 */
@DisplayName("IdentityVerificationController — CDI Integration Tests")
class IdentityVerificationControllerCdiTest {

    /** CDI container shared across all tests in this class. */
    private static Weld weld;
    private static WeldContainer container;

    /** CDI-managed controller — logic injected via @Inject. */
    private IdentityVerificationController controller;

    /** CDI-managed logic — same @ApplicationScoped instance throughout the container. */
    private IdentityVerificationLogic logic;

    /** Dummy key — value doesn't matter because HpkeUtils.decrypt is mocked. */
    private static final byte[] DUMMY_PRIVATE_KEY = {0x01, 0x02, 0x03};

    // ═══════════════════════════════════════════════════
    //  CDI lifecycle
    // ═══════════════════════════════════════════════════

    @BeforeAll
    static void startCdiContainer() {
        weld = new Weld()
                .disableDiscovery()
                .addBeanClass(IdentityVerificationController.class)
                .addBeanClass(IdentityVerificationLogic.class)
                .addBeanClass(IdentityVerificationConfig.class);
        container = weld.initialize();
    }

    @AfterAll
    static void stopCdiContainer() {
        if (container != null && container.isRunning()) {
            container.close();
        }
    }

    @BeforeEach
    void setUp() {
        // Get CDI-managed beans — controller is @Dependent (new each time),
        // logic is @ApplicationScoped (same proxy, single underlying instance).
        controller = container.select(IdentityVerificationController.class).get();
        logic = container.select(IdentityVerificationLogic.class).get();

        // Reset logic state before each test
        logic.setServerPrivateKey(DUMMY_PRIVATE_KEY);
        logic.setIacaCertificate(null); // skip IACA chain, COSE sig still verified
    }

    // ═══════════════════════════════════════════════════
    //  GWT: Happy path — full end-to-end via CDI
    // ═══════════════════════════════════════════════════

    @Nested
    @DisplayName("Given real Apple HPKE envelope and nonce via CDI")
    class HappyPathCdiTests {

        @Test
        @DisplayName("When verifyIdentity, Then returns 200 OK with verified=true")
        void verifyIdentity_realEnvelopeAndNonce_returns200Verified() {
            // Arrange
            var request = createAppleRequest();

            try (MockedStatic<HpkeUtils> hpkeMock = mockStatic(HpkeUtils.class)) {
                stubHpkeDecrypt(hpkeMock);

                // Act
                Response response = controller.verifyIdentity(request);

                // Assert
                assertEquals(200, response.getStatus());
                var dto = (IdentityVerificationResponseDto) response.getEntity();
                assertTrue(dto.isVerified());
            }
        }

        @Test
        @DisplayName("When verifyIdentity, Then docType is mDL and elements contain Jane Doe")
        void verifyIdentity_realEnvelopeAndNonce_returnsJaneDoeElements() {
            // Arrange
            var request = createAppleRequest();

            try (MockedStatic<HpkeUtils> hpkeMock = mockStatic(HpkeUtils.class)) {
                stubHpkeDecrypt(hpkeMock);

                // Act
                Response response = controller.verifyIdentity(request);

                // Assert
                var dto = (IdentityVerificationResponseDto) response.getEntity();
                assertEquals(AppleSampleData.EXPECTED_DOC_TYPE, dto.getDocType());

                Map<String, Object> elements = dto.getElements();
                assertEquals(AppleSampleData.EXPECTED_GIVEN_NAME,
                        elements.get("org.iso.18013.5.1:given_name"));
                assertEquals(AppleSampleData.EXPECTED_FAMILY_NAME,
                        elements.get("org.iso.18013.5.1:family_name"));
            }
        }

        @Test
        @DisplayName("When verifyIdentity, Then elements include birth_date")
        void verifyIdentity_realEnvelopeAndNonce_elementsIncludeBirthDate() {
            // Arrange
            var request = createAppleRequest();

            try (MockedStatic<HpkeUtils> hpkeMock = mockStatic(HpkeUtils.class)) {
                stubHpkeDecrypt(hpkeMock);

                // Act
                Response response = controller.verifyIdentity(request);

                // Assert
                var dto = (IdentityVerificationResponseDto) response.getEntity();
                assertEquals(AppleSampleData.EXPECTED_BIRTH_DATE,
                        dto.getElements().get("org.iso.18013.5.1:birth_date"));
            }
        }

        @Test
        @DisplayName("When verifyIdentity, Then response contains multiple namespaces' elements")
        void verifyIdentity_realEnvelopeAndNonce_multipleNamespacesPresent() {
            // Arrange
            var request = createAppleRequest();

            try (MockedStatic<HpkeUtils> hpkeMock = mockStatic(HpkeUtils.class)) {
                stubHpkeDecrypt(hpkeMock);

                // Act
                Response response = controller.verifyIdentity(request);

                // Assert
                var dto = (IdentityVerificationResponseDto) response.getEntity();
                assertFalse(dto.getElements().isEmpty(), "Should extract identity elements");
                assertTrue(dto.getElements().size() > 3,
                        "Should contain more than 3 elements from Apple sample data");
            }
        }
    }

    // ═══════════════════════════════════════════════════
    //  GWT: Hash mismatch — tampered nonce / merchantId / teamId
    // ═══════════════════════════════════════════════════

    @Nested
    @DisplayName("Given tampered request parameters (real HPKE envelope)")
    class HashMismatchTests {

        @Test
        @DisplayName("When wrong nonce, Then throws ValidationException with hash mismatch")
        void verifyIdentity_wrongNonce_hashMismatch() {
            // Arrange — real envelope carries infoHash locked to the correct nonce
            String wrongNonce = "0".repeat(128);
            var request = new IdentityVerificationRequestDto(
                    wrongNonce,
                    AppleSampleData.HPKE_ENVELOPE_HEX,
                    AppleSampleData.MERCHANT_ID,
                    AppleSampleData.TEAM_ID);

            // Act & Assert — no HPKE mock needed; fails at step 3 before decryption
            ValidationException ex = assertThrows(ValidationException.class,
                    () -> controller.verifyIdentity(request));
            assertTrue(ex.getMessage().contains("hash mismatch"));
        }

        @Test
        @DisplayName("When wrong merchantId, Then throws ValidationException")
        void verifyIdentity_wrongMerchantId_hashMismatch() {
            // Arrange
            var request = new IdentityVerificationRequestDto(
                    AppleSampleData.NONCE_HEX,
                    AppleSampleData.HPKE_ENVELOPE_HEX,
                    "Tampered_Merchant_ID",
                    AppleSampleData.TEAM_ID);

            // Act & Assert
            assertThrows(ValidationException.class,
                    () -> controller.verifyIdentity(request));
        }

        @Test
        @DisplayName("When wrong teamId, Then throws ValidationException")
        void verifyIdentity_wrongTeamId_hashMismatch() {
            // Arrange
            var request = new IdentityVerificationRequestDto(
                    AppleSampleData.NONCE_HEX,
                    AppleSampleData.HPKE_ENVELOPE_HEX,
                    AppleSampleData.MERCHANT_ID,
                    "Tampered_Team_ID");

            // Act & Assert
            assertThrows(ValidationException.class,
                    () -> controller.verifyIdentity(request));
        }
    }

    // ═══════════════════════════════════════════════════
    //  GWT: Invalid / corrupted HPKE envelope
    // ═══════════════════════════════════════════════════

    @Nested
    @DisplayName("Given corrupted HPKE envelope")
    class InvalidEnvelopeTests {

        @Test
        @DisplayName("When non-hex envelope, Then throws exception")
        void verifyIdentity_nonHexEnvelope_throws() {
            // Arrange
            var request = new IdentityVerificationRequestDto(
                    AppleSampleData.NONCE_HEX,
                    "ZZZZ_NOT_VALID_HEX",
                    AppleSampleData.MERCHANT_ID,
                    AppleSampleData.TEAM_ID);

            // Act & Assert
            assertThrows(Exception.class,
                    () -> controller.verifyIdentity(request));
        }

        @Test
        @DisplayName("When valid hex but bad CBOR, Then throws IdentityVerificationException")
        void verifyIdentity_badCborEnvelope_throwsIdentityVerificationException() {
            // Arrange — "0102030405" is valid hex but not a valid HPKE envelope CBOR
            var request = new IdentityVerificationRequestDto(
                    AppleSampleData.NONCE_HEX,
                    "0102030405",
                    AppleSampleData.MERCHANT_ID,
                    AppleSampleData.TEAM_ID);

            // Act & Assert
            IdentityVerificationException ex = assertThrows(
                    IdentityVerificationException.class,
                    () -> controller.verifyIdentity(request));
            assertTrue(ex.getMessage().contains("Invalid HPKE envelope format"));
        }
    }

    // ═══════════════════════════════════════════════════
    //  GWT: HPKE decryption failure
    // ═══════════════════════════════════════════════════

    @Test
    @DisplayName("Given HPKE decryption fails, When verifyIdentity, Then IdentityVerificationException")
    void verifyIdentity_hpkeDecryptFails_throwsIdentityVerificationException() {
        // Arrange
        var request = createAppleRequest();

        try (MockedStatic<HpkeUtils> hpkeMock = mockStatic(HpkeUtils.class)) {
            hpkeMock.when(() -> HpkeUtils.decrypt(any(), any(), any(), any()))
                    .thenThrow(new RuntimeException("Bad key"));

            // Act & Assert
            IdentityVerificationException ex = assertThrows(
                    IdentityVerificationException.class,
                    () -> controller.verifyIdentity(request));
            assertTrue(ex.getMessage().contains("Failed to decrypt"));
        }
    }

    // ═══════════════════════════════════════════════════
    //  GWT: Issuer signature failure (bad IACA cert)
    // ═══════════════════════════════════════════════════

    @Test
    @DisplayName("Given bad IACA certificate, When verifyIdentity, Then issuer sig fails")
    void verifyIdentity_badIacaCert_issuerSignatureFails() {
        // Arrange — set an invalid DER cert so cert chain validation fails
        logic.setIacaCertificate(new byte[]{0x30, 0x00});
        var request = createAppleRequest();

        try (MockedStatic<HpkeUtils> hpkeMock = mockStatic(HpkeUtils.class)) {
            stubHpkeDecrypt(hpkeMock);

            // Act & Assert
            IdentityVerificationException ex = assertThrows(
                    IdentityVerificationException.class,
                    () -> controller.verifyIdentity(request));
            assertTrue(ex.getMessage().contains("Issuer signature verification failed"));
        }
    }

    // ═══════════════════════════════════════════════════
    //  GWT: Request validation (via CDI-wired controller)
    // ═══════════════════════════════════════════════════

    @Nested
    @DisplayName("Given invalid request fields via CDI controller")
    class ValidationTests {

        @Test
        @DisplayName("When null request, Then throws ValidationException")
        void verifyIdentity_nullRequest_throws() {
            // Act & Assert
            ValidationException ex = assertThrows(ValidationException.class,
                    () -> controller.verifyIdentity(null));
            assertTrue(ex.getMessage().contains("Request body is required"));
        }

        @Test
        @DisplayName("When empty nonce, Then throws ValidationException")
        void verifyIdentity_emptyNonce_throws() {
            // Arrange
            var request = createAppleRequest();
            request.setNonce("");

            // Act & Assert
            ValidationException ex = assertThrows(ValidationException.class,
                    () -> controller.verifyIdentity(request));
            assertTrue(ex.getMessage().contains("Nonce is required"));
        }

        @Test
        @DisplayName("When null hpkeEnvelope, Then throws ValidationException")
        void verifyIdentity_nullEnvelope_throws() {
            // Arrange
            var request = createAppleRequest();
            request.setHpkeEnvelope(null);

            // Act & Assert
            ValidationException ex = assertThrows(ValidationException.class,
                    () -> controller.verifyIdentity(request));
            assertTrue(ex.getMessage().contains("HPKE envelope is required"));
        }

        @Test
        @DisplayName("When blank merchantId, Then throws ValidationException")
        void verifyIdentity_blankMerchantId_throws() {
            // Arrange
            var request = createAppleRequest();
            request.setMerchantId("   ");

            // Act & Assert
            ValidationException ex = assertThrows(ValidationException.class,
                    () -> controller.verifyIdentity(request));
            assertTrue(ex.getMessage().contains("Merchant ID is required"));
        }

        @Test
        @DisplayName("When null teamId, Then throws ValidationException")
        void verifyIdentity_nullTeamId_throws() {
            // Arrange
            var request = createAppleRequest();
            request.setTeamId(null);

            // Act & Assert
            ValidationException ex = assertThrows(ValidationException.class,
                    () -> controller.verifyIdentity(request));
            assertTrue(ex.getMessage().contains("Team ID is required"));
        }
    }

    // ═══════════════════════════════════════════════════
    //  Helpers
    // ═══════════════════════════════════════════════════

    /**
     * Creates a request with all real Apple test vector data.
     */
    private IdentityVerificationRequestDto createAppleRequest() {
        return new IdentityVerificationRequestDto(
                AppleSampleData.NONCE_HEX,
                AppleSampleData.HPKE_ENVELOPE_HEX,
                AppleSampleData.MERCHANT_ID,
                AppleSampleData.TEAM_ID);
    }

    /**
     * Stubs HpkeUtils.decrypt to return real decrypted plaintext from Apple sample data.
     * This is the only mock in the entire test — everything else runs for real.
     */
    private void stubHpkeDecrypt(MockedStatic<HpkeUtils> mock) {
        mock.when(() -> HpkeUtils.decrypt(any(), any(), any(), any()))
                .thenReturn(AppleSampleData.loadPlaintextTopicsBytes());
    }
}
