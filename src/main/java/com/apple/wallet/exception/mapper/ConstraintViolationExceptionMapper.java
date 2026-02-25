package com.apple.wallet.exception.mapper;

import com.apple.wallet.model.dto.ErrorResponseDto;

import javax.validation.ConstraintViolation;
import javax.validation.ConstraintViolationException;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import javax.ws.rs.ext.ExceptionMapper;
import javax.ws.rs.ext.Provider;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * JAX-RS ExceptionMapper for ConstraintViolationException.
 * Maps Bean Validation errors to HTTP 400 Bad Request responses.
 */
@Provider
public class ConstraintViolationExceptionMapper implements ExceptionMapper<ConstraintViolationException> {

    private static final Logger LOGGER = Logger.getLogger(ConstraintViolationExceptionMapper.class.getName());

    @Override
    public Response toResponse(ConstraintViolationException exception) {
        LOGGER.log(Level.WARNING, "Validation error: {0}", exception.getMessage());

        List<String> details = exception.getConstraintViolations().stream()
                .map(this::formatViolation)
                .collect(Collectors.toList());

        var errorResponse = new ErrorResponseDto(
                Response.Status.BAD_REQUEST.getStatusCode(),
                "Validation failed",
                "VALIDATION_ERROR"
        );
        errorResponse.setDetails(details);

        return Response.status(Response.Status.BAD_REQUEST)
                .entity(errorResponse)
                .type(MediaType.APPLICATION_JSON)
                .build();
    }

    private String formatViolation(ConstraintViolation<?> violation) {
        return violation.getPropertyPath() + ": " + violation.getMessage();
    }
}
