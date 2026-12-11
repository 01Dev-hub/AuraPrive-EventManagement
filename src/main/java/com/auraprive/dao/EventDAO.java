package com.auraprive.dao;

import com.auraprive.exception.ExclusiveAccessException;
import com.auraprive.model.*;

import java.sql.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Thread-safe Data Access Object (DAO) managing engagements, clients, vendors,
 * Sovereign Escrow payments, and encrypted concierge dispatches for Aura Privé.
 * <p>
* Identity persistence and {@code PBKDF2WithHmacSHA256} credential hashing are delegated to {@link UserDAO}. * </p>
 */
public class EventDAO {

    /** Lightweight key-value map representing a database row for clients, vendors, or payments. */
    public static class RecordMap extends LinkedHashMap<String, Object> {
    }

    /** Immutable representation of an authenticated platform account. */
    public static class UserAccount {
        public final String email;
        public final String passwordHash;
        public final String role;
        public final String displayName;
        public final int clientId;

        /**
         * Creates an immutable user account record.
         *
         * @param email        unique login email
        * @param passwordHash PBKDF2WithHmacSHA256 password digest
         * @param role         assigned role ({@code ADMIN}, {@code CLIENT}, or {@code VENDOR})
         * @param displayName  patron or organization name
         * @param clientId     linked client ID, or {@code 0} for non-client roles
         */
        public UserAccount(String email, String passwordHash, String role, String displayName, int clientId) {
            this.email = email.toLowerCase();
            this.passwordHash = passwordHash;
            this.role = role.toUpperCase();
            this.displayName = displayName;
            this.clientId = clientId;
        }
    }

    private static final Object DB_LOCK = new Object();

    private static final AtomicInteger EVENT_SEQ = new AtomicInteger(3);
    private static final AtomicInteger CLIENT_SEQ = new AtomicInteger(4);
    private static final AtomicInteger VENDOR_SEQ = new AtomicInteger(4);
    private static final AtomicInteger PAYMENT_SEQ = new AtomicInteger(2);

    private static final List<Event> FALLBACK_EVENTS = new CopyOnWriteArrayList<>();
    private static final Map<Integer, RecordMap> FALLBACK_CLIENTS = new ConcurrentHashMap<>();
    private static final List<RecordMap> FALLBACK_VENDORS = new CopyOnWriteArrayList<>();
    private static final List<RecordMap> FALLBACK_PAYMENTS = new CopyOnWriteArrayList<>();

    private final UserDAO userDAO = new UserDAO();

    static {
        seedFallbackData();
    }

    /** Keeps the offline client ID sequence ahead of loaded disk user accounts. */
    static void ensureClientSequenceAtLeast(int minValue) {
        CLIENT_SEQ.accumulateAndGet(minValue, Math::max);
    }

