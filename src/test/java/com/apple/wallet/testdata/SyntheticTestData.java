package com.apple.wallet.testdata;

import com.apple.wallet.util.CborUtils;
import com.apple.wallet.util.HexUtils;
import com.upokecenter.cbor.CBORObject;

import java.security.*;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;

/**
 * Synthetic test data builder for edge cases NOT covered by Apple's sample data.
 *
 * <p>Apple only provides one mDL (Mobile Driving License) sample with standard COSE
 * integer keys. These builders generate structurally valid CBOR for scenarios like:
 * <ul>
 *   <li>x5chain with string key "33" (CBORDecoder roundtrip — Bug 1)</li>
 *   <li>x5chain in protected headers (fallback extraction)</li>
 *   <li>Single DS certificate without IACA root (Bug 2)</li>
 *   <li>Empty DeviceNameSpaces (Bug 3a edge case)</li>
 *   <li>COSE_Key with string keys instead of integer keys (roundtrip)</li>
 *   <li>docType = org.iso.23220.1.jp.mnc (Japan My Number Card)</li>
 * </ul>
 *
 * <p><b>Note:</b> Since we don't have the private keys matching the Apple sample
 * certificates, these synthetic structures cannot have valid cryptographic signatures.
 * They are designed to test structural parsing and branch coverage, not real crypto.
 * For full end-to-end crypto tests, use {@link AppleSampleData}.
 */
public final class SyntheticTestData {

    private SyntheticTestData() {
        // Constants class — no instances
    }

    // ═══════════════════════════════════════════════════════════
    //  Constants
    // ═══════════════════════════════════════════════════════════

    /** Japan My Number Card document type (ISO 23220-1). */
    public static final String DOC_TYPE_MY_NUMBER_CARD = "org.iso.23220.1.jp.mnc";

    /** Standard mDL document type. */
    public static final String DOC_TYPE_MDL = "org.iso.18013.5.1.mDL";

    /** COSE header label for x5chain (integer 33 — the standard). */
    private static final int X5CHAIN_INT_KEY = 33;

    /** COSE header label for x5chain as string "33" (after CBORDecoder roundtrip). */
    private static final String X5CHAIN_STRING_KEY = "33";

    // ═══════════════════════════════════════════════════════════
    //  Ephemeral Key Pair (for synthetic data that needs signing)
    // ═══════════════════════════════════════════════════════════

    /**
     * Holds an ephemeral EC P-256 key pair for building synthetic signed data.
     */
    public static final class EphemeralKeyPair {
        private final ECPublicKey publicKey;
        private final ECPrivateKey privateKey;

        private EphemeralKeyPair(ECPublicKey publicKey, ECPrivateKey privateKey) {
            this.publicKey = publicKey;
            this.privateKey = privateKey;
        }

        public ECPublicKey getPublicKey() { return publicKey; }
        public ECPrivateKey getPrivateKey() { return privateKey; }
    }

    /**
     * Generates a fresh P-256 key pair for signing synthetic test data.
     *
     * @return an ephemeral key pair
     */
    public static EphemeralKeyPair generateKeyPair() {
        try {
            KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC");
            kpg.initialize(new ECGenParameterSpec("secp256r1"), new SecureRandom());
            KeyPair kp = kpg.generateKeyPair();
            return new EphemeralKeyPair(
                    (ECPublicKey) kp.getPublic(),
                    (ECPrivateKey) kp.getPrivate());
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate EC P-256 key pair", e);
        }
    }

    // ═══════════════════════════════════════════════════════════
    //  Bug 1: x5chain key type scenarios
    // ═══════════════════════════════════════════════════════════

    /**
     * Builds a COSE_Sign1-like issuerAuth where x5chain uses a <b>string key "33"</b>
     * instead of the standard integer key 33.
     *
     * <p>This simulates the CBORDecoder → CBOREncoder roundtrip that corrupts
     * integer keys to text string keys, which caused Bug 1.
     *
     * @return a COSE_Sign1 CBOR array with x5chain under string key "33"
     */
    public static CBORObject buildIssuerAuthWithStringX5chainKey() {
        CBORObject realIssuerAuth = loadRealIssuerAuth();

        // Extract the real leaf certificate bytes
        byte[] certBytes = extractFirstCertBytes(realIssuerAuth);

        // Build unprotected headers with STRING key "33" instead of integer 33
        CBORObject unprotectedHeaders = CBORObject.NewMap();
        unprotectedHeaders.set(CBORObject.FromObject(X5CHAIN_STRING_KEY),
                CBORObject.FromObject(certBytes));

        // Rebuild COSE_Sign1 with modified unprotected headers
        return buildCoseSign1(
                realIssuerAuth.get(0).GetByteString(), // protectedHeaders
                unprotectedHeaders,
                realIssuerAuth.get(2).GetByteString(), // payload (MSO)
                realIssuerAuth.get(3).GetByteString()  // signature
        );
    }

