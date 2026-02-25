package com.apple.wallet.util;

import com.upokecenter.cbor.CBORObject;
import org.bouncycastle.asn1.ASN1InputStream;
import org.bouncycastle.asn1.ASN1Integer;
import org.bouncycastle.asn1.ASN1Sequence;
import org.bouncycastle.jce.ECNamedCurveTable;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.jce.spec.ECNamedCurveParameterSpec;
import org.bouncycastle.jce.spec.ECNamedCurveSpec;
import org.bouncycastle.math.ec.ECPoint;

import java.io.ByteArrayInputStream;
import java.math.BigInteger;
import java.security.*;
import java.security.cert.*;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPublicKeySpec;
import java.util.logging.Logger;

/**
 * Utility class for verifying issuer and device signatures
 * in the Apple Wallet mDL (ISO 18013-5) response.
 *
 * <p>Issuer signature verification checks that the mDL was created by
 * a trusted issuing authority (e.g., Government of Japan for My Number card).
 *
 * <p>Device signature verification checks that the mDL response was
 * presented from the correct iPhone/Apple Watch.
 */
public final class SignatureVerifier {

    private static final Logger LOGGER = Logger.getLogger(SignatureVerifier.class.getName());

    // ── COSE Header Parameters (RFC 9052 Table 2, RFC 9360) ──
    /** COSE header label for X.509 certificate chain (RFC 9360 §2). */
    private static final int COSE_HEADER_X5CHAIN = 33;

    // ── COSE Key Parameters for EC2 curves (RFC 9053 §7.1.1) ──
    /** COSE_Key label for EC x-coordinate. */
    private static final int COSE_KEY_PARAM_X = -2;
    /** COSE_Key label for EC y-coordinate. */
    private static final int COSE_KEY_PARAM_Y = -3;

    // ── COSE_Sign1 Array Indices (RFC 9052 §4.2) ──
    /** Index 0: protected headers (bstr). */
    private static final int COSE_SIGN1_PROTECTED = 0;
    /** Index 1: unprotected headers (map). */
    private static final int COSE_SIGN1_UNPROTECTED = 1;
    /** Index 2: payload (bstr or nil). */
    private static final int COSE_SIGN1_PAYLOAD = 2;
    /** Index 3: signature (bstr). */
    private static final int COSE_SIGN1_SIGNATURE = 3;

    /** COSE Sig_structure context string for Sign1 (RFC 9052 §4.4). */
    private static final String SIG_STRUCTURE_CONTEXT = "Signature1";

    /** CBOR tag 24 — "encoded CBOR data item" (RFC 8949 §3.4.5.1). */
    private static final int CBOR_TAG_ENCODED = 24;

    static {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
    }

    private SignatureVerifier() {
        // Utility class — no instances allowed
    }

    /**
     * Verifies the issuer signature (COSE_Sign1) from the mDL response.
     *
     * <p>Steps (ISO 18013-5 section 9.1.2):
     * <ol>
     *   <li>Extract the COSE_Sign1 structure from issuerAuth</li>
     *   <li>Get the signing certificate from the unprotected header (x5chain)</li>
     *   <li>Verify the COSE_Sign1 signature using the certificate's public key</li>
     *   <li>Verify the certificate chain against the trusted IACA root</li>
     * </ol>
     *
     * @param issuerAuth      the issuerAuth COSE_Sign1 CBOR object
     * @param iacaCertificate the trusted IACA root certificate (DER bytes)
     * @return true if the issuer signature is valid
     */
    public static boolean verifyIssuerSignature(CBORObject issuerAuth, byte[] iacaCertificate) {
        try {
            LOGGER.fine("Verifying issuer signature");

            // ── 1. Decompose COSE_Sign1 [protectedHeaders, unprotected, payload, signature] ──
            byte[] protectedHeaderBytes = issuerAuth.get(COSE_SIGN1_PROTECTED).GetByteString();
            CBORObject unprotectedHeaders = issuerAuth.get(COSE_SIGN1_UNPROTECTED);
            byte[] payload = issuerAuth.get(COSE_SIGN1_PAYLOAD).GetByteString();
            byte[] signature = issuerAuth.get(COSE_SIGN1_SIGNATURE).GetByteString();

            // ── 2. Extract signing certificate from x5chain (COSE header 33, RFC 9360 §2) ──
            X509Certificate signingCert = extractSigningCertificate(unprotectedHeaders);
            if (signingCert == null) {
                LOGGER.warning("No x5chain found in issuer auth unprotected headers");
                return false;
            }

            // ── 3. Build Sig_structure and verify ECDSA ──
            byte[] dataToVerify = buildCoseSigStructure(protectedHeaderBytes, payload);
            ECPublicKey publicKey = (ECPublicKey) signingCert.getPublicKey();
            boolean signatureValid = verifyEcdsaSignature(dataToVerify, signature, publicKey);

            if (!signatureValid) {
                LOGGER.warning("Issuer COSE_Sign1 signature verification failed");
                return false;
            }

            // ── 4. Verify certificate chain against IACA root (if provided) ──
            if (iacaCertificate != null && iacaCertificate.length > 0) {
                verifyCertificateChain(signingCert, iacaCertificate);
            }

            LOGGER.fine("Issuer signature verified successfully");
            return true;

        } catch (Exception e) {
            LOGGER.warning("Issuer signature verification error: " + e.getMessage());
            return false;
        }
    }

