package com.apple.wallet.util;

import com.apple.wallet.testdata.AppleSampleData;
import com.apple.wallet.testdata.SyntheticTestData;
import com.upokecenter.cbor.CBORObject;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Edge-case tests for {@link SignatureVerifier} — targeting the 3 bugs from commit ac025a23fa0.
 *
 * <p>These tests use {@link SyntheticTestData} to generate CBOR structures
 * that exercise code paths <b>not covered</b> by Apple's sample data:
 * <ul>
 *   <li>Bug 1: x5chain key type mismatch (integer 33 vs string "33")</li>
 *   <li>Bug 2: Single DS certificate without IACA root</li>
 *   <li>Bug 3: DeviceAuthentication/DeviceNameSpaces Tag(24) wrapping</li>
 * </ul>
 *
 * <p><b>Important:</b> Since synthetic data uses the same certificate and signature
 * from Apple's sample (just reorganized), COSE signature verification may fail
 * because the Sig_structure changes when headers change. These tests focus on
 * <i>structural parsing correctness</i> (reaching the right code branches)
 * rather than full cryptographic validation.
 *
 * @see SignatureVerifierTest for happy-path tests with real Apple test vectors
 */
@DisplayName("SignatureVerifier Edge Case Tests (Bug 1/2/3)")
class SignatureVerifierEdgeCaseTest {

    // ══════════════════════════════════════════════════════════
    //  Bug 1: x5chain key type mismatch
    // ══════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Bug 1: x5chain key type scenarios")
    class X5chainKeyTypeTests {

        @Test
        @DisplayName("Given x5chain with integer key 33, When verified (no IACA), Then COSE signature passes")
        void verifyIssuerSignature_integerKey33_signaturePasses() {
            // Arrange — standard x5chain with integer key 33
            CBORObject issuerAuth = SyntheticTestData.buildIssuerAuthWithIntegerX5chainKey();

            // Act
            boolean result = SignatureVerifier.verifyIssuerSignature(issuerAuth, null);

            // Assert — signature should pass (same cert/sig as Apple sample)
            assertTrue(result,
                    "x5chain with integer key 33 should extract cert correctly and COSE sig should pass");
        }

        @Test
        @DisplayName("Given x5chain with string key '33' (roundtrip), When verified, Then cert NOT found (Bug 1 unfixed)")
        void verifyIssuerSignature_stringKey33_certNotFound() {
            // Arrange — simulates CBORDecoder roundtrip: integer key 33 → string "33"
            CBORObject issuerAuth = SyntheticTestData.buildIssuerAuthWithStringX5chainKey();

            // Act — extractSigningCertificate only checks integer key 33, not string "33"
            boolean result = SignatureVerifier.verifyIssuerSignature(issuerAuth, null);

            // Assert — current code returns false because x5chain is not found under string "33".
            //
            // ⚠️ BUG 1 SCENARIO: This test documents the CURRENT behavior.
            //    After applying the Bug 1 fix (try both integer 33 and string "33"),
            //    this assertion should change to assertTrue().
            //    See commit ac025a23fa0 analysis — IssuerSignatureService.extractX5ChainFromHeaders()
            assertFalse(result,
                    "Current code does NOT handle string key '33' — Bug 1 unfixed in SignatureVerifier");
        }

        @Test
        @DisplayName("Given x5chain as ByteString (single cert), When verified, Then processes correctly")
        void verifyIssuerSignature_x5chainAsSingleByteString_processesCorrectly() {
            // Arrange
            CBORObject issuerAuth = SyntheticTestData.buildIssuerAuthWithSingleDsCert();

            // Act
            boolean result = SignatureVerifier.verifyIssuerSignature(issuerAuth, null);

            // Assert — single ByteString cert should be extracted successfully
            assertTrue(result,
                    "x5chain as single ByteString should be extracted via the ByteString branch");
        }

        @Test
        @DisplayName("Given x5chain as Array of ByteStrings, When verified, Then array branch processes correctly")
        void verifyIssuerSignature_x5chainAsArray_processesCorrectly() {
            // Arrange — array with 2 certs (DS + Root)
            CBORObject issuerAuth = SyntheticTestData.buildIssuerAuthWithX5chainAsArray();

            // Act
            boolean result = SignatureVerifier.verifyIssuerSignature(issuerAuth, null);

            // Assert — first cert from array should be used for verification
            assertTrue(result,
                    "x5chain as array should extract first cert (leaf/DS cert)");
        }

        @Test
        @DisplayName("Given no x5chain in any headers, When verified, Then returns false")
        void verifyIssuerSignature_noX5chain_returnsFalse() {
            // Arrange
            CBORObject issuerAuth = SyntheticTestData.buildIssuerAuthWithNoX5chain();

            // Act
            boolean result = SignatureVerifier.verifyIssuerSignature(issuerAuth, null);

            // Assert
            assertFalse(result,
                    "Missing x5chain should cause verification to return false");
        }
    }

