package com.routealert.exceptions;

/**
 * Thrown when an unauthenticated or unauthorized user attempts a protected operation.
 */
public class UnauthorizedAccessException extends RuntimeException {

    public UnauthorizedAccessException(String message) {
        super(message);
    }
}
