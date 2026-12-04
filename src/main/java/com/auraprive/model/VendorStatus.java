package com.auraprive.model;

/**
 * Type-safe enumeration for syndicate vendor fulfillment states.
 */
public enum VendorStatus {
    PENDING_ACCEPTANCE("Pending Vendor Acceptance"),
    ACCEPTED_ASSIGNED("Accepted & Team Assigned"),
    PERIMETER_SECURED("Airspace & Perimeter Secured"),
    DEPLOYED_ONSITE("Deployed On-Site"),
    DECLINED("Declined by Vendor");

    private final String label;

    VendorStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static VendorStatus fromLabel(String text) {
        if (text == null) {
            return PENDING_ACCEPTANCE;
        }
        for (VendorStatus status : values()) {
            if (status.label.equalsIgnoreCase(text.trim())) {
                return status;
            }
        }
        return PENDING_ACCEPTANCE;
    }
}