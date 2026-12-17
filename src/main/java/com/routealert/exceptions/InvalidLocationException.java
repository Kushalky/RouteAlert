package com.routealert.exceptions;

/**
 * Thrown when geographic coordinates or location descriptions are invalid or out of range.
 */
public class InvalidLocationException extends RuntimeException {

    public InvalidLocationException(String message) {
        super(message);
    }
}
