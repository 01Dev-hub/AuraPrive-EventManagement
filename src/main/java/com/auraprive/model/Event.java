package com.auraprive.model;

import com.auraprive.exception.ExclusiveAccessException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * Abstract base domain entity representing a private bespoke engagement in Aura Privé.
 * <p>
 * Implements {@link SecuredEntity} to enforce security clearance contracts and encapsulates
 * shared attributes across polymorphic subclasses ({@link GalaEvent} and {@link SummitEvent}),
 * including vendor fulfillment status, sovereign escrow settlement, Royal Access Pass vouchers,
 * and encrypted concierge notes.
 * </p>
 */
public abstract class Event implements SecuredEntity {

    protected int id;
    protected int clientId;
    protected String clientName;
    protected String title;
    protected String venue;
    protected String date;
    protected String securityLevel;
    protected int vipGuests;
    protected String vendorStatus;
    protected String claimedByVendor;

    // Review 2: Sovereign Escrow billing, voucher code, and encrypted dispatch log
    protected PaymentStatus paymentStatus;
    protected String transactionRef;
    protected String voucherCode;
    protected String conciergeNotes;

    /**
     * Full constructor used when hydrating persisted database records with resolved client names.
     *
     * @param id            unique database primary key
     * @param clientId      foreign key referencing the commissioning patron
     * @param clientName    display name of the commissioning patron
     * @param title         engagement title
     * @param venue         heritage palace or sanctuary location
     * @param date          scheduled date in ISO format (YYYY-MM-DD)
     * @param securityLevel approved clearance protocol label
     * @param vipGuests     number of verified VIP attendees (1–500)
     */
    public Event(int id, int clientId, String clientName, String title, String venue,
                 String date, String securityLevel, int vipGuests) {
        this.id = id;
        this.clientId = clientId;
        this.clientName = (clientName != null && !clientName.trim().isEmpty()) ? clientName : "Verified Patron";
        this.title = title;
        this.venue = venue;
        this.date = date;
        this.securityLevel = securityLevel;
        this.vipGuests = vipGuests;
        this.vendorStatus = VendorStatus.PENDING_ACCEPTANCE.getLabel();
        this.claimedByVendor = null;
        this.paymentStatus = PaymentStatus.UNPAID_DEPOSIT;
        this.transactionRef = "PENDING";
        this.voucherCode = "UNISSUED";
        this.conciergeNotes = "Standard sovereign perimeter protocol active.";
    }

    /**
     * Overloaded constructor omitting explicit client name resolution.
     */
    public Event(int id, int clientId, String title, String venue, String date,
                 String securityLevel, int vipGuests) {
        this(id, clientId, "Verified Patron", title, venue, date, securityLevel, vipGuests);
    }

    /**
     * Overloaded constructor defaulting to primary patron ID {@code 1}.
     */
    public Event(int id, String title, String venue, String date, String securityLevel, int vipGuests) {
        this(id, 1, "Verified Patron", title, venue, date, securityLevel, vipGuests);
    }

    /**
     * Constructor for newly commissioned engagements prior to database ID assignment.
     */
    public Event(String title, String venue, String date, String securityLevel, int vipGuests) {
        this(0, 1, "Verified Patron", title, venue, date, securityLevel, vipGuests);
    }

    /**
     * Computes the total logistics and retainer fee using subclass-specific pricing rules.
     *
     * @return calculated logistics fee in USD
     */
    public abstract double calculateBaseLogisticsFee();

    /**
     * Returns the event architecture code (e.g., {@code GALA} or {@code SUMMIT}).
     *
     * @return uppercase event type code
     */
    public abstract String getEventType();

