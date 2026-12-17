package com.routealert.exceptions;

/**
 * Thrown when a submitted disruption report matches an existing active/pending report nearby.
 */
public class DuplicateReportException extends RuntimeException {

    public DuplicateReportException(String message) {
        super(message);
    }
}
