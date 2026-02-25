package com.apple.wallet.exception;

/**
 * Exception thrown when an external service call fails.
 * Maps to HTTP 502 Bad Gateway.
 */
public class ExternalServiceException extends BusinessException {

    /**
     * Constructs an ExternalServiceException with a message.
     *
     * @param message the detail message
     */
    public ExternalServiceException(String message) {
        super(message, "EXTERNAL_SERVICE_ERROR");
    }

    /**
     * Constructs an ExternalServiceException with a message and cause.
     *
     * @param message the detail message
     * @param cause   the cause of the exception
     */
    public ExternalServiceException(String message, Throwable cause) {
        super(message, "EXTERNAL_SERVICE_ERROR", cause);
    }
}
