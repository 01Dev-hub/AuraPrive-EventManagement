package com.auraprive.model;

/**
 * Type-safe enumeration of approved security clearance protocols.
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

    public String getLabel() {
        return label;
    }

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