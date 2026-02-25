package com.apple.wallet.util;

import org.bouncycastle.crypto.hpke.HPKE;
import org.bouncycastle.crypto.hpke.HPKEContext;
import org.bouncycastle.crypto.AsymmetricCipherKeyPair;
import org.bouncycastle.crypto.params.ECPrivateKeyParameters;
import org.bouncycastle.crypto.params.ECPublicKeyParameters;
import org.bouncycastle.jce.ECNamedCurveTable;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.jce.spec.ECNamedCurveParameterSpec;
import org.bouncycastle.math.ec.ECPoint;
import org.bouncycastle.math.ec.ECCurve;

import java.math.BigInteger;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Security;
import java.security.interfaces.ECPrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.logging.Logger;

/**
 * Utility class for HPKE (Hybrid Public Key Encryption) decryption.
 *
 * <p>Apple Wallet uses HPKE (RFC 9180) with the following options:
 * <ul>
 *   <li>KEM: DHKEM(P-256, HKDF-SHA256)</li>
 *   <li>KDF: HKDF-SHA256</li>
 *   <li>AEAD: AES-128-GCM</li>
 *   <li>Mode: Base (0)</li>
 * </ul>
 *
 * <p>The "info" parameter is the session transcript (CBOR-encoded).
 * The "enc" parameter is the pkEm from the HPKE envelope.
 */
public final class HpkeUtils {

    private static final Logger LOGGER = Logger.getLogger(HpkeUtils.class.getName());

    /** HPKE mode: Base (no PSK, no Auth). */
    private static final byte HPKE_MODE_BASE = HPKE.mode_base;

    /** KEM: DHKEM(P-256, HKDF-SHA256). */
    private static final short HPKE_KEM_P256 = HPKE.kem_P256_SHA256;

    /** KDF: HKDF-SHA256. */
    private static final short HPKE_KDF_HKDF_SHA256 = HPKE.kdf_HKDF_SHA256;

    /** AEAD: AES-128-GCM. */
    private static final short HPKE_AEAD_AES_128_GCM = HPKE.aead_AES_GCM128;

    static {
        // Register Bouncy Castle as a security provider
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
    }

    private HpkeUtils() {
        // Utility class — no instances allowed
    }

    /**
     * Decrypts the HPKE-encrypted data from the Apple Wallet identity response.
     *
     * @param encryptedData     the encrypted data from the HPKE envelope
     * @param privateKeyBytes   the server's private key (PKCS#8 DER-encoded)
     * @param sessionTranscript the CBOR-encoded session transcript (used as HPKE "info")
     * @param pkEm              the ephemeral sender public key from the HPKE envelope
     * @return the decrypted plaintext bytes
     * @throws Exception if decryption fails
     */
    public static byte[] decrypt(byte[] encryptedData, byte[] privateKeyBytes,
                                  byte[] sessionTranscript, byte[] pkEm) throws Exception {
        LOGGER.fine("Starting HPKE decryption");

        // Step 1: Create the HPKE instance with Apple's chosen parameters
        HPKE hpke = new HPKE(HPKE_MODE_BASE, HPKE_KEM_P256, HPKE_KDF_HKDF_SHA256, HPKE_AEAD_AES_128_GCM);

        // Step 2: Convert the private key to Bouncy Castle format
        AsymmetricCipherKeyPair recipientKeyPair = buildRecipientKeyPair(privateKeyBytes);

        // Step 3: Set up the HPKE receiver context
        // enc = pkEm (ephemeral sender public key)
        // info = sessionTranscript
        HPKEContext context = hpke.setupBaseR(pkEm, recipientKeyPair, sessionTranscript);

        // Step 4: Decrypt with empty AAD (associated additional data)
        byte[] aad = new byte[0];
        byte[] plaintext = context.open(aad, encryptedData);

        LOGGER.fine("HPKE decryption succeeded. Plaintext size: " + plaintext.length + " bytes");
        return plaintext;
    }

    /**
     * Builds a Bouncy Castle EC key pair from a PKCS#8 DER-encoded private key.
     *
     * @param privateKeyBytes the PKCS#8 DER-encoded private key
     * @return the Bouncy Castle asymmetric key pair
     * @throws Exception if key conversion fails
     */
    private static AsymmetricCipherKeyPair buildRecipientKeyPair(byte[] privateKeyBytes) throws Exception {
        // Parse the PKCS#8 private key using JCA
        KeyFactory keyFactory = KeyFactory.getInstance("EC", "BC");
        PKCS8EncodedKeySpec keySpec = new PKCS8EncodedKeySpec(privateKeyBytes);
        PrivateKey privateKey = keyFactory.generatePrivate(keySpec);

        // Get the private key value (S)
        ECPrivateKey ecPrivateKey = (ECPrivateKey) privateKey;
        BigInteger s = ecPrivateKey.getS();

        // Set up the EC curve parameters for P-256
        ECNamedCurveParameterSpec curveSpec = ECNamedCurveTable.getParameterSpec("P-256");
        ECCurve curve = curveSpec.getCurve();

        // Derive the public key point: Q = s * G
        ECPoint publicKeyPoint = curveSpec.getG().multiply(s).normalize();

        // Build Bouncy Castle key parameters
        org.bouncycastle.crypto.params.ECDomainParameters domainParams =
                new org.bouncycastle.crypto.params.ECDomainParameters(
                        curve, curveSpec.getG(), curveSpec.getN(), curveSpec.getH());

        ECPrivateKeyParameters bcPrivateKey = new ECPrivateKeyParameters(s, domainParams);
        ECPublicKeyParameters bcPublicKey = new ECPublicKeyParameters(publicKeyPoint, domainParams);

        return new AsymmetricCipherKeyPair(bcPublicKey, bcPrivateKey);
    }
}
