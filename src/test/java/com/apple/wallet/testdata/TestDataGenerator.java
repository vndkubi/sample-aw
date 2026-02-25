package com.apple.wallet.testdata;

import com.apple.wallet.util.HexUtils;
import com.upokecenter.cbor.CBORObject;
import org.bouncycastle.asn1.ASN1Integer;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.BasicConstraints;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.X509v3CertificateBuilder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.crypto.AsymmetricCipherKeyPair;
import org.bouncycastle.crypto.hpke.HPKE;
import org.bouncycastle.crypto.hpke.HPKEContext;
import org.bouncycastle.crypto.hpke.HPKEContextWithEncapsulation;
import org.bouncycastle.crypto.params.ECPrivateKeyParameters;
import org.bouncycastle.crypto.params.ECPublicKeyParameters;
import org.bouncycastle.jce.ECNamedCurveTable;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.jce.spec.ECNamedCurveParameterSpec;
import org.bouncycastle.math.ec.ECCurve;
import org.bouncycastle.math.ec.ECPoint;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;

import java.math.BigInteger;
import java.security.*;
import java.security.cert.X509Certificate;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.logging.Logger;

/**
 * Generates complete, cryptographically valid test data for the Apple Wallet
 * identity verification pipeline.
 *
 * <p>This generator creates a full end-to-end data set with real keys and
 * signatures that pass through:
 * <ol>
 *   <li>{@link com.apple.wallet.util.CborUtils#parseHpkeEnvelope} — HPKE envelope parsing</li>
 *   <li>{@link com.apple.wallet.util.SessionTranscriptBuilder#build} — session transcript</li>
 *   <li>{@link com.apple.wallet.util.HpkeUtils#decrypt} — HPKE decryption</li>
 *   <li>{@link com.apple.wallet.util.SignatureVerifier#verifyIssuerSignature} — COSE_Sign1 issuer</li>
 *   <li>{@link com.apple.wallet.util.SignatureVerifier#verifyDeviceSignature} — COSE_Sign1 device</li>
 *   <li>{@link com.apple.wallet.util.CborUtils#extractElements} — element extraction</li>
 * </ol>
 *
 * <p>Usage example:
 * <pre>{@code
 * TestDataGenerator gen = new TestDataGenerator.Builder()
 *     .docType("org.iso.18013.5.1.mDL")
 *     .element("org.iso.18013.5.1", "family_name", "Tanaka")
 *     .element("org.iso.18013.5.1", "given_name", "Taro")
 *     .element("org.iso.18013.5.1", "birth_date", "1990-01-15")
 *     .nonce(randomNonce)
 *     .merchantId("Test_Merchant_ID")
 *     .teamId("Test_Team_ID")
 *     .build();
 *
 * GeneratedTestData data = gen.generate();
 * // data.getHpkeEnvelopeHex()  — feed to IdentityVerificationLogic
 * // data.getServerPrivateKey() — PKCS#8 for HPKE decryption
 * // data.getIacaCertificate()  — DER for issuer chain verification
 * }</pre>
 *
 * @see AppleSampleData  for Apple's fixed test vectors
 * @see SyntheticTestData for structural edge-case builders
 */
public final class TestDataGenerator {

    private static final Logger LOGGER = Logger.getLogger(TestDataGenerator.class.getName());

    // ── COSE constants ──
    private static final int COSE_HEADER_ALG = 1;
    private static final int COSE_ALG_ES256 = -7;
    private static final int COSE_HEADER_X5CHAIN = 33;
    private static final int CBOR_TAG_ENCODED = 24;

    // ── HPKE parameters (Apple-HPKE-v1) ──
    private static final String HPKE_ALGORITHM = "APPLE-HPKE-v1";

    // ── Builder parameters ──
    private final String docType;
    private final Map<String, List<ElementEntry>> nameSpaceElements;
    private final byte[] nonce;
    private final String merchantId;
    private final String teamId;

    static {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
    }

    private TestDataGenerator(Builder builder) {
        this.docType = builder.docType;
        this.nameSpaceElements = builder.nameSpaceElements;
        this.nonce = builder.nonce;
        this.merchantId = builder.merchantId;
        this.teamId = builder.teamId;
    }

    // ═══════════════════════════════════════════════════════════
    //  Generated output container
    // ═══════════════════════════════════════════════════════════

    /**
     * Holds all generated test artifacts needed to run the verification pipeline.
     */
    public static final class GeneratedTestData {
        private final byte[] hpkeEnvelopeBytes;
        private final byte[] serverPrivateKey;
        private final byte[] iacaCertificate;
        private final byte[] sessionTranscriptBytes;
        private final byte[] plaintextTopicsBytes;
        private final byte[] nonce;
        private final String merchantId;
        private final String teamId;
        private final String docType;
        private final Map<String, Object> expectedElements;

