package com.apple.wallet.exception;

/**
 * Exception thrown when a resource conflict occurs (e.g., duplicate).
 * Maps to HTTP 409 Conflict.
 */
public class ConflictException extends BusinessException {

    /**
     * Constructs a ConflictException with a message.
     *
     * @param message the detail message
     */
    public ConflictException(String message) {
        super(message, "CONFLICT");
    }
}
