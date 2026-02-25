package com.apple.wallet.exception;

/**
 * Base exception for all business logic exceptions in the application.
 * All custom business exceptions should extend this class.
 */
public abstract class BusinessException extends RuntimeException {

    private final String errorCode;

    /**
     * Constructs a new BusinessException with message and error code.
     *
     * @param message   the detail message
     * @param errorCode the application-specific error code
     */
    protected BusinessException(String message, String errorCode) {
        super(message);
        this.errorCode = errorCode;
    }

    /**
     * Constructs a new BusinessException with message, error code, and cause.
     *
     * @param message   the detail message
     * @param errorCode the application-specific error code
     * @param cause     the cause of the exception
     */
    protected BusinessException(String message, String errorCode, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    /**
     * Gets the application-specific error code.
     *
     * @return the error code
     */
    public String getErrorCode() {
        return errorCode;
    }
}
