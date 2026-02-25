package com.apple.wallet.util;

import org.bouncycastle.crypto.hpke.HPKE;
import org.bouncycastle.crypto.hpke.HPKEContextWithEncapsulation;
import org.bouncycastle.crypto.params.ECPublicKeyParameters;
import org.bouncycastle.jce.ECNamedCurveTable;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.jce.spec.ECNamedCurveParameterSpec;
import org.bouncycastle.math.ec.ECPoint;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.security.*;
import java.security.interfaces.ECPrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link HpkeUtils}.
 *
 * <p>Tests use a generated P-256 key pair to perform real HPKE encrypt/decrypt roundtrips.
 * No mocking — exercising actual Bouncy Castle HPKE cryptographic operations.
 */
@DisplayName("HpkeUtils Tests")
class HpkeUtilsTest {

    static {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
    }

    // ═══════════════════════════════════════════════════
    //  decrypt() — HPKE roundtrip
    // ═══════════════════════════════════════════════════

    @Nested
    @DisplayName("decrypt — HPKE roundtrip with generated key pair")
    class DecryptTests {

        @Test
        @DisplayName("Given valid HPKE encryption, When decrypt, Then returns original plaintext")
        void decrypt_validHpkeEncryption_returnsOriginalPlaintext() throws Exception {
            // Arrange — generate a P-256 key pair
            KeyPair keyPair = generateP256KeyPair();
            byte[] privateKeyBytes = keyPair.getPrivate().getEncoded(); // PKCS#8

            // Create test data and session transcript (info)
            byte[] originalPlaintext = "Hello HPKE Apple Wallet!".getBytes();
            byte[] sessionTranscript = new byte[]{(byte) 0x83, (byte) 0xf6, (byte) 0xf6, (byte) 0x80}; // [nil, nil, []]

            // Encrypt using Bouncy Castle HPKE sender
            EncryptionResult encResult = hpkeEncrypt(keyPair, originalPlaintext, sessionTranscript);

            // Act — decrypt using HpkeUtils
            byte[] decrypted = HpkeUtils.decrypt(
                    encResult.ciphertext, privateKeyBytes, sessionTranscript, encResult.pkEm);

            // Assert
            assertArrayEquals(originalPlaintext, decrypted,
                    "Decrypted plaintext should match original");
        }

        @Test
        @DisplayName("Given valid encryption with empty plaintext, When decrypt, Then returns empty bytes")
        void decrypt_emptyPlaintext_returnsEmptyBytes() throws Exception {
            // Arrange
            KeyPair keyPair = generateP256KeyPair();
            byte[] privateKeyBytes = keyPair.getPrivate().getEncoded();
            byte[] emptyPlaintext = new byte[0];
            byte[] info = new byte[]{(byte) 0x80}; // CBOR empty array

            EncryptionResult encResult = hpkeEncrypt(keyPair, emptyPlaintext, info);

            // Act
            byte[] decrypted = HpkeUtils.decrypt(
                    encResult.ciphertext, privateKeyBytes, info, encResult.pkEm);

            // Assert
            assertArrayEquals(emptyPlaintext, decrypted);
        }

        @Test
        @DisplayName("Given wrong private key, When decrypt, Then throws exception")
        void decrypt_wrongPrivateKey_throwsException() throws Exception {
            // Arrange — encrypt with one key pair, try to decrypt with another
            KeyPair encryptKeyPair = generateP256KeyPair();
            KeyPair wrongKeyPair = generateP256KeyPair();
            byte[] wrongPrivateKeyBytes = wrongKeyPair.getPrivate().getEncoded();

            byte[] plaintext = "secret data".getBytes();
            byte[] info = new byte[]{(byte) 0x80};

            EncryptionResult encResult = hpkeEncrypt(encryptKeyPair, plaintext, info);

            // Act & Assert — decryption with wrong key should fail
            assertThrows(Exception.class,
                    () -> HpkeUtils.decrypt(encResult.ciphertext, wrongPrivateKeyBytes, info, encResult.pkEm));
        }

