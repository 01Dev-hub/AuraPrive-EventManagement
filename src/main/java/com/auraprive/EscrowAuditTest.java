package com.auraprive;

import com.auraprive.dao.EventDAO;
import com.auraprive.exception.ExclusiveAccessException;
import com.auraprive.model.Event;
import com.auraprive.model.GalaEvent;
import com.auraprive.model.PaymentStatus;

/**
 * Standalone Escrow & Boundary Audit Test verifying Royal Access Pass voucher
 * formatting, payment enum transitions, and VIP delegate capacity guards.
 */
public class EscrowAuditTest {

    public static void main(String[] args) throws Exception {
        System.out.println("============================================================");
        System.out.println("   AURA PRIVÉ — ESCROW & BOUNDARY AUDIT VERIFICATION");
        System.out.println("============================================================");

        EventDAO dao = new EventDAO();

        // 1. Verify Royal Access Pass voucher format after escrow settlement
        String voucher = dao.settleEventPayment(1, 1, 115000.0, "Sovereign UPI / QR", "UTR2026TEST01");
        if (!voucher.startsWith("PASS-AP-001")) {
            throw new AssertionError("Unexpected voucher format: " + voucher);
        }

        // 2. Verify PaymentStatus enum resolution for settled vouchers
        if (PaymentStatus.fromLabel("Settled - Royal Pass Issued") != PaymentStatus.SETTLED_WITH_VOUCHER) {
            throw new AssertionError("PaymentStatus enum mismatch for settled voucher label.");
        }

        // 3. Verify upper VIP guest capacity boundary (>500 rejected)
        boolean oversizeRejected = false;
        try {
            Event oversize = new GalaEvent("Oversize Gala", "Taj Lake Palace", "2027-09-10", "Maximum Discretion", 550);
            oversize.validateNewBooking();
        } catch (ExclusiveAccessException e) {
            oversizeRejected = true;
        }
        if (!oversizeRejected) {
            throw new AssertionError("Guest capacity upper bound (>500) was not enforced.");
        }

        // 4. Verify lower VIP guest capacity boundary (<=0 rejected)
        boolean zeroRejected = false;
        try {
            Event empty = new GalaEvent("Empty Gala", "Rambagh Palace", "2027-09-12", "Maximum Discretion", 0);
            empty.validateNewBooking();
        } catch (ExclusiveAccessException e) {
            zeroRejected = true;
        }
        if (!zeroRejected) {
            throw new AssertionError("Guest capacity lower bound (<=0) was not enforced.");
        }

        System.out.println(" [PASS] Royal Pass Voucher Generated: " + voucher);
        System.out.println(" [PASS] Guest Capacity Guards (1-500) Enforced");
        System.out.println("============================================================\n");
    }
}