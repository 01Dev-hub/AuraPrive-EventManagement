-- ============================================================================
-- AURA PRIVÉ — Live Evaluation & Audit Queries (Review 2)
-- Run these queries during faculty viva to demonstrate relational JOINs
-- ============================================================================

USE auraprive_db;

-- 1. Full Engagement, Client & Escrow Audit Join
SELECT e.event_id, c.full_name AS client_name, e.event_title, e.event_type,
       e.venue_location, e.event_date, e.vendor_status, e.payment_status, e.voucher_code
FROM exclusive_events e
LEFT JOIN clients c ON e.client_id = c.client_id
ORDER BY e.event_id ASC;

-- 2. Settled Escrow Ledger & Revenue Summary
SELECT p.payment_id, e.event_title, p.amount_usd, p.payment_method,
       p.transaction_ref, p.voucher_code, p.paid_at
FROM event_payments p
INNER JOIN exclusive_events e ON p.event_id = e.event_id;

-- 3. Cleared Syndicate Vendors Directory
SELECT vendor_id, vendor_name, specialty, clearance_level, contact_email
FROM elite_vendors
WHERE clearance_verified = TRUE;

-- 4. Aggregate Escrow Volume by Event Architecture
SELECT e.event_type, COUNT(e.event_id) AS total_events,
       COALESCE(SUM(p.amount_usd), 0) AS settled_escrow_usd
FROM exclusive_events e
LEFT JOIN event_payments p ON e.event_id = p.event_id
GROUP BY e.event_type;