    /**
     * Builds a COSE_Sign1-like issuerAuth where x5chain uses the standard
     * <b>integer key 33</b> (for comparison/baseline testing).
     *
     * @return a COSE_Sign1 CBOR array with x5chain under integer key 33
     */
    public static CBORObject buildIssuerAuthWithIntegerX5chainKey() {
        CBORObject realIssuerAuth = loadRealIssuerAuth();
        byte[] certBytes = extractFirstCertBytes(realIssuerAuth);

        CBORObject unprotectedHeaders = CBORObject.NewMap();
        unprotectedHeaders.set(CBORObject.FromObject(X5CHAIN_INT_KEY),
                CBORObject.FromObject(certBytes));

        return buildCoseSign1(
                realIssuerAuth.get(0).GetByteString(),
                unprotectedHeaders,
                realIssuerAuth.get(2).GetByteString(),
                realIssuerAuth.get(3).GetByteString()
        );
    }

    /**
     * Builds an issuerAuth where x5chain is an <b>array of ByteStrings</b>
     * (multiple certs in chain — standard RFC 9360 format).
     *
     * @return a COSE_Sign1 with x5chain as array [cert1, cert2]
     */
    public static CBORObject buildIssuerAuthWithX5chainAsArray() {
        CBORObject realIssuerAuth = loadRealIssuerAuth();
        byte[] certBytes = extractFirstCertBytes(realIssuerAuth);

        // Create array with same cert twice (simulates DS + Root)
        CBORObject certArray = CBORObject.NewArray();
        certArray.Add(certBytes);
        certArray.Add(certBytes); // duplicate as "root" for structural test

        CBORObject unprotectedHeaders = CBORObject.NewMap();
        unprotectedHeaders.set(CBORObject.FromObject(X5CHAIN_INT_KEY), certArray);

        return buildCoseSign1(
                realIssuerAuth.get(0).GetByteString(),
                unprotectedHeaders,
                realIssuerAuth.get(2).GetByteString(),
                realIssuerAuth.get(3).GetByteString()
        );
    }

    /**
     * Builds an issuerAuth where x5chain is in the <b>protected headers</b>
     * instead of unprotected headers (fallback scenario).
     *
     * @return a COSE_Sign1 where protected headers contain x5chain, unprotected is empty
     */
    public static CBORObject buildIssuerAuthWithX5chainInProtected() {
        CBORObject realIssuerAuth = loadRealIssuerAuth();
        byte[] certBytes = extractFirstCertBytes(realIssuerAuth);

        // Build protected headers MAP with x5chain
        CBORObject protectedMap = CBORObject.NewMap();
        protectedMap.set(CBORObject.FromObject(1), CBORObject.FromObject(-7)); // alg = ES256
        protectedMap.set(CBORObject.FromObject(X5CHAIN_INT_KEY),
                CBORObject.FromObject(certBytes));

        // Encode protected map to bytes (as per COSE spec)
        byte[] protectedBytes = protectedMap.EncodeToBytes();

        // Empty unprotected headers (no x5chain here)
        CBORObject emptyUnprotected = CBORObject.NewMap();

        return buildCoseSign1(
                protectedBytes,
                emptyUnprotected,
                realIssuerAuth.get(2).GetByteString(),
                realIssuerAuth.get(3).GetByteString()
        );
    }

    /**
     * Builds an issuerAuth with <b>no x5chain in any headers</b>.
     *
     * @return a COSE_Sign1 where neither protected nor unprotected contains x5chain
     */
    public static CBORObject buildIssuerAuthWithNoX5chain() {
        CBORObject realIssuerAuth = loadRealIssuerAuth();

        CBORObject emptyUnprotected = CBORObject.NewMap();

        return buildCoseSign1(
                realIssuerAuth.get(0).GetByteString(),
                emptyUnprotected,
                realIssuerAuth.get(2).GetByteString(),
                realIssuerAuth.get(3).GetByteString()
        );
    }

    // ═══════════════════════════════════════════════════════════
    //  Bug 2: Single DS certificate (no IACA root)
    // ═══════════════════════════════════════════════════════════

    /**
     * Builds an issuerAuth with a <b>single DS certificate</b> (not an array).
     *
     * <p>This is the common scenario for Japan My Number Card where only the
     * Document Signer cert is in x5chain. The IACA root is a trust anchor
     * obtained out-of-band (from デジタル庁 / Digital Agency).
     *
     * @return a COSE_Sign1 with a single DS cert as ByteString (not array)
     */
    public static CBORObject buildIssuerAuthWithSingleDsCert() {
        CBORObject realIssuerAuth = loadRealIssuerAuth();
        byte[] certBytes = extractFirstCertBytes(realIssuerAuth);

        // Single cert as ByteString (NOT wrapped in array)
        CBORObject unprotected = CBORObject.NewMap();
        unprotected.set(CBORObject.FromObject(X5CHAIN_INT_KEY),
                CBORObject.FromObject(certBytes));

        return buildCoseSign1(
                realIssuerAuth.get(0).GetByteString(),
                unprotected,
                realIssuerAuth.get(2).GetByteString(),
                realIssuerAuth.get(3).GetByteString()
        );
    }

