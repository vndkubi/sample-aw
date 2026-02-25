package com.apple.wallet.exception;

/**
 * Exception thrown when business validation fails.
 * Maps to HTTP 400 Bad Request.
 */
public class ValidationException extends BusinessException {

    /**
     * Constructs a ValidationException with a message.
     *
     * @param message the detail message
     */
    public ValidationException(String message) {
        super(message, "VALIDATION_ERROR");
    }

    /**
     * Constructs a ValidationException with a message and cause.
     *
     * @param message the detail message
     * @param cause   the cause of the exception
     */
    public ValidationException(String message, Throwable cause) {
        super(message, "VALIDATION_ERROR", cause);
    }
}
