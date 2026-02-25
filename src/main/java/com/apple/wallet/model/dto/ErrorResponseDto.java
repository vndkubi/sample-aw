package com.apple.wallet.model.dto;

import java.io.Serializable;
import java.util.List;

/**
 * Generic error response DTO for REST API errors.
 */
public class ErrorResponseDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private int status;
    private String message;
    private String errorCode;
    private List<String> details;

    /**
     * Default constructor.
     */
    public ErrorResponseDto() {
    }

    /**
     * Constructs an error response with status and message.
     *
     * @param status  HTTP status code
     * @param message error message
     */
    public ErrorResponseDto(int status, String message) {
        this.status = status;
        this.message = message;
    }

    /**
     * Constructs an error response with status, message, and error code.
     *
     * @param status    HTTP status code
     * @param message   error message
     * @param errorCode application-specific error code
     */
    public ErrorResponseDto(int status, String message, String errorCode) {
        this.status = status;
        this.message = message;
        this.errorCode = errorCode;
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public void setErrorCode(String errorCode) {
        this.errorCode = errorCode;
    }

    public List<String> getDetails() {
        return details;
    }

    public void setDetails(List<String> details) {
        this.details = details;
    }
}
