package com.auraprive;

import com.auraprive.dao.EventDAO;
import com.auraprive.dao.UserDAO;
import com.auraprive.exception.ExclusiveAccessException;
import com.auraprive.model.*;
import com.auraprive.service.DiscreetNotificationService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.awt.Desktop;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;

/**
 * Embedded HTTP Web Server enabling zero-dependency execution for local evaluation,
 * one-click batch scripts, and Docker/cloud container deployments.
 * <p>
 * View markup is delegated to {@link StandaloneHtmlRenderer}.
 * </p>
 */
public class StandaloneWebRunner {

    private static final EventDAO DAO = new EventDAO();
    private static final DiscreetNotificationService NOTIFIER = new DiscreetNotificationService();
    private static final long SESSION_TTL_MS = 30L * 60L * 1000L;

    private static class SessionRecord {
        final EventDAO.UserAccount user;
        volatile long lastAccess;

        SessionRecord(EventDAO.UserAccount user) {
            this.user = user;
            this.lastAccess = System.currentTimeMillis();
        }
    }

    private static final Map<String, SessionRecord> SESSIONS = new ConcurrentHashMap<>();
/**
     * Entry point for standalone execution; reads {@code PORT} from the environment
     * (defaulting to {@code 8080}) and starts the embedded HTTP server.
     *
     * @param args command-line arguments (unused)
     * @throws IOException if the HTTP server fails to bind to the port
     */
    public static void main(String[] args) throws IOException {
        int port = 8080;
        String envPort = System.getenv("PORT");
        if (envPort != null && !envPort.trim().isEmpty()) {
            port = Integer.parseInt(envPort.trim());
        }
        startServer(port, false);
    }
/**
     * Starts the embedded HTTP server, registers all web and API routes, and
     * optionally launches the default browser to the login gate.
     *
     * @param port        TCP port to listen on
     * @param openBrowser {@code true} to open the login page in the desktop browser
     * @throws IOException if the server socket cannot be created
     */
    public static void startServer(int port, boolean openBrowser) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.setExecutor(Executors.newFixedThreadPool(8));

        server.createContext("/css/", ex -> serveStatic(ex, "src/main/webapp" + ex.getRequestURI().getPath(), "text/css"));
        server.createContext("/js/", ex -> serveStatic(ex, "src/main/webapp" + ex.getRequestURI().getPath(), "application/javascript"));

        server.createContext("/", ex -> {
            String path = ex.getRequestURI().getPath();
            EventDAO.UserAccount user = getActiveUser(ex);
            if ("/".equals(path) || "/index.jsp".equals(path)) {
                sendHtml(ex, 200, StandaloneHtmlRenderer.renderHomeHtml(user));
            } else if ("/login.jsp".equals(path)) {
                serveJspClean(ex, "src/main/webapp/login.jsp");
            } else if ("/sanctuaries.jsp".equals(path) || "/sanctuaries".equals(path)) {
                Map<String, String> q = parseQuery(ex.getRequestURI().getRawQuery());
                sendHtml(ex, 200, StandaloneHtmlRenderer.renderSanctuariesHtml(user, DAO, q.get("checkVenue"), q.get("checkDate")));
            } else if ("/logistics.jsp".equals(path) || "/logistics".equals(path)) {
                sendHtml(ex, 200, StandaloneHtmlRenderer.renderLogisticsHtml(user));
            } else if ("/telemetry.jsp".equals(path) || "/telemetry".equals(path)) {
                sendHtml(ex, 200, StandaloneHtmlRenderer.renderTelemetryHtml(user, DAO.getAllEvents().size(), NOTIFIER.getTotalDispatches()));
            } else {
                sendHtml(ex, 404, "<h3>404 - Sanctuary Endpoint Not Found</h3>");
            }
        });

        server.createContext("/auth", StandaloneWebRunner::handleAuth);
        server.createContext("/events", StandaloneWebRunner::handleEvents);
        server.createContext("/dashboard.jsp", StandaloneWebRunner::handleEvents);
        server.createContext("/api/telemetry", StandaloneWebRunner::handleTelemetryApi);

