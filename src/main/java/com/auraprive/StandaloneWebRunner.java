package com.auraprive;

import com.auraprive.dao.EventDAO;
import com.auraprive.exception.ExclusiveAccessException;
import com.auraprive.model.*;
import com.auraprive.service.DiscreetNotificationService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.awt.Desktop;
import java.io.*;
import java.net.*;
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
 * Mirrors the Apache Tomcat 9 Servlet/JSP routes ({@code /}, {@code /auth}, {@code /events},
 * {@code /sanctuaries.jsp}, {@code /logistics.jsp}, {@code /telemetry.jsp}) with
 * 30-minute {@code HttpOnly} cookie sessions and role-isolated UI rendering.
 * </p>
 */
public class StandaloneWebRunner {

    private static final EventDAO DAO = new EventDAO();
    private static final DiscreetNotificationService NOTIFIER = new DiscreetNotificationService();
    private static final long SESSION_TTL_MS = 30L * 60L * 1000L; // 30-minute sliding session timeout

    /**
     * Tracks an authenticated session and its most recent activity timestamp.
     */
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
     * Direct container/CLI entrypoint used by Docker {@code CMD} and cloud runtimes.
     * Reads {@code PORT} from the environment (defaulting to {@code 8080}) without opening a desktop browser.
     *
     * @param args optional command-line arguments
     * @throws IOException if the HTTP server socket cannot bind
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
     * Initializes routes on an 8-thread {@link HttpServer} pool and starts listening on {@code port}.
     *
     * @param port        TCP port to bind (e.g., {@code 8080})
     * @param openBrowser {@code true} to launch the system default browser on local Windows runs
     * @throws IOException if socket binding fails
     */
    public static void startServer(int port, boolean openBrowser) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.setExecutor(Executors.newFixedThreadPool(8));

        // Static CSS and JS assets
        server.createContext("/css/", ex -> serveStatic(ex, "src/main/webapp" + ex.getRequestURI().getPath(), "text/css"));
        server.createContext("/js/", ex -> serveStatic(ex, "src/main/webapp" + ex.getRequestURI().getPath(), "application/javascript"));

        // Landing and Pillar views
        server.createContext("/", ex -> {
            String path = ex.getRequestURI().getPath();
            EventDAO.UserAccount user = getActiveUser(ex);
            if ("/".equals(path) || "/index.jsp".equals(path)) {
                sendHtml(ex, 200, renderHomeHtml(user));
            } else if ("/login.jsp".equals(path)) {
                serveStatic(ex, "src/main/webapp/login.jsp", "text/html; charset=UTF-8");
            } else if ("/sanctuaries.jsp".equals(path) || "/sanctuaries".equals(path)) {
                Map<String, String> q = parseQuery(ex.getRequestURI().getRawQuery());
                sendHtml(ex, 200, renderSanctuariesHtml(user, q.get("checkVenue"), q.get("checkDate")));
            } else if ("/logistics.jsp".equals(path) || "/logistics".equals(path)) {
                sendHtml(ex, 200, renderLogisticsHtml(user));
            } else if ("/telemetry.jsp".equals(path) || "/telemetry".equals(path)) {
                sendHtml(ex, 200, renderTelemetryHtml(user));
            } else {
                sendHtml(ex, 404, "<h3>404 - Sanctuary Endpoint Not Found</h3>");
            }
        });

        // Authentication and Role-Isolated Portal controllers
        server.createContext("/auth", StandaloneWebRunner::handleAuth);
        server.createContext("/events", StandaloneWebRunner::handleEvents);
        server.createContext("/dashboard.jsp", StandaloneWebRunner::handleEvents);

        server.start();
        System.out.println("\n[WEB SERVER LIVE] Frontend running at:");
        System.out.println(" -> Landing Page: http://localhost:" + port);
        System.out.println(" -> Login Gate:   http://localhost:" + port + "/login.jsp");

