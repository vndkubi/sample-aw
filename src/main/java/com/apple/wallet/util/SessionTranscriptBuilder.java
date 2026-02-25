package com.apple.wallet.util;

import com.upokecenter.cbor.CBORObject;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.logging.Logger;

/**
 * Builds the CBOR-encoded session transcript for Apple Wallet identity verification.
 *
 * <p>The session transcript is used as the "info" parameter for HPKE decryption
 * and for verifying the device signature. Its structure follows a modified
 * version of ISO 18013-5 section 9.1.5.1:
 *
 * <pre>
 * SessionTranscript = [
 *     nil,            // DeviceEngagementBytes (not used)
 *     nil,            // EReaderKeyBytes (not used)
 *     AppleHandover   // Custom Apple handover
 * ]
 *
 * AppleHandover = [
 *     "AppleIdentityPresentment_1.0",   // Version string
 *     nonce,                             // The app-provided nonce (bytes)
 *     merchantId,                        // Merchant ID (text string)
 *     teamId,                            // Team ID (text string)
 *     pkRHash                            // SHA256 hash of recipient public key (bytes)
 * ]
 * </pre>
 */
public final class SessionTranscriptBuilder {

    private static final Logger LOGGER = Logger.getLogger(SessionTranscriptBuilder.class.getName());

    /** The version string used in the Apple handover structure. */
    private static final String HANDOVER_VERSION = "AppleIdentityPresentment_1.0";

    private SessionTranscriptBuilder() {
        // Utility class — no instances allowed
    }

    /**
     * Builds the session transcript as CBOR-encoded bytes.
     *
     * @param nonce      the nonce bytes from the identity request
     * @param merchantId the merchant ID string
     * @param teamId     the team ID string
     * @param pkRHash    the SHA256 hash of the recipient's uncompressed public key (bytes)
     * @return the CBOR-encoded session transcript bytes
     */
    public static byte[] build(byte[] nonce, String merchantId, String teamId, byte[] pkRHash) {
        LOGGER.fine("Building session transcript");

        // Step 1: Build the AppleHandover array
        // AppleHandover = ["AppleIdentityPresentment_1.0", nonce, merchantId, teamId, pkRHash]
        CBORObject appleHandover = CBORObject.NewArray();
        appleHandover.Add(HANDOVER_VERSION);
        appleHandover.Add(nonce);
        appleHandover.Add(merchantId);
        appleHandover.Add(teamId);
        appleHandover.Add(pkRHash);

        // Step 2: Build the SessionTranscript array
        // SessionTranscript = [nil, nil, AppleHandover]
        CBORObject sessionTranscript = CBORObject.NewArray();
        sessionTranscript.Add(CBORObject.Null);   // DeviceEngagementBytes = nil
        sessionTranscript.Add(CBORObject.Null);   // EReaderKeyBytes = nil
        sessionTranscript.Add(appleHandover);      // AppleHandover

        // Step 3: Encode to CBOR bytes
        byte[] encoded = sessionTranscript.EncodeToBytes();
        LOGGER.fine("Session transcript built. Size: " + encoded.length + " bytes");
        return encoded;
    }

    /**
     * Computes the SHA-256 hash of the session transcript.
     *
     * <p>This hash should match the "infoHash" in the HPKE envelope params.
     *
     * @param sessionTranscriptBytes the CBOR-encoded session transcript
     * @return the SHA-256 hash (32 bytes)
     */
    public static byte[] computeHash(byte[] sessionTranscriptBytes) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return digest.digest(sessionTranscriptBytes);
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 is always available in Java
            throw new RuntimeException("SHA-256 not available", e);
        }
    }
}