    private static void seedFallbackData() {
        if (!FALLBACK_CLIENTS.isEmpty()) {
            return;
        }

        RecordMap c1 = new RecordMap();
        c1.put("client_id", 1);
        c1.put("full_name", "Maharaja Vikramaditya Rathore");
        c1.put("membership_tier", "Sovereign Founders Circle");
        c1.put("encrypted_contact", "rathore@vault.auraprive.in");
        FALLBACK_CLIENTS.put(1, c1);

        RecordMap c2 = new RecordMap();
        c2.put("client_id", 2);
        c2.put("full_name", "Arundhati Devi Scindia");
        c2.put("membership_tier", "Diplomatic Black Tier");
        c2.put("encrypted_contact", "scindia@vault.auraprive.in");
        FALLBACK_CLIENTS.put(2, c2);

        RecordMap c3 = new RecordMap();
        c3.put("client_id", 3);
        c3.put("full_name", "Rajeshwar Singhania");
        c3.put("membership_tier", "Royal Heritage Patron");
        c3.put("encrypted_contact", "client@pro.abc");
        FALLBACK_CLIENTS.put(3, c3);

        RecordMap v1 = new RecordMap();
        v1.put("vendor_id", 1);
        v1.put("vendor_name", "Garuda Tactical Airspace & Perimeter");
        v1.put("specialty", "Anti-Drone & Executive Protection");
        v1.put("clearance_level", "Maximum Discretion");
        v1.put("contact_email", "ven@pro.abc");
        v1.put("clearance_verified", true);
        FALLBACK_VENDORS.add(v1);

        RecordMap v2 = new RecordMap();
        v2.put("vendor_id", 2);
        v2.put("vendor_name", "Rajputana Royal Aviation Charter");
        v2.put("specialty", "Private Gulfstream & Helipad Ops");
        v2.put("clearance_level", "Diplomatic Tier");
        v2.put("contact_email", "aviation@auraprive.in");
        v2.put("clearance_verified", true);
        FALLBACK_VENDORS.add(v2);

        GalaEvent e1 = new GalaEvent(1, "Udaipur Royal Solstice Gala", "Taj Lake Palace, Udaipur",
                "2026-12-31", "Maximum Discretion", 60);
        e1.setClientId(1);
        e1.setClientName("Maharaja Vikramaditya Rathore");
        e1.setConciergeNotes("Private boat jetty & lake perimeter lockdown requested.");
        FALLBACK_EVENTS.add(e1);

        SummitEvent e2 = new SummitEvent(2, "Jodhpur Sovereign Founders Summit", "Umaid Bhawan Palace, Jodhpur",
                "2026-11-18", "Diplomatic Tier", 40);
        e2.setClientId(2);
        e2.setClientName("Arundhati Devi Scindia");
        e2.setVendorStatus(VendorStatus.ACCEPTED_ASSIGNED.getLabel());
        e2.setClaimedByVendor("ven@pro.abc");
        e2.setPaymentStatus(PaymentStatus.SETTLED_WITH_VOUCHER);
        e2.setTransactionRef("UTR-AP2026-99481");
        e2.setVoucherCode("PASS-AP-002-JDH");
        e2.setConciergeNotes("[VENDOR] Helipad clearance confirmed by Garuda Tactical.");
        FALLBACK_EVENTS.add(e2);

        RecordMap p1 = new RecordMap();
        p1.put("payment_id", 1);
        p1.put("event_id", 2);
        p1.put("client_id", 2);
        p1.put("amount_usd", 128000.00);
        p1.put("payment_method", "Sovereign QR / Wire Escrow");
        p1.put("transaction_ref", "UTR-AP2026-99481");
        p1.put("voucher_code", "PASS-AP-002-JDH");
        p1.put("escrow_status", PaymentStatus.SETTLED_WITH_VOUCHER.getLabel());
        FALLBACK_PAYMENTS.add(p1);
    }

// --- Delegated Identity & PBKDF2 Credential Operations (UserDAO) ---
   /**
     * Authenticates a user via {@link UserDAO}.
     *
     * @param email         account email
     * @param plainPassword plaintext passcode
     * @return matching {@link UserAccount}, or {@code null} if invalid or locked
     */
    public UserAccount authenticateUser(String email, String plainPassword) {
        return userDAO.authenticateUser(email, plainPassword);
    }

    public UserAccount registerNewUser(String email, String plainPassword, String role, String fullName, String tier)
            throws ExclusiveAccessException {
        return userDAO.registerNewUser(this, email, plainPassword, role, fullName, tier);
    }

    public void updateUserPassword(String email, String currentPassword, String newPassword)
            throws ExclusiveAccessException {
        userDAO.updateUserPassword(email, currentPassword, newPassword);
    }

   /**
     * Deletes a user account and linked profile rows by email.
     *
     * @param email account email to remove
     */
    public void deleteUserByEmail(String email) {
        userDAO.deleteUserByEmail(email);
    }

   /**
     * Computes a lowercase hex SHA-256 digest via {@link UserDAO}.
     *
     * @param input plaintext input string
     * @return 64-character SHA-256 hex digest
     */
    public static String sha256(String input) {
        return UserDAO.sha256(input);
    }

    // --- Engagement, Escrow & Logistics CRUD ---

