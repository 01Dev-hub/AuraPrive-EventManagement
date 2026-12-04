package com.auraprive.model;

public class GalaEvent extends Event {

    public GalaEvent(int eventId, int clientId, String clientName, String eventTitle,
                     String venueLocation, String eventDate, String securityLevel, int expectedVipGuests) {
        super(eventId, clientId, clientName, eventTitle, venueLocation, eventDate, securityLevel, expectedVipGuests);
    }

    public GalaEvent(int eventId, int clientId, String eventTitle,
                     String venueLocation, String eventDate, String securityLevel, int expectedVipGuests) {
        super(eventId, clientId, eventTitle, venueLocation, eventDate, securityLevel, expectedVipGuests);
    }

    public GalaEvent(int eventId, String eventTitle,
                     String venueLocation, String eventDate, String securityLevel, int expectedVipGuests) {
        super(eventId, eventTitle, venueLocation, eventDate, securityLevel, expectedVipGuests);
    }

    public GalaEvent(String eventTitle, String venueLocation, String eventDate,
                     String securityLevel, int expectedVipGuests) {
        super(eventTitle, venueLocation, eventDate, securityLevel, expectedVipGuests);
    }

    @Override
    public double calculateBaseLogisticsFee() {
        return 25000.0 + (1500.0 * vipGuests);
    }

    @Override
    public String getEventType() {
        return EventType.GALA.getCode();
    }
}