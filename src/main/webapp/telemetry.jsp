<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="com.auraprive.dao.EventDAO" %>
<%@ page import="com.auraprive.service.DiscreetNotificationService" %>
<%
    String loggedInRole = (session != null && session.getAttribute("userRole") != null)
            ? String.valueOf(session.getAttribute("userRole")) : "";
    boolean isLoggedIn = !loggedInRole.isEmpty();
    String ctx = request.getContextPath();
    int activeEvents = new EventDAO().getAllEvents().size();
    int dispatches = new DiscreetNotificationService().getTotalDispatches();
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>AURA PRIVÉ — Zero-Trust Telemetry & Privacy Vault</title>
    <link rel="stylesheet" href="<%= ctx %>/css/luxury-style.css">
    <style>
        body { background: #0a0908; color: #f5efe6; font-family: 'Inter', sans-serif; margin: 0; }
        .top-nav { display: flex; justify-content: space-between; align-items: center; padding: 20px 44px; border-bottom: 1px solid #2b2317; }
        .brand { font-family: Georgia, serif; letter-spacing: 4px; color: #d4af37; font-size: 18px; text-decoration: none; }
        .wrap { max-width: 1040px; margin: 38px auto; padding: 0 24px; }
        .stats { display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 18px; margin-bottom: 26px; }
        .stat-box { background: #120f0c; border: 1px solid #2b2317; border-radius: 10px; padding: 22px; }
        .stat-val { font-size: 28px; color: #d4af37; font-family: Georgia, serif; margin-top: 6px; }
        .btn-gold { display: inline-block; background: #d4af37; color: #0a0908; font-weight: 700; font-size: 11px; letter-spacing: 1.5px; padding: 12px 20px; border-radius: 6px; text-decoration: none; }
    </style>
</head>
<body>
<nav class="top-nav">
    <a href="<%= ctx %>/index.jsp" class="brand">AURA PRIVÉ</a>
    <div style="display:flex; gap:20px; align-items:center; font-size:12px;">
        <a href="<%= ctx %>/index.jsp" style="color:#c7b89e; text-decoration:none;">SANCTUARY HOME</a>
        <a href="<%= isLoggedIn ? (ctx + "/events") : (ctx + "/login.jsp") %>" class="btn-gold">
            <%= isLoggedIn ? ("MY ACTIVE PORTAL (" + loggedInRole + ")") : "AUTHENTICATE TERMINAL" %>
        </a>
    </div>
</nav>

<div class="wrap">
    <div style="color:#d4af37; font-size:10px; letter-spacing:2.5px;">03 / ZERO-EXPOSURE PRIVACY ARCHITECTURE</div>
    <h1 style="font-family:Georgia,serif; font-weight:400; margin:8px 0 22px;">Zero-Trust Telemetry & Privacy Vault</h1>

    <div class="stats">
        <div class="stat-box"><div style="font-size:11px;color:#a89b84;">ACTIVE SEALED ENGAGEMENTS</div><div class="stat-val"><%= activeEvents %></div></div>
        <div class="stat-box"><div style="font-size:11px;color:#a89b84;">ASYNC THREAD-POOL PACKETS</div><div class="stat-val"><%= dispatches %></div></div>
        <div class="stat-box"><div style="font-size:11px;color:#a89b84;">PUBLIC MEDIA / REVIEW EXPOSURE</div><div class="stat-val" style="color:#8ef0ab;">0.0% (BLOCKED)</div></div>
        <div class="stat-box"><div style="font-size:11px;color:#a89b84;">VENDOR CLIENT-IDENTITY MASK</div><div class="stat-val" style="color:#8ef0ab;">ENFORCED</div></div>
    </div>

    <div style="background:#120f0c; border:1px solid #2b2317; border-radius:12px; padding:26px; line-height:1.8; font-size:13.5px; color:#c7b89e;">
        <h3 style="font-family:Georgia,serif; color:#d4af37; margin-top:0; font-weight:400;">Why Aura Privé Prohibits Public Photo/Video Uploads & Public Reviews</h3>
        <ul style="margin:0 0 20px; padding-left:20px;">
            <li><strong>Zero-Exposure Mandate:</strong> Sovereign gatherings prohibit unencrypted media uploads, EXIF metadata leaks, or public guest testimonials.</li>
            <li><strong>Blind Vendor Fulfillment:</strong> Syndicate vendors receive venue coordinates and clearance tiers while patron names remain redacted (<code>Redacted (Client #ID)</code>).</li>
            <li><strong>Role-Isolated Session Guard:</strong> Every <code>/events</code> request is intercepted by <code>AuthFilter</code> and cryptographically hashed via SHA-256.</li>
        </ul>
        <a href="<%= isLoggedIn ? (ctx + "/events") : (ctx + "/login.jsp") %>" class="btn-gold">
            <%= isLoggedIn ? ("OPEN MY ROLE-ISOLATED TERMINAL (" + loggedInRole + ") →") : "SIGN IN TO ROLE-ISOLATED TERMINAL →" %>
        </a>
    </div>
</div>
</body>
</html>