package com.apple.wallet.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link IdentityVerificationException}.
 */
@DisplayName("IdentityVerificationException Tests")
class IdentityVerificationExceptionTest {

    @Test
    @DisplayName("constructor - message only - sets message and error code")
    void constructor_messageOnly_setsMessageAndErrorCode() {
        // Arrange & Act
        var ex = new IdentityVerificationException("Test message");

        // Assert
        assertEquals("Test message", ex.getMessage());
        assertEquals("IDENTITY_VERIFICATION_ERROR", ex.getErrorCode());
    }

    @Test
    @DisplayName("constructor - message and cause - sets both")
    void constructor_messageAndCause_setsBoth() {
        // Arrange
        var cause = new RuntimeException("root cause");

        // Act
        var ex = new IdentityVerificationException("Verification failed", cause);

        // Assert
        assertEquals("Verification failed", ex.getMessage());
        assertEquals("IDENTITY_VERIFICATION_ERROR", ex.getErrorCode());
        assertSame(cause, ex.getCause());
    }
}