        @Test
        @DisplayName("Given corrupted ciphertext, When decrypt, Then throws exception")
        void decrypt_corruptedCiphertext_throwsException() throws Exception {
            // Arrange
            KeyPair keyPair = generateP256KeyPair();
            byte[] privateKeyBytes = keyPair.getPrivate().getEncoded();
            byte[] plaintext = "test data".getBytes();
            byte[] info = new byte[]{(byte) 0x80};

            EncryptionResult encResult = hpkeEncrypt(keyPair, plaintext, info);

            // Corrupt the ciphertext
            byte[] corrupted = encResult.ciphertext.clone();
            corrupted[corrupted.length - 1] ^= 0xFF;

            // Act & Assert
            assertThrows(Exception.class,
                    () -> HpkeUtils.decrypt(corrupted, privateKeyBytes, info, encResult.pkEm));
        }

        @Test
        @DisplayName("Given invalid private key bytes, When decrypt, Then throws exception")
        void decrypt_invalidPrivateKeyBytes_throwsException() {
            // Arrange
            byte[] invalidKey = new byte[]{0x00, 0x01, 0x02};
            byte[] ciphertext = new byte[]{0x10, 0x20};
            byte[] info = new byte[]{(byte) 0x80};
            byte[] pkEm = new byte[65]; // dummy

            // Act & Assert
            assertThrows(Exception.class,
                    () -> HpkeUtils.decrypt(ciphertext, invalidKey, info, pkEm));
        }
    }

    // ──────────────────────────────────────────────
    //  Test helpers
    // ──────────────────────────────────────────────

    /** Result of an HPKE encryption operation. */
    private static class EncryptionResult {
        final byte[] ciphertext;
        final byte[] pkEm; // ephemeral public key

        EncryptionResult(byte[] ciphertext, byte[] pkEm) {
            this.ciphertext = ciphertext;
            this.pkEm = pkEm;
        }
    }

    /**
     * Generates a fresh P-256 key pair using Bouncy Castle.
     */
    private static KeyPair generateP256KeyPair() throws Exception {
        KeyPairGenerator keyGen = KeyPairGenerator.getInstance("EC", "BC");
        keyGen.initialize(new java.security.spec.ECGenParameterSpec("P-256"));
        return keyGen.generateKeyPair();
    }

    /**
     * Encrypts plaintext using HPKE Base mode with P-256.
     *
     * <p>Uses the same HPKE parameters as Apple Wallet:
     * KEM=P-256, KDF=HKDF-SHA256, AEAD=AES-128-GCM, mode=Base.
     *
     * @param recipientKeyPair the recipient's key pair
     * @param plaintext        the data to encrypt
     * @param info             the info parameter (session transcript)
     * @return encryption result containing ciphertext and ephemeral public key
     */
    private static EncryptionResult hpkeEncrypt(KeyPair recipientKeyPair,
                                                 byte[] plaintext, byte[] info) throws Exception {
        // Convert JCA key pair to Bouncy Castle format
        ECPrivateKey ecPrivateKey = (ECPrivateKey) recipientKeyPair.getPrivate();
        BigInteger s = ecPrivateKey.getS();

        ECNamedCurveParameterSpec curveSpec = ECNamedCurveTable.getParameterSpec("P-256");
        ECPoint publicKeyPoint = curveSpec.getG().multiply(s).normalize();

        org.bouncycastle.crypto.params.ECDomainParameters domainParams =
                new org.bouncycastle.crypto.params.ECDomainParameters(
                        curveSpec.getCurve(), curveSpec.getG(), curveSpec.getN(), curveSpec.getH());

        ECPublicKeyParameters bcPublicKey = new ECPublicKeyParameters(publicKeyPoint, domainParams);

        // Create HPKE sender context
        HPKE hpke = new HPKE(HPKE.mode_base, HPKE.kem_P256_SHA256,
                HPKE.kdf_HKDF_SHA256, HPKE.aead_AES_GCM128);

        // setupBaseS returns HPKEContextWithEncapsulation with enc + seal/open methods
        HPKEContextWithEncapsulation senderContext = hpke.setupBaseS(bcPublicKey, info);

        // Get the ephemeral public key (enc) from the encapsulation context
        byte[] enc = senderContext.getEncapsulation();

        // Encrypt
        byte[] aad = new byte[0];
        byte[] ciphertext = senderContext.seal(aad, plaintext);

        return new EncryptionResult(ciphertext, enc);
    }
}
