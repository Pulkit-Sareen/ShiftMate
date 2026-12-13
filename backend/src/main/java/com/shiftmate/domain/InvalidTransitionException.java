package com.shiftmate.domain;

/** Thrown when code tries an illegal status change, e.g. COMPLETED -> APPLIED. */
public class InvalidTransitionException extends RuntimeException {
    public InvalidTransitionException(String message) {
        super(message);
    }
}
