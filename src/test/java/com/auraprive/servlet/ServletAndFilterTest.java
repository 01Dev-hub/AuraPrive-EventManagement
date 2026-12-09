package com.auraprive.servlet;

import com.auraprive.dao.DBConfig;
import com.auraprive.dao.EventDAO;
import com.auraprive.model.Event;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import javax.servlet.FilterChain;
import javax.servlet.RequestDispatcher;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Proxy;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JUnit 5 web-layer tests verifying {@link AuthFilter}, {@link AuthServlet},
 * {@link EventServlet}, and {@link TelemetryApiServlet} using JDK dynamic proxies.
 */
public class ServletAndFilterTest {

    private final EventDAO eventDAO = new EventDAO();
    private final List<Integer> cleanupEventIds = new ArrayList<>();

    @AfterEach
    void cleanupEvents() {
        for (int id : cleanupEventIds) {
            eventDAO.cancelEvent(id);
        }
        cleanupEventIds.clear();
    }

    @Test
    void authFilterBlocksUnauthenticatedRequests() throws Exception {
        AuthFilter filter = new AuthFilter();
        RequestHarness req = new RequestHarness(null);
        ResponseHarness res = new ResponseHarness();
        boolean[] chainCalled = {false};
        FilterChain chain = (r, s) -> chainCalled[0] = true;

        filter.doFilter(req.proxy, res.proxy, chain);

        assertFalse(chainCalled[0], "Unauthenticated request must not pass through AuthFilter.");
        assertNotNull(res.redirectUrl);
        assertTrue(res.redirectUrl.contains("/login.jsp?error="));
    }

    @Test
    void authFilterAllowsAuthenticatedSessionThrough() throws Exception {
        AuthFilter filter = new AuthFilter();
        SessionHarness session = new SessionHarness();
        session.attrs.put("userRole", "CLIENT");
        RequestHarness req = new RequestHarness(session);
        ResponseHarness res = new ResponseHarness();
        boolean[] chainCalled = {false};
        FilterChain chain = (r, s) -> chainCalled[0] = true;

        filter.doFilter(req.proxy, res.proxy, chain);

        assertTrue(chainCalled[0], "Authenticated session must proceed to protected resource.");
        assertNull(res.redirectUrl);
    }

    @Test
    void authServletRejectsInvalidCredentials() throws Exception {
        AuthServlet servlet = new AuthServlet();
        RequestHarness req = new RequestHarness(null);
        req.params.put("action", "login");
        req.params.put("email", "admin@pro.abc");
        req.params.put("password", "definitely-wrong");
        ResponseHarness res = new ResponseHarness();

        servlet.doPost(req.proxy, res.proxy);

        assertNotNull(res.redirectUrl);
        assertTrue(res.redirectUrl.contains("/login.jsp?error="));
    }

    @Test
    void authServletAuthenticatesAndRotatesSessionToPreventFixation() throws Exception {
        AuthServlet servlet = new AuthServlet();
        SessionHarness oldSession = new SessionHarness();
        RequestHarness req = new RequestHarness(oldSession);
        req.params.put("action", "login");
        req.params.put("email", "admin@pro.abc");
        req.params.put("password", DBConfig.getDemoPasscode());
        ResponseHarness res = new ResponseHarness();

        servlet.doPost(req.proxy, res.proxy);

        assertTrue(oldSession.invalidated, "Prior session must be invalidated on login.");
        assertNotSame(oldSession.proxy, req.session.proxy, "A fresh HttpSession must be created.");
        assertEquals("ADMIN", req.session.attrs.get("userRole"));
        assertEquals("admin@pro.abc", req.session.attrs.get("userEmail"));
        assertEquals("/auraprive/events", res.redirectUrl);
    }

    @Test
    void authServletLogoutInvalidatesActiveSession() throws Exception {
        AuthServlet servlet = new AuthServlet();
        SessionHarness activeSession = new SessionHarness();
        activeSession.attrs.put("userRole", "CLIENT");
        RequestHarness req = new RequestHarness(activeSession);
        req.params.put("action", "logout");
        ResponseHarness res = new ResponseHarness();

        servlet.doGet(req.proxy, res.proxy);

        assertTrue(activeSession.invalidated);
        assertNotNull(res.redirectUrl);
        assertTrue(res.redirectUrl.contains("/login.jsp?msg="));
    }

