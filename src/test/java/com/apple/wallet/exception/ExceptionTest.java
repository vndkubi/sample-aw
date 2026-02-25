package com.apple.wallet.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for exception classes.
 */
@DisplayName("Exception Tests")
class ExceptionTest {

    @Test
    @DisplayName("ResourceNotFoundException - with message - has correct error code")
    void resourceNotFoundException_withMessage_hasCorrectErrorCode() {
        // Act
        var exception = new ResourceNotFoundException("Wallet not found");

        // Assert
        assertEquals("Wallet not found", exception.getMessage());
        assertEquals("RESOURCE_NOT_FOUND", exception.getErrorCode());
    }

    @Test
    @DisplayName("ResourceNotFoundException - with type and id - formats message correctly")
    void resourceNotFoundException_withTypeAndId_formatsMessageCorrectly() {
        // Act
        var exception = new ResourceNotFoundException("Wallet", 123L);

        // Assert
        assertEquals("Wallet not found with id: 123", exception.getMessage());
        assertEquals("RESOURCE_NOT_FOUND", exception.getErrorCode());
    }

    @Test
    @DisplayName("ValidationException - with message - has correct error code")
    void validationException_withMessage_hasCorrectErrorCode() {
        // Act
        var exception = new ValidationException("Invalid input");

        // Assert
        assertEquals("Invalid input", exception.getMessage());
        assertEquals("VALIDATION_ERROR", exception.getErrorCode());
    }

    @Test
    @DisplayName("ExternalServiceException - with message and cause - preserves both")
    void externalServiceException_withMessageAndCause_preservesBoth() {
        // Arrange
        var cause = new RuntimeException("Connection refused");

        // Act
        var exception = new ExternalServiceException("Service unavailable", cause);

        // Assert
        assertEquals("Service unavailable", exception.getMessage());
        assertEquals("EXTERNAL_SERVICE_ERROR", exception.getErrorCode());
        assertEquals(cause, exception.getCause());
    }

    @Test
    @DisplayName("ConflictException - with message - has correct error code")
    void conflictException_withMessage_hasCorrectErrorCode() {
        // Act
        var exception = new ConflictException("Duplicate wallet");

        // Assert
        assertEquals("Duplicate wallet", exception.getMessage());
        assertEquals("CONFLICT", exception.getErrorCode());
    }
}
