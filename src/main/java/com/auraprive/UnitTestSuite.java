package com.auraprive;

import com.auraprive.dao.DBConfig;
import com.auraprive.dao.EventDAO;
import com.auraprive.exception.ExclusiveAccessException;
import com.auraprive.model.*;

/**
 * Automated 10-Point Unit & Security Regression Suite for Review 2 Evaluation.
 */
public class UnitTestSuite {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        System.out.println("============================================================");
        System.out.println("   AURA PRIVÉ — AUTOMATED UNIT & SECURITY TEST SUITE (10)");
        System.out.println("============================================================");

        testGalaPolymorphicFee();
        testSummitAirspaceSurcharge();
        testPastDateBookingGuard();
        testDoubleBookingConflictGuard();
        testGenericRegistryClearanceGuard();
        testTypeSafeEnums();
        testSha256AndAuthentication();
        testXssHtmlSanitization();
        testExternalizedDbConfig();
        testInvalidEscrowRefRejection();

        System.out.println("------------------------------------------------------------");
        System.out.printf("   TEST SUMMARY: %d PASSED | %d FAILED (TOTAL: %d)%n", passed, failed, (passed + failed));
        System.out.println("============================================================\n");

        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void assertTrue(String testName, boolean condition) {
        if (condition) {
            passed++;
            System.out.println(" [PASS] " + testName);
        } else {
            failed++;
            System.err.println(" [FAIL] " + testName);
        }
    }

    private static void testGalaPolymorphicFee() {
        Event gala = new GalaEvent("Solstice Gala", "Taj Lake Palace, Udaipur", "2027-05-15", "Maximum Discretion", 60);
        assertTrue("1. GalaEvent Polymorphic Fee ($25k + 60*$1.5k = $115,000)",
                Math.abs(gala.calculateBaseLogisticsFee() - 115000.0) < 0.01);
    }

    private static void testSummitAirspaceSurcharge() {
        Event summit = new SummitEvent("Sovereign Summit", "Umaid Bhawan Palace, Jodhpur", "2027-06-20", "Maximum Discretion", 40);
        assertTrue("2. SummitEvent Airspace Lock Surcharge ($40k + 40*$2.2k + $15k = $143,000)",
                Math.abs(summit.calculateBaseLogisticsFee() - 143000.0) < 0.01);
    }

    private static void testPastDateBookingGuard() {
        boolean threw = false;
        try {
            Event past = new GalaEvent("Past Gala", "Rambagh Palace", "2020-01-01", "Maximum Discretion", 25);
            past.validateNewBooking();
        } catch (ExclusiveAccessException e) {
            threw = true;
        }
        assertTrue("3. Past-Date Booking Rejection (ExclusiveAccessException)", threw);
    }

    private static void testDoubleBookingConflictGuard() {
        EventDAO dao = new EventDAO();
        boolean available = dao.isVenueAvailable("Taj Lake Palace, Udaipur", "2026-12-31", 0);
        assertTrue("4. Single-Client Double-Booking Prevention on Seeded Date", !available);
    }

    private static void testGenericRegistryClearanceGuard() {
        VIPRegistry<Event> registry = new VIPRegistry<>();
        boolean rejectedInvalid = false;
        try {
            Event bad = new GalaEvent("Unverified", "Unknown", "2027-08-10", "UNAPPROVED_TIER", 10);
            registry.register(bad);
        } catch (ExclusiveAccessException e) {
            rejectedInvalid = true;
        }
        assertTrue("5. Bounded Generic VIPRegistry<T> Clearance Guard", rejectedInvalid);
    }

    private static void testTypeSafeEnums() {
        boolean ok = EventType.fromString("SUMMIT") == EventType.SUMMIT
                && SecurityClearance.isValid("Diplomatic Tier")
                && PaymentStatus.fromLabel("Settled - Royal Pass Issued") == PaymentStatus.SETTLED_WITH_VOUCHER
                && VendorStatus.fromLabel("Accepted & Team Assigned") == VendorStatus.ACCEPTED_ASSIGNED;
        assertTrue("6. Type-Safe Java Enums (EventType, Clearance, Payment, Vendor)", ok);
    }

    private static void testSha256AndAuthentication() {
        EventDAO dao = new EventDAO();
        EventDAO.UserAccount admin = dao.authenticateUser("admin@pro.abc", "123456");
        EventDAO.UserAccount wrong = dao.authenticateUser("admin@pro.abc", "wrongpass");
        assertTrue("7. SHA-256 Credential Hashing & Role Authentication",
                admin != null && "ADMIN".equals(admin.role) && wrong == null);
    }

    private static void testXssHtmlSanitization() {
        String sanitized = Event.escapeHtml("<script>alert('xss')</script>");
        assertTrue("8. XSS HTML Output Escaping in Domain Model",
                !sanitized.contains("<script>") && sanitized.contains("&lt;script&gt;"));
    }

    private static void testExternalizedDbConfig() {
        assertTrue("9. Externalized DBConfig JDBC Driver & URL Resolution",
                "com.mysql.cj.jdbc.Driver".equals(DBConfig.getDriver()) && DBConfig.getUrl().contains("auraprive_db"));
    }

    private static void testInvalidEscrowRefRejection() {
        EventDAO dao = new EventDAO();
        boolean rejected = false;
        try {
            dao.settleEventPayment(1, 1, 115000.0, "UPI", "12");
        } catch (ExclusiveAccessException e) {
            rejected = true;
        }
        assertTrue("10. Escrow Payment Short/Blank Reference Guard", rejected);
    }
}