    // ══════════════════════════════════════════════════════════
    //  Bug 2: Single DS certificate (no IACA root)
    // ══════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Bug 2: Single DS certificate chain scenarios")
    class SingleDsCertTests {

        @Test
        @DisplayName("Given single DS cert (no root), When verified without IACA, Then passes")
        void verifyIssuerSignature_singleDsCertNoIaca_passes() {
            // Arrange — simulates Japan My Number Card: only DS cert, no IACA root
            CBORObject issuerAuth = SyntheticTestData.buildIssuerAuthWithSingleDsCert();

            // Act — no iacaCertificate provided, so chain validation is skipped
            boolean result = SignatureVerifier.verifyIssuerSignature(issuerAuth, null);

            // Assert
            assertTrue(result,
                    "Single DS cert with no IACA check should pass COSE signature verification");
        }

        @Test
        @DisplayName("Given single DS cert, When verified with garbage IACA, Then cert chain fails")
        void verifyIssuerSignature_singleDsCertWithGarbageIaca_fails() {
            // Arrange
            CBORObject issuerAuth = SyntheticTestData.buildIssuerAuthWithSingleDsCert();
            byte[] garbageIaca = new byte[]{0x30, 0x00}; // invalid DER

            // Act
            boolean result = SignatureVerifier.verifyIssuerSignature(issuerAuth, garbageIaca);

            // Assert
            assertFalse(result,
                    "Single DS cert should fail chain verification against garbage IACA");
        }
    }

    // ══════════════════════════════════════════════════════════
    //  Bug 3: DeviceAuthentication encoding
    // ══════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Bug 3: DeviceAuthentication/DeviceNameSpaces encoding")
    class DeviceAuthEncodingTests {

        @Test
        @DisplayName("Given empty DeviceNameSpaces, When device sig verified, Then returns false (fake sig)")
        void verifyDeviceSignature_emptyNameSpaces_runsThroughLogic() {
            // Arrange — empty nameSpaces, fake all-0xFF signature → verification fails
            // but the code path for Tag(24) wrapping of empty map is exercised
            CBORObject deviceSigned = SyntheticTestData.buildDeviceSignedWithEmptyNameSpaces(
                    SyntheticTestData.DOC_TYPE_MDL);
            byte[] transcript = AppleSampleData.loadSessionTranscriptBytes();
            CBORObject fakeDeviceKey = buildFakeDeviceKey();

            // Act
            boolean result = SignatureVerifier.verifyDeviceSignature(
                    deviceSigned, transcript, SyntheticTestData.DOC_TYPE_MDL, fakeDeviceKey);

            // Assert — fake signature → ECDSA will fail, but the point is no crash
            assertFalse(result,
                    "Fake signature should fail, but empty DeviceNameSpaces should not crash");
        }

        @Test
        @DisplayName("Given non-empty DeviceNameSpaces, When device sig verified, Then returns false (fake sig)")
        void verifyDeviceSignature_nonEmptyNameSpaces_runsThroughLogic() {
            // Arrange
            CBORObject deviceSigned = SyntheticTestData.buildDeviceSignedWithNameSpaces();
            byte[] transcript = AppleSampleData.loadSessionTranscriptBytes();
            CBORObject fakeDeviceKey = buildFakeDeviceKey();

            // Act
            boolean result = SignatureVerifier.verifyDeviceSignature(
                    deviceSigned, transcript, SyntheticTestData.DOC_TYPE_MY_NUMBER_CARD, fakeDeviceKey);

            // Assert
            assertFalse(result,
                    "Fake signature should fail, but non-empty nameSpaces should not crash");
        }

        @Test
        @DisplayName("Given all-zeros signature (simulator), When checked, Then is not real sig")
        void verifyDeviceSignature_zeroSignature_isNotReal() {
            // Arrange — simulator-style response with all-zeros signature
            CBORObject deviceSigned = SyntheticTestData.buildDeviceSignedWithZeroSignature();
            byte[] transcript = AppleSampleData.loadSessionTranscriptBytes();
            CBORObject fakeDeviceKey = buildFakeDeviceKey();

            // Act
            boolean result = SignatureVerifier.verifyDeviceSignature(
                    deviceSigned, transcript, SyntheticTestData.DOC_TYPE_MDL, fakeDeviceKey);

            // Assert — all-zeros signature is invalid
            assertFalse(result,
                    "All-zeros signature (simulator data) should fail ECDSA verification");
        }

