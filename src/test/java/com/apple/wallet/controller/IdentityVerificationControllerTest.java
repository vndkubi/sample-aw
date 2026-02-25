package com.apple.wallet.controller;

import com.apple.wallet.exception.IdentityVerificationException;
import com.apple.wallet.exception.ValidationException;
import com.apple.wallet.logic.IdentityVerificationLogic;
import com.apple.wallet.model.dto.IdentityVerificationRequestDto;
import com.apple.wallet.model.dto.IdentityVerificationResponseDto;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.ws.rs.core.Response;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link IdentityVerificationController}.
 *
 * <p>Tests cover:
 * <ul>
 *   <li>Request validation (missing/empty fields)</li>
 *   <li>Successful verification — delegates to logic and returns 200</li>
 *   <li>Logic exception propagation</li>
 * </ul>
 */
@DisplayName("IdentityVerificationController Tests")
@ExtendWith(MockitoExtension.class)
class IdentityVerificationControllerTest {

    @Mock
    private IdentityVerificationLogic identityVerificationLogic;

    private IdentityVerificationController controller;

    @BeforeEach
    void setUp() {
        controller = new IdentityVerificationController(identityVerificationLogic);
    }

    // ──────────────────────────────────────────────
    //  Happy path tests
    // ──────────────────────────────────────────────

    @Test
    @DisplayName("verifyIdentity - valid request - returns 200 OK with response")
    void verifyIdentity_validRequest_returns200OkWithResponse() {
        // Arrange
        var request = createValidRequest();
        Map<String, Object> elements = new LinkedHashMap<>();
        elements.put("org.iso.18013.5.1:family_name", "Tanaka");
        elements.put("org.iso.18013.5.1:given_name", "Taro");

        var expectedResponse = new IdentityVerificationResponseDto(
                true, "org.iso.18013.5.1.mDL", elements);
        when(identityVerificationLogic.verifyIdentity(any())).thenReturn(expectedResponse);

        // Act
        Response response = controller.verifyIdentity(request);

        // Assert
        assertEquals(200, response.getStatus());
        assertNotNull(response.getEntity());

        var responseDto = (IdentityVerificationResponseDto) response.getEntity();
        assertTrue(responseDto.isVerified());
        assertEquals("org.iso.18013.5.1.mDL", responseDto.getDocType());
        assertEquals(2, responseDto.getElements().size());
        assertEquals("Tanaka", responseDto.getElements().get("org.iso.18013.5.1:family_name"));
    }

    @Test
    @DisplayName("verifyIdentity - valid request - delegates to logic exactly once")
    void verifyIdentity_validRequest_delegatesToLogicExactlyOnce() {
        // Arrange
        var request = createValidRequest();
        when(identityVerificationLogic.verifyIdentity(any()))
                .thenReturn(new IdentityVerificationResponseDto(true, "mDL", new LinkedHashMap<>()));

        // Act
        controller.verifyIdentity(request);

        // Assert
        verify(identityVerificationLogic, times(1)).verifyIdentity(request);
    }

    // ──────────────────────────────────────────────
    //  Request validation tests
    // ──────────────────────────────────────────────

    @Test
    @DisplayName("verifyIdentity - null request - throws ValidationException")
    void verifyIdentity_nullRequest_throwsValidationException() {
        // Act & Assert
        ValidationException ex = assertThrows(ValidationException.class,
                () -> controller.verifyIdentity(null));
        assertTrue(ex.getMessage().contains("Request body is required"));
    }

    @Test
    @DisplayName("verifyIdentity - missing nonce - throws ValidationException")
    void verifyIdentity_missingNonce_throwsValidationException() {
        // Arrange
        var request = createValidRequest();
        request.setNonce(null);

        // Act & Assert
        ValidationException ex = assertThrows(ValidationException.class,
                () -> controller.verifyIdentity(request));
        assertTrue(ex.getMessage().contains("Nonce is required"));
    }

    @Test
    @DisplayName("verifyIdentity - empty nonce - throws ValidationException")
    void verifyIdentity_emptyNonce_throwsValidationException() {
        // Arrange
        var request = createValidRequest();
        request.setNonce("   ");

        // Act & Assert
        ValidationException ex = assertThrows(ValidationException.class,
                () -> controller.verifyIdentity(request));
        assertTrue(ex.getMessage().contains("Nonce is required"));
    }

