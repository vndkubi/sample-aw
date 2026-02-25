package com.apple.wallet.logic;

import com.apple.wallet.config.IdentityVerificationConfig;
import com.apple.wallet.exception.IdentityVerificationException;
import com.apple.wallet.exception.ValidationException;
import com.apple.wallet.model.dto.HpkeEnvelopeDto;
import com.apple.wallet.model.dto.IdentityVerificationRequestDto;
import com.apple.wallet.model.dto.IdentityVerificationResponseDto;
import com.apple.wallet.util.CborUtils;
import com.apple.wallet.util.HexUtils;
import com.apple.wallet.util.HpkeUtils;
import com.apple.wallet.util.SessionTranscriptBuilder;
import com.apple.wallet.util.SignatureVerifier;
import com.upokecenter.cbor.CBORObject;

import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Business logic for Apple Wallet identity verification (My Number card).
 *
 * <p>This service orchestrates the full verification flow:
 * <ol>
 *   <li>Parse the HPKE envelope (CBOR)</li>
 *   <li>Build and verify the session transcript</li>
 *   <li>Decrypt the HPKE envelope</li>
 *   <li>Verify the issuer signature (IACA certificate chain)</li>
 *   <li>Verify the device signature (ECDSA)</li>
 *   <li>Extract and return identity elements</li>
 * </ol>
 *
 * <p>See: <a href="https://developer.apple.com/documentation/passkit/verifying-wallet-identity-requests">
 * Apple Docs: Verifying Wallet identity requests</a>
 */
@ApplicationScoped
public class IdentityVerificationLogic {

    private static final Logger LOGGER = Logger.getLogger(IdentityVerificationLogic.class.getName());

    /**
     * Environment configuration — injected by CDI.
     * Determines SAMPLE vs PRODUCTION mode and provides key paths.
     */
    @Inject
    private IdentityVerificationConfig config;

    /**
     * The server's private key for HPKE decryption (PKCS#8 DER-encoded).
     * In production, loaded from config or set programmatically.
     */
    private byte[] serverPrivateKey;

    /**
     * The IACA (Issuing Authority Certificate Authority) root certificate (DER-encoded).
     * For Japan My Number: download from https://www.j-lis.go.jp/pn/mdociaca.html
     * In production, loaded from config or set programmatically.
     */
    private byte[] iacaCertificate;

    /**
     * Verifies an Apple Wallet identity response.
     *
     * <p>This is the main entry point called by the controller.
     *
     * @param request the verification request containing nonce and HPKE envelope
     * @return the verification response with identity elements
     * @throws ValidationException              if the request is invalid
     * @throws IdentityVerificationException    if verification fails
     */
    public IdentityVerificationResponseDto verifyIdentity(IdentityVerificationRequestDto request) {
        LOGGER.info("Starting identity verification");

        // ──────────────────────────────────────────────
        // Step 1: Parse the HPKE envelope from CBOR bytes
        // ──────────────────────────────────────────────
        LOGGER.fine("Step 1: Parsing HPKE envelope");
        byte[] envelopeBytes = HexUtils.decode(request.getHpkeEnvelope());
        HpkeEnvelopeDto envelope = parseEnvelope(envelopeBytes);

        // ──────────────────────────────────────────────
        // Step 2: Build the session transcript
        // ──────────────────────────────────────────────
        LOGGER.fine("Step 2: Building session transcript");
        byte[] nonce = HexUtils.decode(request.getNonce());
        byte[] sessionTranscript = SessionTranscriptBuilder.build(
                nonce,
                request.getMerchantId(),
                request.getTeamId(),
                envelope.getPkRHash()
        );

        // ──────────────────────────────────────────────
        // Step 3: Verify the info hash
        // ──────────────────────────────────────────────
        LOGGER.fine("Step 3: Verifying info hash");
        verifyInfoHash(sessionTranscript, envelope.getInfoHash());

        // ──────────────────────────────────────────────
        // Step 4: Decrypt the HPKE envelope
        // ──────────────────────────────────────────────
        LOGGER.fine("Step 4: Decrypting HPKE envelope");
        byte[] decryptedBytes = decryptEnvelope(envelope, sessionTranscript);

        // ──────────────────────────────────────────────
        // Step 5: Parse the mDL DeviceResponse
        // ──────────────────────────────────────────────
        LOGGER.fine("Step 5: Parsing mDL DeviceResponse");
        CBORObject deviceResponse = CborUtils.parseDeviceResponse(decryptedBytes);
        CBORObject document = CborUtils.getFirstDocument(deviceResponse);
        String docType = CborUtils.getDocType(document);

        // ──────────────────────────────────────────────
        // Step 6: Verify the issuer signature
        // ──────────────────────────────────────────────
        LOGGER.fine("Step 6: Verifying issuer signature");
        verifyIssuerSignature(document);

        // ──────────────────────────────────────────────
        // Step 7: Verify the device signature
        // ──────────────────────────────────────────────
        LOGGER.fine("Step 7: Verifying device signature");
        verifyDeviceSignature(document, sessionTranscript, docType);

        // ──────────────────────────────────────────────
        // Step 8: Extract identity elements
        // ──────────────────────────────────────────────
        LOGGER.fine("Step 8: Extracting identity elements");
        Map<String, Object> elements = CborUtils.extractElements(document);

        LOGGER.info("Identity verification completed successfully. Elements: " + elements.size());

        return new IdentityVerificationResponseDto(true, docType, elements);
    }

