package com.auraprive;

import com.auraprive.dao.DatabaseConnection;
import org.junit.jupiter.api.BeforeAll;
import java.sql.Connection;
import java.sql.SQLException;

import com.auraprive.dao.EventDAO;
import com.auraprive.exception.ExclusiveAccessException;
import com.auraprive.model.Event;
import com.auraprive.model.GalaEvent;
import com.auraprive.model.PaymentStatus;
import com.auraprive.model.VendorStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;


/**
 * Isolated JUnit 5 persistence, Escrow audit, and multi-threaded concurrency tests.
 * Creates temporary future-dated bookings and cleans up all records in {@code @AfterEach}.
 */
public class EventAndEscrowDAOTest {

    private final EventDAO eventDAO = new EventDAO();
    private final List<Integer> createdEventIds = Collections.synchronizedList(new ArrayList<>());

@BeforeAll
    static void reportActiveDatabaseBackend() {
        try (Connection conn = DatabaseConnection.getConnection()) {
            String product = conn.getMetaData().getDatabaseProductName();
            String version = conn.getMetaData().getDatabaseProductVersion();
            System.out.println("[TEST ENV] DB mode: " + product + " " + version + " (LIVE JDBC)");
        } catch (SQLException e) {
            System.out.println("[TEST ENV] DB mode: In-Memory Fallback (MariaDB unreachable)");
        }
    }

    private Event createTempEvent(int daysAhead, String venuePrefix) throws Exception {
        String uniqueVenue = venuePrefix + " Sanctuary " + System.nanoTime();
        String futureDate = LocalDate.now().plusDays(daysAhead).toString();
        GalaEvent event = new GalaEvent("JUnit Gala " + daysAhead, uniqueVenue, futureDate, "Maximum Discretion", 30);
        event.setClientId(1);
        int id = eventDAO.registerEvent(event);
        assertTrue(id > 0, "Expected positive generated event ID.");
        createdEventIds.add(id);
        return event;
    }

    @AfterEach
    void tearDownTempEvents() {
        synchronized (createdEventIds) {
            for (int id : createdEventIds) {
                eventDAO.cancelEvent(id);
            }
            createdEventIds.clear();
        }
    }

    

    @Test
    void preventsDoubleBookingSameVenueAndDate() throws Exception {
        Event first = createTempEvent(50, "Taj");
        assertFalse(eventDAO.isVenueAvailable(first.getVenue(), first.getDate(), 0));

        Event duplicate = new GalaEvent("Conflicting Gala", first.getVenue(), first.getDate(), "Diplomatic Tier", 20);
        duplicate.setClientId(2);
        assertThrows(ExclusiveAccessException.class, () -> eventDAO.registerEvent(duplicate));
    }

    @Test
    void settlesEscrowIssuesRoyalPassVoucherAndRecordsLedgerEntry() throws Exception {
        Event temp = createTempEvent(55, "Udaipur");
        String txRef = "UTR-JUNIT-" + (System.nanoTime() % 100000);

        String voucher = eventDAO.settleEventPayment(
                temp.getId(), temp.getClientId(), temp.calculateBaseLogisticsFee(), "Sovereign QR / Wire Escrow", txRef);

        String expectedPrefix = String.format("PASS-AP-%03d-UDA", temp.getId());
        assertEquals(expectedPrefix, voucher);

        Event reloaded = eventDAO.getEventById(temp.getId());
        assertNotNull(reloaded);
        assertEquals(PaymentStatus.SETTLED_WITH_VOUCHER, reloaded.getPaymentStatus());
        assertEquals(voucher, reloaded.getVoucherCode());
        assertEquals(txRef.toUpperCase(), reloaded.getTransactionRef());

        boolean ledgerRecorded = eventDAO.getAllPayments().stream()
                .anyMatch(p -> Integer.valueOf(temp.getId()).equals(p.get("event_id"))
                        && voucher.equals(p.get("voucher_code")));
        assertTrue(ledgerRecorded, "Expected settled escrow row in event_payments ledger.");
    }

    @Test
    void rejectsShortOrBlankEscrowTransactionReference() throws Exception {
        Event temp = createTempEvent(60, "Jodhpur");
        assertThrows(ExclusiveAccessException.class,
                () -> eventDAO.settleEventPayment(temp.getId(), 1, 50000.0, "UPI", "12"));
        assertThrows(ExclusiveAccessException.class,
                () -> eventDAO.settleEventPayment(temp.getId(), 1, 50000.0, "UPI", "   "));
    }