        GeneratedTestData(byte[] hpkeEnvelopeBytes, byte[] serverPrivateKey,
                          byte[] iacaCertificate, byte[] sessionTranscriptBytes,
                          byte[] plaintextTopicsBytes, byte[] nonce,
                          String merchantId, String teamId, String docType,
                          Map<String, Object> expectedElements) {
            this.hpkeEnvelopeBytes = hpkeEnvelopeBytes;
            this.serverPrivateKey = serverPrivateKey;
            this.iacaCertificate = iacaCertificate;
            this.sessionTranscriptBytes = sessionTranscriptBytes;
            this.plaintextTopicsBytes = plaintextTopicsBytes;
            this.nonce = nonce;
            this.merchantId = merchantId;
            this.teamId = teamId;
            this.docType = docType;
            this.expectedElements = expectedElements;
        }

        /** HPKE envelope CBOR bytes — primary input to the verification pipeline. */
        public byte[] getHpkeEnvelopeBytes() { return hpkeEnvelopeBytes; }

        /** Hex-encoded HPKE envelope — for use in request DTOs. */
        public String getHpkeEnvelopeHex() { return HexUtils.encode(hpkeEnvelopeBytes); }

        /** Server's PKCS#8 private key for HPKE decryption. */
        public byte[] getServerPrivateKey() { return serverPrivateKey; }

        /** IACA root certificate (DER) for issuer chain verification. */
        public byte[] getIacaCertificate() { return iacaCertificate; }

        /** CBOR-encoded session transcript bytes. */
        public byte[] getSessionTranscriptBytes() { return sessionTranscriptBytes; }

        /** Decrypted plaintext topics CBOR bytes. */
        public byte[] getPlaintextTopicsBytes() { return plaintextTopicsBytes; }

        /** Nonce bytes (hex-decodable). */
        public byte[] getNonce() { return nonce; }

        /** Hex-encoded nonce. */
        public String getNonceHex() { return HexUtils.encode(nonce); }

        /** Merchant ID. */
        public String getMerchantId() { return merchantId; }

        /** Team ID. */
        public String getTeamId() { return teamId; }

        /** Document type. */
        public String getDocType() { return docType; }

        /**
         * Expected elements map (namespace:elementId → value).
         * Can be used to assert extracted elements match.
         */
        public Map<String, Object> getExpectedElements() { return expectedElements; }
    }

    // ═══════════════════════════════════════════════════════════
    //  Builder
    // ═══════════════════════════════════════════════════════════

    /**
     * Builder for configuring the test data to generate.
     */
    public static final class Builder {
        private String docType = "org.iso.18013.5.1.mDL";
        private final Map<String, List<ElementEntry>> nameSpaceElements = new LinkedHashMap<>();
        private byte[] nonce;
        private String merchantId = "Test_Merchant_ID";
        private String teamId = "Test_Team_ID";

        /** Sets the document type (default: mDL). */
        public Builder docType(String docType) {
            this.docType = docType;
            return this;
        }

        /**
         * Adds an identity element to the generated data.
         *
         * @param nameSpace the namespace (e.g., "org.iso.18013.5.1")
         * @param elementId the element identifier (e.g., "family_name")
         * @param value     the element value (String, Integer, Boolean, byte[])
         */
        public Builder element(String nameSpace, String elementId, Object value) {
            nameSpaceElements.computeIfAbsent(nameSpace, k -> new ArrayList<>())
                    .add(new ElementEntry(elementId, value));
            return this;
        }

        /** Sets the nonce (raw bytes). If not set, a random 64-byte nonce is generated. */
        public Builder nonce(byte[] nonce) {
            this.nonce = nonce;
            return this;
        }

        /** Sets the nonce from hex string. */
        public Builder nonceHex(String nonceHex) {
            this.nonce = HexUtils.decode(nonceHex);
            return this;
        }

        /** Sets the merchant ID (default: "Test_Merchant_ID"). */
        public Builder merchantId(String merchantId) {
            this.merchantId = merchantId;
            return this;
        }

        /** Sets the team ID (default: "Test_Team_ID"). */
        public Builder teamId(String teamId) {
            this.teamId = teamId;
            return this;
        }

        /**
         * Pre-configures with default mDL elements (Jane Doe replacement).
         *
         * @return this builder with family_name, given_name, birth_date set
         */
        public Builder withDefaultMdlElements() {
            return element("org.iso.18013.5.1", "family_name", "Tanaka")
                    .element("org.iso.18013.5.1", "given_name", "Taro")
                    .element("org.iso.18013.5.1", "birth_date", "1990-01-15");
        }

