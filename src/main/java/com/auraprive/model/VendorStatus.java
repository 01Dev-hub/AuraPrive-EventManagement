package com.auraprive.model;

/**
 * Type-safe enumeration representing syndicate vendor operational fulfillment states.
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

    /** Returns the human-readable status label stored in {@code vendor_status}. */
    public String getLabel() {
        return label;
    }

    /**
     * Maps a database status string to its corresponding {@link VendorStatus} constant.
     *
     * @param text raw status string
     * @return matching {@link VendorStatus}, defaulting to {@link #PENDING_ACCEPTANCE}
     */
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