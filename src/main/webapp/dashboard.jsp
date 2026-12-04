<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.List" %>
<%@ page import="com.auraprive.model.*" %>
<%@ page import="com.auraprive.dao.EventDAO" %>
<%
    String role = (String) session.getAttribute("userRole");
    String email = (String) session.getAttribute("userEmail");
    if (role == null || email == null) {
        response.sendRedirect(request.getContextPath() + "/login.jsp");
        return;
    }
    List<Event> events = (List<Event>) request.getAttribute("events");
    List<EventDAO.RecordMap> clients = (List<EventDAO.RecordMap>) request.getAttribute("clients");
    List<EventDAO.RecordMap> vendors = (List<EventDAO.RecordMap>) request.getAttribute("vendors");
    List<EventDAO.RecordMap> payments = (List<EventDAO.RecordMap>) request.getAttribute("payments");

    String successMsg = request.getParameter("success");
    String errorMsg = request.getParameter("error");
    String ctx = request.getContextPath();
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>AURA PRIVÉ — Concierge & Sanctuary Terminal</title>
    <link rel="stylesheet" href="<%= ctx %>/css/luxury-style.css">
    <style>
        body { background: #0a0908; color: #f5efe6; font-family: 'Inter', sans-serif; margin: 0; }
        .top-nav { display: flex; justify-content: space-between; align-items: center; padding: 18px 40px; border-bottom: 1px solid #2b2317; background: #0d0b09; }
        .brand { font-family: Georgia, serif; letter-spacing: 4px; color: #d4af37; font-size: 18px; text-decoration: none; }
        .nav-right { display: flex; gap: 20px; align-items: center; font-size: 12px; }
        .nav-link { color: #c7b89e; text-decoration: none; letter-spacing: 1px; }
        .power-btn { color: #e06c6c; border: 1px solid #5c2828; border-radius: 50%; padding: 5px 9px; text-decoration: none; font-weight: bold; }
        .container { max-width: 1360px; margin: 28px auto; padding: 0 24px; }
        .alert-ok { background: #13261a; border: 1px solid #2e7d47; color: #8ef0ab; padding: 12px 18px; border-radius: 8px; margin-bottom: 16px; font-size: 13px; }
        .alert-err { background: #2b1212; border: 1px solid #8a2c2c; color: #ff9c9c; padding: 12px 18px; border-radius: 8px; margin-bottom: 16px; font-size: 13px; }
        .panel { background: #12100d; border: 1px solid #2c2419; border-radius: 10px; padding: 18px; overflow-x: auto; margin-bottom: 22px; }
        .tab-bar { display: flex; gap: 10px; flex-wrap: wrap; margin-bottom: 18px; }
        .tab-btn { background: #17140f; color: #d4af37; border: 1px solid #3a2f1d; padding: 8px 14px; border-radius: 6px; cursor: pointer; font-size: 11px; letter-spacing: 1px; }
        .tab-btn.active { background: #d4af37; color: #0a0908; font-weight: 700; }
        table { width: 100%; border-collapse: collapse; font-size: 12px; text-align: left; }
        th { color: #d4af37; border-bottom: 1px solid #2c2419; padding: 10px 8px; font-size: 11px; letter-spacing: 1px; }
        td { padding: 12px 8px; border-bottom: 1px solid #1f1a13; vertical-align: top; }
        .inp { background: #0a0908; color: #f5efe6; border: 1px solid #382e20; padding: 7px 9px; border-radius: 5px; font-size: 12px; }
        .btn-gold { background: #d4af37; color: #0a0908; border: none; padding: 7px 11px; font-weight: 700; cursor: pointer; border-radius: 5px; font-size: 11px; }
        .btn-pass { background: #183824; color: #8ef0ab; border: 1px solid #2e7d47; padding: 7px 11px; font-weight: 600; cursor: pointer; border-radius: 5px; font-size: 11px; }
        .btn-danger { background: #2b1212; color: #ff8f8f; border: 1px solid #752727; padding: 5px 9px; cursor: pointer; border-radius: 5px; font-size: 10px; }
        .modal-bg { display: none; position: fixed; inset: 0; background: rgba(0,0,0,0.84); align-items: center; justify-content: center; z-index: 999; }
        .modal-box { background: #14110d; border: 1px solid #d4af37; border-radius: 12px; padding: 28px; max-width: 450px; width: 92%; text-align: center; }
    </style>
</head>
<body>
<nav class="top-nav">
    <a href="<%= ctx %>/index.jsp" class="brand">AURA PRIVÉ</a>
    <div class="nav-right">
        <a href="<%= ctx %>/index.jsp" class="nav-link">SANCTUARY HOME</a>
        <span style="color:#d4af37;"><%= Event.escapeHtml(email.toUpperCase()) %> [<%= Event.escapeHtml(role) %>]</span>
        <a href="<%= ctx %>/auth?action=logout" title="Sign Out" class="power-btn">&#9211;</a>
    </div>
</nav>

<div class="container">
    <% if (successMsg != null && !successMsg.isEmpty()) { %>
        <div class="alert-ok"><%= Event.escapeHtml(successMsg) %></div>
    <% } %>
    <% if (errorMsg != null && !errorMsg.isEmpty()) { %>
        <div class="alert-err"><%= Event.escapeHtml(errorMsg) %></div>
    <% } %>

    <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:12px; margin-bottom:14px;">
        <h2 style="font-family:Georgia,serif; font-weight:400; margin:0;">
            <%= "ADMIN".equalsIgnoreCase(role) ? "Executive Developer & Concierge Console"
                : ("VENDOR".equalsIgnoreCase(role) ? "Syndicate Vendor Operations & Logistics Dispatch" : "My Commissioned Engagements") %>
        </h2>
        <% if ("ADMIN".equalsIgnoreCase(role)) { %>
            <div class="tab-bar" style="margin:0;">
                <button type="button" class="tab-btn active" onclick="showTab('tabEvents', this)">1. ENGAGEMENTS CRUD</button>
                <button type="button" class="tab-btn" onclick="showTab('tabClients', this)">2. VERIFIED CLIENTS</button>
                <button type="button" class="tab-btn" onclick="showTab('tabVendors', this)">3. SYNDICATE VENDORS</button>
                <button type="button" class="tab-btn" onclick="showTab('tabPayments', this)">4. ESCROW LEDGER</button>
            </div>
        <% } %>
    </div>

    <div id="tabEvents" class="panel">
        <table>
            <thead>
                <tr>
                    <th>ID</th>
                    <th>CLIENT</th>
                    <th>TITLE & CLASS</th>
                    <th>SANCTUARY VENUE</th>
                    <th>DATE</th>
                    <th>GUESTS</th>
                    <th>CLEARANCE</th>
                    <th>VENDOR STATUS</th>
                    <th>FEE & ESCROW</th>
                    <th>CONCIERGE NOTES</th>
                    <th>ACTIONS</th>
                </tr>
            </thead>
            <tbody>
            <% if (events == null || events.isEmpty()) { %>
                <tr><td colspan="11" style="text-align:center; color:#9e8f77; padding:24px;">No active engagements registered. Commission a new gathering below.</td></tr>
            <% } else {
                for (Event ev : events) {
                    String clientDisplay = "VENDOR".equalsIgnoreCase(role)
                        ? "Redacted (Client #" + ev.getClientId() + ")"
                        : Event.escapeHtml(ev.getClientName());
                    boolean isSettled = ev.getPaymentStatus() == PaymentStatus.SETTLED_WITH_VOUCHER;
                    String feeStr = String.format("$%,.2f", ev.calculateBaseLogisticsFee());
            %>
                <tr>
                    <td style="color:#d4af37;">#PRV-<%= String.format("%03d", ev.getId()) %></td>
                    <td><%= clientDisplay %></td>
                    <td>
                        <strong><%= Event.escapeHtml(ev.getTitle()) %></strong><br>
                        <span style="color:#d4af37; font-size:10px;">[<%= Event.escapeHtml(ev.getEventType()) %>]</span>
                    </td>
                    <td><%= Event.escapeHtml(ev.getVenue()) %></td>
                    <td><%= Event.escapeHtml(ev.getDate()) %></td>
                    <td><%= ev.getVipGuests() %></td>
                    <td><%= Event.escapeHtml(ev.getSecurityLevel()) %></td>
                    <td style="color:#e3b868;"><%= Event.escapeHtml(ev.getVendorStatus()) %></td>
                    <td>
                        <strong><%= feeStr %></strong><br>
                        <span style="font-size:10px; color:<%= isSettled ? "#7ce89e" : "#e69f5c" %>;">
                            <%= isSettled ? Event.escapeHtml(ev.getVoucherCode()) : Event.escapeHtml(ev.getPaymentStatusLabel()) %>
                        </span>
                    </td>
                    <td style="max-width:210px;">
                        <div style="font-size:11px; color:#c2b59b; margin-bottom:6px;"><%= Event.escapeHtml(ev.getConciergeNotes()) %></div>
                        <form method="POST" action="<%= ctx %>/events" style="display:flex; gap:4px;">
                            <input type="hidden" name="action" value="note">
                            <input type="hidden" name="eventId" value="<%= ev.getId() %>">
                            <input class="inp" name="noteText" placeholder="Dispatch note..." required style="width:110px; padding:4px 6px; font-size:11px;">
                            <button type="submit" class="tab-btn" style="padding:4px 7px; font-size:10px;">SEND</button>
                        </form>
                    </td>
                    <td>
                        <% if ("VENDOR".equalsIgnoreCase(role)) { %>
                            <form method="POST" action="<%= ctx %>/events" style="display:flex; flex-direction:column; gap:5px;">
                                <input type="hidden" name="action" value="vendor_status">
                                <input type="hidden" name="eventId" value="<%= ev.getId() %>">
                                <select name="vendorStatus" class="inp" style="padding:4px; font-size:11px;">
                                    <option>Accepted & Team Assigned</option>
                                    <option>Airspace & Perimeter Secured</option>
                                    <option>Deployed On-Site</option>
                                    <option>Declined by Vendor</option>
                                </select>
                                <button type="submit" class="btn-gold">CONFIRM ACTION</button>
                            </form>
                        <% } else { %>
                            <div style="display:flex; flex-direction:column; gap:5px;">
                                <% if (!isSettled) { %>
                                    <button type="button" class="btn-gold" onclick="openPayModal(<%= ev.getId() %>, '<%= Event.escapeHtml(ev.getTitle()) %>', '<%= feeStr %>')">PAY ESCROW & QR</button>
                                <% } else { %>
                                    <button type="button" class="btn-pass" onclick="openVoucherModal('<%= Event.escapeHtml(ev.getVoucherCode()) %>', '<%= Event.escapeHtml(ev.getTitle()) %>', '<%= Event.escapeHtml(ev.getVenue()) %>', '<%= Event.escapeHtml(ev.getDate()) %>', '<%= feeStr %>', '<%= Event.escapeHtml(ev.getTransactionRef()) %>')">VIEW ROYAL PASS</button>
                                <% } %>
                                <form method="POST" action="<%= ctx %>/events" style="margin:0;">
                                    <input type="hidden" name="action" value="delete">
                                    <input type="hidden" name="eventId" value="<%= ev.getId() %>">
                                    <button type="submit" class="btn-danger" style="width:100%;">CANCEL</button>
                                </form>
                            </div>
                        <% } %>
                    </td>
                </tr>
            <%  }
               } %>
            </tbody>
        </table>
    </div>

    <% if ("ADMIN".equalsIgnoreCase(role)) { %>
        <div id="tabClients" class="panel" style="display:none;">
            <table>
                <thead><tr><th>CLIENT ID</th><th>PATRON NAME</th><th>MEMBERSHIP TIER</th><th>ENCRYPTED CONTACT</th></tr></thead>
                <tbody>
                <% if (clients != null) { for (EventDAO.RecordMap c : clients) { %>
                    <tr>
                        <td style="color:#d4af37;">#CL-<%= c.get("client_id") %></td>
                        <td><%= Event.escapeHtml(String.valueOf(c.get("full_name"))) %></td>
                        <td><%= Event.escapeHtml(String.valueOf(c.get("membership_tier"))) %></td>
                        <td><%= Event.escapeHtml(String.valueOf(c.get("encrypted_contact"))) %></td>
                    </tr>
                <% } } %>
                </tbody>
            </table>
        </div>

        <div id="tabVendors" class="panel" style="display:none;">
            <table>
                <thead><tr><th>VENDOR ID</th><th>SYNDICATE PARTNER</th><th>SPECIALTY</th><th>CLEARANCE</th><th>CONTACT</th></tr></thead>
                <tbody>
                <% if (vendors != null) { for (EventDAO.RecordMap v : vendors) { %>
                    <tr>
                        <td style="color:#d4af37;">#VN-<%= v.get("vendor_id") %></td>
                        <td><%= Event.escapeHtml(String.valueOf(v.get("vendor_name"))) %></td>
                        <td><%= Event.escapeHtml(String.valueOf(v.get("specialty"))) %></td>
                        <td><%= Event.escapeHtml(String.valueOf(v.get("clearance_level"))) %></td>
                        <td><%= Event.escapeHtml(String.valueOf(v.get("contact_email"))) %></td>
                    </tr>
                <% } } %>
                </tbody>
            </table>
        </div>

        <div id="tabPayments" class="panel" style="display:none;">
            <table>
                <thead><tr><th>PAYMENT ID</th><th>EVENT ID</th><th>AMOUNT (USD)</th><th>METHOD</th><th>WIRE / QR REF</th><th>ROYAL PASS CODE</th><th>STATUS</th></tr></thead>
                <tbody>
                <% if (payments != null) { for (EventDAO.RecordMap p : payments) { %>
                    <tr>
                        <td style="color:#d4af37;">#PAY-<%= p.get("payment_id") %></td>
                        <td>#PRV-<%= p.get("event_id") %></td>
                        <td>$<%= p.get("amount_usd") %></td>
                        <td><%= Event.escapeHtml(String.valueOf(p.get("payment_method"))) %></td>
                        <td><%= Event.escapeHtml(String.valueOf(p.get("transaction_ref"))) %></td>
                        <td style="color:#8ef0ab; font-family:monospace;"><%= Event.escapeHtml(String.valueOf(p.get("voucher_code"))) %></td>
                        <td><%= Event.escapeHtml(String.valueOf(p.get("escrow_status"))) %></td>
                    </tr>
                <% } } %>
                </tbody>
            </table>
        </div>
    <% } %>

    <% if (!"VENDOR".equalsIgnoreCase(role)) { %>
        <div class="panel">
            <h3 style="font-family:Georgia,serif; color:#d4af37; margin-top:0; font-weight:400;">Commission New Bespoke Engagement</h3>
            <form method="POST" action="<%= ctx %>/events" style="display:grid; grid-template-columns:repeat(auto-fit, minmax(175px, 1fr)); gap:12px;">
                <input type="hidden" name="action" value="create">
                <select name="eventType" class="inp">
                    <option value="GALA">Royal Gala ($25k + $1.5k/Guest)</option>
                    <option value="SUMMIT">Sovereign Summit ($40k + $2.2k/Guest)</option>
                </select>
                <input name="title" class="inp" placeholder="Engagement Title" required>
                <input name="venue" class="inp" placeholder="Sanctuary Palace Venue" required>
                <input type="date" name="date" class="inp" required>