   /**
     * Retrieves all active engagements with resolved client names.
     *
     * @return list of all {@link Event} records
     */
    public List<Event> getAllEvents()  {
        synchronized (DB_LOCK) {
            List<Event> list = new ArrayList<>();
            String sql = "SELECT e.*, COALESCE(c.full_name, CONCAT('Patron #', e.client_id)) AS client_name " +
                         "FROM exclusive_events e LEFT JOIN clients c ON e.client_id = c.client_id " +
                         "ORDER BY e.event_id ASC";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRowToEvent(rs));
                }
                return list;
            } catch (SQLException e) {
                return new ArrayList<>(FALLBACK_EVENTS);
            }
        }
    }

  /**
     * Retrieves only the engagements commissioned by a specific client.
     *
     * @param clientId patron client ID
     * @return list of {@link Event} records belonging to {@code clientId}
     */
    public List<Event> getEventsByClientId(int clientId) {
        List<Event> filtered = new ArrayList<>();
        for (Event ev : getAllEvents()) {
            if (ev.getClientId() == clientId) {
                filtered.add(ev);
            }
        }
        return filtered;
    }

 /**
     * Looks up a single engagement by its primary key.
     *
     * @param eventId unique event ID
     * @return matching {@link Event}, or {@code null} if not found
     */
    public Event getEventById(int eventId) {
        for (Event ev : getAllEvents()) {
            if (ev.getId() == eventId) {
                return ev;
            }
        }
        return null;
    }

   /**
     * Returns {@code true} if no other event holds this venue on this date.
     *
     * @param venue          sanctuary name
     * @param date           ISO date ({@code yyyy-MM-dd})
     * @param excludeEventId event ID to ignore when editing, or {@code 0} for new bookings
     * @return {@code true} if the venue is available
     */
    public boolean isVenueAvailable(String venue, String date, int excludeEventId) {
        if (venue == null || date == null) {
            return false;
        }
        String targetVenue = venue.trim().toLowerCase();
        String targetDate = date.trim();
        for (Event ev : getAllEvents()) {
            if (ev.getId() != excludeEventId
                    && ev.getVenue() != null
                    && ev.getVenue().trim().toLowerCase().equals(targetVenue)
                    && ev.getDate() != null
                    && ev.getDate().trim().equals(targetDate)
                    && !VendorStatus.DECLINED.getLabel().equalsIgnoreCase(ev.getVendorStatus())) {
                return false;
            }
        }
        return true;
    }
