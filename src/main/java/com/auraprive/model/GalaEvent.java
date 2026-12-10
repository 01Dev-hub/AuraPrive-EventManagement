package com.auraprive.model;

/**
 * Polymorphic {@link Event} subclass modeling Royal Heritage Galas.
 * <p>
 * Computes logistics fees using a $25,000.00 base sanctuary retainer plus
 * $1,500.00 per verified VIP guest.
 * </p>
 */
public class GalaEvent extends Event {

    public static final double BASE_RETAINER_USD = 25000.0;
    public static final double PER_VIP_GUEST_USD = 1500.0;

    /** Full constructor with resolved client display name. */
    public GalaEvent(int eventId, int clientId, String clientName, String eventTitle,
                     String venueLocation, String eventDate, String securityLevel, int expectedVipGuests) {
        super(eventId, clientId, clientName, eventTitle, venueLocation, eventDate, securityLevel, expectedVipGuests);
    }

    /** Overloaded constructor with explicit client ID. */
    public GalaEvent(int eventId, int clientId, String eventTitle,
                     String venueLocation, String eventDate, String securityLevel, int expectedVipGuests) {
        super(eventId, clientId, eventTitle, venueLocation, eventDate, securityLevel, expectedVipGuests);
    }

    /** Overloaded constructor for seeded records. */
    public GalaEvent(int eventId, String eventTitle,
                     String venueLocation, String eventDate, String securityLevel, int expectedVipGuests) {
        super(eventId, eventTitle, venueLocation, eventDate, securityLevel, expectedVipGuests);
    }

    /** Constructor for commissioning a new Royal Gala prior to ID assignment. */
    public GalaEvent(String eventTitle, String venueLocation, String eventDate,
                     String securityLevel, int expectedVipGuests) {
        super(eventTitle, venueLocation, eventDate, securityLevel, expectedVipGuests);
    }

    /**
     * Calculates Royal Gala logistics fee: {@code $25,000 + ($1,500 * vipGuests)}.
     *
     * @return total gala fee in USD
     */
    @Override
    public double calculateBaseLogisticsFee() {
        return BASE_RETAINER_USD + (getVipGuests() * PER_VIP_GUEST_USD);
    }

    @Override
    public String getEventType() {
        return EventType.GALA.getCode();
    }
}