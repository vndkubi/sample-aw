package com.apple.wallet.util;

import com.apple.wallet.testdata.AppleSampleData;
import com.upokecenter.cbor.CBORObject;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link SignatureVerifier}.
 *
 * <p>Uses <b>real Apple test vectors</b> from:
 * {@code docs/identity_verification_sample/identity_verification_sample/sample/}
 *
 * <p>No mocking — all signature verification is performed against real cryptographic data.
 *
 * <p>Test strategy:
 * <ul>
 *   <li>Happy path: verify real issuer and device signatures pass with sample data</li>
 *   <li>Error paths: missing headers, corrupted data, null inputs</li>
 * </ul>
 */
@DisplayName("SignatureVerifier Tests")
class SignatureVerifierTest {

    // ──────────────────────────────────────────────
    //  Shared test data — loaded once from real Apple test vectors
    // ──────────────────────────────────────────────

    /**
     * Loads the full DeviceResponse, extracts the first Document,
     * and returns its issuerAuth COSE_Sign1 structure.
     */
    private static CBORObject loadIssuerAuth() {
        byte[] plaintext = AppleSampleData.loadPlaintextTopicsBytes();
        CBORObject deviceResponse = CborUtils.parseDeviceResponse(plaintext);
        CBORObject document = CborUtils.getFirstDocument(deviceResponse);
        return CborUtils.getIssuerAuth(document);
    }

    /**
     * Loads the full DeviceResponse, extracts the first Document,
     * and returns its deviceSigned structure.
     */
    private static CBORObject loadDeviceSigned() {
        byte[] plaintext = AppleSampleData.loadPlaintextTopicsBytes();
        CBORObject deviceResponse = CborUtils.parseDeviceResponse(plaintext);
        CBORObject document = CborUtils.getFirstDocument(deviceResponse);
        return CborUtils.getDeviceSigned(document);
    }

    // ═══════════════════════════════════════════════════
    //  verifyIssuerSignature()
    // ═══════════════════════════════════════════════════

    @Nested
    @DisplayName("verifyIssuerSignature")
    class VerifyIssuerSignatureTests {

        @Test
        @DisplayName("Given real Apple issuerAuth and no IACA cert, When verified, Then COSE signature passes")
        void verifyIssuerSignature_realDataNoIacaCert_returnsTrue() {
            // Arrange — real issuerAuth from Apple sample, null iacaCertificate skips chain validation
            CBORObject issuerAuth = loadIssuerAuth();

            // Act
            boolean result = SignatureVerifier.verifyIssuerSignature(issuerAuth, null);

            // Assert
            assertTrue(result, "Issuer COSE_Sign1 signature should be valid with real Apple test data");
        }

        @Test
        @DisplayName("Given real Apple issuerAuth and empty IACA cert, When verified, Then COSE signature passes")
        void verifyIssuerSignature_realDataEmptyIacaCert_returnsTrue() {
            // Arrange
            CBORObject issuerAuth = loadIssuerAuth();

            // Act
            boolean result = SignatureVerifier.verifyIssuerSignature(issuerAuth, new byte[0]);

            // Assert
            assertTrue(result, "Empty iacaCertificate should skip chain validation, COSE sig still passes");
        }

        @Test
        @DisplayName("Given real Apple issuerAuth and garbage IACA cert, When verified, Then cert chain fails")
        void verifyIssuerSignature_realDataGarbageIacaCert_returnsFalse() {
            // Arrange — COSE signature is fine but cert chain against garbage root will fail
            CBORObject issuerAuth = loadIssuerAuth();
            byte[] garbageCert = new byte[]{0x30, 0x00}; // Invalid DER

            // Act
            boolean result = SignatureVerifier.verifyIssuerSignature(issuerAuth, garbageCert);

            // Assert
            assertFalse(result, "Cert chain verification should fail with garbage IACA certificate");
        }

        @Test
        @DisplayName("Given null issuerAuth, When verified, Then returns false")
        void verifyIssuerSignature_nullIssuerAuth_returnsFalse() {
            // Act & Assert — should not throw, just return false
            assertFalse(SignatureVerifier.verifyIssuerSignature(null, null));
        }