        server.start();
        System.out.println("\n[WEB SERVER LIVE] Frontend running at:");
        System.out.println(" -> Landing Page:  http://localhost:" + port);
        System.out.println(" -> Login Gate:    http://localhost:" + port + "/login.jsp");
        System.out.println(" -> Telemetry API: http://localhost:" + port + "/api/telemetry");

        if (openBrowser && Desktop.isDesktopSupported()) {
            try {
                Desktop.getDesktop().browse(new URI("http://localhost:" + port + "/login.jsp"));
            } catch (Exception ignored) {
            }
        }
    }

    private static void handleTelemetryApi(HttpExchange ex) throws IOException {
        List<Event> events = DAO.getAllEvents();
        double totalEscrow = 0.0;
        int settledCount = 0;
        for (Event ev : events) {
            totalEscrow += ev.calculateBaseLogisticsFee();
            if (ev.getPaymentStatus() == PaymentStatus.SETTLED_WITH_VOUCHER) {
                settledCount++;
            }
        }
        String json = String.format(
                "{\"platform\":\"AURA_PRIVE\",\"privacyMode\":\"ZERO_EXPOSURE\",\"activeEngagements\":%d," +
                "\"settledVouchers\":%d,\"projectedEscrowUsd\":%.2f,\"asyncPacketsDispatched\":%d," +
                "\"verifiedClients\":%d,\"syndicateVendors\":%d}",
                events.size(), settledCount, totalEscrow, NOTIFIER.getTotalDispatches(),
                DAO.getAllClients().size(), DAO.getAllVendors().size());
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static void serveJspClean(HttpExchange ex, String filePath) throws IOException {
        Path p = Paths.get(filePath);
        if (!Files.exists(p)) {
            sendHtml(ex, 404, "File not found: " + filePath);
            return;
        }
        String content = Files.readString(p, StandardCharsets.UTF_8);
        content = content.replace("<%= request.getContextPath() %>", "");
        content = content.replaceAll("(?s)<%@.*?%>", "");
        content = content.replaceAll("(?s)<%.*?%>", "");
        if (!content.contains("/js/app.js") && content.contains("</body>")) {
            content = content.replace("</body>", "<script src='/js/app.js'></script></body>");
        }
        sendHtml(ex, 200, content.trim());
    }

    private static EventDAO.UserAccount getActiveUser(HttpExchange ex) {
        String sid = getSessionCookie(ex);
        if (sid == null) return null;
        SessionRecord rec = SESSIONS.get(sid);
        if (rec == null) return null;
        if (System.currentTimeMillis() - rec.lastAccess > SESSION_TTL_MS) {
            SESSIONS.remove(sid);
            return null;
        }
        rec.lastAccess = System.currentTimeMillis();
        return rec.user;
    }

    private static void handleAuth(HttpExchange ex) throws IOException {
        Map<String, String> q = parseQuery(ex.getRequestURI().getRawQuery());
        Map<String, String> form = "POST".equalsIgnoreCase(ex.getRequestMethod()) ? parseForm(ex) : new LinkedHashMap<>();
        String action = form.getOrDefault("action", q.getOrDefault("action", "login"));

        if ("logout".equalsIgnoreCase(action)) {
            String sid = getSessionCookie(ex);
            if (sid != null) SESSIONS.remove(sid);
ex.getResponseHeaders().add("Set-Cookie", "AURASID=; Path=/; Max-Age=0; HttpOnly; SameSite=Strict");
            redirect(ex, "/login.jsp?msg=Session+signed+out+cleanly.");
            return;
        }

        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            redirect(ex, getActiveUser(ex) != null ? "/events" : "/login.jsp");
            return;
        }

        String email = form.getOrDefault("email", "").trim().toLowerCase();
        String pass = form.getOrDefault("password", "");

        try {
            if ("signup".equalsIgnoreCase(action)) {
                EventDAO.UserAccount created = DAO.registerNewUser(
                        email, pass,
                        form.getOrDefault("role", "CLIENT"),
                        form.getOrDefault("fullName", "Verified Member"),
                        form.getOrDefault("tier", ""));
                loginAndRedirect(ex, created);
            } else if ("password".equalsIgnoreCase(action) || "resetPassword".equalsIgnoreCase(action)) {
                String currentPass = form.containsKey("oldPassword") ? form.get("oldPassword") : pass;
                DAO.updateUserPassword(email, currentPass, form.getOrDefault("newPassword", ""));
                redirect(ex, "/login.jsp?msg=Passcode+updated+and+saved+permanently.");
            } else {
                if (UserDAO.isAccountLocked(email)) {
                    long mins = UserDAO.getRemainingLockoutMinutes(email);
                    String lockMsg = "Account locked, try again in " + mins + (mins == 1 ? " minute." : " minutes.");
                    redirect(ex, "/login.jsp?error=" + URLEncoder.encode(lockMsg, StandardCharsets.UTF_8.name()));
                    return;
                }
                EventDAO.UserAccount user = DAO.authenticateUser(email, pass);
                if (user != null) {
                    loginAndRedirect(ex, user);
                } else if (UserDAO.isAccountLocked(email)) {
                    long mins = UserDAO.getRemainingLockoutMinutes(email);
                    String lockMsg = "Account locked, try again in " + mins + (mins == 1 ? " minute." : " minutes.");
                    redirect(ex, "/login.jsp?error=" + URLEncoder.encode(lockMsg, StandardCharsets.UTF_8.name()));
                } else {
                    redirect(ex, "/login.jsp?error=Invalid+credentials+or+passcode.");
                }
            }
        } catch (ExclusiveAccessException e) {
            redirect(ex, "/login.jsp?error=" + URLEncoder.encode(e.getMessage(), StandardCharsets.UTF_8.name()));
        }
    }

    private static void loginAndRedirect(HttpExchange ex, EventDAO.UserAccount account) throws IOException {
        String oldSid = getSessionCookie(ex);
        if (oldSid != null) SESSIONS.remove(oldSid);
        String sid = UUID.randomUUID().toString();
        SESSIONS.put(sid, new SessionRecord(account));
     ex.getResponseHeaders().add("Set-Cookie", "AURASID=" + sid + "; Path=/; Max-Age=1800; HttpOnly; SameSite=Strict");
        redirect(ex, "/events");
    }

    private static void handleEvents(HttpExchange ex) throws IOException {
        EventDAO.UserAccount user = getActiveUser(ex);
        if (user == null) {
            redirect(ex, "/login.jsp");
            return;
        }

        if ("POST".equalsIgnoreCase(ex.getRequestMethod())) {
            Map<String, String> f = parseForm(ex);
            String action = f.getOrDefault("action", "create");
            try {
                if ("create".equalsIgnoreCase(action)) {
                    if ("VENDOR".equalsIgnoreCase(user.role)) {
                        throw new ExclusiveAccessException("Vendors cannot commission client engagements.");
                    }
                    String title = f.get("title");
                    int guests = Integer.parseInt(f.getOrDefault("vipGuests", "50").trim());
                    int cid = "ADMIN".equals(user.role) && f.containsKey("clientId")
                            ? Integer.parseInt(f.get("clientId")) : (user.clientId > 0 ? user.clientId : 1);
                    Event ev = EventType.fromString(f.get("eventType")) == EventType.SUMMIT
                            ? new SummitEvent(title, f.get("venue"), f.get("date"), f.get("securityLevel"), guests)
                            : new GalaEvent(title, f.get("venue"), f.get("date"), f.get("securityLevel"), guests);
                    ev.setClientId(cid);
                    DAO.registerEvent(ev);
                    NOTIFIER.dispatchEncryptedNotification(title, "syndicate@auraprive.in");
                    redirect(ex, "/events?success=Engagement+registered+and+locked.");
                } else if ("update".equalsIgnoreCase(action)) {
                    int eid = Integer.parseInt(f.get("eventId"));
                    verifyClientOwnership(user, eid);
                    DAO.updateEventProtocolAndGuests(eid, f.get("securityLevel"), Integer.parseInt(f.get("vipGuests")));
                    redirect(ex, "/events?success=Protocol+and+VIP+count+updated.");
                } else if ("delete".equalsIgnoreCase(action)) {
                    int eid = Integer.parseInt(f.get("eventId"));
                    verifyClientOwnership(user, eid);
                    DAO.cancelEvent(eid);
                    redirect(ex, "/events?success=Engagement+cancelled.");
                } else if ("vendor_status".equalsIgnoreCase(action)) {
                    if (!"VENDOR".equalsIgnoreCase(user.role) && !"ADMIN".equalsIgnoreCase(user.role)) {
                        throw new ExclusiveAccessException("Only verified syndicate vendors can update fulfillment status.");
                    }
                    DAO.updateVendorFulfillment(Integer.parseInt(f.get("eventId")), f.get("vendorStatus"), user.email);
                    redirect(ex, "/events?success=Vendor+status+updated.");
                } else if ("pay".equalsIgnoreCase(action)) {
                    int eid = Integer.parseInt(f.get("eventId"));
                    Event ev = verifyClientOwnership(user, eid);
                    String vCode = DAO.settleEventPayment(eid, ev.getClientId(), ev.calculateBaseLogisticsFee(),
                            f.get("paymentMethod"), f.get("transactionRef"));
                    redirect(ex, "/events?success=Escrow+Settled!+Royal+Pass+Issued:+" + vCode);
                } else if ("note".equalsIgnoreCase(action)) {
                    int eid = Integer.parseInt(f.get("eventId"));
                    verifyClientOwnership(user, eid);
                    DAO.addConciergeNote(eid, user.role, f.get("noteText"));
                    redirect(ex, "/events?success=Concierge+note+dispatched.");
                }
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : "Unable to process request.";
                redirect(ex, "/events?error=" + URLEncoder.encode(msg, StandardCharsets.UTF_8.name()));
            }
            return;
        }

        Map<String, String> q = parseQuery(ex.getRequestURI().getRawQuery());
        List<Event> events = "CLIENT".equals(user.role) ? DAO.getEventsByClientId(user.clientId) : DAO.getAllEvents();
        sendHtml(ex, 200, StandaloneHtmlRenderer.renderDashboardHtml(user, events, q));
    }

    private static Event verifyClientOwnership(EventDAO.UserAccount user, int eventId) throws ExclusiveAccessException {
        Event existing = DAO.getEventById(eventId);
        if (existing == null) {
            throw new ExclusiveAccessException("Engagement not found.");
        }
        if ("CLIENT".equalsIgnoreCase(user.role) && existing.getClientId() != user.clientId) {
            throw new ExclusiveAccessException("Access denied: You can only manage your own engagements.");
        }
        return existing;
    }

    private static void serveStatic(HttpExchange ex, String filePath, String contentType) throws IOException {
        Path p = Paths.get(filePath);
        if (!Files.exists(p)) {
            sendHtml(ex, 404, "File not found: " + filePath);
            return;
        }
        byte[] bytes = Files.readAllBytes(p);
        ex.getResponseHeaders().set("Content-Type", contentType);
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static void sendHtml(HttpExchange ex, int code, String html) throws IOException {
        byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static void redirect(HttpExchange ex, String location) throws IOException {
        ex.getResponseHeaders().set("Location", location);
        ex.sendResponseHeaders(302, -1);
        ex.close();
    }

    private static String getSessionCookie(HttpExchange ex) {
        List<String> cookies = ex.getRequestHeaders().get("Cookie");
        if (cookies == null) return null;
        for (String header : cookies) {
            for (String part : header.split(";")) {
                String[] kv = part.trim().split("=", 2);
                if (kv.length == 2 && "AURASID".equals(kv[0])) return kv[1];
            }
        }
        return null;
    }

    private static Map<String, String> parseForm(HttpExchange ex) throws IOException {
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        return parseQuery(body);
    }

    private static Map<String, String> parseQuery(String raw) {
        Map<String, String> map = new LinkedHashMap<>();
        if (raw == null || raw.isEmpty()) return map;
        for (String pair : raw.split("&")) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2) {
                map.put(URLDecoder.decode(kv[0], StandardCharsets.UTF_8),
                        URLDecoder.decode(kv[1], StandardCharsets.UTF_8));
            }
        }
        return map;
    }
}