        if (openBrowser && Desktop.isDesktopSupported()) {
            try {
                Desktop.getDesktop().browse(new URI("http://localhost:" + port + "/login.jsp"));
            } catch (Exception ignored) {
            }
        }
    }

    /**
     * Resolves the authenticated {@link EventDAO.UserAccount} from the {@code AURASID} cookie,
     * refreshing its sliding 30-minute expiration timestamp on each request.
     */
    private static EventDAO.UserAccount getActiveUser(HttpExchange ex) {
        String sid = getSessionCookie(ex);
        if (sid == null) {
            return null;
        }
        SessionRecord rec = SESSIONS.get(sid);
        if (rec == null) {
            return null;
        }
        if (System.currentTimeMillis() - rec.lastAccess > SESSION_TTL_MS) {
            SESSIONS.remove(sid);
            return null;
        }
        rec.lastAccess = System.currentTimeMillis();
        return rec.user;
    }

    /**
     * Handles login, persistent self sign-up, passcode updates, and cookie logout on {@code /auth}.
     */
    private static void handleAuth(HttpExchange ex) throws IOException {
        Map<String, String> q = parseQuery(ex.getRequestURI().getRawQuery());
        Map<String, String> form = "POST".equalsIgnoreCase(ex.getRequestMethod()) ? parseForm(ex) : new LinkedHashMap<>();
        String action = form.getOrDefault("action", q.getOrDefault("action", "login"));

        if ("logout".equalsIgnoreCase(action)) {
            String sid = getSessionCookie(ex);
            if (sid != null) {
                SESSIONS.remove(sid);
            }
            ex.getResponseHeaders().add("Set-Cookie", "AURASID=; Path=/; Max-Age=0");
            redirect(ex, "/login.jsp?msg=Session+signed+out+cleanly.");
            return;
        }

        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            EventDAO.UserAccount existing = getActiveUser(ex);
            if (existing != null) {
                redirect(ex, "/events");
            } else {
                redirect(ex, "/login.jsp");
            }
            return;
        }

        String email = form.getOrDefault("email", "").trim().toLowerCase();
        String pass = form.getOrDefault("password", "");

        try {
            if ("signup".equalsIgnoreCase(action)) {
                String role = form.getOrDefault("role", "CLIENT");
                String name = form.getOrDefault("fullName", "Verified Member");
                String tier = form.getOrDefault("tier", "");
                EventDAO.UserAccount created = DAO.registerNewUser(email, pass, role, name, tier);
                loginAndRedirect(ex, created);
            } else if ("password".equalsIgnoreCase(action)) {
                String newPass = form.getOrDefault("newPassword", "");
                DAO.updateUserPassword(email, pass, newPass);
                redirect(ex, "/login.jsp?msg=Passcode+updated+and+saved+permanently.");
            } else {
                EventDAO.UserAccount user = DAO.authenticateUser(email, pass);
                if (user != null) {
                    loginAndRedirect(ex, user);
                } else {
                    redirect(ex, "/login.jsp?error=Invalid+credentials+or+passcode.");
                }
            }
        } catch (ExclusiveAccessException e) {
            redirect(ex, "/login.jsp?error=" + URLEncoder.encode(e.getMessage(), "UTF-8"));
        }
    }

    /**
     * Generates a random UUID session cookie ({@code AURASID}) and redirects to {@code /events}.
     */
    private static void loginAndRedirect(HttpExchange ex, EventDAO.UserAccount account) throws IOException {
        String sid = UUID.randomUUID().toString();
        SESSIONS.put(sid, new SessionRecord(account));
        ex.getResponseHeaders().add("Set-Cookie", "AURASID=" + sid + "; Path=/; Max-Age=1800; HttpOnly");
        redirect(ex, "/events");
    }

    /**
     * Handles role-isolated CRUD, vendor status locking, QR escrow settlement, and concierge
     * note dispatch on {@code /events}.
     */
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
                    String title = f.get("title");
                    String type = f.get("eventType");
                    String venue = f.get("venue");
                    String date = f.get("date");
                    String sec = f.get("securityLevel");
                    int guests = Integer.parseInt(f.getOrDefault("vipGuests", "50").trim());
                    int cid = "ADMIN".equals(user.role) && f.containsKey("clientId")
                            ? Integer.parseInt(f.get("clientId")) : (user.clientId > 0 ? user.clientId : 1);
                    Event ev = EventType.fromString(type) == EventType.SUMMIT
                            ? new SummitEvent(title, venue, date, sec, guests)
                            : new GalaEvent(title, venue, date, sec, guests);
                    ev.setClientId(cid);
                    DAO.registerEvent(ev);
                    NOTIFIER.dispatchEncryptedNotification(title, "syndicate@auraprive.in");
                    redirect(ex, "/events?success=Engagement+registered+and+locked.");
                } else if ("update".equalsIgnoreCase(action)) {
                    DAO.updateEventProtocolAndGuests(Integer.parseInt(f.get("eventId")),
                            f.get("securityLevel"), Integer.parseInt(f.get("vipGuests")));
                    redirect(ex, "/events?success=Protocol+and+VIP+count+updated.");
                } else if ("delete".equalsIgnoreCase(action)) {
                    DAO.cancelEvent(Integer.parseInt(f.get("eventId")));
                    redirect(ex, "/events?success=Engagement+cancelled.");
                } else if ("vendor_status".equalsIgnoreCase(action)) {
                    DAO.updateVendorFulfillment(Integer.parseInt(f.get("eventId")), f.get("vendorStatus"), user.email);
                    redirect(ex, "/events?success=Vendor+status+updated.");
                } else if ("pay".equalsIgnoreCase(action)) {
                    int eid = Integer.parseInt(f.get("eventId"));
                    Event ev = DAO.getEventById(eid);
                    String vCode = DAO.settleEventPayment(eid, ev.getClientId(), ev.calculateBaseLogisticsFee(),
                            f.get("paymentMethod"), f.get("transactionRef"));
                    redirect(ex, "/events?success=Escrow+Settled!+Royal+Pass+Issued:+" + vCode);
                } else if ("note".equalsIgnoreCase(action)) {
                    DAO.addConciergeNote(Integer.parseInt(f.get("eventId")), user.role, f.get("noteText"));
                    redirect(ex, "/events?success=Concierge+note+dispatched.");
                }
            } catch (Exception e) {
                redirect(ex, "/events?error=" + URLEncoder.encode(e.getMessage(), "UTF-8"));
            }
            return;
        }

        Map<String, String> q = parseQuery(ex.getRequestURI().getRawQuery());
        List<Event> events = "CLIENT".equals(user.role) ? DAO.getEventsByClientId(user.clientId) : DAO.getAllEvents();
        sendHtml(ex, 200, renderDashboardHtml(user, events, q));
    }

    /**
     * Renders the responsive landing page with session-aware portal navigation and the Three Pillars.
     */
    private static String renderHomeHtml(EventDAO.UserAccount user) {
        boolean loggedIn = (user != null);
        String portalHref = loggedIn ? "/events" : "/login.jsp";
        String portalLabel = loggedIn ? ("MY ACTIVE PORTAL (" + user.role + ")") : "MY ACTIVE PORTAL";
        String powerHref = loggedIn ? "/auth?action=logout" : "/login.jsp";
        String powerTitle = loggedIn ? "Sign Out & Terminate Session" : "Sign In to Portal";

        return "<!DOCTYPE html><html lang='en'><head><meta charset='UTF-8'>"
            + "<meta name='viewport' content='width=device-width, initial-scale=1.0'>"
            + "<title>AURA PRIVÉ — By Sovereign Invitation Only</title>"
            + "<link rel='stylesheet' href='/css/luxury-style.css'>"
            + "<style>"
            + "body{background:radial-gradient(circle at top,#1b150e 0%,#090807 65%);color:#f5efe6;font-family:Inter,sans-serif;margin:0;}"
            + ".top-nav{display:flex;justify-content:space-between;align-items:center;padding:22px 48px;border-bottom:1px solid rgba(212,175,55,0.14);}"
            + ".brand{font-family:Georgia,serif;letter-spacing:5px;color:#d4af37;font-size:18px;text-decoration:none;}"
            + ".nav-links{display:flex;align-items:center;gap:26px;font-size:11px;letter-spacing:2px;}"
            + ".nav-links a{color:#c7b89e;text-decoration:none;}"
            + ".portal-pill{border:1px solid rgba(212,175,55,0.45);padding:8px 15px;border-radius:6px;color:#d4af37 !important;background:rgba(212,175,55,0.06);}"
            + ".power-icon{display:inline-flex;align-items:center;justify-content:center;width:32px;height:32px;border-radius:50%;border:1px solid #8a3434;color:#e06c6c !important;font-size:14px;}"
            + ".hero-wrap{max-width:780px;margin:84px auto 96px;padding:0 24px;text-align:center;}"
            + ".hero-card{background:rgba(18,15,11,0.88);border:1px solid rgba(212,175,55,0.28);border-radius:14px;padding:54px 42px;box-shadow:0 24px 60px rgba(0,0,0,0.65);}"
            + ".eyebrow{font-size:10px;letter-spacing:3.5px;color:#d4af37;text-transform:uppercase;margin-bottom:16px;}"
            + ".hero-title{font-family:Georgia,serif;font-size:46px;font-weight:400;margin:0 0 18px;color:#f7f1e7;}"
            + ".hero-sub{color:#b5a790;font-size:15px;line-height:1.7;max-width:560px;margin:0 auto 32px;}"
            + ".cta-gold{display:inline-block;background:linear-gradient(135deg,#e5c158,#c59b27);color:#0b0907;font-weight:700;font-size:11px;letter-spacing:2.2px;padding:15px 30px;border-radius:6px;text-decoration:none;}"
            + ".pillars-sec{max-width:1220px;margin:0 auto 90px;padding:0 32px;}"
            + ".sec-head{text-align:center;margin-bottom:44px;}.sec-head h2{font-family:Georgia,serif;font-size:32px;font-weight:400;margin:8px 0 0;}"
            + ".grid-3{display:grid;grid-template-columns:repeat(auto-fit,minmax(310px,1fr));gap:24px;}"
            + ".pillar-card{background:#120f0c;border:1px solid #2b2317;border-radius:12px;padding:32px 28px;display:flex;flex-direction:column;justify-content:space-between;}"
            + ".pillar-num{font-size:11px;letter-spacing:2.5px;color:#d4af37;margin-bottom:12px;}"
            + ".pillar-card h3{font-family:Georgia,serif;font-size:22px;font-weight:400;margin:0 0 12px;}"
            + ".pillar-card p{color:#a89b84;font-size:13.5px;line-height:1.7;margin:0 0 24px;}"
            + ".pillar-link{color:#d4af37;text-decoration:none;font-size:12px;letter-spacing:1px;font-weight:600;}"
            + "</style></head><body>"
            + "<nav class='top-nav'><a href='/index.jsp' class='brand'>AURA PRIVÉ</a>"
            + "<div class='nav-links'><a href='#pillars'>BESPOKE PILLARS</a>"
            + "<a href='" + portalHref + "' class='portal-pill'>" + portalLabel + "</a>"
            + "<a href='" + powerHref + "' class='power-icon' title='" + powerTitle + "'>&#9211;</a></div></nav>"
            + "<section class='hero-wrap'><div class='hero-card'>"
            + "<div class='eyebrow'>BY SOVEREIGN INVITATION ONLY</div>"
            + "<h1 class='hero-title'>Architecting the Unseen.</h1>"
            + "<p class='hero-sub'>From zero-airspace heritage palace buyouts in Udaipur to closed-door diplomatic summits in Jodhpur, Aura Privé orchestrates gatherings beyond the public ledger.</p>"
            + "<a href='" + portalHref + "' class='cta-gold'>ENTER SOVEREIGN PORTAL</a></div></section>"
            + "<section id='pillars' class='pillars-sec'><div class='sec-head'><div class='eyebrow'>OPERATIONAL CAPABILITIES</div><h2>The Three Pillars of Discretion</h2></div>"
            + "<div class='grid-3'>"
            + "<div class='pillar-card'><div><div class='pillar-num'>01 / SANCTUARY BUYOUTS</div><h3>Royal Palace Enclaves</h3>"
            + "<p>Complete acoustic, maritime, and airspace isolation across heritage Indian palaces and private island estates with single-client date locking.</p></div>"
            + "<a href='/sanctuaries.jsp' class='pillar-link'>Commission Sanctuary Buyout &rarr;</a></div>"
            + "<div class='pillar-card'><div><div class='pillar-num'>02 / SOVEREIGN LOGISTICS</div><h3>Polymorphic Curation</h3>"
            + "<p>Dynamic logistics modeling tailored to Royal Galas ($25k base) and Diplomatic Summits ($40k base + airspace lock) with real-time clearance verification.</p></div>"
            + "<a href='/logistics.jsp' class='pillar-link'>Launch Logistics Engine &rarr;</a></div>"
            + "<div class='pillar-card'><div><div class='pillar-num'>03 / ZERO-TRUST TELEMETRY</div><h3>Encrypted Dispatch</h3>"
            + "<p>Asynchronous thread-pooled concierge notifications and role-isolated portals for Verified Clients and Syndicate Vendors.</p></div>"
            + "<a href='/telemetry.jsp' class='pillar-link'>Open Role-Isolated Terminal &rarr;</a></div>"
            + "</div></section></body></html>";
    }

    /**
     * Renders Pillar 01: Verified Heritage Palace Enclaves and live single-client date-lock checker.
     */
    private static String renderSanctuariesHtml(EventDAO.UserAccount user, String checkVenue, String checkDate) {
        boolean loggedIn = (user != null);
        boolean isVendor = loggedIn && "VENDOR".equalsIgnoreCase(user.role);
        String portalHref = loggedIn ? "/events" : "/login.jsp";
        String portalLabel = loggedIn ? ("MY ACTIVE PORTAL (" + user.role + ")") : "SIGN IN TO COMMISSION";
        String btnText = isVendor ? "VIEW VENDOR DISPATCHES &rarr;" : "COMMISSION THIS SANCTUARY &rarr;";

        String resultHtml = "";
        if (checkVenue != null && checkDate != null && !checkDate.trim().isEmpty()) {
            boolean ok = DAO.isVenueAvailable(checkVenue, checkDate, 0);
            resultHtml = "<div style='margin-top:14px;padding:12px 16px;border-radius:8px;font-size:13px;background:"
                + (ok ? "#13261a;color:#8ef0ab;border:1px solid #2e7d47;" : "#2b1212;color:#ff9c9c;border:1px solid #8a2c2c;") + "'>"
                + "<strong>" + Event.escapeHtml(checkVenue) + "</strong> on <strong>" + Event.escapeHtml(checkDate) + "</strong>: "
                + (ok ? "AVAILABLE FOR EXCLUSIVE SINGLE-CLIENT LOCK" : "LOCKED — ALREADY RESERVED BY ANOTHER SOVEREIGN ENGAGEMENT") + "</div>";
        }

        String u1 = isVendor ? "/events" : (loggedIn ? "/events?presetVenue=Taj+Lake+Palace,+Udaipur#commissionForm" : "/login.jsp");
        String u2 = isVendor ? "/events" : (loggedIn ? "/events?presetVenue=Umaid+Bhawan+Palace,+Jodhpur#commissionForm" : "/login.jsp");
        String u3 = isVendor ? "/events" : (loggedIn ? "/events?presetVenue=Rambagh+Royal+Enclave,+Jaipur#commissionForm" : "/login.jsp");

        return "<!DOCTYPE html><html><head><meta charset='UTF-8'>"
            + "<meta name='viewport' content='width=device-width, initial-scale=1.0'>"
            + "<title>AURA PRIVÉ — Heritage Sanctuaries</title>"
            + "<link rel='stylesheet' href='/css/luxury-style.css'>"
            + "<style>body{background:#0a0908;color:#f5efe6;font-family:Inter,sans-serif;margin:0;}"
            + ".top-nav{display:flex;justify-content:space-between;align-items:center;padding:20px 44px;border-bottom:1px solid #2b2317;}"
            + ".brand{font-family:Georgia,serif;letter-spacing:4px;color:#d4af37;font-size:18px;text-decoration:none;}"
            + ".wrap{max-width:1180px;margin:36px auto;padding:0 24px;}.card-grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(320px,1fr));gap:22px;margin-bottom:30px;}"
            + ".card{background:#120f0c;border:1px solid #2b2317;border-radius:12px;padding:24px;}.tag{color:#d4af37;font-size:10px;letter-spacing:2px;}"
            + ".btn-gold{display:inline-block;background:#d4af37;color:#0a0908;font-weight:700;font-size:11px;letter-spacing:1.5px;padding:10px 16px;border-radius:6px;text-decoration:none;border:none;cursor:pointer;}"
            + ".inp{background:#0a0908;color:#f5efe6;border:1px solid #382e20;padding:10px;border-radius:6px;font-size:13px;}</style></head><body>"
            + "<nav class='top-nav'><a href='/index.jsp' class='brand'>AURA PRIVÉ</a><div style='display:flex;gap:20px;align-items:center;font-size:12px;'>"
            + "<a href='/index.jsp' style='color:#c7b89e;text-decoration:none;'>SANCTUARY HOME</a><a href='" + portalHref + "' class='btn-gold'>" + portalLabel + "</a></div></nav>"
            + "<div class='wrap'><div class='tag'>01 / SINGLE-CLIENT SANCTUARY BUYOUTS</div><h1 style='font-family:Georgia,serif;font-weight:400;margin:8px 0 24px;'>Verified Heritage Palace Enclaves</h1>"
            + "<div class='card-grid'>"
            + "<div class='card'><div class='tag'>ISLAND MARITIME EXCLUSIVITY</div><h3 style='font-family:Georgia,serif;font-weight:400;'>Taj Lake Palace, Udaipur</h3><p style='color:#a89b84;font-size:13px;line-height:1.6;'>Full Lake Pichola boat-corridor lockdown, no-fly drone perimeter, and 65 royal suites reserved under a single NDA.</p><a href='" + u1 + "' class='btn-gold'>" + btnText + "</a></div>"
            + "<div class='card'><div class='tag'>DIPLOMATIC AIRSPACE SANCTUARY</div><h3 style='font-family:Georgia,serif;font-weight:400;'>Umaid Bhawan Palace, Jodhpur</h3><p style='color:#a89b84;font-size:13px;line-height:1.6;'>Private helipad tarmac access, subterranean encrypted briefing vaults, and 26 acres of walled sandstone gardens.</p><a href='" + u2 + "' class='btn-gold'>" + btnText + "</a></div>"
            + "<div class='card'><div class='tag'>ROYAL HERITAGE ENCLAVE</div><h3 style='font-family:Georgia,serif;font-weight:400;'>Rambagh Royal Enclave, Jaipur</h3><p style='color:#a89b84;font-size:13px;line-height:1.6;'>Zero-press residential buyout with bespoke state banquet curation and biometric perimeter access gates.</p><a href='" + u3 + "' class='btn-gold'>" + btnText + "</a></div>"
            + "</div><div class='card'><div class='tag'>REAL-TIME JDBC DATE-LOCK VERIFIER</div><h3 style='font-family:Georgia,serif;font-weight:400;margin-top:6px;'>Check Single-Client Sanctuary Availability</h3>"
            + "<form method='GET' action='/sanctuaries.jsp' style='display:flex;flex-wrap:wrap;gap:12px;align-items:center;'>"
            + "<select name='checkVenue' class='inp'><option>Taj Lake Palace, Udaipur</option><option>Umaid Bhawan Palace, Jodhpur</option><option>Rambagh Royal Enclave, Jaipur</option></select>"
            + "<input type='date' name='checkDate' class='inp' value='" + (checkDate != null ? Event.escapeHtml(checkDate) : "2026-12-31") + "' required>"
            + "<button type='submit' class='btn-gold'>VERIFY DATE LOCK</button></form>" + resultHtml + "</div></div></body></html>";
    }

    /**
     * Renders Pillar 02: Polymorphic Logistics & Escrow Fee Estimator.
     */
    private static String renderLogisticsHtml(EventDAO.UserAccount user) {
        boolean loggedIn = (user != null);
        boolean isVendor = loggedIn && "VENDOR".equalsIgnoreCase(user.role);
        String portalHref = loggedIn ? "/events" : "/login.jsp";
        String portalLabel = loggedIn ? ("MY ACTIVE PORTAL (" + user.role + ")") : "SIGN IN TO LOCK";
        String proceedHref = isVendor ? "/events" : (loggedIn ? "/events?presetType=GALA&presetGuests=60#commissionForm" : "/login.jsp");
        String proceedText = isVendor ? "OPEN VENDOR DISPATCH QUEUE &rarr;" : (loggedIn ? "PRE-FILL BOOKING FORM IN PORTAL &rarr;" : "SIGN IN TO COMMISSION CONFIGURATION &rarr;");

        return "<!DOCTYPE html><html><head><meta charset='UTF-8'>"
            + "<meta name='viewport' content='width=device-width, initial-scale=1.0'>"
            + "<title>AURA PRIVÉ — Polymorphic Logistics Engine</title>"
            + "<link rel='stylesheet' href='/css/luxury-style.css'>"
            + "<style>body{background:#0a0908;color:#f5efe6;font-family:Inter,sans-serif;margin:0;}"
            + ".top-nav{display:flex;justify-content:space-between;align-items:center;padding:20px 44px;border-bottom:1px solid #2b2317;}"
            + ".brand{font-family:Georgia,serif;letter-spacing:4px;color:#d4af37;font-size:18px;text-decoration:none;}"
            + ".wrap{max-width:920px;margin:38px auto;padding:0 24px;}.panel{background:#120f0c;border:1px solid #2b2317;border-radius:12px;padding:30px;}"
            + ".inp{width:100%;background:#0a0908;color:#f5efe6;border:1px solid #382e20;padding:11px;border-radius:6px;font-size:13px;box-sizing:border-box;}"
            + ".btn-gold{display:inline-block;background:#d4af37;color:#0a0908;font-weight:700;font-size:11px;letter-spacing:1.5px;padding:12px 20px;border-radius:6px;text-decoration:none;}"
            + ".row-line{display:flex;justify-content:space-between;padding:10px 0;border-bottom:1px solid #1f1a13;font-size:14px;}</style></head><body>"
            + "<nav class='top-nav'><a href='/index.jsp' class='brand'>AURA PRIVÉ</a><div style='display:flex;gap:20px;align-items:center;font-size:12px;'>"
            + "<a href='/index.jsp' style='color:#c7b89e;text-decoration:none;'>SANCTUARY HOME</a><a href='" + portalHref + "' class='btn-gold'>" + portalLabel + "</a></div></nav>"
            + "<div class='wrap'><div style='color:#d4af37;font-size:10px;letter-spacing:2.5px;'>02 / RUNTIME POLYMORPHIC FEE ENGINE</div>"
            + "<h1 style='font-family:Georgia,serif;font-weight:400;margin:8px 0 22px;'>Sovereign Logistics & Escrow Estimator</h1><div class='panel'>"
            + "<div style='display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:16px;margin-bottom:24px;'>"
            + "<div><label style='font-size:11px;color:#c7b89e;'>EVENT ARCHITECTURE SUBCLASS</label><select id='eType' class='inp' onchange='recalc()'><option value='GALA'>GalaEvent (Royal Heritage Gala)</option><option value='SUMMIT'>SummitEvent (Diplomatic Summit)</option></select></div>"
            + "<div><label style='font-size:11px;color:#c7b89e;'>VERIFIED VIP DELEGATES (1 – 500)</label><input id='eGuests' type='number' class='inp' value='60' min='1' max='500' oninput='recalc()'></div>"
            + "<div><label style='font-size:11px;color:#c7b89e;'>SECURITY CLEARANCE PROTOCOL</label><select id='eClearance' class='inp' onchange='recalc()'><option value='Maximum Discretion'>Maximum Discretion</option><option value='Diplomatic Tier'>Diplomatic Tier</option><option value='Sovereign Protocol'>Sovereign Protocol</option></select></div></div>"
            + "<div style='background:#0a0908;border:1px solid #2c2419;border-radius:8px;padding:18px;margin-bottom:20px;'>"
            + "<div class='row-line'><span>Base Sanctuary Retainer</span><strong id='baseFee'>$25,000.00</strong></div>"
            + "<div class='row-line'><span>VIP Tactical & Hospitality Allocation</span><strong id='guestFee'>$90,000.00</strong></div>"
            + "<div class='row-line'><span>Zero-Airspace Lockdown Surcharge</span><strong id='airFee'>$0.00</strong></div>"
            + "<div class='row-line' style='border-bottom:none;font-size:18px;color:#d4af37;'><span>Total Polymorphic Logistics Fee</span><strong id='totalFee'>$115,000.00</strong></div></div>"
            + "<a id='proceedBtn' href='" + proceedHref + "' class='btn-gold'>" + proceedText + "</a></div></div>"
            + "<script>var loggedIn=" + loggedIn + ";var isVendor=" + isVendor + ";function fmt(n){return '$'+n.toLocaleString('en-US',{minimumFractionDigits:2,maximumFractionDigits:2});}"
            + "function recalc(){var t=document.getElementById('eType').value;var g=Math.max(1,Math.min(500,parseInt(document.getElementById('eGuests').value||'1')));"
            + "var c=document.getElementById('eClearance').value;var b=(t==='SUMMIT')?40000:25000;var pg=(t==='SUMMIT')?2200*g:1500*g;"
            + "var a=(t==='SUMMIT'&&c==='Maximum Discretion')?15000:0;document.getElementById('baseFee').innerText=fmt(b);document.getElementById('guestFee').innerText=fmt(pg);"
            + "document.getElementById('airFee').innerText=fmt(a);document.getElementById('totalFee').innerText=fmt(b+pg+a);"
            + "if(loggedIn&&!isVendor){document.getElementById('proceedBtn').href='/events?presetType='+t+'&presetGuests='+g+'#commissionForm';}}recalc();</script></body></html>";
    }

    /**
     * Renders Pillar 03: Zero-Trust Telemetry & Privacy Vault metrics.
     */
    private static String renderTelemetryHtml(EventDAO.UserAccount user) {
        boolean loggedIn = (user != null);
        String portalHref = loggedIn ? "/events" : "/login.jsp";
        String portalLabel = loggedIn ? ("MY ACTIVE PORTAL (" + user.role + ")") : "AUTHENTICATE TERMINAL";
        String launchText = loggedIn ? ("OPEN MY ROLE-ISOLATED TERMINAL (" + user.role + ") &rarr;") : "SIGN IN TO ROLE-ISOLATED TERMINAL &rarr;";
        int activeEvents = DAO.getAllEvents().size();
        int dispatches = NOTIFIER.getTotalDispatches();

        return "<!DOCTYPE html><html><head><meta charset='UTF-8'>"
            + "<meta name='viewport' content='width=device-width, initial-scale=1.0'>"
            + "<title>AURA PRIVÉ — Zero-Trust Telemetry</title>"
            + "<link rel='stylesheet' href='/css/luxury-style.css'>"
            + "<style>body{background:#0a0908;color:#f5efe6;font-family:Inter,sans-serif;margin:0;}"
            + ".top-nav{display:flex;justify-content:space-between;align-items:center;padding:20px 44px;border-bottom:1px solid #2b2317;}"
            + ".brand{font-family:Georgia,serif;letter-spacing:4px;color:#d4af37;font-size:18px;text-decoration:none;}"
            + ".wrap{max-width:1040px;margin:38px auto;padding:0 24px;}.stats{display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:18px;margin-bottom:26px;}"
            + ".stat-box{background:#120f0c;border:1px solid #2b2317;border-radius:10px;padding:22px;}.stat-val{font-size:28px;color:#d4af37;font-family:Georgia,serif;margin-top:6px;}"
            + ".btn-gold{display:inline-block;background:#d4af37;color:#0a0908;font-weight:700;font-size:11px;letter-spacing:1.5px;padding:12px 20px;border-radius:6px;text-decoration:none;}</style></head><body>"
            + "<nav class='top-nav'><a href='/index.jsp' class='brand'>AURA PRIVÉ</a><div style='display:flex;gap:20px;align-items:center;font-size:12px;'>"
            + "<a href='/index.jsp' style='color:#c7b89e;text-decoration:none;'>SANCTUARY HOME</a><a href='" + portalHref + "' class='btn-gold'>" + portalLabel + "</a></div></nav>"
            + "<div class='wrap'><div style='color:#d4af37;font-size:10px;letter-spacing:2.5px;'>03 / ZERO-EXPOSURE PRIVACY ARCHITECTURE</div>"
            + "<h1 style='font-family:Georgia,serif;font-weight:400;margin:8px 0 22px;'>Zero-Trust Telemetry & Privacy Vault</h1>"
            + "<div class='stats'>"
            + "<div class='stat-box'><div style='font-size:11px;color:#a89b84;'>ACTIVE SEALED ENGAGEMENTS</div><div class='stat-val'>" + activeEvents + "</div></div>"
            + "<div class='stat-box'><div style='font-size:11px;color:#a89b84;'>ASYNC THREAD-POOL PACKETS</div><div class='stat-val'>" + dispatches + "</div></div>"
            + "<div class='stat-box'><div style='font-size:11px;color:#a89b84;'>PUBLIC MEDIA / REVIEW EXPOSURE</div><div class='stat-val' style='color:#8ef0ab;'>0.0% (BLOCKED)</div></div>"
            + "<div class='stat-box'><div style='font-size:11px;color:#a89b84;'>VENDOR CLIENT-IDENTITY MASK</div><div class='stat-val' style='color:#8ef0ab;'>ENFORCED</div></div></div>"
            + "<div style='background:#120f0c;border:1px solid #2b2317;border-radius:12px;padding:26px;line-height:1.8;font-size:13.5px;color:#c7b89e;'>"
            + "<h3 style='font-family:Georgia,serif;color:#d4af37;margin-top:0;font-weight:400;'>Why Aura Privé Prohibits Public Photo/Video Uploads & Public Reviews</h3>"
            + "<ul style='margin:0 0 20px;padding-left:20px;'>"
            + "<li><strong>Zero-Exposure Mandate:</strong> Sovereign gatherings prohibit unencrypted media uploads, EXIF metadata leaks, or public guest testimonials.</li>"
            + "<li><strong>Blind Vendor Fulfillment:</strong> Syndicate vendors receive venue coordinates and clearance tiers while patron names remain redacted (<code>Redacted (Client #ID)</code>).</li>"
            + "<li><strong>Role-Isolated Session Guard:</strong> Every <code>/events</code> request is intercepted by <code>AuthFilter</code> and cryptographically hashed via SHA-256.</li></ul>"
            + "<a href='" + portalHref + "' class='btn-gold'>" + launchText + "</a></div></div></body></html>";
    }

    /**
     * Renders the role-isolated dashboard ({@code /events}) with QR Escrow billing modal,
     * printable Royal Access Pass voucher modal, encrypted concierge notes, and booking form.
     */
    private static String renderDashboardHtml(EventDAO.UserAccount user, List<Event> events, Map<String, String> q) {
        String success = q.get("success");
        String error = q.get("error");
        String presetVenue = q.getOrDefault("presetVenue", "");
        String presetType = q.getOrDefault("presetType", "GALA");
        String presetGuests = q.getOrDefault("presetGuests", "50");

        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html><head><meta charset='UTF-8'>")
          .append("<meta name='viewport' content='width=device-width, initial-scale=1.0'>")
          .append("<title>AURA PRIVÉ — Portal</title>")
          .append("<link rel='stylesheet' href='/css/luxury-style.css'></head>")
          .append("<body style='background:#0a0908;color:#f5efe6;font-family:Inter,sans-serif;margin:0;'>")
          .append("<nav class='top-nav' style='display:flex;justify-content:space-between;align-items:center;padding:18px 40px;border-bottom:1px solid #2b2317;'>")
          .append("<a href='/index.jsp' style='font-family:Georgia,serif;letter-spacing:4px;color:#d4af37;font-size:18px;text-decoration:none;'>AURA PRIVÉ</a>")
          .append("<div class='nav-links' style='display:flex;gap:20px;align-items:center;font-size:12px;'>")
          .append("<a href='/index.jsp' style='color:#c7b89e;text-decoration:none;'>SANCTUARY HOME</a>")
          .append("<span style='color:#d4af37;'>").append(Event.escapeHtml(user.email.toUpperCase()))
          .append(" [").append(user.role).append("]</span>")
          .append("<a href='/auth?action=logout' title='Sign Out' style='color:#e06c6c;border:1px solid #5c2828;border-radius:50%;padding:5px 9px;text-decoration:none;'>&#9211;</a>")
          .append("</div></nav><div class='container' style='max-width:1340px;margin:28px auto;padding:0 24px;'>");

        if (success != null) {
            sb.append("<div style='background:#13261a;border:1px solid #2e7d47;color:#8ef0ab;padding:12px 18px;border-radius:8px;margin-bottom:16px;'>")
              .append(Event.escapeHtml(success)).append("</div>");
        }
        if (error != null) {
            sb.append("<div style='background:#2b1212;border:1px solid #8a2c2c;color:#ff9c9c;padding:12px 18px;border-radius:8px;margin-bottom:16px;'>")
              .append(Event.escapeHtml(error)).append("</div>");
        }

        String heading = "ADMIN".equals(user.role) ? "Executive Developer & Concierge Console"
                : ("VENDOR".equals(user.role) ? "Syndicate Vendor Operations & Logistics Dispatch" : "My Commissioned Engagements");
        sb.append("<h2 style='font-family:Georgia,serif;font-weight:400;margin-bottom:16px;'>").append(heading).append("</h2>");

        sb.append("<div style='background:#12100d;border:1px solid #2c2419;border-radius:10px;overflow-x:auto;padding:16px;'>")
          .append("<table style='width:100%;border-collapse:collapse;font-size:12px;text-align:left;'>")
          .append("<thead><tr style='color:#d4af37;border-bottom:1px solid #2c2419;'>")
          .append("<th style='padding:10px;'>ID</th><th>CLIENT</th><th>TITLE & CLASS</th><th>VENUE</th><th>DATE</th>")
          .append("<th>GUESTS</th><th>CLEARANCE</th><th>VENDOR STATUS</th><th>FEE & ESCROW</th><th>CONCIERGE NOTES</th><th>ACTIONS</th></tr></thead><tbody>");

        for (Event ev : events) {
            String clientLabel = "VENDOR".equals(user.role) ? "Redacted (Client #" + ev.getClientId() + ")" : Event.escapeHtml(ev.getClientName());
            boolean isSettled = ev.getPaymentStatus() == PaymentStatus.SETTLED_WITH_VOUCHER;
            String feeFormatted = String.format("$%,.2f", ev.calculateBaseLogisticsFee());

            sb.append("<tr style='border-bottom:1px solid #1f1a13;'>")
              .append("<td style='padding:12px 10px;color:#d4af37;'>#PRV-").append(String.format("%03d", ev.getId())).append("</td>")
              .append("<td>").append(clientLabel).append("</td>")
              .append("<td><strong>").append(Event.escapeHtml(ev.getTitle())).append("</strong><br><span style='color:#d4af37;font-size:10px;'>[")
              .append(ev.getEventType()).append("]</span></td>")
              .append("<td>").append(Event.escapeHtml(ev.getVenue())).append("</td>")
              .append("<td>").append(Event.escapeHtml(ev.getDate())).append("</td>")
              .append("<td>").append(ev.getVipGuests()).append("</td>")
              .append("<td>").append(Event.escapeHtml(ev.getSecurityLevel())).append("</td>")
              .append("<td style='color:#e3b868;'>").append(Event.escapeHtml(ev.getVendorStatus())).append("</td>")
              .append("<td><strong>").append(feeFormatted).append("</strong><br><span style='font-size:10px;color:")
              .append(isSettled ? "#7ce89e;'>" + Event.escapeHtml(ev.getVoucherCode()) : "#e69f5c;'>" + Event.escapeHtml(ev.getPaymentStatusLabel()))
              .append("</span></td>")
              .append("<td style='max-width:210px;'><div style='font-size:11px;color:#c2b59b;margin-bottom:6px;'>")
              .append(Event.escapeHtml(ev.getConciergeNotes())).append("</div>")
              .append("<form method='POST' action='/events' style='display:flex;gap:4px;'>")
              .append("<input type='hidden' name='action' value='note'><input type='hidden' name='eventId' value='").append(ev.getId()).append("'>")
              .append("<input name='noteText' placeholder='Send note...' required style='background:#0a0908;border:1px solid #382e20;color:#fff;padding:4px 6px;font-size:11px;width:110px;'>")
              .append("<button type='submit' style='background:#2b2317;color:#d4af37;border:1px solid #d4af37;padding:4px 7px;cursor:pointer;font-size:10px;'>SEND</button></form></td>")
              .append("<td style='padding:10px;'>");

            if ("VENDOR".equals(user.role)) {
                sb.append("<form method='POST' action='/events' style='display:flex;flex-direction:column;gap:5px;'>")
                  .append("<input type='hidden' name='action' value='vendor_status'><input type='hidden' name='eventId' value='").append(ev.getId()).append("'>")
                  .append("<select name='vendorStatus' style='background:#0a0908;color:#fff;border:1px solid #382e20;padding:4px;font-size:11px;'>")
                  .append("<option>Accepted & Team Assigned</option><option>Airspace & Perimeter Secured</option><option>Deployed On-Site</option><option>Declined by Vendor</option></select>")
                  .append("<button type='submit' style='background:#d4af37;color:#000;border:none;padding:5px;font-weight:600;cursor:pointer;font-size:11px;'>CONFIRM ACTION</button></form>");
            } else {
                if (!isSettled) {
                    sb.append("<button onclick=\"openPayModal(").append(ev.getId()).append(",'").append(Event.escapeHtml(ev.getTitle()))
                      .append("','").append(feeFormatted).append("')\" style='background:#d4af37;color:#000;border:none;padding:6px 10px;font-weight:700;cursor:pointer;font-size:11px;border-radius:4px;margin-bottom:5px;width:100%;'>PAY ESCROW & QR</button>");
                } else {
                    sb.append("<button onclick=\"openVoucherModal('").append(Event.escapeHtml(ev.getVoucherCode())).append("','")
                      .append(Event.escapeHtml(ev.getTitle())).append("','").append(Event.escapeHtml(ev.getVenue())).append("','")
                      .append(Event.escapeHtml(ev.getDate())).append("','").append(feeFormatted).append("','")
                      .append(Event.escapeHtml(ev.getTransactionRef())).append("')\" style='background:#183824;color:#8ef0ab;border:1px solid #2e7d47;padding:6px 10px;font-weight:600;cursor:pointer;font-size:11px;border-radius:4px;margin-bottom:5px;width:100%;'>VIEW ROYAL PASS</button>");
                }
                sb.append("<form method='POST' action='/events' style='display:inline;'>")
                  .append("<input type='hidden' name='action' value='delete'><input type='hidden' name='eventId' value='").append(ev.getId()).append("'>")
                  .append("<button type='submit' style='background:#2b1212;color:#ff8f8f;border:1px solid #752727;padding:4px 8px;cursor:pointer;font-size:10px;width:100%;'>CANCEL</button></form>");
            }
            sb.append("</td></tr>");
        }
        sb.append("</tbody></table></div>");

        if (!"VENDOR".equals(user.role)) {
            sb.append("<div id='commissionForm' style='background:#12100d;border:1px solid #d4af37;border-radius:10px;padding:20px;margin-top:22px;'>")
              .append("<h3 style='font-family:Georgia,serif;color:#d4af37;margin-top:0;'>Commission New Bespoke Engagement</h3>")
              .append("<form method='POST' action='/events' style='display:grid;grid-template-columns:repeat(auto-fit,minmax(170px,1fr));gap:12px;'>")
              .append("<input type='hidden' name='action' value='create'>")
              .append("<select name='eventType' style='background:#0a0908;color:#fff;border:1px solid #382e20;padding:10px;'>")
              .append("<option value='GALA'").append("GALA".equalsIgnoreCase(presetType) ? " selected" : "").append(">Royal Gala ($25k + $1.5k/Guest)</option>")
              .append("<option value='SUMMIT'").append("SUMMIT".equalsIgnoreCase(presetType) ? " selected" : "").append(">Sovereign Summit ($40k + $2.2k/Guest)</option></select>")
              .append("<input name='title' placeholder='Engagement Title' required style='background:#0a0908;color:#fff;border:1px solid #382e20;padding:10px;'>")
              .append("<input name='venue' placeholder='Sanctuary Palace Venue' value='").append(Event.escapeHtml(presetVenue)).append("' required style='background:#0a0908;color:#fff;border:1px solid #382e20;padding:10px;'>")
              .append("<input type='date' name='date' required style='background:#0a0908;color:#fff;border:1px solid #382e20;padding:10px;'>")
              .append("<input type='number' name='vipGuests' value='").append(Event.escapeHtml(presetGuests)).append("' min='1' max='500' required style='background:#0a0908;color:#fff;border:1px solid #382e20;padding:10px;'>")
              .append("<select name='securityLevel' style='background:#0a0908;color:#fff;border:1px solid #382e20;padding:10px;'><option>Maximum Discretion</option><option>Diplomatic Tier</option><option>Sovereign Protocol</option></select>")
              .append("<button type='submit' style='grid-column:1/-1;background:#d4af37;color:#000;border:none;padding:12px;font-weight:700;letter-spacing:1px;cursor:pointer;'>AUTHORIZE & REGISTER ENGAGEMENT</button>")
              .append("</form></div>");
        }

        sb.append("<div id='payModal' style='display:none;position:fixed;inset:0;background:rgba(0,0,0,0.82);align-items:center;justify-content:center;z-index:999;'>")
          .append("<div class='modal-box' style='background:#14110d;border:1px solid #d4af37;border-radius:12px;padding:28px;max-width:440px;width:90%;text-align:center;'>")
          .append("<h3 style='font-family:Georgia,serif;color:#d4af37;margin-top:0;'>Sovereign Escrow Billing & QR</h3>")
          .append("<p id='payTitle' style='color:#e8dec8;font-size:14px;'></p>")
          .append("<div id='payAmount' style='font-size:24px;font-weight:700;color:#d4af37;margin:8px 0;'></div>")
          .append("<img id='qrImg' alt='Escrow QR' style='width:160px;height:160px;border:4px solid #d4af37;border-radius:8px;background:#fff;margin:10px auto;'>")
          .append("<form method='POST' action='/events' style='margin-top:14px;display:flex;flex-direction:column;gap:10px;'>")
          .append("<input type='hidden' name='action' value='pay'><input type='hidden' id='payEventId' name='eventId'>")
          .append("<select name='paymentMethod' style='background:#0a0908;color:#fff;border:1px solid #382e20;padding:9px;'><option>Sovereign UPI / QR Instant Wire</option><option>RTGS Private Vault Transfer</option></select>")
          .append("<input name='transactionRef' placeholder='Enter UTR / Wire Ref (e.g., UTR20268891)' required style='background:#0a0908;color:#fff;border:1px solid #382e20;padding:9px;'>")
          .append("<button type='submit' style='background:#d4af37;color:#000;border:none;padding:11px;font-weight:700;cursor:pointer;'>VERIFY PAYMENT & ISSUE ROYAL PASS</button>")
          .append("<button type='button' onclick=\"document.getElementById('payModal').style.display='none'\" style='background:transparent;color:#aaa;border:1px solid #444;padding:8px;cursor:pointer;'>CLOSE</button>")
          .append("</form></div></div>");

        sb.append("<div id='voucherModal' style='display:none;position:fixed;inset:0;background:rgba(0,0,0,0.85);align-items:center;justify-content:center;z-index:999;'>")
          .append("<div class='modal-box' style='background:#14110d;border:2px solid #d4af37;border-radius:12px;padding:28px;max-width:460px;width:90%;text-align:center;'>")
          .append("<div style='font-size:11px;letter-spacing:3px;color:#d4af37;'>AURA PRIVÉ • VERIFIED ROYAL ACCESS PASS</div>")
          .append("<h2 id='vCode' style='font-family:monospace;color:#8ef0ab;margin:10px 0;'></h2>")
          .append("<div id='vDetails' style='text-align:left;background:#0a0908;padding:14px;border-radius:8px;font-size:13px;line-height:1.8;border:1px solid #2c2419;'></div>")
          .append("<div style='display:flex;gap:10px;margin-top:16px;'>")
          .append("<button onclick='window.print()' style='flex:1;background:#d4af37;color:#000;border:none;padding:10px;font-weight:700;cursor:pointer;'>PRINT / SAVE PASS</button>")
          .append("<button onclick=\"document.getElementById('voucherModal').style.display='none'\" style='flex:1;background:#222;color:#fff;border:1px solid #555;padding:10px;cursor:pointer;'>CLOSE</button>")
          .append("</div></div></div>");

        sb.append("<script>")
          .append("function openPayModal(id,title,amt){document.getElementById('payEventId').value=id;document.getElementById('payTitle').innerText=title;")
          .append("document.getElementById('payAmount').innerText=amt;document.getElementById('qrImg').src='https://api.qrserver.com/v1/create-qr-code/?size=180x180&data=AURAPRIVE-ESCROW-PRV'+id;")
          .append("document.getElementById('payModal').style.display='flex';}")
          .append("function openVoucherModal(code,title,venue,date,amt,ref){document.getElementById('vCode').innerText=code;")
          .append("document.getElementById('vDetails').innerHTML='<strong>Engagement:</strong> '+title+'<br><strong>Sanctuary:</strong> '+venue+'<br><strong>Date:</strong> '+date+'<br><strong>Escrow Settled:</strong> '+amt+'<br><strong>Wire Ref:</strong> '+ref;")
          .append("document.getElementById('voucherModal').style.display='flex';}")
          .append("</script></div></body></html>");
        return sb.toString();
    }

    /**
     * Serves static CSS and JavaScript files from {@code src/main/webapp}.
     */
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

    /**
     * Writes an HTML response payload with UTF-8 encoding.
     */
    private static void sendHtml(HttpExchange ex, int code, String html) throws IOException {
        byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    /**
     * Issues an HTTP 302 redirect to {@code location}.
     */
    private static void redirect(HttpExchange ex, String location) throws IOException {
        ex.getResponseHeaders().set("Location", location);
        ex.sendResponseHeaders(302, -1);
        ex.close();
    }

    /**
     * Extracts the {@code AURASID} session identifier from incoming HTTP {@code Cookie} headers.
     */
    private static String getSessionCookie(HttpExchange ex) {
        List<String> cookies = ex.getRequestHeaders().get("Cookie");
        if (cookies == null) {
            return null;
        }
        for (String header : cookies) {
            for (String part : header.split(";")) {
                String[] kv = part.trim().split("=", 2);
                if (kv.length == 2 && "AURASID".equals(kv[0])) {
                    return kv[1];
                }
            }
        }
        return null;
    }

    /**
     * Parses URL-encoded form parameters from an HTTP POST request body.
     */
    private static Map<String, String> parseForm(HttpExchange ex) throws IOException {
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        return parseQuery(body);
    }

    /**
     * Decodes URL query string pairs into an insertion-ordered map.
     */
    private static Map<String, String> parseQuery(String raw) {
        Map<String, String> map = new LinkedHashMap<>();
        if (raw == null || raw.isEmpty()) {
            return map;
        }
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