    // ═══════════════════════════════════════════════════════════
    //  Bug 3: DeviceAuthentication encoding scenarios
    // ═══════════════════════════════════════════════════════════

    /**
     * Builds a deviceSigned structure with <b>empty DeviceNameSpaces</b>
     * (CBOR empty map 0xA0).
     *
     * <p>When DeviceNameSpaces is empty, the Tag(24) wrapping should
     * still be applied: Tag(24, encode({})).
     *
     * @param docType the document type (e.g., mDL or My Number Card)
     * @return a deviceSigned CBOR map with empty nameSpaces
     */
    public static CBORObject buildDeviceSignedWithEmptyNameSpaces(String docType) {
        CBORObject deviceSignature = buildFakeCoseSign1();

        CBORObject deviceAuth = CBORObject.NewMap();
        deviceAuth.set("deviceAuth", createDeviceAuthMap(deviceSignature));

        // Empty nameSpaces
        CBORObject deviceSigned = CBORObject.NewMap();
        deviceSigned.set("deviceAuth", createDeviceAuthMap(deviceSignature));
        // intentionally no "nameSpaces" key → null → should default to empty map

        return deviceSigned;
    }

    /**
     * Builds a deviceSigned structure with <b>non-empty DeviceNameSpaces</b>
     * matching the My Number Card format.
     *
     * @return a deviceSigned CBOR map with a sample namespace
     */
    public static CBORObject buildDeviceSignedWithNameSpaces() {
        CBORObject deviceSignature = buildFakeCoseSign1();

        CBORObject nameSpaces = CBORObject.NewMap();
        CBORObject innerMap = CBORObject.NewMap();
        innerMap.set("test_element", CBORObject.FromObject("test_value"));
        nameSpaces.set("org.iso.23220.1.jp.mnc", innerMap);

        CBORObject deviceSigned = CBORObject.NewMap();
        deviceSigned.set("deviceAuth", createDeviceAuthMap(deviceSignature));
        deviceSigned.set("nameSpaces", nameSpaces);

        return deviceSigned;
    }

    /**
     * Builds a deviceSigned structure with <b>all-zeros signature</b>
     * (simulator-style, no real signing).
     *
     * @return a deviceSigned CBOR map where signature is 64 zero bytes
     */
    public static CBORObject buildDeviceSignedWithZeroSignature() {
        CBORObject deviceSignature = CBORObject.NewArray();
        deviceSignature.Add(new byte[]{(byte) 0xa1, 0x01, 0x26}); // {1: -7} ES256
        deviceSignature.Add(CBORObject.NewMap());
        deviceSignature.Add(CBORObject.Null);
        deviceSignature.Add(new byte[64]); // all-zeros = simulator

        CBORObject deviceSigned = CBORObject.NewMap();
        deviceSigned.set("deviceAuth", createDeviceAuthMap(deviceSignature));

        return deviceSigned;
    }

    // ═══════════════════════════════════════════════════════════
    //  COSE_Key with string keys (CBORDecoder roundtrip)
    // ═══════════════════════════════════════════════════════════

    /**
     * Builds a COSE_Key with <b>integer keys</b> (standard RFC 9053).
     *
     * <pre>
     * { 1: 2, -1: 1, -2: x_bytes, -3: y_bytes }
     * </pre>
     *
     * @param xCoord EC P-256 x coordinate (32 bytes)
     * @param yCoord EC P-256 y coordinate (32 bytes)
     * @return COSE_Key CBOR object
     */
    public static CBORObject buildCoseKeyWithIntegerKeys(byte[] xCoord, byte[] yCoord) {
        CBORObject coseKey = CBORObject.NewMap();
        coseKey.set(CBORObject.FromObject(1), CBORObject.FromObject(2));   // kty = EC2
        coseKey.set(CBORObject.FromObject(-1), CBORObject.FromObject(1));  // crv = P-256
        coseKey.set(CBORObject.FromObject(-2), CBORObject.FromObject(xCoord)); // x
        coseKey.set(CBORObject.FromObject(-3), CBORObject.FromObject(yCoord)); // y
        return coseKey;
    }