/**
     * Validates and atomically registers a new engagement, enforcing single-client
     * venue-date locking.
     *
     * @param event validated {@link Event} instance to persist
     * @return generated event ID
     * @throws ExclusiveAccessException if validation fails or the venue is already locked
     */
    public int registerEvent(Event event) throws ExclusiveAccessException {
        event.validateNewBooking();
        synchronized (DB_LOCK) {
            if (!isVenueAvailable(event.getVenue(), event.getDate(), 0)) {
                throw new ExclusiveAccessException("Sanctuary venue is already booked on " + event.getDate());
            }

            String sql = "INSERT INTO exclusive_events (client_id, event_title, event_type, venue_location, " +
                         "event_date, security_level, vip_guests, vendor_status, payment_status, " +
                         "transaction_ref, voucher_code, concierge_notes) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, event.getClientId() > 0 ? event.getClientId() : 1);
                ps.setString(2, event.getTitle());
                ps.setString(3, event.getEventType());
                ps.setString(4, event.getVenue());
                ps.setString(5, event.getDate());
                ps.setString(6, event.getSecurityLevel());
                ps.setInt(7, event.getVipGuests());
                ps.setString(8, event.getVendorStatus());
                ps.setString(9, event.getPaymentStatusLabel());
                ps.setString(10, event.getTransactionRef());
                ps.setString(11, event.getVoucherCode());
                ps.setString(12, event.getConciergeNotes());
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        int newId = keys.getInt(1);
                        event.setId(newId);
                        return newId;
                    }
                }
            } catch (SQLException e) {
                int newId = EVENT_SEQ.getAndIncrement();
                event.setId(newId);
                RecordMap client = FALLBACK_CLIENTS.get(event.getClientId());
                if (client != null) {
                    event.setClientName(String.valueOf(client.get("full_name")));
                }
                FALLBACK_EVENTS.add(event);
                return newId;
            }
            return -1;
        }
    }

    public void updateEventProtocolAndGuests(int eventId, String securityLevel, int vipGuests)
            throws ExclusiveAccessException {
        if (!SecurityClearance.isValid(securityLevel)) {
            throw new ExclusiveAccessException("Invalid security protocol: " + securityLevel);
        }
        if (vipGuests < 1 || vipGuests > 500) {
            throw new ExclusiveAccessException("VIP guest count must be between 1 and 500.");
        }
        synchronized (DB_LOCK) {
            String sql = "UPDATE exclusive_events SET security_level = ?, vip_guests = ? WHERE event_id = ?";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, securityLevel);
                ps.setInt(2, vipGuests);
                ps.setInt(3, eventId);
                ps.executeUpdate();
            } catch (SQLException e) {
                for (Event ev : FALLBACK_EVENTS) {
                    if (ev.getId() == eventId) {
                        ev.setSecurityLevel(securityLevel);
                        ev.setVipGuests(vipGuests);
                    }
                }
            }
        }
    }

    public void updateVendorFulfillment(int eventId, String newStatus, String vendorEmail)
            throws ExclusiveAccessException {
        synchronized (DB_LOCK) {
            Event target = getEventById(eventId);
            if (target == null) {
                throw new ExclusiveAccessException("Engagement #" + eventId + " not found.");
            }
            if (target.getClaimedByVendor() != null
                    && !target.getClaimedByVendor().isEmpty()
                    && !target.getClaimedByVendor().equalsIgnoreCase(vendorEmail)
                    && !"admin@pro.abc".equalsIgnoreCase(vendorEmail)) {
                throw new ExclusiveAccessException("Engagement locked exclusively to vendor: " + target.getClaimedByVendor());
            }

            String assignedVendor = VendorStatus.PENDING_ACCEPTANCE.getLabel().equalsIgnoreCase(newStatus)
                    ? null : vendorEmail;

            String sql = "UPDATE exclusive_events SET vendor_status = ?, claimed_by_vendor = ? WHERE event_id = ?";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, newStatus);
                ps.setString(2, assignedVendor);
                ps.setInt(3, eventId);
                ps.executeUpdate();
            } catch (SQLException e) {
                for (Event ev : FALLBACK_EVENTS) {
                    if (ev.getId() == eventId) {
                        ev.setVendorStatus(newStatus);
                        ev.setClaimedByVendor(assignedVendor);
                    }
                }
            }
        }
    }

    public String settleEventPayment(int eventId, int clientId, double amount, String method, String txRef)
            throws ExclusiveAccessException {
        if (txRef == null || txRef.trim().length() < 4) {
            throw new ExclusiveAccessException("Valid Wire / QR Transaction Reference (min 4 chars) is required.");
        }
        synchronized (DB_LOCK) {
            Event ev = getEventById(eventId);
            if (ev == null) {
                throw new ExclusiveAccessException("Engagement #" + eventId + " not found.");
            }
            String cleanRef = txRef.trim().toUpperCase();
            String venueCode = ev.getVenue().replaceAll("[^A-Za-z]", "").toUpperCase();
            venueCode = venueCode.length() >= 3 ? venueCode.substring(0, 3) : "PRV";
            String voucherCode = String.format("PASS-AP-%03d-%s", eventId, venueCode);
            String settledLabel = PaymentStatus.SETTLED_WITH_VOUCHER.getLabel();
            String payMethod = (method == null || method.trim().isEmpty()) ? "Sovereign QR / Wire Escrow" : method.trim();

            String updateSql = "UPDATE exclusive_events SET payment_status = ?, transaction_ref = ?, voucher_code = ? WHERE event_id = ?";
            String insertSql = "INSERT INTO event_payments (event_id, client_id, amount_usd, payment_method, transaction_ref, voucher_code, escrow_status) VALUES (?, ?, ?, ?, ?, ?, ?)";

            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement psUpd = conn.prepareStatement(updateSql);
                 PreparedStatement psIns = conn.prepareStatement(insertSql)) {
                psUpd.setString(1, settledLabel);
                psUpd.setString(2, cleanRef);
                psUpd.setString(3, voucherCode);
                psUpd.setInt(4, eventId);
                psUpd.executeUpdate();

                psIns.setInt(1, eventId);
                psIns.setInt(2, clientId);
                psIns.setDouble(3, amount);
                psIns.setString(4, payMethod);
                psIns.setString(5, cleanRef);
                psIns.setString(6, voucherCode);
                psIns.setString(7, settledLabel);
                psIns.executeUpdate();
            } catch (SQLException e) {
                for (Event item : FALLBACK_EVENTS) {
                    if (item.getId() == eventId) {
                        item.setPaymentStatus(PaymentStatus.SETTLED_WITH_VOUCHER);
                        item.setTransactionRef(cleanRef);
                        item.setVoucherCode(voucherCode);
                    }
                }
                RecordMap payRow = new RecordMap();
                payRow.put("payment_id", PAYMENT_SEQ.getAndIncrement());
                payRow.put("event_id", eventId);
                payRow.put("client_id", clientId);
                payRow.put("amount_usd", amount);
                payRow.put("payment_method", payMethod);
                payRow.put("transaction_ref", cleanRef);
                payRow.put("voucher_code", voucherCode);
                payRow.put("escrow_status", settledLabel);
                FALLBACK_PAYMENTS.add(payRow);
            }
            return voucherCode;
        }
    }

    public void addConciergeNote(int eventId, String senderRole, String noteText)
            throws ExclusiveAccessException {
        if (noteText == null || noteText.trim().length() < 2) {
            throw new ExclusiveAccessException("Concierge note cannot be empty.");
        }
        String formatted = "[" + senderRole.toUpperCase() + "] " + noteText.trim();
        if (formatted.length() > 480) {
            formatted = formatted.substring(0, 480);
        }
        synchronized (DB_LOCK) {
            String updSql = "UPDATE exclusive_events SET concierge_notes = ? WHERE event_id = ?";
            String insSql = "INSERT INTO concierge_messages (event_id, sender_role, message_text) VALUES (?, ?, ?)";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement psUpd = conn.prepareStatement(updSql);
                 PreparedStatement psIns = conn.prepareStatement(insSql)) {
                psUpd.setString(1, formatted);
                psUpd.setInt(2, eventId);
                psUpd.executeUpdate();

                psIns.setInt(1, eventId);
                psIns.setString(2, senderRole.toUpperCase());
                psIns.setString(3, noteText.trim());
                psIns.executeUpdate();
            } catch (SQLException e) {
                for (Event ev : FALLBACK_EVENTS) {
                    if (ev.getId() == eventId) {
                        ev.setConciergeNotes(formatted);
                    }
                }
            }
        }
    }

   /**
     * Cancels an engagement, removes its record, and releases its venue-date lock.
     *
     * @param eventId unique event ID to cancel
     */
    public void cancelEvent(int eventId) {
        synchronized (DB_LOCK) {
            try (Connection conn = DatabaseConnection.getConnection()) {
                try (PreparedStatement psMsg = conn.prepareStatement("DELETE FROM concierge_messages WHERE event_id = ?")) {
                    psMsg.setInt(1, eventId);
                    psMsg.executeUpdate();
                }
                try (PreparedStatement psPay = conn.prepareStatement("DELETE FROM event_payments WHERE event_id = ?")) {
                    psPay.setInt(1, eventId);
                    psPay.executeUpdate();
                }
                try (PreparedStatement psEvt = conn.prepareStatement("DELETE FROM exclusive_events WHERE event_id = ?")) {
                    psEvt.setInt(1, eventId);
                    psEvt.executeUpdate();
                }
            } catch (SQLException e) {
                FALLBACK_EVENTS.removeIf(ev -> ev.getId() == eventId);
                FALLBACK_PAYMENTS.removeIf(p -> Integer.valueOf(eventId).equals(p.get("event_id")));
            }
        }
    }
    /**
     * Retrieves all registered client accounts for administrative oversight.
     *
     * @return list of client records as key-value maps
     */
    public List<RecordMap> getAllClients() {
        List<RecordMap> list = new ArrayList<>();
        String sql = "SELECT client_id, full_name, membership_tier, encrypted_contact FROM clients ORDER BY client_id ASC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                RecordMap row = new RecordMap();
                row.put("client_id", rs.getInt("client_id"));
                row.put("full_name", rs.getString("full_name"));
                row.put("membership_tier", rs.getString("membership_tier"));
                row.put("encrypted_contact", rs.getString("encrypted_contact"));
                list.add(row);
            }
            return list;
        } catch (SQLException e) {
            return new ArrayList<>(FALLBACK_CLIENTS.values());
        }
    }
