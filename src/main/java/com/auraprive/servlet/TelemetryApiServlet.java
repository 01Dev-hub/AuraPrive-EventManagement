package com.auraprive.servlet;

import com.auraprive.dao.EventDAO;
import com.auraprive.model.Event;
import com.auraprive.model.PaymentStatus;
import com.auraprive.service.DiscreetNotificationService;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;

/**
 * Live REST/JSON Telemetry & Escrow Audit API Endpoint mapped to {@code /api/telemetry}.
 * <p>
 * Aggregates real-time engagement counts, settled Royal Access Pass vouchers, projected
 * escrow volume, and asynchronous notification metrics without exposing patron PII.
 * </p>
 */
@WebServlet("/api/telemetry")
public class TelemetryApiServlet extends HttpServlet {

    private final EventDAO eventDAO = new EventDAO();
    private final DiscreetNotificationService notificationService = new DiscreetNotificationService();

    /**
     * Serializes platform telemetry and escrow metrics as a UTF-8 JSON payload.
     *
     * @param request  incoming HTTP GET request
     * @param response HTTP response carrying {@code application/json}
     * @throws IOException if writing to the response stream fails
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setContentType("application/json; charset=UTF-8");
        List<Event> events = eventDAO.getAllEvents();

        double totalEscrowVolume = 0.0;
        int settledCount = 0;
        for (Event ev : events) {
            totalEscrowVolume += ev.calculateBaseLogisticsFee();
            if (ev.getPaymentStatus() == PaymentStatus.SETTLED_WITH_VOUCHER) {
                settledCount++;
            }
        }

        String json = String.format(
                "{\"platform\":\"AURA_PRIVE\",\"privacyMode\":\"ZERO_EXPOSURE\",\"activeEngagements\":%d," +
                "\"settledVouchers\":%d,\"projectedEscrowUsd\":%.2f,\"asyncPacketsDispatched\":%d," +
                "\"verifiedClients\":%d,\"syndicateVendors\":%d}",
                events.size(),
                settledCount,
                totalEscrowVolume,
                notificationService.getTotalDispatches(),
                eventDAO.getAllClients().size(),
                eventDAO.getAllVendors().size()
        );
        response.getWriter().write(json);
    }
}