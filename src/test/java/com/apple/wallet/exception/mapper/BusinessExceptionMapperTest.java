package com.apple.wallet.exception.mapper;

import com.apple.wallet.exception.ConflictException;
import com.apple.wallet.exception.ExternalServiceException;
import com.apple.wallet.exception.ResourceNotFoundException;
import com.apple.wallet.exception.ValidationException;
import com.apple.wallet.model.dto.ErrorResponseDto;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.ws.rs.core.Response;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for BusinessExceptionMapper.
 */
@DisplayName("BusinessExceptionMapper Tests")
class BusinessExceptionMapperTest {

    private BusinessExceptionMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new BusinessExceptionMapper();
    }

    @Test
    @DisplayName("toResponse - ResourceNotFoundException - returns 404")
    void toResponse_resourceNotFound_returns404() {
        // Arrange
        var exception = new ResourceNotFoundException("Not found");

        // Act
        Response response = mapper.toResponse(exception);

        // Assert
        assertEquals(404, response.getStatus());
        var errorDto = (ErrorResponseDto) response.getEntity();
        assertEquals("RESOURCE_NOT_FOUND", errorDto.getErrorCode());
    }

    @Test
    @DisplayName("toResponse - ValidationException - returns 400")
    void toResponse_validationException_returns400() {
        // Arrange
        var exception = new ValidationException("Invalid");

        // Act
        Response response = mapper.toResponse(exception);

        // Assert
        assertEquals(400, response.getStatus());
    }

    @Test
    @DisplayName("toResponse - ConflictException - returns 409")
    void toResponse_conflictException_returns409() {
        // Arrange
        var exception = new ConflictException("Duplicate");

        // Act
        Response response = mapper.toResponse(exception);

        // Assert
        assertEquals(409, response.getStatus());
    }

    @Test
    @DisplayName("toResponse - ExternalServiceException - returns 502")
    void toResponse_externalServiceException_returns502() {
        // Arrange
        var exception = new ExternalServiceException("Service down");

        // Act
        Response response = mapper.toResponse(exception);

        // Assert
        assertEquals(502, response.getStatus());
    }
}