    @Test
    void enforcesSingleVendorExclusivityLock() throws Exception {
        Event temp = createTempEvent(65, "Jaipur");
        eventDAO.updateVendorFulfillment(temp.getId(), VendorStatus.ACCEPTED_ASSIGNED.getLabel(), "ven@pro.abc");

        Event claimed = eventDAO.getEventById(temp.getId());
        assertNotNull(claimed);
        assertEquals("ven@pro.abc", claimed.getClaimedByVendor());

        assertThrows(ExclusiveAccessException.class,
                () -> eventDAO.updateVendorFulfillment(temp.getId(), VendorStatus.DEPLOYED_ONSITE.getLabel(), "other.vendor@pro.abc"));
    }

    @Test
    void updatesProtocolGuestsAndConciergeNotes() throws Exception {
        Event temp = createTempEvent(70, "Falaknuma");
        eventDAO.updateEventProtocolAndGuests(temp.getId(), "Sovereign Protocol", 75);
        eventDAO.addConciergeNote(temp.getId(), "CLIENT", "Helipad perimeter check confirmed.");

        Event updated = eventDAO.getEventById(temp.getId());
        assertNotNull(updated);
        assertEquals("Sovereign Protocol", updated.getSecurityLevel());
        assertEquals(75, updated.getVipGuests());
        assertTrue(updated.getConciergeNotes().contains("[CLIENT] Helipad perimeter check confirmed."));
    }

    @Test
    void cancelEventRemovesRecordAndReleasesVenueDateLock() throws Exception {
        Event temp = createTempEvent(75, "Mysore");
        int id = temp.getId();

        eventDAO.cancelEvent(id);
        createdEventIds.remove(Integer.valueOf(id));

        assertNull(eventDAO.getEventById(id));
        assertTrue(eventDAO.isVenueAvailable(temp.getVenue(), temp.getDate(), 0));
    }

    @Test
    void concurrentBookingSameVenueAndDateAllowsOnlyOneWinner() throws Exception {
        String sharedVenue = "Concurrent Palace " + System.nanoTime();
        String sharedDate = LocalDate.now().plusDays(90).toString();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch startGate = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger(0);
        AtomicInteger conflicts = new AtomicInteger(0);

        Callable<Void> task = () -> {
            startGate.await();
            GalaEvent ev = new GalaEvent("Race Gala", sharedVenue, sharedDate, "Maximum Discretion", 25);
            ev.setClientId(1);
            try {
                int id = eventDAO.registerEvent(ev);
                createdEventIds.add(id);
                successes.incrementAndGet();
            } catch (ExclusiveAccessException e) {
                conflicts.incrementAndGet();
            }
            return null;
        };

        Future<Void> f1 = pool.submit(task);
        Future<Void> f2 = pool.submit(task);
        startGate.countDown();
        f1.get(5, TimeUnit.SECONDS);
        f2.get(5, TimeUnit.SECONDS);
        pool.shutdownNow();

        assertEquals(1, successes.get(), "Exactly one thread must win the venue date lock.");
        assertEquals(1, conflicts.get(), "Exactly one thread must be rejected with ExclusiveAccessException.");
    }

    @Test
    void concurrentVendorClaimAllowsOnlyOneVendor() throws Exception {
        Event temp = createTempEvent(95, "ConcurrentVendor");
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch startGate = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger(0);
        AtomicInteger rejections = new AtomicInteger(0);

        String[] vendors = {"alpha.vendor@pro.abc", "beta.vendor@pro.abc"};
        List<Future<Void>> futures = new ArrayList<>();
        for (String vendorEmail : vendors) {
            futures.add(pool.submit(() -> {
                startGate.await();
                try {
                    eventDAO.updateVendorFulfillment(temp.getId(), VendorStatus.ACCEPTED_ASSIGNED.getLabel(), vendorEmail);
                    successes.incrementAndGet();
                } catch (ExclusiveAccessException e) {
                    rejections.incrementAndGet();
                }
                return null;
            }));
        }

        startGate.countDown();
        for (Future<Void> f : futures) {
            f.get(5, TimeUnit.SECONDS);
        }
        pool.shutdownNow();

        assertEquals(1, successes.get(), "Exactly one vendor must claim the engagement.");
        assertEquals(1, rejections.get(), "The second vendor must be rejected by the exclusivity lock.");
    }
}