        @Test
        @DisplayName("Given issuerAuth without x5chain, When verified, Then returns false")
        void verifyIssuerSignature_missingX5chain_returnsFalse() {
            // Arrange — build a COSE_Sign1-like structure with empty unprotected headers
            CBORObject issuerAuth = CBORObject.NewArray();
            issuerAuth.Add(new byte[]{(byte) 0xa0}); // protectedHeaders (empty map bytes)
            issuerAuth.Add(CBORObject.NewMap());       // unprotectedHeaders (no x5chain)
            issuerAuth.Add(new byte[]{0x01});           // payload
            issuerAuth.Add(new byte[]{0x02});           // signature

            // Act
            boolean result = SignatureVerifier.verifyIssuerSignature(issuerAuth, null);

            // Assert
            assertFalse(result, "Should return false when x5chain is missing");
        }

        @Test
        @DisplayName("Given issuerAuth with x5chain as ByteString (single cert), When verified, Then processes correctly")
        void verifyIssuerSignature_x5chainAsByteString_processesCorrectly() {
            // Arrange — take real issuerAuth and convert x5chain from array to single ByteString
            CBORObject realIssuerAuth = loadIssuerAuth();
            CBORObject unprotected = realIssuerAuth.get(1);
            CBORObject x5chain = unprotected.get(CBORObject.FromObject(33));

            // Get the first cert (leaf cert) from the x5chain array
            byte[] leafCertBytes;
            if (x5chain.getType() == com.upokecenter.cbor.CBORType.ByteString) {
                leafCertBytes = x5chain.GetByteString();
            } else {
                leafCertBytes = x5chain.get(0).GetByteString();
            }

            // Rebuild issuerAuth with x5chain as a single ByteString (not array)
            CBORObject newUnprotected = CBORObject.NewMap();
            newUnprotected.set(CBORObject.FromObject(33), CBORObject.FromObject(leafCertBytes));

            CBORObject modified = CBORObject.NewArray();
            modified.Add(realIssuerAuth.get(0)); // protectedHeaders
            modified.Add(newUnprotected);         // x5chain as ByteString
            modified.Add(realIssuerAuth.get(2)); // payload
            modified.Add(realIssuerAuth.get(3)); // signature

            // Act
            boolean result = SignatureVerifier.verifyIssuerSignature(modified, null);

            // Assert — COSE signature should still be valid
            assertTrue(result, "Should verify successfully when x5chain is a single ByteString");
        }

        @Test
        @DisplayName("Given valid issuerAuth and a self-signed IACA cert, When verified, Then cert chain fails gracefully")
        void verifyIssuerSignature_unmatchedIacaCert_certChainFails() {
            // Arrange — use the REAL leaf cert from issuerAuth as the "IACA root".
            //   Since the leaf cert (CN=PassKit Identity Test Document Signing) is NOT
            //   self-signed (issuer=CN=PassKit Identity Test Issuer Root CA),
            //   signingCert.verify(rootPublicKey) throws SignatureException.
            CBORObject issuerAuth = loadIssuerAuth();
            CBORObject x5chain = issuerAuth.get(1).get(CBORObject.FromObject(33));

            byte[] leafCertBytes;
            if (x5chain.getType() == com.upokecenter.cbor.CBORType.ByteString) {
                leafCertBytes = x5chain.GetByteString();
            } else {
                leafCertBytes = x5chain.get(0).GetByteString();
            }

            // Act — COSE signature passes, but cert chain verification fails
            boolean result = SignatureVerifier.verifyIssuerSignature(issuerAuth, leafCertBytes);

            // Assert — should return false because leaf cert was not signed by itself
            assertFalse(result, "Cert chain should fail when IACA root doesn't match leaf issuer");
        }

