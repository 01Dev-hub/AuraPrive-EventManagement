package com.auraprive.model;

/**
 * Type-safe allow-list enumeration of approved security clearance protocols.
 */
public enum SecurityClearance {
    MAXIMUM_DISCRETION("Maximum Discretion"),
    DIPLOMATIC_TIER("Diplomatic Tier"),
    SOVEREIGN_PROTOCOL("Sovereign Protocol"),
    CONFIDENTIAL("Confidential");

    private final String label;

    SecurityClearance(String label) {
        this.label = label;
    }

    /** Returns the display label persisted in {@code exclusive_events.security_level}. */
    public String getLabel() {
        return label;
    }

    /**
     * Validates whether the provided string matches an approved clearance tier.
     *
     * @param input candidate security clearance label
     * @return {@code true} if valid, {@code false} otherwise
     */
    public static boolean isValid(String input) {
        if (input == null || input.trim().isEmpty()) {
            return false;
        }
        String normalized = input.trim();
        for (SecurityClearance clearance : values()) {
            if (clearance.label.equalsIgnoreCase(normalized)) {
                return true;
            }
        }
        return false;
    }
}