    @Test
    void eventServletDoGetEnforcesClientIsolationAndPopulatesAdminTables() throws Exception {
        EventServlet servlet = new EventServlet();

        // Client view: strictly scoped to clientId = 1, no admin directories exposed
        SessionHarness clientSession = new SessionHarness();
        clientSession.attrs.put("userRole", "CLIENT");
        clientSession.attrs.put("clientId", 1);
        RequestHarness clientReq = new RequestHarness(clientSession);
        ResponseHarness clientRes = new ResponseHarness();
        servlet.doGet(clientReq.proxy, clientRes.proxy);

        assertEquals("/dashboard.jsp", clientReq.forwardedPath);
        @SuppressWarnings("unchecked")
        List<Event> clientEvents = (List<Event>) clientReq.attrs.get("events");
        assertNotNull(clientEvents);
        assertTrue(clientEvents.stream().allMatch(e -> e.getClientId() == 1));
        assertNull(clientReq.attrs.get("clients"));

        // Admin view: includes full directory attributes
        SessionHarness adminSession = new SessionHarness();
        adminSession.attrs.put("userRole", "ADMIN");
        adminSession.attrs.put("clientId", 0);
        RequestHarness adminReq = new RequestHarness(adminSession);
        ResponseHarness adminRes = new ResponseHarness();
        servlet.doGet(adminReq.proxy, adminRes.proxy);

        assertEquals("/dashboard.jsp", adminReq.forwardedPath);
        assertNotNull(adminReq.attrs.get("events"));
        assertNotNull(adminReq.attrs.get("clients"));
        assertNotNull(adminReq.attrs.get("vendors"));
        assertNotNull(adminReq.attrs.get("payments"));
    }

    @Test
    void eventServletBlocksVendorCreateAndSupportsClientCreateAndDelete() throws Exception {
        EventServlet servlet = new EventServlet();

        // Vendors cannot create engagements
        SessionHarness vendorSession = new SessionHarness();
        vendorSession.attrs.put("userRole", "VENDOR");
        vendorSession.attrs.put("userEmail", "ven@pro.abc");
        vendorSession.attrs.put("clientId", 0);
        RequestHarness vendorReq = new RequestHarness(vendorSession);
        vendorReq.params.put("action", "create");
        ResponseHarness vendorRes = new ResponseHarness();
        servlet.doPost(vendorReq.proxy, vendorRes.proxy);
        assertTrue(vendorRes.redirectUrl.contains("error="));

        // Client creates and deletes a temporary future engagement cleanly
        String uniqueTitle = "Servlet Gala " + System.nanoTime();
        String uniqueVenue = "Servlet Palace " + System.nanoTime();
        SessionHarness clientSession = new SessionHarness();
        clientSession.attrs.put("userRole", "CLIENT");
        clientSession.attrs.put("userEmail", "client@pro.abc");
        clientSession.attrs.put("clientId", 3);

        RequestHarness createReq = new RequestHarness(clientSession);
        createReq.params.put("action", "create");
        createReq.params.put("title", uniqueTitle);
        createReq.params.put("eventType", "GALA");
        createReq.params.put("venue", uniqueVenue);
        createReq.params.put("date", LocalDate.now().plusDays(80).toString());
        createReq.params.put("securityLevel", "Maximum Discretion");
        createReq.params.put("vipGuests", "25");
        ResponseHarness createRes = new ResponseHarness();

        servlet.doPost(createReq.proxy, createRes.proxy);
        assertTrue(createRes.redirectUrl.contains("success="));

        Event created = eventDAO.getAllEvents().stream()
                .filter(e -> uniqueTitle.equals(e.getTitle()))
                .findFirst()
                .orElse(null);
        assertNotNull(created, "Created engagement must be persisted via EventServlet.");
        cleanupEventIds.add(created.getId());

        RequestHarness deleteReq = new RequestHarness(clientSession);
        deleteReq.params.put("action", "delete");
        deleteReq.params.put("eventId", String.valueOf(created.getId()));
        ResponseHarness deleteRes = new ResponseHarness();

        servlet.doPost(deleteReq.proxy, deleteRes.proxy);
        assertTrue(deleteRes.redirectUrl.contains("success="));
        assertNull(eventDAO.getEventById(created.getId()));
        cleanupEventIds.remove(Integer.valueOf(created.getId()));
    }

