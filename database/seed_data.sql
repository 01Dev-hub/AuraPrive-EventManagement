-- ============================================================================
-- AURA PRIVÉ — Initial Seed Dataset (Review 2)
-- Pre-loads evaluator accounts (SHA-256 of '123456'), heritage palaces & ledger
-- ============================================================================

USE auraprive_db;
-- Default evaluator logins across ADMIN, CLIENT, and VENDOR roles (PBKDF2WithHmacSHA256, 120,000 iterations)
INSERT INTO users (email, password_hash, role, display_name, client_id) VALUES
('admin@pro.abc', 'pbkdf2_sha256$120000$eea7d6aa612b38e818563e5dd00315b5$e626788c7aaee64479df3d228393727938acba05becda44e8d2f31e2183954f5', 'ADMIN', 'Executive Admin', 0),
('client@pro.abc', 'pbkdf2_sha256$120000$7bf1f47321d5db5d83d5e73b2f71d7a8$db74bd7c47d706c128ce62cf1786179dab3e1b1dabf79bc627516f74e2378ed8', 'CLIENT', 'Rajeshwar Singhania', 3),
('ven@pro.abc', 'pbkdf2_sha256$120000$05be0968512f1b71c20e4b58f00e28a7$8859b9b55b6541f4d4a133847c3a86eddd4ba684df6ef956a13a30a733c940d4', 'VENDOR', 'Garuda Tactical', 0);

-- Sample Indian royal heritage patrons
INSERT INTO clients (client_id, full_name, membership_tier, encrypted_contact) VALUES
(1, 'Maharaja Vikramaditya Rathore', 'Sovereign Founders Circle', 'rathore@vault.auraprive.in'),
(2, 'Arundhati Devi Scindia', 'Diplomatic Black Tier', 'scindia@vault.auraprive.in'),
(3, 'Rajeshwar Singhania', 'Royal Heritage Patron', 'client@pro.abc');

-- Verified tactical, aviation, and culinary syndicate vendors
INSERT INTO elite_vendors (vendor_id, vendor_name, specialty, clearance_level, contact_email, clearance_verified) VALUES
(1, 'Garuda Tactical Airspace & Perimeter', 'Anti-Drone & Executive Protection', 'Maximum Discretion', 'ven@pro.abc', TRUE),
(2, 'Rajputana Royal Aviation Charter', 'Private Gulfstream & Helipad Ops', 'Diplomatic Tier', 'aviation@auraprive.in', TRUE),
(3, 'Awadh Royal Culinary Guild', 'Bespoke Palace State Banquets', 'Sovereign Protocol', 'culinary@auraprive.in', TRUE);

-- Sample Udaipur Gala (unpaid) and Jodhpur Summit (escrow settled + voucher issued)
INSERT INTO exclusive_events (
    event_id, client_id, event_title, event_type, venue_location, event_date,
    security_level, vip_guests, vendor_status, claimed_by_vendor,
    payment_status, transaction_ref, voucher_code, concierge_notes
) VALUES
(1, 1, 'Udaipur Royal Solstice Gala', 'GALA', 'Taj Lake Palace, Udaipur', '2026-12-31',
 'Maximum Discretion', 60, 'Pending Vendor Acceptance', NULL,
 'Awaiting Escrow Deposit', 'PENDING', 'UNISSUED', 'Private boat jetty & lake perimeter lockdown requested.'),
(2, 2, 'Jodhpur Sovereign Founders Summit', 'SUMMIT', 'Umaid Bhawan Palace, Jodhpur', '2026-11-18',
 'Diplomatic Tier', 40, 'Accepted & Team Assigned', 'ven@pro.abc',
 'Settled - Royal Pass Issued', 'UTR-AP2026-99481', 'PASS-AP-002-JDH', 'Helipad clearance confirmed by Garuda Tactical.');

-- Seeded escrow audit record matching Event #2
INSERT INTO event_payments (event_id, client_id, amount_usd, payment_method, transaction_ref, voucher_code, escrow_status) VALUES
(2, 2, 128000.00, 'Sovereign QR / Wire Escrow', 'UTR-AP2026-99481', 'PASS-AP-002-JDH', 'Settled - Royal Pass Issued');