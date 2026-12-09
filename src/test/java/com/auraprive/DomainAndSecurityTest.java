package com.auraprive;

import com.auraprive.dao.DBConfig;
import com.auraprive.dao.EventDAO;
import com.auraprive.dao.UserDAO;
import com.auraprive.exception.ExclusiveAccessException;
import com.auraprive.model.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JUnit 5 suite verifying domain OOP polymorphism, validation boundaries,
 * generics, enums, XSS output sanitization, configuration loading, and salted SHA-256 auth.
 */
public class DomainAndSecurityTest {

    private final EventDAO eventDAO = new EventDAO();
    private final List<String> createdTestUsers = new ArrayList<>();

    private String futureDate(int daysAhead) {
        return LocalDate.now().plusDays(daysAhead).toString();
    }

    @AfterEach
    void cleanupCreatedUsers() {
        for (String email : createdTestUsers) {
            eventDAO.deleteUserByEmail(email);
        }
        createdTestUsers.clear();
    }

    @Test
    void galaEventComputesPolymorphicFee() {
        Event gala = new GalaEvent("Solstice Gala", "Taj Lake Palace, Udaipur",
                futureDate(30), "Maximum Discretion", 60);
        assertEquals(115000.0, gala.calculateBaseLogisticsFee(), 0.01);
        assertEquals(EventType.GALA, gala.getEventTypeEnum());
    }

    @Test
    void summitEventAppliesAirspaceSurchargeOnlyUnderMaximumDiscretion() {
        Event maxDiscretionSummit = new SummitEvent("Sovereign Summit", "Umaid Bhawan Palace, Jodhpur",
                futureDate(40), "Maximum Discretion", 40);
        Event diplomaticSummit = new SummitEvent("Diplomatic Summit", "Umaid Bhawan Palace, Jodhpur",
                futureDate(45), "Diplomatic Tier", 40);

        assertEquals(143000.0, maxDiscretionSummit.calculateBaseLogisticsFee(), 0.01);
        assertEquals(128000.0, diplomaticSummit.calculateBaseLogisticsFee(), 0.01);
        assertEquals(EventType.SUMMIT, maxDiscretionSummit.getEventTypeEnum());
    }

    @Test
    void validateNewBookingRejectsPastDates() {
        String yesterday = LocalDate.now().minusDays(1).toString();
        Event pastEvent = new GalaEvent("Past Gala", "Rambagh Palace", yesterday, "Maximum Discretion", 25);
        assertThrows(ExclusiveAccessException.class, pastEvent::validateNewBooking);
    }

    @Test
    void validateNewBookingEnforcesGuestCapacityBounds() {
        Event zeroGuests = new GalaEvent("Empty Gala", "Rambagh Palace", futureDate(20), "Maximum Discretion", 0);
        Event oversize = new GalaEvent("Oversize Gala", "Rambagh Palace", futureDate(21), "Maximum Discretion", 501);
        Event validMin = new GalaEvent("Private Dinner", "Rambagh Palace", futureDate(22), "Maximum Discretion", 1);
        Event validMax = new GalaEvent("Grand Banquet", "Rambagh Palace", futureDate(23), "Maximum Discretion", 500);

        assertThrows(ExclusiveAccessException.class, zeroGuests::validateNewBooking);
        assertThrows(ExclusiveAccessException.class, oversize::validateNewBooking);
        assertDoesNotThrow(validMin::validateNewBooking);
        assertDoesNotThrow(validMax::validateNewBooking);
    }

    @Test
    void vipRegistryAcceptsVerifiedAndRejectsUnapprovedClearance() throws Exception {
        VIPRegistry<Event> registry = new VIPRegistry<>();
        Event valid = new GalaEvent("Verified Gala", "Taj Lake Palace", futureDate(35), "Sovereign Protocol", 20);
        Event invalid = new GalaEvent("Unverified Gala", "Unknown Hall", futureDate(36), "UNAPPROVED_TIER", 10);

        registry.register(valid);
        assertEquals(1, registry.size());
        assertThrows(ExclusiveAccessException.class, () -> registry.register(invalid));
    }

    @Test
    void typeSafeEnumsResolveExpectedConstants() {
        assertEquals(EventType.SUMMIT, EventType.fromString("SUMMIT"));
        assertTrue(SecurityClearance.isValid("Diplomatic Tier"));
        assertFalse(SecurityClearance.isValid("OPEN_PUBLIC"));
        assertEquals(PaymentStatus.SETTLED_WITH_VOUCHER, PaymentStatus.fromLabel("Settled - Royal Pass Issued"));
        assertEquals(VendorStatus.ACCEPTED_ASSIGNED, VendorStatus.fromLabel("Accepted & Team Assigned"));
    }

    @Test
    void escapeHtmlNeutralizesScriptInjection() {
        String escaped = Event.escapeHtml("<script>alert(\"xss\" & '1')</script>");
        assertFalse(escaped.contains("<script>"));
        assertTrue(escaped.contains("&lt;script&gt;"));
        assertTrue(escaped.contains("&quot;xss&quot;"));
        assertTrue(escaped.contains("&#39;1&#39;"));
    }

    @Test
    void dbConfigResolvesDriverUrlAndDemoPasscode() {
        assertEquals("com.mysql.cj.jdbc.Driver", DBConfig.getDriver());
        assertTrue(DBConfig.getUrl().contains("auraprive_db"));
        assertNotNull(DBConfig.getDemoPasscode());
        assertFalse(DBConfig.getDemoPasscode().isEmpty());
    }

    @Test
    void saltedSha256GeneratesUniqueSaltsAndVerifiesCorrectly() {
        String hash1 = UserDAO.hashPasswordSalted("Sovereign#2026");
        String hash2 = UserDAO.hashPasswordSalted("Sovereign#2026");

        assertTrue(hash1.contains(":"));
        assertNotEquals(hash1, hash2, "Random salts must produce unique hashes for identical passwords.");
        assertTrue(UserDAO.verifyPassword("Sovereign#2026", hash1));
        assertTrue(UserDAO.verifyPassword("Sovereign#2026", hash2));
        assertFalse(UserDAO.verifyPassword("WrongPasscode", hash1));
    }

    @Test
    void userRegistrationAuthenticationAndPasswordRotationRoundTrip() throws Exception {
        String email = "junit.user." + System.nanoTime() + "@vault.test";
        createdTestUsers.add(email);

        EventDAO.UserAccount created = eventDAO.registerNewUser(
                email, "Initial#99", "CLIENT", "JUnit Patron", "Sovereign Founders Circle");
        assertNotNull(created);
        assertTrue(created.passwordHash.contains(":"), "New accounts must use salted SHA-256.");

        assertNotNull(eventDAO.authenticateUser(email, "Initial#99"));
        assertNull(eventDAO.authenticateUser(email, "Wrong#00"));

        eventDAO.updateUserPassword(email, "Initial#99", "Rotated#88");
        assertNull(eventDAO.authenticateUser(email, "Initial#99"));
        assertNotNull(eventDAO.authenticateUser(email, "Rotated#88"));
    }
}