package com.apple.wallet.testdata;

import com.apple.wallet.model.dto.HpkeEnvelopeDto;
import com.apple.wallet.util.*;
import com.upokecenter.cbor.CBORObject;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.MethodOrderer.OrderAnnotation;

import java.security.MessageDigest;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for {@link TestDataGenerator} — verifies that generated test data
 * passes through the full Apple Wallet identity verification pipeline.
 *
 * <p>These are not edge-case tests — they prove the generator produces
 * cryptographically valid, end-to-end data.
 */
@DisplayName("TestDataGenerator")
@TestMethodOrder(OrderAnnotation.class)
class TestDataGeneratorTest {

    private TestDataGenerator.GeneratedTestData data;

    @BeforeEach
    void setUp() {
        TestDataGenerator gen = new TestDataGenerator.Builder()
                .docType("org.iso.18013.5.1.mDL")
                .element("org.iso.18013.5.1", "family_name", "Tanaka")
                .element("org.iso.18013.5.1", "given_name", "Taro")
                .element("org.iso.18013.5.1", "birth_date", "1990-01-15")
                .merchantId("Test_Merchant_ID")
                .teamId("Test_Team_ID")
                .build();

        data = gen.generate();
    }

    // ═══════════════════════════════════════════════════════════
    //  Step 1: Envelope parsing
    // ═══════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Step 1: HPKE Envelope Parsing")
    class EnvelopeParsing {

        @Test
        @Order(1)
        @DisplayName("parseHpkeEnvelope succeeds on generated envelope")
        void parseHpkeEnvelope_generatedData_succeeds() {
            HpkeEnvelopeDto envelope = CborUtils.parseHpkeEnvelope(data.getHpkeEnvelopeBytes());

            assertNotNull(envelope);
            assertEquals("APPLE-HPKE-v1", envelope.getAlgorithm());
            assertEquals(0, envelope.getMode());
            assertNotNull(envelope.getPkEm());
            assertNotNull(envelope.getPkRHash());
            assertNotNull(envelope.getInfoHash());
            assertNotNull(envelope.getEncryptedData());
        }
    }

    // ═══════════════════════════════════════════════════════════
    //  Step 2: Session transcript
    // ═══════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Step 2: Session Transcript")
    class SessionTranscriptTests {

        @Test
        @Order(2)
        @DisplayName("session transcript matches rebuilt transcript")
        void sessionTranscript_rebuiltFromParams_matches() {
            HpkeEnvelopeDto envelope = CborUtils.parseHpkeEnvelope(data.getHpkeEnvelopeBytes());

            byte[] rebuilt = SessionTranscriptBuilder.build(
                    data.getNonce(),
                    data.getMerchantId(),
                    data.getTeamId(),
                    envelope.getPkRHash()
            );

            assertArrayEquals(data.getSessionTranscriptBytes(), rebuilt,
                    "Rebuilt session transcript should match generator's transcript");
        }
    }

    // ═══════════════════════════════════════════════════════════
    //  Step 3: Info hash verification
    // ═══════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Step 3: Info Hash")
    class InfoHashTests {

        @Test
        @Order(3)
        @DisplayName("infoHash in envelope matches SHA-256 of session transcript")
        void infoHash_matchesSessionTranscriptHash() throws Exception {
            HpkeEnvelopeDto envelope = CborUtils.parseHpkeEnvelope(data.getHpkeEnvelopeBytes());

            byte[] expectedHash = MessageDigest.getInstance("SHA-256")
                    .digest(data.getSessionTranscriptBytes());

            assertArrayEquals(expectedHash, envelope.getInfoHash(),
                    "infoHash should equal SHA-256(sessionTranscript)");
        }
    }

    // ═══════════════════════════════════════════════════════════
    //  Step 4: HPKE decryption
    // ═══════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Step 4: HPKE Decryption")
    class HpkeDecryptionTests {