        @Test
        @DisplayName("Given issuerAuth with x5chain as Array (not single ByteString), When verified, Then array branch is used")
        void verifyIssuerSignature_x5chainAsArray_processesCorrectly() {
            // Arrange — take real issuerAuth and ensure x5chain is wrapped as an array
            CBORObject realIssuerAuth = loadIssuerAuth();
            CBORObject x5chain = realIssuerAuth.get(1).get(CBORObject.FromObject(33));

            byte[] certBytes;
            if (x5chain.getType() == com.upokecenter.cbor.CBORType.ByteString) {
                certBytes = x5chain.GetByteString();
            } else {
                certBytes = x5chain.get(0).GetByteString();
            }

            // Rebuild issuerAuth with x5chain as an array (covers line 86: else branch)
            CBORObject certArray = CBORObject.NewArray();
            certArray.Add(certBytes);

            CBORObject newUnprotected = CBORObject.NewMap();
            newUnprotected.set(CBORObject.FromObject(33), certArray);

            CBORObject modified = CBORObject.NewArray();
            modified.Add(realIssuerAuth.get(0)); // protectedHeaders
            modified.Add(newUnprotected);         // x5chain as Array
            modified.Add(realIssuerAuth.get(2)); // payload
            modified.Add(realIssuerAuth.get(3)); // signature

            // Act
            boolean result = SignatureVerifier.verifyIssuerSignature(modified, null);

            // Assert — COSE signature should still be valid
            assertTrue(result, "Should verify successfully when x5chain is an array");
        }
    }

    // ═══════════════════════════════════════════════════
    //  Remaining issuer signature edge cases (outside @Nested)
    // ═══════════════════════════════════════════════════

    @Test
    @DisplayName("Given issuerAuth with corrupted signature, When verified, Then returns false")
    void verifyIssuerSignature_corruptedSignature_returnsFalse() {
            // Arrange — take real issuerAuth and corrupt the last byte of signature
            CBORObject issuerAuth = loadIssuerAuth();

            // Create a copy with a flipped signature byte
            byte[] sig = issuerAuth.get(3).GetByteString();
            byte[] corruptedSig = sig.clone();
            corruptedSig[corruptedSig.length - 1] ^= 0xFF; // flip all bits of last byte

            CBORObject corrupted = CBORObject.NewArray();
            corrupted.Add(issuerAuth.get(0)); // protectedHeaders
            corrupted.Add(issuerAuth.get(1)); // unprotectedHeaders (with real x5chain)
            corrupted.Add(issuerAuth.get(2)); // payload
            corrupted.Add(corruptedSig);       // corrupted signature

            // Act
            boolean result = SignatureVerifier.verifyIssuerSignature(corrupted, null);

            // Assert
            assertFalse(result, "Corrupted COSE signature should fail verification");
    }

    @Test
    @DisplayName("Given issuerAuth with modified payload, When verified, Then signatureValid is false (not throwing)")
    void verifyIssuerSignature_modifiedPayload_signatureCheckReturnsFalse() {
            // Arrange — keep the real (valid DER) signature but change the payload,
            //   so verifyEcdsaSignature returns false rather than throwing.
            CBORObject issuerAuth = loadIssuerAuth();

            byte[] originalPayload = issuerAuth.get(2).GetByteString();
            byte[] modifiedPayload = originalPayload.clone();
            modifiedPayload[0] ^= 0x01; // flip one bit → Sig_structure differs

            CBORObject modified = CBORObject.NewArray();
            modified.Add(issuerAuth.get(0)); // protectedHeaders
            modified.Add(issuerAuth.get(1)); // unprotectedHeaders (with real x5chain)
            modified.Add(modifiedPayload);    // MODIFIED payload — different Sig_structure
            modified.Add(issuerAuth.get(3)); // ORIGINAL signature

            // Act — ECDSA verify computes cleanly but returns false because data differs
            boolean result = SignatureVerifier.verifyIssuerSignature(modified, null);

            // Assert — covers the !signatureValid branch (LOGGER.warning + return false)
            assertFalse(result, "Modified payload should cause COSE_Sign1 signature mismatch");
    }

    // ═══════════════════════════════════════════════════
    //  verifyDeviceSignature()
    // ═══════════════════════════════════════════════════

    @Nested
    @DisplayName("verifyDeviceSignature")
    class VerifyDeviceSignatureTests {

