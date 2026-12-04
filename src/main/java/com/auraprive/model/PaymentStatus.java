package com.auraprive.model;

/**
 * Type-safe enumeration for Sovereign Escrow & Invoice settlement lifecycle.
 */
public enum PaymentStatus {
    UNPAID_DEPOSIT("Awaiting Escrow Deposit"),
    ESCROW_SECURED("Escrow Secured in Vault"),
    SETTLED_WITH_VOUCHER("Settled - Royal Pass Issued");

    private final String label;

    PaymentStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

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