        @Test
        @Order(4)
        @DisplayName("HPKE decryption with generated key succeeds")
        void hpkeDecrypt_generatedData_succeeds() throws Exception {
            HpkeEnvelopeDto envelope = CborUtils.parseHpkeEnvelope(data.getHpkeEnvelopeBytes());

            byte[] plaintext = HpkeUtils.decrypt(
                    envelope.getEncryptedData(),
                    data.getServerPrivateKey(),
                    data.getSessionTranscriptBytes(),
                    envelope.getPkEm()
            );

            assertNotNull(plaintext);
            assertTrue(plaintext.length > 0, "Decrypted plaintext should not be empty");
        }

        @Test
        @Order(5)
        @DisplayName("Decrypted plaintext matches generated plaintext")
        void hpkeDecrypt_generatedData_plaintextMatches() throws Exception {
            HpkeEnvelopeDto envelope = CborUtils.parseHpkeEnvelope(data.getHpkeEnvelopeBytes());

            byte[] plaintext = HpkeUtils.decrypt(
                    envelope.getEncryptedData(),
                    data.getServerPrivateKey(),
                    data.getSessionTranscriptBytes(),
                    envelope.getPkEm()
            );

            assertArrayEquals(data.getPlaintextTopicsBytes(), plaintext,
                    "Decrypted bytes should match generator's original plaintext");
        }
    }

    // ═══════════════════════════════════════════════════════════
    //  Step 5: DeviceResponse parsing
    // ═══════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Step 5: DeviceResponse Parsing")
    class DeviceResponseParsing {

        @Test
        @Order(6)
        @DisplayName("parseDeviceResponse extracts valid document")
        void parseDeviceResponse_generatedData_extractsDocument() throws Exception {
            byte[] plaintext = decrypt();

            CBORObject deviceResponse = CborUtils.parseDeviceResponse(plaintext);
            CBORObject document = CborUtils.getFirstDocument(deviceResponse);

            assertNotNull(document);
            assertEquals("org.iso.18013.5.1.mDL", CborUtils.getDocType(document));
        }

        @Test
        @Order(7)
        @DisplayName("extractElements returns expected identity data")
        void extractElements_generatedData_returnsExpectedValues() throws Exception {
            byte[] plaintext = decrypt();

            CBORObject deviceResponse = CborUtils.parseDeviceResponse(plaintext);
            CBORObject document = CborUtils.getFirstDocument(deviceResponse);
            Map<String, Object> elements = CborUtils.extractElements(document);

            assertEquals("Tanaka", elements.get("org.iso.18013.5.1:family_name"));
            assertEquals("Taro", elements.get("org.iso.18013.5.1:given_name"));
            assertEquals("1990-01-15", elements.get("org.iso.18013.5.1:birth_date"));
        }
    }

    // ═══════════════════════════════════════════════════════════
    //  Step 6: Issuer signature verification
    // ═══════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Step 6: Issuer Signature Verification")
    class IssuerSignatureTests {

        @Test
        @Order(8)
        @DisplayName("verifyIssuerSignature succeeds with generated IACA cert")
        void verifyIssuerSignature_generatedData_succeeds() throws Exception {
            byte[] plaintext = decrypt();

            CBORObject deviceResponse = CborUtils.parseDeviceResponse(plaintext);
            CBORObject document = CborUtils.getFirstDocument(deviceResponse);
            CBORObject issuerAuth = CborUtils.getIssuerAuth(document);

            boolean valid = SignatureVerifier.verifyIssuerSignature(
                    issuerAuth, data.getIacaCertificate());

            assertTrue(valid, "Issuer signature should verify with generated IACA cert");
        }

        @Test
        @Order(9)
        @DisplayName("verifyIssuerSignature succeeds without IACA cert (signature only)")
        void verifyIssuerSignature_noCert_signatureStillValid() throws Exception {
            byte[] plaintext = decrypt();

            CBORObject deviceResponse = CborUtils.parseDeviceResponse(plaintext);
            CBORObject document = CborUtils.getFirstDocument(deviceResponse);
            CBORObject issuerAuth = CborUtils.getIssuerAuth(document);

            boolean valid = SignatureVerifier.verifyIssuerSignature(issuerAuth, null);

            assertTrue(valid, "Issuer signature should verify without IACA cert check");
        }
    }