        @Test
        @DisplayName("Given real device signed data and correct transcript, When verified, Then passes")
        void verifyDeviceSignature_realDataCorrectTranscript_returnsTrue() {
            // Arrange
            CBORObject issuerAuth = loadIssuerAuth();
            CBORObject deviceSigned = loadDeviceSigned();
            CBORObject deviceKey = SignatureVerifier.extractDeviceKey(issuerAuth);
            byte[] sessionTranscript = AppleSampleData.loadSessionTranscriptBytes();
            String docType = AppleSampleData.EXPECTED_DOC_TYPE;

            // Act
            boolean result = SignatureVerifier.verifyDeviceSignature(
                    deviceSigned, sessionTranscript, docType, deviceKey);

            // Assert
            assertTrue(result, "Device signature should be valid with real Apple test data");
        }

        @Test
        @DisplayName("Given real device signed data and wrong transcript, When verified, Then fails")
        void verifyDeviceSignature_wrongSessionTranscript_returnsFalse() {
            // Arrange — use a different transcript to cause hash mismatch
            CBORObject issuerAuth = loadIssuerAuth();
            CBORObject deviceSigned = loadDeviceSigned();
            CBORObject deviceKey = SignatureVerifier.extractDeviceKey(issuerAuth);
            byte[] wrongTranscript = new byte[]{0x01, 0x02, 0x03}; // not valid CBOR transcript

            // Act — the CBOR decoding of wrongTranscript may fail, returning false
            boolean result = SignatureVerifier.verifyDeviceSignature(
                    deviceSigned, wrongTranscript, AppleSampleData.EXPECTED_DOC_TYPE, deviceKey);

            // Assert
            assertFalse(result, "Device sig should fail with wrong session transcript");
        }

        @Test
        @DisplayName("Given deviceSigned without deviceAuth, When verified, Then returns false")
        void verifyDeviceSignature_missingDeviceAuth_returnsFalse() {
            // Arrange
            CBORObject deviceSigned = CBORObject.NewMap();
            // no "deviceAuth" key
            byte[] transcript = AppleSampleData.loadSessionTranscriptBytes();
            CBORObject deviceKey = CBORObject.NewMap();

            // Act
            boolean result = SignatureVerifier.verifyDeviceSignature(
                    deviceSigned, transcript, "org.iso.18013.5.1.mDL", deviceKey);

            // Assert
            assertFalse(result, "Should return false when deviceAuth is missing");
        }

        @Test
        @DisplayName("Given deviceSigned without deviceSignature, When verified, Then returns false")
        void verifyDeviceSignature_missingDeviceSignature_returnsFalse() {
            // Arrange — has deviceAuth but no deviceSignature (only deviceMac which we don't support)
            CBORObject deviceAuth = CBORObject.NewMap();
            // no "deviceSignature" — only "deviceMac" if this were MAC-based
            CBORObject deviceSigned = CBORObject.NewMap();
            deviceSigned.set("deviceAuth", deviceAuth);

            byte[] transcript = AppleSampleData.loadSessionTranscriptBytes();
            CBORObject deviceKey = CBORObject.NewMap();

            // Act
            boolean result = SignatureVerifier.verifyDeviceSignature(
                    deviceSigned, transcript, "org.iso.18013.5.1.mDL", deviceKey);

            // Assert
            assertFalse(result, "Should return false when only deviceMac exists (ECDSA not found)");
        }

        @Test
        @DisplayName("Given null deviceSigned, When verified, Then returns false")
        void verifyDeviceSignature_nullDeviceSigned_returnsFalse() {
            // Act & Assert
            assertFalse(SignatureVerifier.verifyDeviceSignature(
                    null, new byte[]{}, "mDL", CBORObject.NewMap()));
        }

