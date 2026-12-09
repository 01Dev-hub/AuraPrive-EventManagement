package com.auraprive.exception;

/**
 * Custom checked domain exception enforcing security clearance contracts,
 * single-client venue date locking, and input validation across Aura Privé.
 */
public class ExclusiveAccessException extends Exception {

    private static final long serialVersionUID = 1L;

    /**
     * Constructs a new security or validation exception with a descriptive reason.
     *
     * @param message detail message explaining the policy or validation violation
     */
    public ExclusiveAccessException(String message) {
        super(message);
    }

    /**
     * Constructs a new exception wrapping an underlying cause.
     *
     * @param message detail message
     * @param cause   root cause throwable
     */
    public ExclusiveAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}