    // ═══════════════════════════════════════════════════════════
    //  Step 7: Device signature verification
    // ═══════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Step 7: Device Signature Verification")
    class DeviceSignatureTests {

        @Test
        @Order(10)
        @DisplayName("verifyDeviceSignature succeeds with generated keys")
        void verifyDeviceSignature_generatedData_succeeds() throws Exception {
            byte[] plaintext = decrypt();

            CBORObject deviceResponse = CborUtils.parseDeviceResponse(plaintext);
            CBORObject document = CborUtils.getFirstDocument(deviceResponse);
            CBORObject issuerAuth = CborUtils.getIssuerAuth(document);
            CBORObject deviceKey = SignatureVerifier.extractDeviceKey(issuerAuth);
            CBORObject deviceSigned = CborUtils.getDeviceSigned(document);

            boolean valid = SignatureVerifier.verifyDeviceSignature(
                    deviceSigned,
                    data.getSessionTranscriptBytes(),
                    data.getDocType(),
                    deviceKey
            );

            assertTrue(valid, "Device signature should verify with generated device key");
        }
    }

    // ═══════════════════════════════════════════════════════════
    //  Builder variations
    // ═══════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Builder Variants")
    class BuilderVariants {

        @Test
        @Order(11)
        @DisplayName("Default builder with no elements uses default mDL data")
        void defaultBuilder_noElements_usesDefaultMdl() {
            TestDataGenerator gen = new TestDataGenerator.Builder().build();
            TestDataGenerator.GeneratedTestData result = gen.generate();

            assertNotNull(result);
            assertEquals("org.iso.18013.5.1.mDL", result.getDocType());
            assertTrue(result.getExpectedElements().containsKey("org.iso.18013.5.1:family_name"));
        }

        @Test
        @Order(12)
        @DisplayName("My Number Card builder generates valid data")
        void myNumberBuilder_generatesValidData() throws Exception {
            TestDataGenerator gen = new TestDataGenerator.Builder()
                    .withDefaultMyNumberElements()
                    .build();
            TestDataGenerator.GeneratedTestData myNumberData = gen.generate();

            assertEquals("org.iso.23220.1.jp.mnc", myNumberData.getDocType());

            // Verify full pipeline
            HpkeEnvelopeDto envelope = CborUtils.parseHpkeEnvelope(myNumberData.getHpkeEnvelopeBytes());
            byte[] plaintext = HpkeUtils.decrypt(
                    envelope.getEncryptedData(),
                    myNumberData.getServerPrivateKey(),
                    myNumberData.getSessionTranscriptBytes(),
                    envelope.getPkEm()
            );

            CBORObject deviceResponse = CborUtils.parseDeviceResponse(plaintext);
            CBORObject document = CborUtils.getFirstDocument(deviceResponse);
            assertEquals("org.iso.23220.1.jp.mnc", CborUtils.getDocType(document));

            Map<String, Object> elements = CborUtils.extractElements(document);
            assertEquals("田中", elements.get("org.iso.23220.1.jp:family_name"));
            assertEquals("太郎", elements.get("org.iso.23220.1.jp:given_name"));
        }

        @Test
        @Order(13)
        @DisplayName("Custom nonce is preserved in generated data")
        void customNonce_isPreservedInData() {
            byte[] customNonce = new byte[64];
            java.util.Arrays.fill(customNonce, (byte) 0xAB);

            TestDataGenerator gen = new TestDataGenerator.Builder()
                    .nonce(customNonce)
                    .build();
            TestDataGenerator.GeneratedTestData result = gen.generate();

            assertArrayEquals(customNonce, result.getNonce());
        }