    /**
     * Maps the subclass event type code to its type-safe {@link EventType} enum constant.
     *
     * @return corresponding {@link EventType}
     */
    public EventType getEventTypeEnum() {
        return EventType.fromString(getEventType());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getSecurityClearance() {
        return securityLevel;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean verifyAccess() {
        return SecurityClearance.isValid(securityLevel) && title != null && !title.trim().isEmpty();
    }

    /**
     * Validates structural integrity of an event record (title, venue, ISO date format,
     * clearance protocol allow-list, and guest capacity bounds).
     *
     * @throws ExclusiveAccessException if any field violates domain rules
     */
    public void validatePayload() throws ExclusiveAccessException {
        if (title == null || title.trim().length() < 3) {
            throw new ExclusiveAccessException("Engagement title must be at least 3 characters.");
        }
        if (venue == null || venue.trim().length() < 3) {
            throw new ExclusiveAccessException("Sanctuary venue location is required.");
        }
        if (date == null || date.trim().isEmpty()) {
            throw new ExclusiveAccessException("Scheduled engagement date is required.");
        }
        try {
            LocalDate.parse(date.trim());
        } catch (DateTimeParseException e) {
            throw new ExclusiveAccessException("Invalid date format. Expected YYYY-MM-DD.");
        }
        if (!SecurityClearance.isValid(securityLevel)) {
            throw new ExclusiveAccessException("Unrecognized security clearance protocol: " + securityLevel);
        }
        if (vipGuests < 1 || vipGuests > 500) {
            throw new ExclusiveAccessException("VIP guest count must be between 1 and 500.");
        }
    }

    /**
     * Enforces future-or-present date checks exclusively when creating a new booking,
     * allowing historical seeded records to remain readable.
     *
     * @throws ExclusiveAccessException if payload validation fails or date is in the past
     */
    public void validateNewBooking() throws ExclusiveAccessException {
        validatePayload();
        LocalDate parsedDate = LocalDate.parse(date.trim());
        if (parsedDate.isBefore(LocalDate.now())) {
            throw new ExclusiveAccessException("Engagement date cannot be in the past: " + date);
        }
    }

    /**
     * Escapes HTML special characters to prevent Cross-Site Scripting (XSS) in JSP/HTML views.
     *
     * @param input raw user-supplied string
     * @return HTML-safe escaped string
     */
    public static String escapeHtml(String input) {
        if (input == null) {
            return "";
        }
        return input.replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;")
                    .replace("\"", "&quot;")
                    .replace("'", "&#39;");
    }

    // --- Standard Getters & Setters ---

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getClientId() { return clientId; }
    public void setClientId(int clientId) { this.clientId = clientId; }

    public String getClientName() { return clientName; }
    public void setClientName(String clientName) { this.clientName = clientName; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getVenue() { return venue; }
    public void setVenue(String venue) { this.venue = venue; }

    public String getDate() { return date; }
    public void setDate(String date) { this.date = date; }

    public String getSecurityLevel() { return securityLevel; }
    public void setSecurityLevel(String securityLevel) { this.securityLevel = securityLevel; }

    public int getVipGuests() { return vipGuests; }
    public void setVipGuests(int vipGuests) { this.vipGuests = vipGuests; }

    public String getVendorStatus() { return vendorStatus; }
    public void setVendorStatus(String vendorStatus) { this.vendorStatus = vendorStatus; }

    public VendorStatus getVendorStatusEnum() {
        return VendorStatus.fromLabel(vendorStatus);
    }

    public String getClaimedByVendor() { return claimedByVendor; }
    public void setClaimedByVendor(String claimedByVendor) { this.claimedByVendor = claimedByVendor; }

    public PaymentStatus getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(PaymentStatus paymentStatus) { this.paymentStatus = paymentStatus; }

    public String getPaymentStatusLabel() {
        return paymentStatus != null ? paymentStatus.getLabel() : PaymentStatus.UNPAID_DEPOSIT.getLabel();
    }

    public String getTransactionRef() { return transactionRef; }
    public void setTransactionRef(String transactionRef) { this.transactionRef = transactionRef; }

    public String getVoucherCode() { return voucherCode; }
    public void setVoucherCode(String voucherCode) { this.voucherCode = voucherCode; }

    public String getConciergeNotes() { return conciergeNotes; }
    public void setConciergeNotes(String conciergeNotes) { this.conciergeNotes = conciergeNotes; }
}