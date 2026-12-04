package com.auraprive.model;

public class SummitEvent extends Event {

    public SummitEvent(int eventId, int clientId, String clientName, String eventTitle,
                       String venueLocation, String eventDate, String securityLevel, int expectedDelegates) {
        super(eventId, clientId, clientName, eventTitle, venueLocation, eventDate, securityLevel, expectedDelegates);
    }

    public SummitEvent(int eventId, int clientId, String eventTitle,
                       String venueLocation, String eventDate, String securityLevel, int expectedDelegates) {
        super(eventId, clientId, eventTitle, venueLocation, eventDate, securityLevel, expectedDelegates);
    }

    public SummitEvent(int eventId, String eventTitle,
                       String venueLocation, String eventDate, String securityLevel, int expectedDelegates) {
        super(eventId, eventTitle, venueLocation, eventDate, securityLevel, expectedDelegates);
    }

    public SummitEvent(String eventTitle, String venueLocation, String eventDate,
                       String securityLevel, int expectedDelegates) {
        super(eventTitle, venueLocation, eventDate, securityLevel, expectedDelegates);
    }

    @Override
    public double calculateBaseLogisticsFee() {
        double airspaceSurcharge = SecurityClearance.MAXIMUM_DISCRETION.getLabel().equalsIgnoreCase(securityLevel)
                ? 15000.0 : 0.0;
        return 40000.0 + (2200.0 * vipGuests) + airspaceSurcharge;
    }

    @Override
    public String getEventType() {
        return EventType.SUMMIT.getCode();
    }
}