    /**
     * Verifies the device signature from the mDL response.
     *
     * <p>Steps (ISO 18013-5 section 9.1.3):
     * <ol>
     *   <li>Build the DeviceAuthentication structure</li>
     *   <li>Extract the device signature from deviceSigned</li>
     *   <li>Get the device public key from the MSO</li>
     *   <li>Verify the ECDSA signature</li>
     * </ol>
     *
     * @param deviceSigned       the deviceSigned CBOR structure
     * @param sessionTranscript  the CBOR-encoded session transcript bytes
     * @param docType            the document type string
     * @param deviceKeyBytes     the device public key from the MSO (COSE_Key CBOR bytes)
     * @return true if the device signature is valid
     */
    public static boolean verifyDeviceSignature(CBORObject deviceSigned, byte[] sessionTranscript,
                                                 String docType, CBORObject deviceKeyBytes) {
        try {
            LOGGER.fine("Verifying device signature");

            // ── 1. Extract device COSE_Sign1 from deviceAuth ──
            CBORObject deviceAuth = deviceSigned.get("deviceAuth");
            if (deviceAuth == null) {
                LOGGER.warning("Missing deviceAuth in deviceSigned");
                return false;
            }

            CBORObject deviceSignature = deviceAuth.get("deviceSignature");
            if (deviceSignature == null) {
                LOGGER.warning("No deviceSignature found (only ECDSA is supported)");
                return false;
            }

            // ── 2. Decompose COSE_Sign1 ──
            byte[] protectedHeaderBytes = deviceSignature.get(COSE_SIGN1_PROTECTED).GetByteString();
            byte[] signature = deviceSignature.get(COSE_SIGN1_SIGNATURE).GetByteString();

            // ── 3. Build DeviceAuthentication payload ──
            // DeviceAuthentication = ["DeviceAuthentication", SessionTranscript, docType, DeviceNameSpacesBytes]
            CBORObject deviceAuthentication = CBORObject.NewArray();
            deviceAuthentication.Add("DeviceAuthentication");
            deviceAuthentication.Add(CBORObject.DecodeFromBytes(sessionTranscript));
            deviceAuthentication.Add(docType);

            CBORObject deviceNameSpaces = deviceSigned.get("nameSpaces");
            deviceAuthentication.Add(deviceNameSpaces != null ? deviceNameSpaces : CBORObject.NewMap());

            // Encode as tagged CBOR bytes (tag 24 = "encoded CBOR")
            byte[] deviceAuthBytes = CBORObject.FromObjectAndTag(
                    deviceAuthentication.EncodeToBytes(), CBOR_TAG_ENCODED).EncodeToBytes();

            // ── 4. Build Sig_structure and verify ECDSA ──
            byte[] dataToVerify = buildCoseSigStructure(protectedHeaderBytes, deviceAuthBytes);
            ECPublicKey devicePublicKey = coseKeyToEcPublicKey(deviceKeyBytes);

            boolean valid = verifyEcdsaSignature(dataToVerify, signature, devicePublicKey);
            if (valid) {
                LOGGER.fine("Device signature verified successfully");
            } else {
                LOGGER.warning("Device signature verification failed");
            }
            return valid;

        } catch (Exception e) {
            LOGGER.warning("Device signature verification error: " + e.getMessage());
            return false;
        }
    }

