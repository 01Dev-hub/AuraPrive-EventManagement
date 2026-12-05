<%@ page language="java" contentType="text/html; charset=UTF-8"
pageEncoding="UTF-8"%> <% String loggedInRole = (session != null &&
session.getAttribute("userRole") != null) ?
String.valueOf(session.getAttribute("userRole")) : ""; boolean isLoggedIn =
!loggedInRole.isEmpty(); String ctx = request.getContextPath(); String
portalHref = isLoggedIn ? (ctx + "/events") : (ctx + "/login.jsp"); String
powerHref = isLoggedIn ? (ctx + "/auth?action=logout") : (ctx + "/login.jsp");
String powerTitle = isLoggedIn ? "Sign Out & Terminate Session" : "Sign In to Portal"; %>
<!DOCTYPE html>
<html lang="en">
  <head>
    <meta charset="UTF-8" />
    <meta name="viewport" content="width=device-width, initial-scale=1.0" />
    <title>AURA PRIVÉ — By Sovereign Invitation Only</title>
    <link rel="stylesheet" href="<%= ctx %>/css/luxury-style.css" />
    <style>
      body {
        background: radial-gradient(circle at top, #1b150e 0%, #090807 65%);
        color: #f5efe6;
        font-family: "Inter", sans-serif;
        margin: 0;
      }
      .top-nav {
        display: flex;
        justify-content: space-between;
        align-items: center;
        padding: 22px 48px;
        border-bottom: 1px solid rgba(212, 175, 55, 0.14);
      }
      .brand {
        font-family: Georgia, serif;
        letter-spacing: 5px;
        color: #d4af37;
        font-size: 18px;
        text-decoration: none;
      }
      .nav-links {
        display: flex;
        align-items: center;
        gap: 26px;
        font-size: 11px;
        letter-spacing: 2px;
      }
      .nav-links a {
        color: #c7b89e;
        text-decoration: none;
        transition: color 0.2s;
      }
      .nav-links a:hover {
        color: #d4af37;
      }
      .portal-pill {
        border: 1px solid rgba(212, 175, 55, 0.45);
        padding: 8px 15px;
        border-radius: 6px;
        color: #d4af37 !important;
        background: rgba(212, 175, 55, 0.06);
      }
      .power-icon {
        display: inline-flex;
        align-items: center;
        justify-content: center;
        width: 32px;
        height: 32px;
        border-radius: 50%;
        border: 1px solid #8a3434;
        color: #e06c6c !important;
        font-size: 14px;
        text-decoration: none;
      }
      .hero-wrap {
        max-width: 780px;
        margin: 84px auto 96px;
        padding: 0 24px;
        text-align: center;
      }
      .hero-card {
        background: rgba(18, 15, 11, 0.88);
        border: 1px solid rgba(212, 175, 55, 0.28);
        border-radius: 14px;
        padding: 54px 42px;
        box-shadow: 0 24px 60px rgba(0, 0, 0, 0.65);
      }
      .eyebrow {
        font-size: 10px;
        letter-spacing: 3.5px;
        color: #d4af37;
        text-transform: uppercase;
        margin-bottom: 16px;
      }
      .hero-title {
        font-family: Georgia, serif;
        font-size: 46px;
        font-weight: 400;
        margin: 0 0 18px;
        color: #f7f1e7;
      }
      .hero-sub {
        color: #b5a790;
        font-size: 15px;
        line-height: 1.7;
        max-width: 560px;
        margin: 0 auto 32px;
      }
      .cta-gold {
        display: inline-block;
        background: linear-gradient(135deg, #e5c158, #c59b27);
        color: #0b0907;
        font-weight: 700;
        font-size: 11px;
        letter-spacing: 2.2px;
        padding: 15px 30px;
        border-radius: 6px;
        text-decoration: none;
      }
      .pillars-sec {
        max-width: 1220px;
        margin: 0 auto 90px;
        padding: 0 32px;
      }
      .sec-head {
        text-align: center;
        margin-bottom: 44px;
      }
      .sec-head h2 {
        font-family: Georgia, serif;
        font-size: 32px;
        font-weight: 400;
        margin: 8px 0 0;
      }
      .grid-3 {
        display: grid;
        grid-template-columns: repeat(auto-fit, minmax(310px, 1fr));
        gap: 24px;
      }
      .pillar-card {
        background: #120f0c;
        border: 1px solid #2b2317;
        border-radius: 12px;
        padding: 32px 28px;
        display: flex;
        flex-direction: column;
        justify-content: space-between;
      }
      .pillar-num {
        font-size: 11px;
        letter-spacing: 2.5px;
        color: #d4af37;
        margin-bottom: 12px;
      }
      .pillar-card h3 {
        font-family: Georgia, serif;
        font-size: 22px;
        font-weight: 400;
        margin: 0 0 12px;
      }
      .pillar-card p {
        color: #a89b84;
        font-size: 13.5px;
        line-height: 1.7;
        margin: 0 0 24px;
      }
      .pillar-link {
        color: #d4af37;
        text-decoration: none;
        font-size: 12px;
        letter-spacing: 1px;
        font-weight: 600;
      }
      .pillar-link:hover {
        text-decoration: underline;
      }
    </style>
  </head>
  <body>
    <nav class="top-nav">
      <a href="<%= ctx %>/index.jsp" class="brand">AURA PRIVÉ</a>
      <div class="nav-links">
        <a href="#pillars">BESPOKE PILLARS</a>
        <a href="<%= portalHref %>" class="portal-pill">
          <%= isLoggedIn ? ("MY ACTIVE PORTAL (" + loggedInRole.toUpperCase() +
          ")") : "MY ACTIVE PORTAL" %>
        </a>
        <a href="<%= powerHref %>" class="power-icon" title="<%= powerTitle %>"
          >&#9211;</a
        >
      </div>
    </nav>

    <section class="hero-wrap">
      <div class="hero-card">
        <div class="eyebrow">BY SOVEREIGN INVITATION ONLY</div>
        <h1 class="hero-title">Architecting the Unseen.</h1>
        <p class="hero-sub">
          From zero-airspace heritage palace buyouts in Udaipur to closed-door
          diplomatic summits in Jodhpur, Aura Privé orchestrates gatherings
          beyond the public ledger.
        </p>
        <a href="<%= portalHref %>" class="cta-gold">ENTER SOVEREIGN PORTAL</a>
      </div>
    </section>

    <section id="pillars" class="pillars-sec">
      <div class="sec-head">
        <div class="eyebrow">OPERATIONAL CAPABILITIES</div>
        <h2>The Three Pillars of Discretion</h2>
      </div>
      <div class="grid-3">
        <div class="pillar-card">
          <div>
            <div class="pillar-num">01 / SANCTUARY BUYOUTS</div>
            <h3>Royal Palace Enclaves</h3>
            <p>
              Complete acoustic, maritime, and airspace isolation across
              heritage Indian palaces and private island estates with
              single-client date locking.
            </p>
          </div>
          <a href="<%= ctx %>/sanctuaries.jsp" class="pillar-link"
            >Commission Sanctuary Buyout &rarr;</a
          >
        </div>

        <div class="pillar-card">
          <div>
            <div class="pillar-num">02 / SOVEREIGN LOGISTICS</div>
            <h3>Polymorphic Curation</h3>
            <p>
              Dynamic logistics modeling tailored to Royal Galas ($25k base) and
              Diplomatic Summits ($40k base + airspace lock) with real-time
              clearance verification.
            </p>
          </div>
          <a href="<%= ctx %>/logistics.jsp" class="pillar-link"
            >Launch Logistics Engine &rarr;</a
          >
        </div>

        <div class="pillar-card">
          <div>
            <div class="pillar-num">03 / ZERO-TRUST TELEMETRY</div>
            <h3>Encrypted Dispatch</h3>
            <p>
              Asynchronous thread-pooled concierge notifications and
              role-isolated portals for Verified Clients and Syndicate Vendors.
            </p>
          </div>
          <a href="<%= ctx %>/telemetry.jsp" class="pillar-link"
            >Open Role-Isolated Terminal &rarr;</a
          >
        </div>
      </div>
    </section>
  </body>
</html>
