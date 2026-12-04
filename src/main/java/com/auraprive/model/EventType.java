package com.auraprive.model;

/**
 * Type-safe enumeration of bespoke event architectures.
 */
public enum EventType {
    GALA("GALA", "Royal Heritage Gala"),
    SUMMIT("SUMMIT", "Closed-Door Sovereign Summit");

    private final String code;
    private final String displayName;

    EventType(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public String getCode() {
        return code;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static EventType fromString(String value) {
        if (value != null && value.trim().equalsIgnoreCase("SUMMIT")) {
            return SUMMIT;
        }
        return GALA;
    }
}