    // ═══════════════════════════════════════════════════
    //  Private helper methods (one per step)
    // ═══════════════════════════════════════════════════

    /**
     * Parses the HPKE envelope from CBOR bytes.
     * Wraps CBOR parsing errors in a user-friendly exception.
     */
    private HpkeEnvelopeDto parseEnvelope(byte[] envelopeBytes) {
        try {
            return CborUtils.parseHpkeEnvelope(envelopeBytes);
        } catch (Exception e) {
            throw new IdentityVerificationException("Invalid HPKE envelope format: " + e.getMessage(), e);
        }
    }

    /**
     * Verifies that SHA-256(sessionTranscript) matches the infoHash from the HPKE envelope.
     * This ensures the session transcript was built correctly.
     */
    private void verifyInfoHash(byte[] sessionTranscript, byte[] expectedInfoHash) {
        byte[] computedHash = SessionTranscriptBuilder.computeHash(sessionTranscript);

        if (!MessageDigest.isEqual(computedHash, expectedInfoHash)) {
            String expected = HexUtils.encode(expectedInfoHash);
            String computed = HexUtils.encode(computedHash);
            throw new ValidationException(
                    "Session transcript hash mismatch. Expected: " + expected + ", Got: " + computed);
        }
        LOGGER.fine("Info hash matches — session transcript is correct");
    }

    /**
     * Decrypts the HPKE envelope using the server's private key.
     * In SAMPLE mode, loads the pre-decrypted plaintext from Apple sample data.
     */
    private byte[] decryptEnvelope(HpkeEnvelopeDto envelope, byte[] sessionTranscript) {
        // ── SAMPLE mode: bypass HPKE decryption ──
        if (config != null && config.isSampleMode()) {
            LOGGER.info("SAMPLE mode — loading pre-decrypted plaintext from Apple sample data");
            return loadSamplePlaintext();
        }

        // ── PRODUCTION mode: real HPKE decryption ──
        try {
            return HpkeUtils.decrypt(
                    envelope.getEncryptedData(),
                    getEffectivePrivateKey(),
                    sessionTranscript,
                    envelope.getPkEm()
            );
        } catch (Exception e) {
            throw new IdentityVerificationException("Failed to decrypt HPKE envelope: " + e.getMessage(), e);
        }
    }

    /**
     * Gets the effective private key: from setter (programmatic) or config (env var).
     */
    private byte[] getEffectivePrivateKey() {
        if (serverPrivateKey != null) {
            return serverPrivateKey;
        }
        if (config != null && config.getServerPrivateKey() != null) {
            return config.getServerPrivateKey();
        }
        throw new IdentityVerificationException("Server private key is not configured");
    }

    /**
     * Gets the effective IACA certificate: from setter (programmatic) or config (env var).
     */
    private byte[] getEffectiveIacaCertificate() {
        if (iacaCertificate != null) {
            return iacaCertificate;
        }
        if (config != null) {
            return config.getIacaCertificate();
        }
        return null;
    }

    /**
     * Loads the pre-decrypted plaintext from Apple's sample data file.
     * Used in SAMPLE mode when the private key is not available.
     *
     * @return the decrypted plaintext CBOR bytes
     */
    private byte[] loadSamplePlaintext() {
        String path = (config != null && config.getSamplePlaintextPath() != null)
                ? config.getSamplePlaintextPath()
                : "docs/identity_verification_sample/identity_verification_sample/sample/plaintext_topics.cbor";
        try {
            String hex = Files.readString(Paths.get(path)).trim();
            return HexUtils.decode(hex);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot load sample plaintext from: " + path, e);
        }
    }

    /**
     * Verifies the issuer signature using the IACA certificate chain.
     */
    private void verifyIssuerSignature(CBORObject document) {
        CBORObject issuerAuth = CborUtils.getIssuerAuth(document);
        boolean valid = SignatureVerifier.verifyIssuerSignature(issuerAuth, getEffectiveIacaCertificate());
        if (!valid) {
            throw new IdentityVerificationException("Issuer signature verification failed");
        }
    }

    /**
     * Verifies the device signature using the device key from the MSO.
     */
    private void verifyDeviceSignature(CBORObject document, byte[] sessionTranscript, String docType) {
        CBORObject issuerAuth = CborUtils.getIssuerAuth(document);
        CBORObject deviceKey = SignatureVerifier.extractDeviceKey(issuerAuth);
        CBORObject deviceSigned = CborUtils.getDeviceSigned(document);

        boolean valid = SignatureVerifier.verifyDeviceSignature(
                deviceSigned, sessionTranscript, docType, deviceKey);
        if (!valid) {
            throw new IdentityVerificationException("Device signature verification failed");
        }
    }

    // ═══════════════════════════════════════════════════
    //  Configuration setters (for DI or testing)
    // ═══════════════════════════════════════════════════

    /**
     * Sets the server's private key for HPKE decryption.
     *
     * @param serverPrivateKey PKCS#8 DER-encoded private key bytes
     */
    public void setServerPrivateKey(byte[] serverPrivateKey) {
        this.serverPrivateKey = serverPrivateKey;
    }

    /**
     * Sets the IACA root certificate for issuer signature verification.
     *
     * @param iacaCertificate DER-encoded X.509 certificate bytes
     */
    public void setIacaCertificate(byte[] iacaCertificate) {
        this.iacaCertificate = iacaCertificate;
    }
}
