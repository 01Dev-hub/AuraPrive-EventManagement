<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="com.auraprive.dao.EventDAO" %>
<%@ page import="com.auraprive.model.Event" %>
<%
    String loggedInRole = (session != null && session.getAttribute("userRole") != null)
            ? String.valueOf(session.getAttribute("userRole")) : "";
    boolean isLoggedIn = !loggedInRole.isEmpty();
    boolean isVendor = "VENDOR".equalsIgnoreCase(loggedInRole);
    String ctx = request.getContextPath();
    String checkVenue = request.getParameter("checkVenue");
    String checkDate = request.getParameter("checkDate");
    Boolean available = null;
    if (checkVenue != null && checkDate != null && !checkDate.trim().isEmpty()) {
        available = new EventDAO().isVenueAvailable(checkVenue, checkDate, 0);
    }
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>AURA PRIVÉ — Heritage Sanctuary Buyouts</title>
    <link rel="stylesheet" href="<%= ctx %>/css/luxury-style.css">
    <style>
        body { background: #0a0908; color: #f5efe6; font-family: 'Inter', sans-serif; margin: 0; }
        .top-nav { display: flex; justify-content: space-between; align-items: center; padding: 20px 44px; border-bottom: 1px solid #2b2317; }
        .brand { font-family: Georgia, serif; letter-spacing: 4px; color: #d4af37; font-size: 18px; text-decoration: none; }
        .wrap { max-width: 1180px; margin: 36px auto; padding: 0 24px; }
        .card-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(320px, 1fr)); gap: 22px; margin-bottom: 30px; }
        .card { background: #120f0c; border: 1px solid #2b2317; border-radius: 12px; padding: 24px; }
        .tag { color: #d4af37; font-size: 10px; letter-spacing: 2px; text-transform: uppercase; }
        .btn-gold { display: inline-block; background: #d4af37; color: #0a0908; font-weight: 700; font-size: 11px; letter-spacing: 1.5px; padding: 10px 16px; border-radius: 6px; text-decoration: none; border: none; cursor: pointer; }
        .inp { background: #0a0908; color: #f5efe6; border: 1px solid #382e20; padding: 10px; border-radius: 6px; font-size: 13px; }
    </style>
</head>
<body>
<nav class="top-nav">
    <a href="<%= ctx %>/index.jsp" class="brand">AURA PRIVÉ</a>
    <div style="display:flex; gap:20px; align-items:center; font-size:12px;">
        <a href="<%= ctx %>/index.jsp" style="color:#c7b89e; text-decoration:none;">SANCTUARY HOME</a>
        <a href="<%= isLoggedIn ? (ctx + "/events") : (ctx + "/login.jsp") %>" class="btn-gold">
            <%= isLoggedIn ? ("MY ACTIVE PORTAL (" + loggedInRole + ")") : "SIGN IN TO COMMISSION" %>
        </a>
    </div>
</nav>

<div class="wrap">
    <div class="tag">01 / SINGLE-CLIENT SANCTUARY BUYOUTS</div>
    <h1 style="font-family:Georgia,serif; font-weight:400; margin:8px 0 24px;">Verified Heritage Palace Enclaves</h1>

    <div class="card-grid">
        <div class="card">
            <div class="tag">ISLAND MARITIME EXCLUSIVITY</div>
            <h3 style="font-family:Georgia,serif; font-weight:400;">Taj Lake Palace, Udaipur</h3>
            <p style="color:#a89b84; font-size:13px; line-height:1.6;">Full Lake Pichola boat-corridor lockdown, no-fly drone perimeter, and 65 royal suites reserved under a single NDA.</p>
            <a href="<%= isVendor ? (ctx + "/events") : (isLoggedIn ? (ctx + "/events?presetVenue=Taj+Lake+Palace,+Udaipur#commissionForm") : (ctx + "/login.jsp")) %>" class="btn-gold">
                <%= isVendor ? "VIEW VENDOR DISPATCHES →" : "COMMISSION THIS SANCTUARY →" %>
            </a>
        </div>
        <div class="card">
            <div class="tag">DIPLOMATIC AIRSPACE SANCTUARY</div>
            <h3 style="font-family:Georgia,serif; font-weight:400;">Umaid Bhawan Palace, Jodhpur</h3>
            <p style="color:#a89b84; font-size:13px; line-height:1.6;">Private helipad tarmac access, subterranean encrypted briefing vaults, and 26 acres of walled sandstone gardens.</p>
            <a href="<%= isVendor ? (ctx + "/events") : (isLoggedIn ? (ctx + "/events?presetVenue=Umaid+Bhawan+Palace,+Jodhpur#commissionForm") : (ctx + "/login.jsp")) %>" class="btn-gold">
                <%= isVendor ? "VIEW VENDOR DISPATCHES →" : "COMMISSION THIS SANCTUARY →" %>
            </a>
        </div>
        <div class="card">
            <div class="tag">ROYAL HERITAGE ENCLAVE</div>
            <h3 style="font-family:Georgia,serif; font-weight:400;">Rambagh Royal Enclave, Jaipur</h3>
            <p style="color:#a89b84; font-size:13px; line-height:1.6;">Zero-press residential buyout with bespoke state banquet curation and biometric perimeter access gates.</p>
            <a href="<%= isVendor ? (ctx + "/events") : (isLoggedIn ? (ctx + "/events?presetVenue=Rambagh+Royal+Enclave,+Jaipur#commissionForm") : (ctx + "/login.jsp")) %>" class="btn-gold">
                <%= isVendor ? "VIEW VENDOR DISPATCHES →" : "COMMISSION THIS SANCTUARY →" %>
            </a>
        </div>
    </div>

    <div class="card">
        <div class="tag">REAL-TIME JDBC DATE-LOCK VERIFIER</div>
        <h3 style="font-family:Georgia,serif; font-weight:400; margin-top:6px;">Check Single-Client Sanctuary Availability</h3>
        <form method="GET" action="<%= ctx %>/sanctuaries.jsp" style="display:flex; flex-wrap:wrap; gap:12px; align-items:center;">
            <select name="checkVenue" class="inp">
                <option>Taj Lake Palace, Udaipur</option>
                <option>Umaid Bhawan Palace, Jodhpur</option>
                <option>Rambagh Royal Enclave, Jaipur</option>
            </select>
            <input type="date" name="checkDate" class="inp" value="<%= checkDate != null ? Event.escapeHtml(checkDate) : "2026-12-31" %>" required>
            <button type="submit" class="btn-gold">VERIFY DATE LOCK</button>
        </form>
        <% if (available != null) { %>
            <div style="margin-top:14px; padding:12px 16px; border-radius:8px; font-size:13px; background:<%= available ? "#13261a" : "#2b1212" %>; color:<%= available ? "#8ef0ab" : "#ff9c9c" %>; border:1px solid <%= available ? "#2e7d47" : "#8a2c2c" %>;">
                <strong><%= Event.escapeHtml(checkVenue) %></strong> on <strong><%= Event.escapeHtml(checkDate) %></strong>:
                <%= available ? "AVAILABLE FOR EXCLUSIVE SINGLE-CLIENT LOCK" : "LOCKED — ALREADY RESERVED BY ANOTHER SOVEREIGN ENGAGEMENT" %>
            </div>
        <% } %>
    </div>
</div>
</body>
</html>