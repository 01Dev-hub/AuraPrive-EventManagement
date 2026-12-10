package com.auraprive.model;

/**
 * Polymorphic {@link Event} subclass modeling Closed-Door Sovereign Summits.
 * <p>
 * Computes logistics fees using a $40,000.00 base retainer, $2,200.00 per delegate,
 * plus an additional $15,000.00 zero-airspace lockdown surcharge when booked under
 * {@link SecurityClearance#MAXIMUM_DISCRETION}.
 * </p>
 */
public class SummitEvent extends Event {
    public static final double BASE_RETAINER_USD = 40000.0;
    public static final double PER_VIP_GUEST_USD = 2200.0;
    public static final double AIRSPACE_LOCKDOWN_SURCHARGE_USD = 15000.0;

    /** Full constructor with resolved client display name. */
    public SummitEvent(int eventId, int clientId, String clientName, String eventTitle,
                       String venueLocation, String eventDate, String securityLevel, int expectedDelegates) {
        super(eventId, clientId, clientName, eventTitle, venueLocation, eventDate, securityLevel, expectedDelegates);
    }

    /** Overloaded constructor with explicit client ID. */
    public SummitEvent(int eventId, int clientId, String eventTitle,
                       String venueLocation, String eventDate, String securityLevel, int expectedDelegates) {
        super(eventId, clientId, eventTitle, venueLocation, eventDate, securityLevel, expectedDelegates);
    }

    /** Overloaded constructor for seeded records. */
    public SummitEvent(int eventId, String eventTitle,
                       String venueLocation, String eventDate, String securityLevel, int expectedDelegates) {
        super(eventId, eventTitle, venueLocation, eventDate, securityLevel, expectedDelegates);
    }

    /** Constructor for commissioning a new Sovereign Summit prior to ID assignment. */
    public SummitEvent(String eventTitle, String venueLocation, String eventDate,
                       String securityLevel, int expectedDelegates) {
        super(eventTitle, venueLocation, eventDate, securityLevel, expectedDelegates);
    }

    /**
     * Calculates Sovereign Summit logistics fee including conditional airspace surcharge.
     *
     * @return total summit fee in USD
     */
    @Override
    public double calculateBaseLogisticsFee() {
        double base = BASE_RETAINER_USD + (getVipGuests() * PER_VIP_GUEST_USD);
        if (SecurityClearance.MAXIMUM_DISCRETION.getLabel().equalsIgnoreCase(getSecurityLevel())) {
            base += AIRSPACE_LOCKDOWN_SURCHARGE_USD;
        }
        return base;
    }

    @Override
    public String getEventType() {
        return EventType.SUMMIT.getCode();
    }
}