    @Test
    void telemetryApiServletOutputsValidZeroExposureJson() throws Exception {
        TelemetryApiServlet servlet = new TelemetryApiServlet();
        RequestHarness req = new RequestHarness(null);
        ResponseHarness res = new ResponseHarness();

        servlet.doGet(req.proxy, res.proxy);

        assertEquals("application/json; charset=UTF-8", res.contentType);
        String json = res.body.toString();
        assertTrue(json.contains("\"platform\":\"AURA_PRIVE\""));
        assertTrue(json.contains("\"privacyMode\":\"ZERO_EXPOSURE\""));
        assertTrue(json.contains("\"activeEngagements\":"));
        assertTrue(json.contains("\"settledVouchers\":"));
        assertTrue(json.contains("\"projectedEscrowUsd\":"));
    }

    // --- Lightweight JDK Proxy Servlet Harnesses ---

    private static Object defaultFor(Class<?> returnType) {
        if (!returnType.isPrimitive()) return null;
        if (returnType == boolean.class) return false;
        if (returnType == int.class) return 0;
        if (returnType == long.class) return 0L;
        if (returnType == double.class) return 0.0;
        return 0;
    }

    private static class SessionHarness {
        final Map<String, Object> attrs = new HashMap<>();
        boolean invalidated = false;
        int maxInactiveInterval = 1800;
        final HttpSession proxy;

        SessionHarness() {
            this.proxy = (HttpSession) Proxy.newProxyInstance(
                    HttpSession.class.getClassLoader(),
                    new Class<?>[]{HttpSession.class},
                    (p, method, args) -> {
                        switch (method.getName()) {
                            case "getAttribute": return attrs.get(args[0]);
                            case "setAttribute": attrs.put((String) args[0], args[1]); return null;
                            case "removeAttribute": attrs.remove(args[0]); return null;
                            case "invalidate": invalidated = true; attrs.clear(); return null;
                            case "setMaxInactiveInterval": maxInactiveInterval = (Integer) args[0]; return null;
                            case "getMaxInactiveInterval": return maxInactiveInterval;
                            case "getId": return "MOCK-SID-" + System.identityHashCode(this);
                            case "equals": return p == args[0];
                            case "hashCode": return System.identityHashCode(p);
                            default: return defaultFor(method.getReturnType());
                        }
                    });
        }
    }

    private static class RequestHarness {
        final Map<String, String> params = new HashMap<>();
        final Map<String, Object> attrs = new HashMap<>();
        SessionHarness session;
        String forwardedPath;
        final HttpServletRequest proxy;

        RequestHarness(SessionHarness initialSession) {
            this.session = initialSession;
            this.proxy = (HttpServletRequest) Proxy.newProxyInstance(
                    HttpServletRequest.class.getClassLoader(),
                    new Class<?>[]{HttpServletRequest.class},
                    (p, method, args) -> {
                        switch (method.getName()) {
                            case "getParameter": return params.get(args[0]);
                            case "getAttribute": return attrs.get(args[0]);
                            case "setAttribute": attrs.put((String) args[0], args[1]); return null;
                            case "getContextPath": return "/auraprive";
                            case "setCharacterEncoding": return null;
                            case "getSession":
                                boolean create = (args == null || args.length == 0) || Boolean.TRUE.equals(args[0]);
                                if (session == null || session.invalidated) {
                                    if (!create) return null;
                                    session = new SessionHarness();
                                }
                                return session.proxy;
                            case "getRequestDispatcher":
                                String target = (String) args[0];
                                return Proxy.newProxyInstance(
                                        RequestDispatcher.class.getClassLoader(),
                                        new Class<?>[]{RequestDispatcher.class},
                                        (dp, dm, da) -> {
                                            if ("forward".equals(dm.getName())) {
                                                forwardedPath = target;
                                            }
                                            return null;
                                        });
                            default: return defaultFor(method.getReturnType());
                        }
                    });
        }
    }

    private static class ResponseHarness {
        String redirectUrl;
        String contentType;
        final StringWriter body = new StringWriter();
        final PrintWriter writer = new PrintWriter(body, true);
        final HttpServletResponse proxy;

        ResponseHarness() {
            this.proxy = (HttpServletResponse) Proxy.newProxyInstance(
                    HttpServletResponse.class.getClassLoader(),
                    new Class<?>[]{HttpServletResponse.class},
                    (p, method, args) -> {
                        switch (method.getName()) {
                            case "sendRedirect": redirectUrl = (String) args[0]; return null;
                            case "setContentType": contentType = (String) args[0]; return null;
                            case "getWriter": return writer;
                            default: return defaultFor(method.getReturnType());
                        }
                    });
        }
    }
}