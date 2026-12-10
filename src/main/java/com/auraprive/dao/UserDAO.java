package com.auraprive.dao;

import com.auraprive.exception.ExclusiveAccessException;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Dedicated User Authentication &amp; Credential Persistence DAO for Aura Privé.
 * <p>
 * Separates identity management, per-user salted SHA-256 cryptography, and brute-force
 * login lockout protection from {@link EventDAO}.
 * </p>
 */
public class UserDAO {

    /** Maximum consecutive failed login attempts before temporary lockout. */
    public static final int MAX_FAILED_ATTEMPTS = 5;

    /** Temporary lockout cooldown duration (2 minutes) after exceeding failed login attempts. */
    public static final long LOCKOUT_DURATION_MS = 2L * 60L * 1000L;

    private static final Object USER_LOCK = new Object();
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final String OFFLINE_USER_STORE = "data/users_store.properties";
    private static final Map<String, EventDAO.UserAccount> FALLBACK_USERS = new ConcurrentHashMap<>();
    private static final Map<String, Integer> FAILED_ATTEMPTS = new ConcurrentHashMap<>();
    private static final Map<String, Long> LOCKOUT_UNTIL = new ConcurrentHashMap<>();

    static {
        seedDefaultUsers();
        loadOfflineUsersFromDisk();
    }

    private static void seedDefaultUsers() {
        if (!FALLBACK_USERS.isEmpty()) {
            return;
        }
        String demoPass = DBConfig.getDemoPasscode();
        FALLBACK_USERS.put("admin@pro.abc",
                new EventDAO.UserAccount("admin@pro.abc", hashPasswordSalted(demoPass), "ADMIN", "Executive Admin", 0));
        FALLBACK_USERS.put("client@pro.abc",
                new EventDAO.UserAccount("client@pro.abc", hashPasswordSalted(demoPass), "CLIENT", "Rajeshwar Singhania", 3));
        FALLBACK_USERS.put("ven@pro.abc",
                new EventDAO.UserAccount("ven@pro.abc", hashPasswordSalted(demoPass), "VENDOR", "Garuda Tactical", 0));
    }