    // ═══════════════════════════════════════════════════
    //  Shared COSE helpers
    // ═══════════════════════════════════════════════════

    /**
     * Builds the COSE Sig_structure for COSE_Sign1 verification (RFC 9052 §4.4).
     *
     * <pre>
     * Sig_structure = ["Signature1", protectedHeaders, externalAad, payload]
     * </pre>
     *
     * <p>The external AAD is always empty for Apple Wallet.
     *
     * @param protectedHeaderBytes the protected headers (bstr)
     * @param payload              the payload bytes to include in the structure
     * @return the encoded Sig_structure bytes
     */
    private static byte[] buildCoseSigStructure(byte[] protectedHeaderBytes, byte[] payload) {
        CBORObject sigStructure = CBORObject.NewArray();
        sigStructure.Add(SIG_STRUCTURE_CONTEXT);
        sigStructure.Add(protectedHeaderBytes);
        sigStructure.Add(new byte[0]);  // external_aad (empty for Apple Wallet)
        sigStructure.Add(payload);
        return sigStructure.EncodeToBytes();
    }

    /**
     * Extracts the X.509 signing certificate from the unprotected headers (x5chain).
     *
     * <p>The x5chain (header label 33, RFC 9360 §2) can be a single bstr or
     * an array of certs; the first cert is always the signer.
     *
     * @param unprotectedHeaders the COSE unprotected headers map
     * @return the signing certificate, or null if x5chain is missing
     * @throws Exception if the certificate bytes cannot be parsed
     */
    private static X509Certificate extractSigningCertificate(CBORObject unprotectedHeaders) throws Exception {
        CBORObject x5chain = unprotectedHeaders.get(CBORObject.FromObject(COSE_HEADER_X5CHAIN));
        if (x5chain == null) {
            return null;
        }

        // x5chain can be a single cert (bstr) or array of certs
        byte[] signingCertBytes;
        if (x5chain.getType() == com.upokecenter.cbor.CBORType.ByteString) {
            signingCertBytes = x5chain.GetByteString();
        } else {
            signingCertBytes = x5chain.get(0).GetByteString();
        }

        CertificateFactory certFactory = CertificateFactory.getInstance("X.509");
        return (X509Certificate) certFactory.generateCertificate(
                new ByteArrayInputStream(signingCertBytes));
    }

    /**
     * Verifies that the signing certificate was issued by the IACA root certificate.
     *
     * @param signingCert    the signing certificate from the COSE_Sign1
     * @param iacaCertBytes  the DER-encoded IACA root certificate bytes
     * @throws Exception if the certificate chain validation fails
     */
    private static void verifyCertificateChain(X509Certificate signingCert, byte[] iacaCertBytes) throws Exception {
        CertificateFactory certFactory = CertificateFactory.getInstance("X.509");
        X509Certificate rootCert = (X509Certificate) certFactory.generateCertificate(
                new ByteArrayInputStream(iacaCertBytes));

        LOGGER.fine("Verifying certificate chain against IACA root");
        signingCert.verify(rootCert.getPublicKey());
    }

    // ═══════════════════════════════════════════════════
    //  ECDSA signature helpers
    // ═══════════════════════════════════════════════════

    /**
     * Verifies an ECDSA signature.
     *
     * <p>COSE signatures use raw (r||s) format, but Java's Signature API expects DER format.
     * This method handles the conversion.
     *
     * @param data      the data that was signed
     * @param signature the COSE signature (raw r||s format)
     * @param publicKey the EC public key
     * @return true if the signature is valid
     */
    private static boolean verifyEcdsaSignature(byte[] data, byte[] signature,
                                                 ECPublicKey publicKey) throws Exception {
        // Convert COSE raw (r||s) signature to DER format
        byte[] derSignature = rawToDerSignature(signature);

        // Hash the data with SHA-256 and verify with ECDSA
        Signature verifier = Signature.getInstance("SHA256withECDSA", "BC");
        verifier.initVerify(publicKey);
        verifier.update(data);
        return verifier.verify(derSignature);
    }