        /**
         * Pre-configures with My Number Card elements.
         *
         * @return this builder with Japanese identity elements
         */
        public Builder withDefaultMyNumberElements() {
            docType = "org.iso.23220.1.jp.mnc";
            return element("org.iso.23220.1.jp", "family_name", "田中")
                    .element("org.iso.23220.1.jp", "given_name", "太郎")
                    .element("org.iso.23220.1.jp", "birth_date", "1990-01-15")
                    .element("org.iso.23220.1.jp", "address", "東京都千代田区");
        }

        /** Builds the TestDataGenerator with the configured parameters. */
        public TestDataGenerator build() {
            if (nameSpaceElements.isEmpty()) {
                withDefaultMdlElements();
            }
            if (nonce == null) {
                nonce = new byte[64];
                new SecureRandom().nextBytes(nonce);
            }
            return new TestDataGenerator(this);
        }
    }

    // ═══════════════════════════════════════════════════════════
    //  Main generation method
    // ═══════════════════════════════════════════════════════════

    /**
     * Generates a complete, cryptographically valid test data set.
     *
     * <p>This creates real key pairs, certificates, COSE_Sign1 signatures,
     * and HPKE encryption — producing data that passes through the full
     * verification pipeline.
     *
     * @return the generated test data
     * @throws GenerationException if any crypto operation fails
     */
    public GeneratedTestData generate() {
        try {
            LOGGER.fine("Generating test data for docType: " + docType);

            // ── Step 1: Generate key pairs ──
            KeyPair issuerKeyPair = generateP256KeyPair();
            KeyPair deviceKeyPair = generateP256KeyPair();
            KeyPair serverKeyPair = generateP256KeyPair();

            // ── Step 2: Create self-signed IACA root certificate ──
            X509Certificate iacaCert = generateSelfSignedCertificate(
                    issuerKeyPair, "CN=Test IACA Root, O=Test, C=JP");

            // ── Step 3: Create Document Signer certificate (signed by IACA root) ──
            // For simplicity, use same key pair (self-signed scenario similar to test environments)
            X509Certificate dsCert = iacaCert;

            // ── Step 4: Build IssuerSignedItems + value digests ──
            Map<String, CBORObject> nameSpacesMap = new LinkedHashMap<>();
            Map<String, Map<Integer, byte[]>> valueDigests = new LinkedHashMap<>();
            Map<String, Object> expectedElements = new LinkedHashMap<>();

            for (Map.Entry<String, List<ElementEntry>> nsEntry : nameSpaceElements.entrySet()) {
                String ns = nsEntry.getKey();
                List<ElementEntry> elements = nsEntry.getValue();
                CBORObject itemsArray = CBORObject.NewArray();
                Map<Integer, byte[]> digests = new LinkedHashMap<>();

                for (int i = 0; i < elements.size(); i++) {
                    ElementEntry elem = elements.get(i);
                    byte[] random = new byte[16];
                    new SecureRandom().nextBytes(random);

                    // Build IssuerSignedItem
                    CBORObject item = CBORObject.NewMap();
                    item.set("digestID", CBORObject.FromObject(i));
                    item.set("random", CBORObject.FromObject(random));
                    item.set("elementIdentifier", CBORObject.FromObject(elem.elementId));
                    item.set("elementValue", toCbor(elem.value));

                    // Wrap in Tag(24) per ISO 18013-5
                    byte[] itemBytes = item.EncodeToBytes();
                    CBORObject taggedItem = CBORObject.FromObjectAndTag(itemBytes, CBOR_TAG_ENCODED);
                    itemsArray.Add(taggedItem);

                    // Compute digest for MSO
                    MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
                    digests.put(i, sha256.digest(itemBytes));

                    // Record expected element
                    expectedElements.put(ns + ":" + elem.elementId, elem.value);
                }

                nameSpacesMap.put(ns, itemsArray);
                valueDigests.put(ns, digests);
            }

            // ── Step 5: Build device COSE_Key from device key pair ──
            ECPublicKey devicePubKey = (ECPublicKey) deviceKeyPair.getPublic();
            CBORObject deviceCoseKey = buildCoseKey(devicePubKey);

            // ── Step 6: Build Mobile Security Object (MSO) ──
            CBORObject mso = buildMso(valueDigests, deviceCoseKey, docType);
            byte[] msoBytes = CBORObject.FromObjectAndTag(
                    mso.EncodeToBytes(), CBOR_TAG_ENCODED).EncodeToBytes();

            // ── Step 7: Sign issuerAuth (COSE_Sign1) ──
            CBORObject issuerAuth = signCoseSign1(
                    msoBytes,
                    (ECPrivateKey) issuerKeyPair.getPrivate(),
                    dsCert.getEncoded());

            // ── Step 8: Build session transcript ──
            ECPublicKey serverPubKey = (ECPublicKey) serverKeyPair.getPublic();
            byte[] uncompressedPubKey = encodeUncompressedPoint(serverPubKey);
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            byte[] pkRHash = sha256.digest(uncompressedPubKey);

            byte[] sessionTranscript = buildSessionTranscript(nonce, merchantId, teamId, pkRHash);

            // ── Step 9: Sign device signature (COSE_Sign1) ──
            CBORObject issuerSignedNameSpaces = CBORObject.NewMap();
            for (Map.Entry<String, CBORObject> entry : nameSpacesMap.entrySet()) {
                issuerSignedNameSpaces.set(entry.getKey(), entry.getValue());
            }

            CBORObject deviceSigned = buildDeviceSigned(
                    sessionTranscript, docType,
                    (ECPrivateKey) deviceKeyPair.getPrivate());

            // ── Step 10: Assemble Document → DeviceResponse → Topics ──
            CBORObject document = CBORObject.NewMap();
            document.set("docType", CBORObject.FromObject(docType));

            CBORObject issuerSigned = CBORObject.NewMap();
            issuerSigned.set("nameSpaces", issuerSignedNameSpaces);
            issuerSigned.set("issuerAuth", issuerAuth);
            document.set("issuerSigned", issuerSigned);
            document.set("deviceSigned", deviceSigned);

            CBORObject deviceResponse = CBORObject.NewMap();
            deviceResponse.set("version", CBORObject.FromObject("1.0"));
            CBORObject documents = CBORObject.NewArray();
            documents.Add(document);
            deviceResponse.set("documents", documents);
            deviceResponse.set("status", CBORObject.FromObject(0));

            // Topics wrapper: {"identity": DeviceResponse as ByteString}
            CBORObject topics = CBORObject.NewMap();
            topics.set("identity", CBORObject.FromObject(deviceResponse.EncodeToBytes()));
            byte[] plaintextBytes = topics.EncodeToBytes();

            // ── Step 11: HPKE encrypt ──
            byte[] infoHash = sha256.digest(sessionTranscript);

            HpkeEncryptionResult hpkeResult = hpkeEncrypt(
                    plaintextBytes, serverKeyPair, sessionTranscript);

            // ── Step 12: Build HPKE envelope ──
            byte[] envelopeBytes = buildHpkeEnvelope(
                    hpkeResult.ciphertext, hpkeResult.pkEm,
                    pkRHash, infoHash);

            LOGGER.fine("Test data generation complete");

            return new GeneratedTestData(
                    envelopeBytes,
                    serverKeyPair.getPrivate().getEncoded(), // PKCS#8
                    iacaCert.getEncoded(),                   // DER
                    sessionTranscript,
                    plaintextBytes,
                    nonce, merchantId, teamId, docType,
                    expectedElements);

        } catch (Exception e) {
            throw new GenerationException("Failed to generate test data: " + e.getMessage(), e);
        }
    }