        @Test
        @DisplayName("Given deviceSigned with non-null payload and no nameSpaces, When verified, Then verification fails gracefully")
        void verifyDeviceSignature_nonNullPayloadNoNameSpaces_returnsFalse() {
            // Arrange — build a synthetic deviceSigned to cover:
            //   1. non-null payload in COSE_Sign1 (line: payload = deviceSignature.get(2).GetByteString())
            //   2. null deviceNameSpaces (line: deviceAuthentication.Add(CBORObject.NewMap()))
            //   3. failed verification (line: LOGGER.warning("Device signature verification failed"))

            // Build a COSE_Sign1 with non-null payload
            CBORObject deviceSignature = CBORObject.NewArray();
            deviceSignature.Add(new byte[]{(byte) 0xa0});       // protectedHeaders (empty map)
            deviceSignature.Add(CBORObject.NewMap());             // unprotectedHeaders
            deviceSignature.Add(new byte[]{0x01, 0x02});          // NON-NULL payload
            deviceSignature.Add(new byte[64]);                    // fake 64-byte signature (P-256 raw r||s)

            CBORObject deviceAuth = CBORObject.NewMap();
            deviceAuth.set("deviceSignature", deviceSignature);

            CBORObject deviceSigned = CBORObject.NewMap();
            deviceSigned.set("deviceAuth", deviceAuth);
            // intentionally NO "nameSpaces" key → null deviceNameSpaces

            // Use real session transcript and device key for a real verification attempt
            CBORObject issuerAuth = loadIssuerAuth();
            CBORObject deviceKey = SignatureVerifier.extractDeviceKey(issuerAuth);
            byte[] sessionTranscript = AppleSampleData.loadSessionTranscriptBytes();

            // Act — signature is obviously wrong (all zeros), verification returns false
            boolean result = SignatureVerifier.verifyDeviceSignature(
                    deviceSigned, sessionTranscript, AppleSampleData.EXPECTED_DOC_TYPE, deviceKey);

            // Assert
            assertFalse(result,
                    "Device signature verification should fail with fake signature");
        }
    }

    // ═══════════════════════════════════════════════════
    //  extractDeviceKey()
    // ═══════════════════════════════════════════════════

    @Nested
    @DisplayName("extractDeviceKey")
    class ExtractDeviceKeyTests {

        @Test
        @DisplayName("Given real issuerAuth, When extractDeviceKey, Then returns non-null COSE_Key")
        void extractDeviceKey_realIssuerAuth_returnsNonNullCoseKey() {
            // Arrange
            CBORObject issuerAuth = loadIssuerAuth();

            // Act
            CBORObject deviceKey = SignatureVerifier.extractDeviceKey(issuerAuth);

            // Assert — COSE_Key should have kty=2 (EC2), crv=1 (P-256), -2 (x), -3 (y)
            assertNotNull(deviceKey, "Device key should not be null");
            assertNotNull(deviceKey.get(CBORObject.FromObject(-2)), "x coordinate should exist");
            assertNotNull(deviceKey.get(CBORObject.FromObject(-3)), "y coordinate should exist");
        }

        @Test
        @DisplayName("Given issuerAuth without deviceKeyInfo, When extractDeviceKey, Then throws")
        void extractDeviceKey_missingDeviceKeyInfo_throwsIllegalArgumentException() {
            // Arrange — build a COSE_Sign1 where the MSO payload lacks deviceKeyInfo
            CBORObject mso = CBORObject.NewMap();
            mso.set("version", CBORObject.FromObject("1.0"));
            // no "deviceKeyInfo"

            CBORObject issuerAuth = CBORObject.NewArray();
            issuerAuth.Add(new byte[0]);           // protectedHeaders
            issuerAuth.Add(CBORObject.NewMap());   // unprotectedHeaders
            issuerAuth.Add(mso.EncodeToBytes());    // payload (MSO bytes)
            issuerAuth.Add(new byte[0]);           // signature

            // Act & Assert
            assertThrows(IllegalArgumentException.class,
                    () -> SignatureVerifier.extractDeviceKey(issuerAuth));
        }

        @Test
        @DisplayName("Given issuerAuth with deviceKeyInfo but no deviceKey, When extractDeviceKey, Then throws")
        void extractDeviceKey_missingDeviceKey_throwsIllegalArgumentException() {
            // Arrange
            CBORObject deviceKeyInfo = CBORObject.NewMap();
            // no "deviceKey"

            CBORObject mso = CBORObject.NewMap();
            mso.set("deviceKeyInfo", deviceKeyInfo);

            CBORObject issuerAuth = CBORObject.NewArray();
            issuerAuth.Add(new byte[0]);
            issuerAuth.Add(CBORObject.NewMap());
            issuerAuth.Add(mso.EncodeToBytes());
            issuerAuth.Add(new byte[0]);

            // Act & Assert
            assertThrows(IllegalArgumentException.class,
                    () -> SignatureVerifier.extractDeviceKey(issuerAuth));
        }
    }
}