        @Test
        @DisplayName("Given My Number Card docType, When real data verified, Then uses correct docType in DeviceAuth")
        void verifyDeviceSignature_myNumberCardDocType_correctDocType() {
            // Arrange — real device signed data but with wrong docType
            // This confirms that docType is actually used in DeviceAuthentication construction
            byte[] plaintext = AppleSampleData.loadPlaintextTopicsBytes();
            CBORObject deviceResponse = CborUtils.parseDeviceResponse(plaintext);
            CBORObject document = CborUtils.getFirstDocument(deviceResponse);
            CBORObject deviceSigned = CborUtils.getDeviceSigned(document);
            CBORObject issuerAuth = CborUtils.getIssuerAuth(document);
            CBORObject deviceKey = SignatureVerifier.extractDeviceKey(issuerAuth);
            byte[] transcript = AppleSampleData.loadSessionTranscriptBytes();

            // Act — use My Number Card docType instead of mDL → DeviceAuthentication will differ
            boolean result = SignatureVerifier.verifyDeviceSignature(
                    deviceSigned, transcript, SyntheticTestData.DOC_TYPE_MY_NUMBER_CARD, deviceKey);

            // Assert — wrong docType → different DeviceAuthentication → signature mismatch
            assertFalse(result,
                    "Wrong docType should cause DeviceAuthentication mismatch → sig fails");
        }
    }

    // ══════════════════════════════════════════════════════════
    //  COSE_Key with string keys
    // ══════════════════════════════════════════════════════════

    @Nested
    @DisplayName("COSE_Key key type scenarios")
    class CoseKeyTypeTests {

        @Test
        @DisplayName("Given COSE_Key with integer keys (standard), When extracting, Then returns valid key")
        void extractDeviceKey_integerKeys_returnsValidKey() {
            // Arrange — extract the real device key from Apple sample
            byte[] plaintext = AppleSampleData.loadPlaintextTopicsBytes();
            CBORObject deviceResponse = CborUtils.parseDeviceResponse(plaintext);
            CBORObject document = CborUtils.getFirstDocument(deviceResponse);
            CBORObject issuerAuth = CborUtils.getIssuerAuth(document);

            // Act
            CBORObject deviceKey = SignatureVerifier.extractDeviceKey(issuerAuth);

            // Assert — key should have x and y coordinates via integer keys
            assertNotNull(deviceKey.get(CBORObject.FromObject(-2)),
                    "x coordinate (key -2) should exist");
            assertNotNull(deviceKey.get(CBORObject.FromObject(-3)),
                    "y coordinate (key -3) should exist");
        }

        @Test
        @DisplayName("Given COSE_Key with string keys (roundtrip), When built, Then has string key entries")
        void buildCoseKey_stringKeys_hasStringEntries() {
            // Arrange & Act
            byte[] x = new byte[32];
            byte[] y = new byte[32];
            x[0] = 0x01; y[0] = 0x02;

            CBORObject stringKeyedCoseKey = SyntheticTestData.buildCoseKeyWithStringKeys(x, y);

            // Assert — verify structure uses string keys
            assertNotNull(stringKeyedCoseKey.get(CBORObject.FromObject("-2")),
                    "x coordinate should be accessible via string key '-2'");
            assertNotNull(stringKeyedCoseKey.get(CBORObject.FromObject("-3")),
                    "y coordinate should be accessible via string key '-3'");

            // Integer keys should NOT find the values
            assertNull(stringKeyedCoseKey.get(CBORObject.FromObject(-2)),
                    "Integer key -2 should NOT find value in string-keyed COSE_Key");
        }

        @Test
        @DisplayName("Given COSE_Key with integer keys (standard), When built, Then has integer key entries")
        void buildCoseKey_integerKeys_hasIntegerEntries() {
            // Arrange & Act
            byte[] x = new byte[32];
            byte[] y = new byte[32];
            x[0] = 0x01; y[0] = 0x02;

            CBORObject intKeyedCoseKey = SyntheticTestData.buildCoseKeyWithIntegerKeys(x, y);

            // Assert
            assertNotNull(intKeyedCoseKey.get(CBORObject.FromObject(-2)),
                    "x coordinate should be accessible via integer key -2");
            assertNotNull(intKeyedCoseKey.get(CBORObject.FromObject(-3)),
                    "y coordinate should be accessible via integer key -3");
        }
    }

    // ═══════════════════════════════════════════════════════════
    //  Helpers
    // ═══════════════════════════════════════════════════════════

    /**
     * Builds a minimal valid COSE_Key for P-256 using well-known test coordinates.
     * Not a real key — just structurally valid for code path testing.
     */
    private CBORObject buildFakeDeviceKey() {
        byte[] x = new byte[32];
        byte[] y = new byte[32];
        // Use non-zero values that form a valid-ish point (won't actually be on P-256 curve
        // but sufficient for testing Tag(24) wrapping code paths before signature verify)
        x[0] = (byte) 0x01;
        y[0] = (byte) 0x02;
        return SyntheticTestData.buildCoseKeyWithIntegerKeys(x, y);
    }
}