    @Test
    @DisplayName("verifyIdentity - missing hpkeEnvelope - throws ValidationException")
    void verifyIdentity_missingHpkeEnvelope_throwsValidationException() {
        // Arrange
        var request = createValidRequest();
        request.setHpkeEnvelope(null);

        // Act & Assert
        ValidationException ex = assertThrows(ValidationException.class,
                () -> controller.verifyIdentity(request));
        assertTrue(ex.getMessage().contains("HPKE envelope is required"));
    }

    @Test
    @DisplayName("verifyIdentity - empty hpkeEnvelope - throws ValidationException")
    void verifyIdentity_emptyHpkeEnvelope_throwsValidationException() {
        // Arrange
        var request = createValidRequest();
        request.setHpkeEnvelope("");

        // Act & Assert
        ValidationException ex = assertThrows(ValidationException.class,
                () -> controller.verifyIdentity(request));
        assertTrue(ex.getMessage().contains("HPKE envelope is required"));
    }

    @Test
    @DisplayName("verifyIdentity - missing merchantId - throws ValidationException")
    void verifyIdentity_missingMerchantId_throwsValidationException() {
        // Arrange
        var request = createValidRequest();
        request.setMerchantId(null);

        // Act & Assert
        ValidationException ex = assertThrows(ValidationException.class,
                () -> controller.verifyIdentity(request));
        assertTrue(ex.getMessage().contains("Merchant ID is required"));
    }

    @Test
    @DisplayName("verifyIdentity - empty merchantId - throws ValidationException")
    void verifyIdentity_emptyMerchantId_throwsValidationException() {
        // Arrange
        var request = createValidRequest();
        request.setMerchantId("   ");

        // Act & Assert
        ValidationException ex = assertThrows(ValidationException.class,
                () -> controller.verifyIdentity(request));
        assertTrue(ex.getMessage().contains("Merchant ID is required"));
    }

    @Test
    @DisplayName("verifyIdentity - missing teamId - throws ValidationException")
    void verifyIdentity_missingTeamId_throwsValidationException() {
        // Arrange
        var request = createValidRequest();
        request.setTeamId(null);

        // Act & Assert
        ValidationException ex = assertThrows(ValidationException.class,
                () -> controller.verifyIdentity(request));
        assertTrue(ex.getMessage().contains("Team ID is required"));
    }

    @Test
    @DisplayName("verifyIdentity - empty teamId - throws ValidationException")
    void verifyIdentity_emptyTeamId_throwsValidationException() {
        // Arrange
        var request = createValidRequest();
        request.setTeamId("  ");

        // Act & Assert
        ValidationException ex = assertThrows(ValidationException.class,
                () -> controller.verifyIdentity(request));
        assertTrue(ex.getMessage().contains("Team ID is required"));
    }

    // ──────────────────────────────────────────────
    //  Exception propagation tests
    // ──────────────────────────────────────────────

    @Test
    @DisplayName("verifyIdentity - logic throws IdentityVerificationException - propagates")
    void verifyIdentity_logicThrowsException_propagates() {
        // Arrange
        var request = createValidRequest();
        when(identityVerificationLogic.verifyIdentity(any()))
                .thenThrow(new IdentityVerificationException("Decryption failed"));

        // Act & Assert
        assertThrows(IdentityVerificationException.class,
                () -> controller.verifyIdentity(request));
    }

    @Test
    @DisplayName("verifyIdentity - logic throws ValidationException - propagates")
    void verifyIdentity_logicThrowsValidationException_propagates() {
        // Arrange
        var request = createValidRequest();
        when(identityVerificationLogic.verifyIdentity(any()))
                .thenThrow(new ValidationException("Hash mismatch"));

        // Act & Assert
        assertThrows(ValidationException.class,
                () -> controller.verifyIdentity(request));
    }

    // ──────────────────────────────────────────────
    //  Helper methods
    // ──────────────────────────────────────────────

    /**
     * Creates a valid request DTO with all required fields populated.
     */
    private IdentityVerificationRequestDto createValidRequest() {
        return new IdentityVerificationRequestDto(
                "964c3e56a06061fa213fce2ba73217a6d359c2e65d44ec6b5b94f9c57eeeb3c0",
                "a369616c676f726974686d6d4150504c452d48504b452d7631",
                "PassKit_Identity_Test_Merchant_ID",
                "PassKit_Identity_Test_Team_ID"
        );
    }
}
