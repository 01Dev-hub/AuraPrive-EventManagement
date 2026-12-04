<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%
    String loggedInRole = (session != null && session.getAttribute("userRole") != null)
            ? String.valueOf(session.getAttribute("userRole")) : "";
    boolean isLoggedIn = !loggedInRole.isEmpty();
    boolean isVendor = "VENDOR".equalsIgnoreCase(loggedInRole);
    String ctx = request.getContextPath();
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>AURA PRIVÉ — Polymorphic Logistics Engine</title>
    <link rel="stylesheet" href="<%= ctx %>/css/luxury-style.css">
    <style>
        body { background: #0a0908; color: #f5efe6; font-family: 'Inter', sans-serif; margin: 0; }
        .top-nav { display: flex; justify-content: space-between; align-items: center; padding: 20px 44px; border-bottom: 1px solid #2b2317; }
        .brand { font-family: Georgia, serif; letter-spacing: 4px; color: #d4af37; font-size: 18px; text-decoration: none; }
        .wrap { max-width: 920px; margin: 38px auto; padding: 0 24px; }
        .panel { background: #120f0c; border: 1px solid #2b2317; border-radius: 12px; padding: 30px; }
        .inp { width: 100%; background: #0a0908; color: #f5efe6; border: 1px solid #382e20; padding: 11px; border-radius: 6px; font-size: 13px; box-sizing: border-box; }
        .btn-gold { display: inline-block; background: #d4af37; color: #0a0908; font-weight: 700; font-size: 11px; letter-spacing: 1.5px; padding: 12px 20px; border-radius: 6px; text-decoration: none; border: none; cursor: pointer; }
        .row-line { display: flex; justify-content: space-between; padding: 10px 0; border-bottom: 1px solid #1f1a13; font-size: 14px; }
    </style>
</head>
<body>
<nav class="top-nav">
    <a href="<%= ctx %>/index.jsp" class="brand">AURA PRIVÉ</a>
    <div style="display:flex; gap:20px; align-items:center; font-size:12px;">
        <a href="<%= ctx %>/index.jsp" style="color:#c7b89e; text-decoration:none;">SANCTUARY HOME</a>
        <a href="<%= isLoggedIn ? (ctx + "/events") : (ctx + "/login.jsp") %>" class="btn-gold">
            <%= isLoggedIn ? ("MY ACTIVE PORTAL (" + loggedInRole + ")") : "SIGN IN TO LOCK" %>
        </a>
    </div>
</nav>

<div class="wrap">
    <div style="color:#d4af37; font-size:10px; letter-spacing:2.5px;">02 / RUNTIME POLYMORPHIC FEE ENGINE</div>
    <h1 style="font-family:Georgia,serif; font-weight:400; margin:8px 0 22px;">Sovereign Logistics & Escrow Estimator</h1>

    <div class="panel">
        <div style="display:grid; grid-template-columns:repeat(auto-fit, minmax(220px, 1fr)); gap:16px; margin-bottom:24px;">
            <div>
                <label style="font-size:11px; color:#c7b89e;">EVENT ARCHITECTURE SUBCLASS</label>
                <select id="eType" class="inp" onchange="recalc()">
                    <option value="GALA">GalaEvent (Royal Heritage Gala)</option>
                    <option value="SUMMIT">SummitEvent (Diplomatic Summit)</option>
                </select>
            </div>
            <div>
                <label style="font-size:11px; color:#c7b89e;">VERIFIED VIP DELEGATES (1 – 500)</label>
                <input id="eGuests" type="number" class="inp" value="60" min="1" max="500" oninput="recalc()">
            </div>
            <div>
                <label style="font-size:11px; color:#c7b89e;">SECURITY CLEARANCE PROTOCOL</label>
                <select id="eClearance" class="inp" onchange="recalc()">
                    <option value="Maximum Discretion">Maximum Discretion</option>
                    <option value="Diplomatic Tier">Diplomatic Tier</option>
                    <option value="Sovereign Protocol">Sovereign Protocol</option>
                </select>
            </div>
        </div>

        <div style="background:#0a0908; border:1px solid #2c2419; border-radius:8px; padding:18px; margin-bottom:20px;">
            <div class="row-line"><span>Base Sanctuary Retainer</span><strong id="baseFee">$25,000.00</strong></div>
            <div class="row-line"><span>VIP Tactical & Hospitality Allocation</span><strong id="guestFee">$90,000.00</strong></div>
            <div class="row-line"><span>Zero-Airspace Lockdown Surcharge</span><strong id="airFee">$0.00</strong></div>
            <div class="row-line" style="border-bottom:none; font-size:18px; color:#d4af37;">
                <span>Total Polymorphic Logistics Fee</span><strong id="totalFee">$115,000.00</strong>
            </div>
        </div>

        <a id="proceedBtn" href="<%= isVendor ? (ctx + "/events") : (isLoggedIn ? (ctx + "/events?presetType=GALA&presetGuests=60#commissionForm") : (ctx + "/login.jsp")) %>" class="btn-gold">
            <%= isVendor ? "OPEN VENDOR DISPATCH QUEUE →" : (isLoggedIn ? "PRE-FILL BOOKING FORM IN PORTAL →" : "SIGN IN TO COMMISSION CONFIGURATION →") %>
        </a>
    </div>
</div>

<script>
var loggedIn = <%= isLoggedIn %>;
var isVendor = <%= isVendor %>;
var ctx = "<%= ctx %>";
function fmt(n) { return "$" + n.toLocaleString("en-US", {minimumFractionDigits: 2, maximumFractionDigits: 2}); }
function recalc() {
    var type = document.getElementById("eType").value;
    var guests = Math.max(1, Math.min(500, parseInt(document.getElementById("eGuests").value || "1")));
    var clearance = document.getElementById("eClearance").value;
    var base = (type === "SUMMIT") ? 40000 : 25000;
    var perGuest = (type === "SUMMIT") ? 2200 * guests : 1500 * guests;
    var air = (type === "SUMMIT" && clearance === "Maximum Discretion") ? 15000 : 0;
    document.getElementById("baseFee").innerText = fmt(base);
    document.getElementById("guestFee").innerText = fmt(perGuest);
    document.getElementById("airFee").innerText = fmt(air);
    document.getElementById("totalFee").innerText = fmt(base + perGuest + air);
    if (loggedIn && !isVendor) {
        document.getElementById("proceedBtn").href = ctx + "/events?presetType=" + type + "&presetGuests=" + guests + "#commissionForm";
    }
}
recalc();
</script>
</body>
</html>