    /**
     * Converts a raw (r || s) ECDSA signature to DER format.
     *
     * @param rawSignature the raw signature (r and s concatenated)
     * @return DER-encoded signature
     */
    private static byte[] rawToDerSignature(byte[] rawSignature) throws Exception {
        int halfLen = rawSignature.length / 2;
        BigInteger r = new BigInteger(1, java.util.Arrays.copyOfRange(rawSignature, 0, halfLen));
        BigInteger s = new BigInteger(1, java.util.Arrays.copyOfRange(rawSignature, halfLen, rawSignature.length));

        // Build DER SEQUENCE { INTEGER r, INTEGER s }
        org.bouncycastle.asn1.ASN1EncodableVector v = new org.bouncycastle.asn1.ASN1EncodableVector();
        v.add(new ASN1Integer(r));
        v.add(new ASN1Integer(s));
        return new org.bouncycastle.asn1.DERSequence(v).getEncoded();
    }

    // ═══════════════════════════════════════════════════
    //  COSE Key conversion
    // ═══════════════════════════════════════════════════

    /**
     * Converts a COSE_Key (CBOR map) to a Java ECPublicKey.
     *
     * <p>COSE_Key for EC2 (P-256):
     * <ul>
     *   <li>1 (kty) = 2 (EC2)</li>
     *   <li>-1 (crv) = 1 (P-256)</li>
     *   <li>-2 (x) = bstr (x coordinate)</li>
     *   <li>-3 (y) = bstr (y coordinate)</li>
     * </ul>
     *
     * @param coseKey the COSE_Key CBOR object
     * @return the ECPublicKey
     */
    private static ECPublicKey coseKeyToEcPublicKey(CBORObject coseKey) throws Exception {
        // Extract x and y coordinates from the COSE_Key (RFC 9053 §7.1.1)
        byte[] x = coseKey.get(CBORObject.FromObject(COSE_KEY_PARAM_X)).GetByteString();
        byte[] y = coseKey.get(CBORObject.FromObject(COSE_KEY_PARAM_Y)).GetByteString();

        // Build the EC public key
        ECNamedCurveParameterSpec bcSpec = ECNamedCurveTable.getParameterSpec("P-256");
        ECPoint point = bcSpec.getCurve().createPoint(
                new BigInteger(1, x), new BigInteger(1, y));

        ECNamedCurveSpec curveSpec = new ECNamedCurveSpec(
                "P-256", bcSpec.getCurve(), bcSpec.getG(), bcSpec.getN());

        java.security.spec.ECPoint javaPoint = new java.security.spec.ECPoint(
                new BigInteger(1, x), new BigInteger(1, y));

        ECPublicKeySpec pubKeySpec = new ECPublicKeySpec(javaPoint, curveSpec);
        KeyFactory keyFactory = KeyFactory.getInstance("EC", "BC");
        return (ECPublicKey) keyFactory.generatePublic(pubKeySpec);
    }

    // ═══════════════════════════════════════════════════
    //  MSO / Device Key extraction
    // ═══════════════════════════════════════════════════

    /**
     * Extracts the device public key (COSE_Key) from the Mobile Security Object (MSO).
     *
     * <p>The MSO is the payload of the issuerAuth COSE_Sign1.
     * Per ISO 18013-5 §9.1.2.4, the payload is encoded as
     * {@code MobileSecurityObjectBytes = #6.24(bstr .cbor MobileSecurityObject)},
     * so we must unwrap CBOR tag 24 before accessing map keys.
     *
     * @param issuerAuth the issuerAuth COSE_Sign1 CBOR
     * @return the device COSE_Key CBOR object
     */
    public static CBORObject extractDeviceKey(CBORObject issuerAuth) {
        // The payload is at index 2 of the COSE_Sign1
        byte[] msoBytes = issuerAuth.get(COSE_SIGN1_PAYLOAD).GetByteString();
        CBORObject mso = CBORObject.DecodeFromBytes(msoBytes);

        // Unwrap CBOR tag 24 (encoded CBOR data item) per ISO 18013-5
        if (mso.isTagged() && mso.getMostInnerTag().ToInt32Checked() == CBOR_TAG_ENCODED) {
            mso = CBORObject.DecodeFromBytes(mso.GetByteString());
        }

        CBORObject deviceKeyInfo = mso.get("deviceKeyInfo");
        if (deviceKeyInfo == null) {
            throw new IllegalArgumentException("Missing deviceKeyInfo in MSO");
        }

        CBORObject deviceKey = deviceKeyInfo.get("deviceKey");
        if (deviceKey == null) {
            throw new IllegalArgumentException("Missing deviceKey in deviceKeyInfo");
        }

        return deviceKey;
    }
}