/**
     * Retrieves all verified syndicate vendors for administrative oversight.
     *
     * @return list of vendor records as key-value maps
     */
    public List<RecordMap> getAllVendors() {
        List<RecordMap> list = new ArrayList<>();
        String sql = "SELECT vendor_id, vendor_name, specialty, clearance_level, contact_email, clearance_verified FROM elite_vendors ORDER BY vendor_id ASC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                RecordMap row = new RecordMap();
                row.put("vendor_id", rs.getInt("vendor_id"));
                row.put("vendor_name", rs.getString("vendor_name"));
                row.put("specialty", rs.getString("specialty"));
                row.put("clearance_level", rs.getString("clearance_level"));
                row.put("contact_email", rs.getString("contact_email"));
                row.put("clearance_verified", rs.getBoolean("clearance_verified"));
                list.add(row);
            }
            return list;
        } catch (SQLException e) {
            return new ArrayList<>(FALLBACK_VENDORS);
        }
    }

    /**
     * Retrieves all settled escrow payment records and issued Royal Access Pass vouchers.
     *
     * @return list of payment ledger rows as key-value maps
     */
    public List<RecordMap> getAllPayments(){
        List<RecordMap> list = new ArrayList<>();
        String sql = "SELECT * FROM event_payments ORDER BY payment_id ASC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                RecordMap row = new RecordMap();
                row.put("payment_id", rs.getInt("payment_id"));
                row.put("event_id", rs.getInt("event_id"));
                row.put("client_id", rs.getInt("client_id"));
                row.put("amount_usd", rs.getDouble("amount_usd"));
                row.put("payment_method", rs.getString("payment_method"));
                row.put("transaction_ref", rs.getString("transaction_ref"));
                row.put("voucher_code", rs.getString("voucher_code"));
                row.put("escrow_status", rs.getString("escrow_status"));
                list.add(row);
            }
            return list;
        } catch (SQLException e) {
            return new ArrayList<>(FALLBACK_PAYMENTS);
        }
    }