    // ═══════════════════════════════════════════════════════════
    //  Key pair generation
    // ═══════════════════════════════════════════════════════════

    /** Generates an EC P-256 key pair. */
    private static KeyPair generateP256KeyPair() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC", "BC");
        kpg.initialize(new ECGenParameterSpec("secp256r1"), new SecureRandom());
        return kpg.generateKeyPair();
    }

    // ═══════════════════════════════════════════════════════════
    //  X.509 certificate generation
    // ═══════════════════════════════════════════════════════════

    /**
     * Creates a self-signed X.509 certificate using the given key pair.
     *
     * @param keyPair the EC P-256 key pair
     * @param dn      the distinguished name (e.g., "CN=Test, O=Test")
     * @return the self-signed certificate
     */
    private static X509Certificate generateSelfSignedCertificate(KeyPair keyPair, String dn)
            throws Exception {
        Instant now = Instant.now();
        Date notBefore = Date.from(now);
        Date notAfter = Date.from(now.plus(365, ChronoUnit.DAYS));

        X509v3CertificateBuilder certBuilder = new JcaX509v3CertificateBuilder(
                new X500Name(dn),
                BigInteger.valueOf(System.currentTimeMillis()),
                notBefore, notAfter,
                new X500Name(dn),
                keyPair.getPublic()
        );

        certBuilder.addExtension(Extension.basicConstraints, true,
                new BasicConstraints(true));

        ContentSigner signer = new JcaContentSignerBuilder("SHA256withECDSA")
                .setProvider("BC")
                .build(keyPair.getPrivate());

        X509CertificateHolder holder = certBuilder.build(signer);
        return new JcaX509CertificateConverter()
                .setProvider("BC")
                .getCertificate(holder);
    }

    // ═══════════════════════════════════════════════════════════
    //  COSE_Key building
    // ═══════════════════════════════════════════════════════════

    /**
     * Builds a COSE_Key from an EC P-256 public key (RFC 9053 §7.1.1).
     *
     * <pre>
     * { 1: 2 (EC2), -1: 1 (P-256), -2: x, -3: y }
     * </pre>
     */
    private static CBORObject buildCoseKey(ECPublicKey publicKey) {
        byte[] x = toUnsignedFixedLength(publicKey.getW().getAffineX(), 32);
        byte[] y = toUnsignedFixedLength(publicKey.getW().getAffineY(), 32);

        CBORObject coseKey = CBORObject.NewMap();
        coseKey.set(CBORObject.FromObject(1), CBORObject.FromObject(2));   // kty = EC2
        coseKey.set(CBORObject.FromObject(-1), CBORObject.FromObject(1));  // crv = P-256
        coseKey.set(CBORObject.FromObject(-2), CBORObject.FromObject(x));  // x
        coseKey.set(CBORObject.FromObject(-3), CBORObject.FromObject(y));  // y
        return coseKey;
    }

    // ═══════════════════════════════════════════════════════════
    //  MSO (Mobile Security Object)
    // ═══════════════════════════════════════════════════════════

    /**
     * Builds the MobileSecurityObject (ISO 18013-5 §9.1.2.4).
     *
     * <pre>
     * MSO = {
     *   "version": "1.0",
     *   "digestAlgorithm": "SHA-256",
     *   "valueDigests": { namespace: { digestID: digest, ... } },
     *   "deviceKeyInfo": { "deviceKey": COSE_Key },
     *   "docType": string,
     *   "validityInfo": { "signed": tdate, "validFrom": tdate, "validUntil": tdate }
     * }
     * </pre>
     */
    private static CBORObject buildMso(Map<String, Map<Integer, byte[]>> valueDigests,
                                        CBORObject deviceCoseKey, String docType) {
        CBORObject mso = CBORObject.NewMap();
        mso.set("version", CBORObject.FromObject("1.0"));
        mso.set("digestAlgorithm", CBORObject.FromObject("SHA-256"));

        // valueDigests
        CBORObject vd = CBORObject.NewMap();
        for (Map.Entry<String, Map<Integer, byte[]>> nsEntry : valueDigests.entrySet()) {
            CBORObject digestMap = CBORObject.NewMap();
            for (Map.Entry<Integer, byte[]> dEntry : nsEntry.getValue().entrySet()) {
                digestMap.set(CBORObject.FromObject(dEntry.getKey()),
                        CBORObject.FromObject(dEntry.getValue()));
            }
            vd.set(nsEntry.getKey(), digestMap);
        }
        mso.set("valueDigests", vd);

        // deviceKeyInfo
        CBORObject deviceKeyInfo = CBORObject.NewMap();
        deviceKeyInfo.set("deviceKey", deviceCoseKey);
        mso.set("deviceKeyInfo", deviceKeyInfo);

        mso.set("docType", CBORObject.FromObject(docType));

        // validityInfo
        CBORObject validityInfo = CBORObject.NewMap();
        String now = Instant.now().toString();
        String until = Instant.now().plus(365, ChronoUnit.DAYS).toString();
        // CBOR tagged date-time string: Tag 0 (RFC 8949)
        validityInfo.set("signed", CBORObject.FromObjectAndTag(now, 0));
        validityInfo.set("validFrom", CBORObject.FromObjectAndTag(now, 0));
        validityInfo.set("validUntil", CBORObject.FromObjectAndTag(until, 0));
        mso.set("validityInfo", validityInfo);

        return mso;
    }

    // ═══════════════════════════════════════════════════════════
    //  COSE_Sign1 signing
    // ═══════════════════════════════════════════════════════════

    /**
     * Signs a COSE_Sign1 structure for issuerAuth.
     *
     * <pre>
     * COSE_Sign1 = [protectedHeaders, {33: certBytes}, payload, signature]
     * Sig_structure = ["Signature1", protectedHeaders, b"", payload]
     * </pre>
     *
     * @param payload     the MSO bytes (already Tag24-wrapped)
     * @param privateKey  the issuer's EC private key
     * @param certDer     the Document Signer certificate (DER-encoded)
     * @return the COSE_Sign1 CBOR array
     */
    private static CBORObject signCoseSign1(byte[] payload, ECPrivateKey privateKey,
                                             byte[] certDer) throws Exception {
        // Build protected headers: {1: -7} (alg = ES256)
        CBORObject protectedMap = CBORObject.NewMap();
        protectedMap.set(CBORObject.FromObject(COSE_HEADER_ALG),
                CBORObject.FromObject(COSE_ALG_ES256));
        byte[] protectedBytes = protectedMap.EncodeToBytes();

        // Build Sig_structure
        CBORObject sigStructure = CBORObject.NewArray();
        sigStructure.Add("Signature1");
        sigStructure.Add(protectedBytes);
        sigStructure.Add(new byte[0]); // external_aad
        sigStructure.Add(payload);

        // Sign with SHA256withECDSA
        byte[] rawSignature = ecdsaSignRaw(sigStructure.EncodeToBytes(), privateKey);

        // Unprotected headers: {33: certDer}
        CBORObject unprotected = CBORObject.NewMap();
        unprotected.set(CBORObject.FromObject(COSE_HEADER_X5CHAIN),
                CBORObject.FromObject(certDer));

        // Assemble COSE_Sign1
        CBORObject coseSign1 = CBORObject.NewArray();
        coseSign1.Add(protectedBytes);
        coseSign1.Add(unprotected);
        coseSign1.Add(payload);
        coseSign1.Add(rawSignature);
        return coseSign1;
    }

    // ═══════════════════════════════════════════════════════════
    //  Device signature
    // ═══════════════════════════════════════════════════════════

    /**
     * Builds the deviceSigned structure with a valid device signature.
     *
     * <p>DeviceAuthentication = ["DeviceAuthentication", SessionTranscript, docType, DeviceNameSpaces]
     * The payload for COSE_Sign1 is Tag24(encode(DeviceAuthentication)).
     */
    private static CBORObject buildDeviceSigned(byte[] sessionTranscript, String docType,
                                                 ECPrivateKey devicePrivateKey) throws Exception {
        // DeviceNameSpaces = empty map (standard for mdoc presentations)
        CBORObject deviceNameSpaces = CBORObject.NewMap();

        // Build DeviceAuthentication
        CBORObject deviceAuthentication = CBORObject.NewArray();
        deviceAuthentication.Add("DeviceAuthentication");
        deviceAuthentication.Add(CBORObject.DecodeFromBytes(sessionTranscript));
        deviceAuthentication.Add(docType);
        deviceAuthentication.Add(deviceNameSpaces);

        // Wrap in Tag(24) — matching the fixed Bug 3 behavior in SignatureVerifier
        byte[] deviceAuthBytes = CBORObject.FromObjectAndTag(
                deviceAuthentication.EncodeToBytes(), CBOR_TAG_ENCODED).EncodeToBytes();

        // Protected headers: {1: -7}
        CBORObject protectedMap = CBORObject.NewMap();
        protectedMap.set(CBORObject.FromObject(COSE_HEADER_ALG),
                CBORObject.FromObject(COSE_ALG_ES256));
        byte[] protectedBytes = protectedMap.EncodeToBytes();

        // Build Sig_structure
        CBORObject sigStructure = CBORObject.NewArray();
        sigStructure.Add("Signature1");
        sigStructure.Add(protectedBytes);
        sigStructure.Add(new byte[0]);     // external_aad
        sigStructure.Add(deviceAuthBytes); // payload = Tag24(DeviceAuthentication)

        // Sign
        byte[] rawSignature = ecdsaSignRaw(sigStructure.EncodeToBytes(), devicePrivateKey);

        // Build device COSE_Sign1 (detached payload = null)
        CBORObject deviceSignature = CBORObject.NewArray();
        deviceSignature.Add(protectedBytes);
        deviceSignature.Add(CBORObject.NewMap()); // empty unprotected
        deviceSignature.Add(CBORObject.Null);     // detached payload
        deviceSignature.Add(rawSignature);

        // Assemble deviceSigned
        CBORObject deviceAuth = CBORObject.NewMap();
        deviceAuth.set("deviceSignature", deviceSignature);

        CBORObject deviceSigned = CBORObject.NewMap();
        deviceSigned.set("nameSpaces", deviceNameSpaces);
        deviceSigned.set("deviceAuth", deviceAuth);
        return deviceSigned;
    }

    // ═══════════════════════════════════════════════════════════
    //  Session transcript building
    // ═══════════════════════════════════════════════════════════

    /**
     * Builds the session transcript CBOR (mirrors SessionTranscriptBuilder.build).
     */
    private static byte[] buildSessionTranscript(byte[] nonce, String merchantId,
                                                  String teamId, byte[] pkRHash) {
        CBORObject appleHandover = CBORObject.NewArray();
        appleHandover.Add("AppleIdentityPresentment_1.0");
        appleHandover.Add(nonce);
        appleHandover.Add(merchantId);
        appleHandover.Add(teamId);
        appleHandover.Add(pkRHash);

        CBORObject transcript = CBORObject.NewArray();
        transcript.Add(CBORObject.Null);
        transcript.Add(CBORObject.Null);
        transcript.Add(appleHandover);
        return transcript.EncodeToBytes();
    }

    // ═══════════════════════════════════════════════════════════
    //  HPKE encryption
    // ═══════════════════════════════════════════════════════════

    /**
     * Encrypts plaintext using HPKE Base mode with the server's public key.
     *
     * <p>Parameters match Apple's HPKE configuration:
     * KEM=DHKEM(P-256), KDF=HKDF-SHA256, AEAD=AES-128-GCM, Mode=Base
     */
    private static HpkeEncryptionResult hpkeEncrypt(byte[] plaintext, KeyPair serverKeyPair,
                                                     byte[] sessionTranscript) throws Exception {
        HPKE hpke = new HPKE(HPKE.mode_base, HPKE.kem_P256_SHA256,
                HPKE.kdf_HKDF_SHA256, HPKE.aead_AES_GCM128);

        // Convert server public key to Bouncy Castle format
        AsymmetricCipherKeyPair recipientBcKeyPair = toBcKeyPair(serverKeyPair);
        ECPublicKeyParameters recipientPubParams =
                (ECPublicKeyParameters) recipientBcKeyPair.getPublic();

        // Sender side: setupBaseS returns HPKEContextWithEncapsulation
        // which includes the encapsulated key (enc/pkEm) and provides seal()
        HPKEContextWithEncapsulation senderContext =
                (HPKEContextWithEncapsulation) hpke.setupBaseS(
                        recipientPubParams, sessionTranscript);

        byte[] enc = senderContext.getEncapsulation();
        byte[] ciphertext = senderContext.seal(new byte[0], plaintext);

        return new HpkeEncryptionResult(ciphertext, enc);
    }

    /**
     * Converts a JCA KeyPair to a BouncyCastle AsymmetricCipherKeyPair for HPKE.
     */
    private static AsymmetricCipherKeyPair toBcKeyPair(KeyPair keyPair) throws Exception {
        ECPrivateKey ecPriv = (ECPrivateKey) keyPair.getPrivate();
        BigInteger s = ecPriv.getS();

        ECNamedCurveParameterSpec curveSpec = ECNamedCurveTable.getParameterSpec("P-256");
        ECCurve curve = curveSpec.getCurve();
        ECPoint pubPoint = curveSpec.getG().multiply(s).normalize();

        org.bouncycastle.crypto.params.ECDomainParameters domainParams =
                new org.bouncycastle.crypto.params.ECDomainParameters(
                        curve, curveSpec.getG(), curveSpec.getN(), curveSpec.getH());

        ECPrivateKeyParameters bcPriv = new ECPrivateKeyParameters(s, domainParams);
        ECPublicKeyParameters bcPub = new ECPublicKeyParameters(pubPoint, domainParams);
        return new AsymmetricCipherKeyPair(bcPub, bcPriv);
    }

    /** Result holder for HPKE encryption. */
    private static final class HpkeEncryptionResult {
        final byte[] ciphertext;
        final byte[] pkEm;

        HpkeEncryptionResult(byte[] ciphertext, byte[] pkEm) {
            this.ciphertext = ciphertext;
            this.pkEm = pkEm;
        }
    }

    // ═══════════════════════════════════════════════════════════
    //  HPKE envelope CBOR building
    // ═══════════════════════════════════════════════════════════

    /**
     * Builds the HPKE envelope CBOR structure.
     *
     * <pre>
     * {
     *   "algorithm": "APPLE-HPKE-v1",
     *   "params": { "mode": 0, "pkEm": bstr, "pkRHash": bstr, "infoHash": bstr },
     *   "data": bstr
     * }
     * </pre>
     */
    private static byte[] buildHpkeEnvelope(byte[] ciphertext, byte[] pkEm,
                                             byte[] pkRHash, byte[] infoHash) {
        CBORObject params = CBORObject.NewMap();
        params.set("mode", CBORObject.FromObject(0));
        params.set("pkEm", CBORObject.FromObject(pkEm));
        params.set("pkRHash", CBORObject.FromObject(pkRHash));
        params.set("infoHash", CBORObject.FromObject(infoHash));

        CBORObject envelope = CBORObject.NewMap();
        envelope.set("algorithm", CBORObject.FromObject(HPKE_ALGORITHM));
        envelope.set("params", params);
        envelope.set("data", CBORObject.FromObject(ciphertext));

        return envelope.EncodeToBytes();
    }

    // ═══════════════════════════════════════════════════════════
    //  ECDSA helpers
    // ═══════════════════════════════════════════════════════════

    /**
     * Signs data with SHA256withECDSA and returns the raw (r||s) signature
     * format used by COSE.
     *
     * @param data       the data to sign (already the Sig_structure bytes)
     * @param privateKey the EC private key
     * @return raw r||s signature (64 bytes for P-256)
     */
    private static byte[] ecdsaSignRaw(byte[] data, ECPrivateKey privateKey) throws Exception {
        Signature sig = Signature.getInstance("SHA256withECDSA", "BC");
        sig.initSign(privateKey);
        sig.update(data);
        byte[] derSignature = sig.sign();

        // Convert DER to raw (r||s)
        return derToRawSignature(derSignature);
    }

    /**
     * Converts a DER-encoded ECDSA signature to raw (r||s) format.
     * Each component is zero-padded to 32 bytes for P-256.
     */
    private static byte[] derToRawSignature(byte[] derSignature) throws Exception {
        org.bouncycastle.asn1.ASN1Sequence seq =
                (org.bouncycastle.asn1.ASN1Sequence) org.bouncycastle.asn1.ASN1Primitive
                        .fromByteArray(derSignature);
        BigInteger r = ((ASN1Integer) seq.getObjectAt(0)).getValue();
        BigInteger s = ((ASN1Integer) seq.getObjectAt(1)).getValue();

        byte[] raw = new byte[64];
        byte[] rBytes = toUnsignedFixedLength(r, 32);
        byte[] sBytes = toUnsignedFixedLength(s, 32);
        System.arraycopy(rBytes, 0, raw, 0, 32);
        System.arraycopy(sBytes, 0, raw, 32, 32);
        return raw;
    }

    // ═══════════════════════════════════════════════════════════
    //  EC point encoding
    // ═══════════════════════════════════════════════════════════

    /**
     * Encodes an EC public key as an uncompressed point (0x04 || x || y).
     */
    private static byte[] encodeUncompressedPoint(ECPublicKey publicKey) {
        byte[] x = toUnsignedFixedLength(publicKey.getW().getAffineX(), 32);
        byte[] y = toUnsignedFixedLength(publicKey.getW().getAffineY(), 32);
        byte[] uncompressed = new byte[65];
        uncompressed[0] = 0x04;
        System.arraycopy(x, 0, uncompressed, 1, 32);
        System.arraycopy(y, 0, uncompressed, 33, 32);
        return uncompressed;
    }

    // ═══════════════════════════════════════════════════════════
    //  Utility helpers
    // ═══════════════════════════════════════════════════════════

    /**
     * Converts a BigInteger to an unsigned byte array of exactly the given length.
     * Handles zero-padding and sign-byte stripping.
     */
    private static byte[] toUnsignedFixedLength(BigInteger value, int length) {
        byte[] bytes = value.toByteArray();
        if (bytes.length == length) {
            return bytes;
        }
        byte[] result = new byte[length];
        if (bytes.length > length) {
            // Strip leading zero byte(s)
            System.arraycopy(bytes, bytes.length - length, result, 0, length);
        } else {
            // Zero-pad on the left
            System.arraycopy(bytes, 0, result, length - bytes.length, bytes.length);
        }
        return result;
    }

    /**
     * Converts a Java value to the appropriate CBOR type.
     */
    private static CBORObject toCbor(Object value) {
        if (value == null) {
            return CBORObject.Null;
        }
        if (value instanceof String) {
            return CBORObject.FromObject((String) value);
        }
        if (value instanceof Integer) {
            return CBORObject.FromObject((int) value);
        }
        if (value instanceof Long) {
            return CBORObject.FromObject((long) value);
        }
        if (value instanceof Boolean) {
            return CBORObject.FromObject((boolean) value);
        }
        if (value instanceof byte[]) {
            return CBORObject.FromObject((byte[]) value);
        }
        // Fallback: encode as string
        return CBORObject.FromObject(value.toString());
    }

    /** Internal element entry for builder. */
    private static final class ElementEntry {
        final String elementId;
        final Object value;

        ElementEntry(String elementId, Object value) {
            this.elementId = elementId;
            this.value = value;
        }
    }

    // ═══════════════════════════════════════════════════════════
    //  Exception
    // ═══════════════════════════════════════════════════════════

    /**
     * Exception thrown when test data generation fails.
     */
    public static final class GenerationException extends RuntimeException {
        public GenerationException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