        @Test
        @Order(14)
        @DisplayName("Multiple namespaces are all extracted correctly")
        void multipleNameSpaces_allExtracted() throws Exception {
            TestDataGenerator gen = new TestDataGenerator.Builder()
                    .docType("org.iso.18013.5.1.mDL")
                    .element("org.iso.18013.5.1", "family_name", "Smith")
                    .element("org.iso.18013.5.1", "given_name", "John")
                    .element("org.iso.18013.5.1.aamva", "DHS_compliance", "F")
                    .build();
            TestDataGenerator.GeneratedTestData multiData = gen.generate();

            byte[] plaintext = decryptWith(multiData);
            CBORObject deviceResponse = CborUtils.parseDeviceResponse(plaintext);
            CBORObject document = CborUtils.getFirstDocument(deviceResponse);
            Map<String, Object> elements = CborUtils.extractElements(document);

            assertEquals("Smith", elements.get("org.iso.18013.5.1:family_name"));
            assertEquals("John", elements.get("org.iso.18013.5.1:given_name"));
            assertEquals("F", elements.get("org.iso.18013.5.1.aamva:DHS_compliance"));
        }
    }

    // ═══════════════════════════════════════════════════════════
    //  Full pipeline test
    // ═══════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Full Pipeline")
    class FullPipelineTests {

        @Test
        @Order(15)
        @DisplayName("Complete verification pipeline from envelope to elements")
        void fullPipeline_envelopeToElements_allStepsPass() throws Exception {
            // Step 1: Parse envelope
            HpkeEnvelopeDto envelope = CborUtils.parseHpkeEnvelope(data.getHpkeEnvelopeBytes());
            assertNotNull(envelope);

            // Step 2: Rebuild session transcript
            byte[] transcript = SessionTranscriptBuilder.build(
                    data.getNonce(), data.getMerchantId(), data.getTeamId(),
                    envelope.getPkRHash());

            // Step 3: Verify info hash
            byte[] computedHash = SessionTranscriptBuilder.computeHash(transcript);
            assertArrayEquals(envelope.getInfoHash(), computedHash);

            // Step 4: Decrypt HPKE
            byte[] plaintext = HpkeUtils.decrypt(
                    envelope.getEncryptedData(),
                    data.getServerPrivateKey(),
                    transcript,
                    envelope.getPkEm());

            // Step 5: Parse DeviceResponse
            CBORObject deviceResponse = CborUtils.parseDeviceResponse(plaintext);
            CBORObject document = CborUtils.getFirstDocument(deviceResponse);
            String docType = CborUtils.getDocType(document);
            assertEquals("org.iso.18013.5.1.mDL", docType);

            // Step 6: Verify issuer signature
            CBORObject issuerAuth = CborUtils.getIssuerAuth(document);
            assertTrue(SignatureVerifier.verifyIssuerSignature(issuerAuth, data.getIacaCertificate()));

            // Step 7: Verify device signature
            CBORObject deviceKey = SignatureVerifier.extractDeviceKey(issuerAuth);
            CBORObject deviceSigned = CborUtils.getDeviceSigned(document);
            assertTrue(SignatureVerifier.verifyDeviceSignature(
                    deviceSigned, transcript, docType, deviceKey));

            // Step 8: Extract elements
            Map<String, Object> elements = CborUtils.extractElements(document);
            assertEquals("Tanaka", elements.get("org.iso.18013.5.1:family_name"));
            assertEquals("Taro", elements.get("org.iso.18013.5.1:given_name"));
            assertEquals("1990-01-15", elements.get("org.iso.18013.5.1:birth_date"));
        }
    }

    // ═══════════════════════════════════════════════════════════
    //  Helpers
    // ═══════════════════════════════════════════════════════════

    /** Decrypts the default test data's HPKE envelope. */
    private byte[] decrypt() throws Exception {
        HpkeEnvelopeDto envelope = CborUtils.parseHpkeEnvelope(data.getHpkeEnvelopeBytes());
        return HpkeUtils.decrypt(
                envelope.getEncryptedData(),
                data.getServerPrivateKey(),
                data.getSessionTranscriptBytes(),
                envelope.getPkEm()
        );
    }

    /** Decrypts any GeneratedTestData's HPKE envelope. */
    private byte[] decryptWith(TestDataGenerator.GeneratedTestData d) throws Exception {
        HpkeEnvelopeDto envelope = CborUtils.parseHpkeEnvelope(d.getHpkeEnvelopeBytes());
        return HpkeUtils.decrypt(
                envelope.getEncryptedData(),
                d.getServerPrivateKey(),
                d.getSessionTranscriptBytes(),
                envelope.getPkEm()
        );
    }
}
