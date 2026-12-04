package com.auraprive.servlet;

import com.auraprive.dao.EventDAO;
import com.auraprive.exception.ExclusiveAccessException;
import com.auraprive.model.*;
import com.auraprive.service.DiscreetNotificationService;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Role-isolated HTTP Controller handling CRUD, Vendor Fulfillment,
 * Escrow Payment Settlement, Royal Vouchers, and Concierge Notes.
 */
@WebServlet("/events")
public class EventServlet extends HttpServlet {

    private final EventDAO eventDAO = new EventDAO();
    private final DiscreetNotificationService notificationService = new DiscreetNotificationService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("userRole") == null) {
            response.sendRedirect(request.getContextPath() + "/login.jsp");
            return;
        }

        String role = String.valueOf(session.getAttribute("userRole"));
        int clientId = session.getAttribute("clientId") != null
                ? Integer.parseInt(String.valueOf(session.getAttribute("clientId"))) : 3;

        List<Event> rawEvents = "CLIENT".equalsIgnoreCase(role)
                ? eventDAO.getEventsByClientId(clientId)
                : eventDAO.getAllEvents();

        VIPRegistry<Event> registry = new VIPRegistry<>();
        List<Event> verifiedEvents = new ArrayList<>();
        for (Event ev : rawEvents) {
            try {
                registry.register(ev);
                verifiedEvents.add(ev);
            } catch (ExclusiveAccessException ignored) {
                // Skip invalid clearance entries
            }
        }

        request.setAttribute("events", verifiedEvents);
        if ("ADMIN".equalsIgnoreCase(role)) {
            request.setAttribute("clients", eventDAO.getAllClients());
            request.setAttribute("vendors", eventDAO.getAllVendors());
            request.setAttribute("payments", eventDAO.getAllPayments());
        }

        request.getRequestDispatcher("/dashboard.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("userRole") == null) {
            response.sendRedirect(request.getContextPath() + "/login.jsp");
            return;
        }

        String role = String.valueOf(session.getAttribute("userRole"));
        String userEmail = String.valueOf(session.getAttribute("userEmail"));
        int sessionClientId = session.getAttribute("clientId") != null
                ? Integer.parseInt(String.valueOf(session.getAttribute("clientId"))) : 3;

        String action = request.getParameter("action");
        if (action == null || action.trim().isEmpty()) {
            action = "create";
        }

        try {
            if ("create".equalsIgnoreCase(action)) {
                if ("VENDOR".equalsIgnoreCase(role)) {
                    throw new ExclusiveAccessException("Vendors cannot commission client engagements.");
                }
                String title = request.getParameter("title");
                String eventType = request.getParameter("eventType");
                String venue = request.getParameter("venue");
                String date = request.getParameter("date");
                String securityLevel = request.getParameter("securityLevel");
                int guests = parsePositiveInt(request.getParameter("vipGuests"), 50);

                int targetClientId = sessionClientId;
                if ("ADMIN".equalsIgnoreCase(role) && request.getParameter("clientId") != null) {
                    targetClientId = parsePositiveInt(request.getParameter("clientId"), 1);
                }

                Event event = EventType.fromString(eventType) == EventType.SUMMIT
                        ? new SummitEvent(title, venue, date, securityLevel, guests)
                        : new GalaEvent(title, venue, date, securityLevel, guests);
                event.setClientId(targetClientId);

                eventDAO.registerEvent(event);
                notificationService.dispatchEncryptedNotification(title, "syndicate@auraprive.in");
                redirectMsg(request, response, "success", "Engagement registered & locked on sanctuary calendar.");

            } else if ("update".equalsIgnoreCase(action)) {
                int eventId = parsePositiveInt(request.getParameter("eventId"), -1);
                Event existing = eventDAO.getEventById(eventId);
                if (existing == null) {
                    throw new ExclusiveAccessException("Engagement not found.");
                }
                if ("CLIENT".equalsIgnoreCase(role) && existing.getClientId() != sessionClientId) {
                    throw new ExclusiveAccessException("Access denied: You can only modify your own engagements.");
                }
                String securityLevel = request.getParameter("securityLevel");
                int guests = parsePositiveInt(request.getParameter("vipGuests"), existing.getVipGuests());
                eventDAO.updateEventProtocolAndGuests(eventId, securityLevel, guests);
                redirectMsg(request, response, "success", "Security protocol and VIP allocation updated.");

            } else if ("delete".equalsIgnoreCase(action)) {
                int eventId = parsePositiveInt(request.getParameter("eventId"), -1);
                Event existing = eventDAO.getEventById(eventId);
                if (existing == null) {
                    throw new ExclusiveAccessException("Engagement not found.");
                }
                if ("CLIENT".equalsIgnoreCase(role) && existing.getClientId() != sessionClientId) {
                    throw new ExclusiveAccessException("Access denied: You can only cancel your own engagements.");
                }
                eventDAO.cancelEvent(eventId);
                redirectMsg(request, response, "success", "Engagement cancelled and sanctuary slot released.");

            } else if ("vendor_status".equalsIgnoreCase(action)) {
                if (!"VENDOR".equalsIgnoreCase(role) && !"ADMIN".equalsIgnoreCase(role)) {
                    throw new ExclusiveAccessException("Only verified syndicate vendors can update fulfillment status.");
                }
                int eventId = parsePositiveInt(request.getParameter("eventId"), -1);
                String vendorStatus = request.getParameter("vendorStatus");
                eventDAO.updateVendorFulfillment(eventId, vendorStatus, userEmail);
                redirectMsg(request, response, "success", "Fulfillment status locked: " + vendorStatus);

            } else if ("pay".equalsIgnoreCase(action)) {
                int eventId = parsePositiveInt(request.getParameter("eventId"), -1);
                Event existing = eventDAO.getEventById(eventId);
                if (existing == null) {
                    throw new ExclusiveAccessException("Engagement not found.");
                }
                if ("CLIENT".equalsIgnoreCase(role) && existing.getClientId() != sessionClientId) {
                    throw new ExclusiveAccessException("Access denied: You can only settle escrow for your own bookings.");
                }
                String txRef = request.getParameter("transactionRef");
                String method = request.getParameter("paymentMethod");
                double amount = existing.calculateBaseLogisticsFee();
                String voucher = eventDAO.settleEventPayment(eventId, existing.getClientId(), amount, method, txRef);
                notificationService.dispatchEncryptedNotification(existing.getTitle() + " [ESCROW SETTLED]", userEmail);
                redirectMsg(request, response, "success", "Escrow settled! Royal Access Pass issued: " + voucher);

            } else if ("note".equalsIgnoreCase(action)) {
                int eventId = parsePositiveInt(request.getParameter("eventId"), -1);
                Event existing = eventDAO.getEventById(eventId);
                if (existing == null) {
                    throw new ExclusiveAccessException("Engagement not found.");
                }
                if ("CLIENT".equalsIgnoreCase(role) && existing.getClientId() != sessionClientId) {
                    throw new ExclusiveAccessException("Access denied to this engagement's encrypted channel.");
                }
                String noteText = request.getParameter("noteText");
                eventDAO.addConciergeNote(eventId, role, noteText);
                redirectMsg(request, response, "success", "Encrypted concierge note dispatched.");
            }
        } catch (ExclusiveAccessException e) {
            redirectMsg(request, response, "error", e.getMessage());
        }
    }

    private int parsePositiveInt(String val, int fallback) {
        try {
            int parsed = Integer.parseInt(val.trim());
            return parsed > 0 ? parsed : fallback;
        } catch (Exception e) {
            return fallback;
        }
    }

    private void redirectMsg(HttpServletRequest req, HttpServletResponse resp, String key, String msg)
            throws IOException {
        String encoded = URLEncoder.encode(msg, StandardCharsets.UTF_8.name());
        resp.sendRedirect(req.getContextPath() + "/events?" + key + "=" + encoded);
    }
}