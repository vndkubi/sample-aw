package com.apple.wallet.controller;

import com.apple.wallet.exception.ValidationException;
import com.apple.wallet.logic.IdentityVerificationLogic;
import com.apple.wallet.model.dto.IdentityVerificationRequestDto;
import com.apple.wallet.model.dto.IdentityVerificationResponseDto;

import javax.inject.Inject;
import javax.ws.rs.Consumes;
import javax.ws.rs.POST;
import javax.ws.rs.Path;
import javax.ws.rs.Produces;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import java.util.logging.Logger;

/**
 * REST controller for Apple Wallet identity verification.
 *
 * <p>Endpoint: POST /api/identity/verify
 *
 * <p>The iOS app sends a nonce and HPKE envelope (from PKIdentityDocument.encryptedData)
 * to this endpoint. The server decrypts, verifies signatures, and returns
 * the verified identity elements (e.g., name, date of birth, My Number).
 *
 * <p>See: <a href="https://developer.apple.com/documentation/passkit/verifying-wallet-identity-requests">
 * Apple Docs: Verifying Wallet identity requests</a>
 */
@Path("/identity")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class IdentityVerificationController {

    private static final Logger LOGGER = Logger.getLogger(IdentityVerificationController.class.getName());

    @Inject
    private IdentityVerificationLogic identityVerificationLogic;

    /**
     * Default constructor for CDI.
     */
    public IdentityVerificationController() {
    }

    /**
     * Constructor for testing (allows injecting the logic manually).
     *
     * @param identityVerificationLogic the identity verification logic
     */
    public IdentityVerificationController(IdentityVerificationLogic identityVerificationLogic) {
        this.identityVerificationLogic = identityVerificationLogic;
    }

    /**
     * Verifies an Apple Wallet identity response.
     *
     * <p>Request body:
     * <pre>
     * {
     *   "nonce": "964c3e56a06061fa...",       (hex-encoded nonce)
     *   "hpkeEnvelope": "a3696...",           (hex-encoded CBOR HPKE envelope)
     *   "merchantId": "your-merchant-id",
     *   "teamId": "your-team-id"
     * }
     * </pre>
     *
     * <p>Response body (200 OK):
     * <pre>
     * {
     *   "verified": true,
     *   "docType": "org.iso.18013.5.1.mDL",
     *   "elements": {
     *     "org.iso.18013.5.1:family_name": "Tanaka",
     *     "org.iso.18013.5.1:given_name": "Taro",
     *     "org.iso.18013.5.1:birth_date": "1990-01-01",
     *     ...
     *   }
     * }
     * </pre>
     *
     * @param request the verification request
     * @return 200 OK with verified identity elements, or 400 if verification fails
     */
    @POST
    @Path("/verify")
    public Response verifyIdentity(IdentityVerificationRequestDto request) {
        LOGGER.info("Received identity verification request");

        // Validate required fields
        validateRequest(request);

        // Delegate to business logic
        IdentityVerificationResponseDto response = identityVerificationLogic.verifyIdentity(request);

        LOGGER.info("Identity verification successful");
        return Response.ok(response).build();
    }

    /**
     * Validates the incoming request has all required fields.
     *
     * @param request the request to validate
     * @throws ValidationException if any required field is missing
     */
    private void validateRequest(IdentityVerificationRequestDto request) {
        if (request == null) {
            throw new ValidationException("Request body is required");
        }
        requireNonBlank(request.getNonce(), "Nonce");
        requireNonBlank(request.getHpkeEnvelope(), "HPKE envelope");
        requireNonBlank(request.getMerchantId(), "Merchant ID");
        requireNonBlank(request.getTeamId(), "Team ID");
    }

    /**
     * Asserts that a string field is not null, empty, or blank.
     *
     * @param value     the field value to check
     * @param fieldName the human-readable field name (used in the error message)
     * @throws ValidationException if the value is null or blank
     */
    private void requireNonBlank(String value, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            throw new ValidationException(fieldName + " is required");
        }
    }
}