/**
     * Creates a new client profile record and returns its generated client ID.
     *
     * @param fullName patron display name
     * @param tier     membership tier
     * @param email    encrypted contact email
     * @return generated client ID
     */
    public int registerClientAccount(String fullName, String tier, String email) {
        String sql = "INSERT INTO clients (full_name, membership_tier, encrypted_contact) VALUES (?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, fullName);
            ps.setString(2, tier);
            ps.setString(3, email);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        } catch (SQLException e) {
            int newId = CLIENT_SEQ.getAndIncrement();
            RecordMap row = new RecordMap();
            row.put("client_id", newId);
            row.put("full_name", fullName);
            row.put("membership_tier", tier);
            row.put("encrypted_contact", email);
            FALLBACK_CLIENTS.put(newId, row);
            return newId;
        }
        return 3;
    }

   /**
     * Creates a new syndicate vendor profile record.
     *
     * @param vendorName vendor organization name
     * @param specialty  service specialty
     * @param clearance  approved security clearance tier
     * @param email      vendor contact email
     */
    public void registerVendorAccount(String vendorName, String specialty, String clearance, String email){
        String sql = "INSERT INTO elite_vendors (vendor_name, specialty, clearance_level, contact_email, clearance_verified) VALUES (?, ?, ?, ?, TRUE)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, vendorName);
            ps.setString(2, specialty);
            ps.setString(3, clearance);
            ps.setString(4, email);
            ps.executeUpdate();
        } catch (SQLException e) {
            RecordMap row = new RecordMap();
            row.put("vendor_id", VENDOR_SEQ.getAndIncrement());
            row.put("vendor_name", vendorName);
            row.put("specialty", specialty);
            row.put("clearance_level", clearance);
            row.put("contact_email", email);
            row.put("clearance_verified", true);
            FALLBACK_VENDORS.add(row);
        }
    }

    private Event mapRowToEvent(ResultSet rs) throws SQLException {
        int id = rs.getInt("event_id");
        String title = rs.getString("event_title");
        String type = rs.getString("event_type");
        String venue = rs.getString("venue_location");
        String date = rs.getString("event_date");
        String security = rs.getString("security_level");
        int guests = rs.getInt("vip_guests");

        Event event = EventType.fromString(type) == EventType.SUMMIT
                ? new SummitEvent(id, title, venue, date, security, guests)
                : new GalaEvent(id, title, venue, date, security, guests);

        event.setClientId(rs.getInt("client_id"));
        event.setClientName(rs.getString("client_name"));
        event.setVendorStatus(rs.getString("vendor_status"));
        event.setClaimedByVendor(rs.getString("claimed_by_vendor"));

        try {
            event.setPaymentStatus(PaymentStatus.fromLabel(rs.getString("payment_status")));
            event.setTransactionRef(rs.getString("transaction_ref"));
            event.setVoucherCode(rs.getString("voucher_code"));
            event.setConciergeNotes(rs.getString("concierge_notes"));
        } catch (SQLException ignored) {
            // Preserve compatibility if optional Review 2 columns are absent
        }
        return event;
    }
}