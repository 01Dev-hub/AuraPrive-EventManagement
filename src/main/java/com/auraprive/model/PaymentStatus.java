package com.auraprive.model;

/**
 * Type-safe enumeration tracking Sovereign Escrow settlement and Royal Access Pass issuance.
 */
public enum PaymentStatus {
    UNPAID_DEPOSIT("Awaiting Escrow Deposit"),
    ESCROW_SECURED("Escrow Secured in Vault"),
    SETTLED_WITH_VOUCHER("Settled - Royal Pass Issued");

    private final String label;

    PaymentStatus(String label) {
        this.label = label;
    }

    /** Returns the display label persisted in {@code payment_status}. */
    public String getLabel() {
        return label;
    }

    /**
     * Parses a status string or enum constant name into a {@link PaymentStatus}.
     *
     * @param text raw payment status text
     * @return matching {@link PaymentStatus}, defaulting to {@link #UNPAID_DEPOSIT}
     */
    public static PaymentStatus fromLabel(String text) {
        if (text == null) {
            return UNPAID_DEPOSIT;
        }
        for (PaymentStatus status : values()) {
            if (status.label.equalsIgnoreCase(text.trim()) || status.name().equalsIgnoreCase(text.trim())) {
                return status;
            }
        }
        return UNPAID_DEPOSIT;
    }
}