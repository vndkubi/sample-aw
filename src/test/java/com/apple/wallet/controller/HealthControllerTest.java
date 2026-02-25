package com.apple.wallet.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.ws.rs.core.Response;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for HealthController.
 */
@DisplayName("HealthController Tests")
class HealthControllerTest {

    private final HealthController healthController = new HealthController();

    @Test
    @DisplayName("health - returns UP status")
    void health_returnsUpStatus() {
        // Act
        Response response = healthController.health();

        // Assert
        assertEquals(200, response.getStatus());
        assertNotNull(response.getEntity());

        @SuppressWarnings("unchecked")
        Map<String, String> entity = (Map<String, String>) response.getEntity();
        assertEquals("UP", entity.get("status"));
        assertEquals("apple-wallet", entity.get("application"));
    }
}