    private static void loadOfflineUsersFromDisk() {
        File file = new File(OFFLINE_USER_STORE);
        if (!file.exists()) {
            return;
        }
        Properties props = new Properties();
        try (FileInputStream in = new FileInputStream(file)) {
            props.load(in);
            for (String email : props.stringPropertyNames()) {
                String[] parts = props.getProperty(email, "").split("\\|", 4);
                if (parts.length == 4) {
                    int cid = Integer.parseInt(parts[3]);
                    FALLBACK_USERS.put(email.toLowerCase(),
                            new EventDAO.UserAccount(email, parts[0], parts[1], parts[2], cid));
                    if ("CLIENT".equalsIgnoreCase(parts[1])) {
                        EventDAO.ensureClientSequenceAtLeast(cid + 1);
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static synchronized void saveOfflineUsersToDisk() {
        try {
            File file = new File(OFFLINE_USER_STORE);
            if (file.getParentFile() != null) {
                file.getParentFile().mkdirs();
            }
            Properties props = new Properties();
            for (EventDAO.UserAccount u : FALLBACK_USERS.values()) {
                props.setProperty(u.email, u.passwordHash + "|" + u.role + "|" + u.displayName + "|" + u.clientId);
            }
            try (FileOutputStream out = new FileOutputStream(file)) {
                props.store(out, "Aura Prive Persistent Offline User Store");
            }
        } catch (IOException ignored) {
        }
    }

    /**
     * Checks whether an account is currently locked due to repeated failed login attempts.
     *
     * @param email account email address
     * @return {@code true} if the account is currently within its lockout window
     */
    public static boolean isAccountLocked(String email) {
        if (email == null) return false;
        String cleanEmail = email.trim().toLowerCase();
        Long until = LOCKOUT_UNTIL.get(cleanEmail);
        if (until == null) return false;
        if (System.currentTimeMillis() >= until) {
            LOCKOUT_UNTIL.remove(cleanEmail);
            FAILED_ATTEMPTS.remove(cleanEmail);
            return false;
        }
        return true;
    }

    /**
     * Returns the remaining lockout duration in whole minutes (rounded up to at least 1).
     *
     * @param email account email address
     * @return remaining lockout minutes, or {@code 0} if not locked
     */
    public static long getRemainingLockoutMinutes(String email) {
        if (!isAccountLocked(email)) {
            return 0;
        }
        Long until = LOCKOUT_UNTIL.get(email.trim().toLowerCase());
        if (until == null) {
            return 0;
        }
        long remainingMs = Math.max(0L, until - System.currentTimeMillis());
        return Math.max(1L, (remainingMs + 59_999L) / 60_000L);
    }

    /**
     * Resets failed login attempt counters and clears any active lockout for {@code email}.
     *
     * @param email account email address
     */
    public static void resetLoginAttempts(String email) {
        if (email == null) return;
        String cleanEmail = email.trim().toLowerCase();
        FAILED_ATTEMPTS.remove(cleanEmail);
        LOCKOUT_UNTIL.remove(cleanEmail);
    }

    private static void recordFailedAttempt(String cleanEmail) {
        int attempts = FAILED_ATTEMPTS.merge(cleanEmail, 1, Integer::sum);
        if (attempts >= MAX_FAILED_ATTEMPTS) {
            LOCKOUT_UNTIL.put(cleanEmail, System.currentTimeMillis() + LOCKOUT_DURATION_MS);
        }
    }

    /**
     * Generates a cryptographically random 16-byte salt and computes a salted SHA-256 digest.
     *
     * @param plainPassword plaintext user passcode
     * @return formatted {@code saltHex:sha256Hex} string (97 characters)
     */
    public static String hashPasswordSalted(String plainPassword) {
        byte[] saltBytes = new byte[16];
        SECURE_RANDOM.nextBytes(saltBytes);
        String saltHex = toHex(saltBytes);
        String digestHex = sha256(saltHex + ":" + plainPassword);
        return saltHex + ":" + digestHex;
    }

    /**
     * Verifies a plaintext passcode against either a salted ({@code salt:hash}) digest
     * or a legacy 64-character SHA-256 seed hash using constant-time byte comparison.
     *
     * @param plainPassword plaintext passcode supplied at login
     * @param storedHash    persisted hash string from database or offline store
     * @return {@code true} if credentials match
     */
    public static boolean verifyPassword(String plainPassword, String storedHash) {
        if (plainPassword == null || storedHash == null || storedHash.isEmpty()) {
            return false;
        }
        String computedHex;
        String targetHex;
        if (storedHash.contains(":")) {
            String[] parts = storedHash.split(":", 2);
            if (parts.length != 2 || parts[0].isEmpty() || parts[1].isEmpty()) {
                return false;
            }
            computedHex = sha256(parts[0] + ":" + plainPassword);
            targetHex = parts[1].toLowerCase();
        } else {
            computedHex = sha256(plainPassword);
            targetHex = storedHash.toLowerCase();
        }
        return MessageDigest.isEqual(
                computedHex.getBytes(StandardCharsets.UTF_8),
                targetHex.getBytes(StandardCharsets.UTF_8)
        );
    }

    /**
     * Computes a lowercase hex-encoded SHA-256 digest of the supplied input string.
     *
     * @param input plaintext input string
     * @return 64-character SHA-256 hex digest
     */
    public static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return toHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            return input;
        }
    }

    private static String toHex(byte[] bytes) {
        StringBuilder hex = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            hex.append(String.format("%02x", b));
        }
        return hex.toString();
    }

    /**
     * Authenticates user credentials against MariaDB first, falling back to the
     * persistent offline user store if the database is unreachable, while enforcing
     * temporary lockout after {@link #MAX_FAILED_ATTEMPTS} consecutive failures.
     *
     * @param email         login email address
     * @param plainPassword plaintext passcode entered by the user
     * @return matching {@link EventDAO.UserAccount}, or {@code null} if invalid or locked
     */
    public EventDAO.UserAccount authenticateUser(String email, String plainPassword) {
        if (email == null || plainPassword == null) {
            return null;
        }
        String cleanEmail = email.trim().toLowerCase();
        if (isAccountLocked(cleanEmail)) {
            return null;
        }

        String sql = "SELECT email, password_hash, role, display_name, client_id FROM users WHERE email = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, cleanEmail);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String dbHash = rs.getString("password_hash");
                    if (verifyPassword(plainPassword, dbHash)) {
                        resetLoginAttempts(cleanEmail);
                        return new EventDAO.UserAccount(
                                rs.getString("email"),
                                dbHash,
                                rs.getString("role"),
                                rs.getString("display_name"),
                                rs.getInt("client_id")
                        );
                    }
                    recordFailedAttempt(cleanEmail);
                    return null;
                }
            }
        } catch (SQLException ignored) {
            // MariaDB offline: verify against persistent local user store
        }