    /**
     * Builds a COSE_Key with <b>string keys</b> (after CBORDecoder roundtrip).
     *
     * <pre>
     * { "1": 2, "-1": 1, "-2": x_bytes, "-3": y_bytes }
     * </pre>
     *
     * <p>This is what happens when CBORDecoder converts all integer keys to
     * Java String, then CBOREncoder writes them back as text strings.
     *
     * @param xCoord EC P-256 x coordinate (32 bytes)
     * @param yCoord EC P-256 y coordinate (32 bytes)
     * @return COSE_Key CBOR object with string keys
     */
    public static CBORObject buildCoseKeyWithStringKeys(byte[] xCoord, byte[] yCoord) {
        CBORObject coseKey = CBORObject.NewMap();
        coseKey.set(CBORObject.FromObject("1"), CBORObject.FromObject(2));   // kty = EC2
        coseKey.set(CBORObject.FromObject("-1"), CBORObject.FromObject(1));  // crv = P-256
        coseKey.set(CBORObject.FromObject("-2"), CBORObject.FromObject(xCoord)); // x
        coseKey.set(CBORObject.FromObject("-3"), CBORObject.FromObject(yCoord)); // y
        return coseKey;
    }

    // ═══════════════════════════════════════════════════════════
    //  My Number Card specific test data
    // ═══════════════════════════════════════════════════════════

    /**
     * Session transcript parameters for a simulated My Number Card verification.
     *
     * <p>Uses different nonce/merchant/team values from the Apple mDL sample
     * to emphasize that these are different document flows.
     */
    public static final String MY_NUMBER_NONCE_HEX =
            "aabbccdd11223344556677889900aabbccddeeff00112233445566778899aabb"
          + "ccddeeff00112233445566778899aabbccddeeff00112233445566778899aabb";

    public static final String MY_NUMBER_MERCHANT_ID = "MyNumber_Test_Merchant_ID";
    public static final String MY_NUMBER_TEAM_ID = "MyNumber_Test_Team_ID";

    public static final String MY_NUMBER_PK_R_HASH_HEX =
            "deadbeefdeadbeefdeadbeefdeadbeefdeadbeefdeadbeefdeadbeefdeadbeef";

    // ═══════════════════════════════════════════════════════════
    //  Internal helpers
    // ═══════════════════════════════════════════════════════════

    /** Loads real issuerAuth from Apple sample data. */
    private static CBORObject loadRealIssuerAuth() {
        byte[] plaintext = AppleSampleData.loadPlaintextTopicsBytes();
        CBORObject deviceResponse = CborUtils.parseDeviceResponse(plaintext);
        CBORObject document = CborUtils.getFirstDocument(deviceResponse);
        return CborUtils.getIssuerAuth(document);
    }

    /** Extracts the first (leaf) certificate bytes from issuerAuth x5chain. */
    private static byte[] extractFirstCertBytes(CBORObject issuerAuth) {
        CBORObject unprotected = issuerAuth.get(1);
        CBORObject x5chain = unprotected.get(CBORObject.FromObject(X5CHAIN_INT_KEY));

        if (x5chain == null) {
            // Try string key (in case Apple data was roundtripped)
            x5chain = unprotected.get(CBORObject.FromObject(X5CHAIN_STRING_KEY));
        }

        if (x5chain.getType() == com.upokecenter.cbor.CBORType.ByteString) {
            return x5chain.GetByteString();
        }
        return x5chain.get(0).GetByteString();
    }

    /** Builds a COSE_Sign1 array from components. */
    private static CBORObject buildCoseSign1(byte[] protectedHeaders,
                                              CBORObject unprotectedHeaders,
                                              byte[] payload,
                                              byte[] signature) {
        CBORObject coseSign1 = CBORObject.NewArray();
        coseSign1.Add(protectedHeaders);
        coseSign1.Add(unprotectedHeaders);
        coseSign1.Add(payload);
        coseSign1.Add(signature);
        return coseSign1;
    }

    /** Creates a fake COSE_Sign1 with empty headers and 64-byte all-0xFF signature. */
    private static CBORObject buildFakeCoseSign1() {
        byte[] fakeSignature = new byte[64];
        java.util.Arrays.fill(fakeSignature, (byte) 0xFF);

        CBORObject coseSign1 = CBORObject.NewArray();
        coseSign1.Add(new byte[]{(byte) 0xa1, 0x01, 0x26}); // {1: -7} ES256
        coseSign1.Add(CBORObject.NewMap());
        coseSign1.Add(CBORObject.Null); // detached payload (standard for device sig)
        coseSign1.Add(fakeSignature);
        return coseSign1;
    }

    /** Wraps a deviceSignature COSE_Sign1 in a deviceAuth map. */
    private static CBORObject createDeviceAuthMap(CBORObject deviceSignature) {
        CBORObject deviceAuth = CBORObject.NewMap();
        deviceAuth.set("deviceSignature", deviceSignature);
        return deviceAuth;
    }
}
