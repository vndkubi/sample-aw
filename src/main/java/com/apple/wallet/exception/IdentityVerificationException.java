package com.apple.wallet.exception;

/**
 * Exception thrown when identity verification fails.
 * Maps to HTTP 400 Bad Request.
 *
 * <p>Covers failures such as:
 * <ul>
 *   <li>Invalid HPKE envelope format</li>
 *   <li>Session transcript hash mismatch</li>
 *   <li>HPKE decryption failure</li>
 *   <li>Issuer signature verification failure</li>
 *   <li>Device signature verification failure</li>
 * </ul>
 */
public class IdentityVerificationException extends BusinessException {

    /**
     * Constructs an IdentityVerificationException with a message.
     *
     * @param message the detail message
     */
    public IdentityVerificationException(String message) {
        super(message, "IDENTITY_VERIFICATION_ERROR");
    }

    /**
     * Constructs an IdentityVerificationException with a message and cause.
     *
     * @param message the detail message
     * @param cause   the cause of the exception
     */
    public IdentityVerificationException(String message, Throwable cause) {
        super(message, "IDENTITY_VERIFICATION_ERROR", cause);
    }
}