        EventDAO.UserAccount cached = FALLBACK_USERS.get(cleanEmail);
        if (cached != null && verifyPassword(plainPassword, cached.passwordHash)) {
            resetLoginAttempts(cleanEmail);
            return cached;
        }
        recordFailedAttempt(cleanEmail);
        return null;
    }

    /**
     * Registers a new Client or Vendor account with a fresh per-user salted SHA-256 hash,
     * persisting to MariaDB and the local disk store. Self-registration cannot grant {@code ADMIN}.
     *
     * @param eventDAO      collaborating DAO used to create linked client or vendor profile rows
     * @param email         unique account email
     * @param plainPassword plaintext passcode (minimum 6 characters)
     * @param role          requested role ({@code CLIENT} or {@code VENDOR})
     * @param fullName      patron or organization display name
     * @param tier          membership tier or vendor specialty
     * @return newly created {@link EventDAO.UserAccount}
     * @throws ExclusiveAccessException if validation fails or email is already registered
     */
    public EventDAO.UserAccount registerNewUser(EventDAO eventDAO, String email, String plainPassword,
                                                String role, String fullName, String tier)
            throws ExclusiveAccessException {
        if (email == null || !email.trim().contains("@")) {
            throw new ExclusiveAccessException("A valid encrypted email address is required.");
        }
        if (plainPassword == null || plainPassword.length() < 6) {
            throw new ExclusiveAccessException("Passcode must be at least 6 characters.");
        }
        String cleanEmail = email.trim().toLowerCase();
        String cleanRole = "VENDOR".equalsIgnoreCase(role) ? "VENDOR" : "CLIENT";
        String cleanName = (fullName == null || fullName.trim().isEmpty()) ? "Verified Member" : fullName.trim();
        String cleanTier = (tier == null || tier.trim().isEmpty())
                ? ("VENDOR".equals(cleanRole) ? "Executive Security" : "Sovereign Founders Circle")
                : tier.trim();
        String saltedHash = hashPasswordSalted(plainPassword);

        synchronized (USER_LOCK) {
            String checkSql = "SELECT user_id FROM users WHERE email = ?";
            String insertUserSql = "INSERT INTO users (email, password_hash, role, display_name, client_id) VALUES (?, ?, ?, ?, ?)";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement psCheck = conn.prepareStatement(checkSql)) {
                psCheck.setString(1, cleanEmail);
                try (ResultSet rs = psCheck.executeQuery()) {
                    if (rs.next()) {
                        throw new ExclusiveAccessException("Account already exists for: " + cleanEmail);
                    }
                }

                int clientId = 0;
                if ("CLIENT".equals(cleanRole)) {
                    clientId = eventDAO.registerClientAccount(cleanName, cleanTier, cleanEmail);
                } else {
                    eventDAO.registerVendorAccount(cleanName, cleanTier, "Maximum Discretion", cleanEmail);
                }

                try (PreparedStatement psIns = conn.prepareStatement(insertUserSql)) {
                    psIns.setString(1, cleanEmail);
                    psIns.setString(2, saltedHash);
                    psIns.setString(3, cleanRole);
                    psIns.setString(4, cleanName);
                    psIns.setInt(5, clientId);
                    psIns.executeUpdate();
                }

                EventDAO.UserAccount created = new EventDAO.UserAccount(cleanEmail, saltedHash, cleanRole, cleanName, clientId);
                FALLBACK_USERS.put(cleanEmail, created);
                saveOfflineUsersToDisk();
                return created;
            } catch (SQLException e) {
                if (FALLBACK_USERS.containsKey(cleanEmail)) {
                    throw new ExclusiveAccessException("Account already exists for: " + cleanEmail);
                }
                int clientId = 0;
                if ("CLIENT".equals(cleanRole)) {
                    clientId = eventDAO.registerClientAccount(cleanName, cleanTier, cleanEmail);
                } else {
                    eventDAO.registerVendorAccount(cleanName, cleanTier, "Maximum Discretion", cleanEmail);
                }
                EventDAO.UserAccount created = new EventDAO.UserAccount(cleanEmail, saltedHash, cleanRole, cleanName, clientId);
                FALLBACK_USERS.put(cleanEmail, created);
                saveOfflineUsersToDisk();
                return created;
            }
        }
    }

    /**
     * Rotates an existing user's passcode with a newly generated random salt after
     * verifying their current credentials.
     *
     * @param email           account email
     * @param currentPassword existing passcode for verification
     * @param newPassword     new passcode (minimum 6 characters)
     * @throws ExclusiveAccessException if current credentials are invalid or new passcode is too short
     */
    public void updateUserPassword(String email, String currentPassword, String newPassword)
            throws ExclusiveAccessException {
        if (newPassword == null || newPassword.length() < 6) {
            throw new ExclusiveAccessException("New passcode must be at least 6 characters.");
        }
        EventDAO.UserAccount verified = authenticateUser(email, currentPassword);
        if (verified == null) {
            throw new ExclusiveAccessException("Current email or passcode is incorrect.");
        }
        String newSaltedHash = hashPasswordSalted(newPassword);
        synchronized (USER_LOCK) {
            String sql = "UPDATE users SET password_hash = ? WHERE email = ?";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, newSaltedHash);
                ps.setString(2, verified.email);
                ps.executeUpdate();
            } catch (SQLException ignored) {
            }
            FALLBACK_USERS.put(verified.email,
                    new EventDAO.UserAccount(verified.email, newSaltedHash, verified.role, verified.displayName, verified.clientId));
            saveOfflineUsersToDisk();
        }
    }

    /**
     * Deletes a user account and its linked client/vendor profile rows (used by automated
     * JUnit test teardown to avoid leaving mutated records).
     *
     * @param email account email to remove
     */
    public void deleteUserByEmail(String email) {
        if (email == null) {
            return;
        }
        String cleanEmail = email.trim().toLowerCase();
        synchronized (USER_LOCK) {
            try (Connection conn = DatabaseConnection.getConnection()) {
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM users WHERE email = ?")) {
                    ps.setString(1, cleanEmail);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM clients WHERE encrypted_contact = ?")) {
                    ps.setString(1, cleanEmail);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM elite_vendors WHERE contact_email = ?")) {
                    ps.setString(1, cleanEmail);
                    ps.executeUpdate();
                }
            } catch (SQLException ignored) {
            }
            FALLBACK_USERS.remove(cleanEmail);
            resetLoginAttempts(cleanEmail);
            saveOfflineUsersToDisk();
        }
    }
}