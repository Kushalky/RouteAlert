package com.routealert.exceptions;

/**
 * Wraps low-level JDBC SQLExceptions without leaking database credentials or internals.
 */
public class DatabaseOperationException extends RuntimeException {

    public DatabaseOperationException(String message, Throwable cause) {
        super(message, cause);
    }

    public DatabaseOperationException(String message) {
        super(message);
    }
}
