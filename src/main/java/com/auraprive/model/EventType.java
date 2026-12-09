package com.auraprive.model;

/**
 * Type-safe enumeration of bespoke event architectures supported by Aura Privé.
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

    /** Returns the database storage code ({@code GALA} or {@code SUMMIT}). */
    public String getCode() {
        return code;
    }

    /** Returns the human-readable luxury architecture title. */
    public String getDisplayName() {
        return displayName;
    }

    /**
     * Parses a raw string into an {@link EventType}, defaulting to {@link #GALA}.
     *
     * @param value raw event type string
     * @return matching {@link EventType}
     */
    public static EventType fromString(String value) {
        if (value != null && value.trim().equalsIgnoreCase("SUMMIT")) {
            return SUMMIT;
        }
        return GALA;
    }
}