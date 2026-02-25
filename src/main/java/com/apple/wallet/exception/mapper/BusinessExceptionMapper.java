package com.apple.wallet.exception.mapper;

import com.apple.wallet.exception.BusinessException;
import com.apple.wallet.model.dto.ErrorResponseDto;

import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import javax.ws.rs.ext.ExceptionMapper;
import javax.ws.rs.ext.Provider;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JAX-RS ExceptionMapper for BusinessException.
 * Maps business exceptions to appropriate HTTP responses.
 */
@Provider
public class BusinessExceptionMapper implements ExceptionMapper<BusinessException> {

    private static final Logger LOGGER = Logger.getLogger(BusinessExceptionMapper.class.getName());

    @Override
    public Response toResponse(BusinessException exception) {
        LOGGER.log(Level.WARNING, "Business exception: {0}", exception.getMessage());

        var status = mapToHttpStatus(exception);
        var errorResponse = new ErrorResponseDto(
                status.getStatusCode(),
                exception.getMessage(),
                exception.getErrorCode()
        );

        return Response.status(status)
                .entity(errorResponse)
                .type(MediaType.APPLICATION_JSON)
                .build();
    }

    private Response.Status mapToHttpStatus(BusinessException exception) {
        var errorCode = exception.getErrorCode();
        switch (errorCode) {
            case "RESOURCE_NOT_FOUND":
                return Response.Status.NOT_FOUND;
            case "VALIDATION_ERROR":
                return Response.Status.BAD_REQUEST;
            case "CONFLICT":
                return Response.Status.CONFLICT;
            case "IDENTITY_VERIFICATION_ERROR":
                return Response.Status.BAD_REQUEST;
            case "EXTERNAL_SERVICE_ERROR":
                return Response.Status.BAD_GATEWAY;
            default:
                return Response.Status.INTERNAL_SERVER_ERROR;
        }
    }
}
