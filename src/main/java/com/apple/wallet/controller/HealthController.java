package com.apple.wallet.controller;

import javax.ws.rs.GET;
import javax.ws.rs.Path;
import javax.ws.rs.Produces;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import java.util.Map;

/**
 * Health check endpoint for application monitoring.
 */
@Path("/health")
@Produces(MediaType.APPLICATION_JSON)
public class HealthController {

    /**
     * Returns the health status of the application.
     *
     * @return health status response
     */
    @GET
    public Response health() {
        var status = Map.of(
                "status", "UP",
                "application", "apple-wallet",
                "version", "1.0.0-SNAPSHOT"
        );
        return Response.ok(status).build();
    }
}
