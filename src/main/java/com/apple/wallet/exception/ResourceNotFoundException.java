package com.apple.wallet.exception;

/**
 * Exception thrown when a requested resource is not found.
 * Maps to HTTP 404 Not Found.
 */
public class ResourceNotFoundException extends BusinessException {

    /**
     * Constructs a ResourceNotFoundException with a message.
     *
     * @param message the detail message
     */
    public ResourceNotFoundException(String message) {
        super(message, "RESOURCE_NOT_FOUND");
    }

    /**
     * Constructs a ResourceNotFoundException for a specific resource type and ID.
     *
     * @param resourceType the type of resource
     * @param id           the resource identifier
     */
    public ResourceNotFoundException(String resourceType, Object id) {
        super(resourceType + " not found with id: " + id, "RESOURCE_NOT_FOUND");
    }
}
