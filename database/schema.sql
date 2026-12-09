-- ============================================================================
-- AURA PRIVÉ — Relational MariaDB 12 Schema Definition (Review 2)
-- Defines 6 normalized tables with foreign-key cascading and unique constraints
-- ============================================================================

CREATE DATABASE IF NOT EXISTS auraprive_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE auraprive_db;

-- Drop child tables first to satisfy foreign-key dependency order
DROP TABLE IF EXISTS concierge_messages;
DROP TABLE IF EXISTS event_payments;
DROP TABLE IF EXISTS exclusive_events;
DROP TABLE IF EXISTS elite_vendors;
DROP TABLE IF EXISTS clients;
DROP TABLE IF EXISTS users;

-- 1. Persistent authentication credentials (SHA-256 hashed passcodes)
CREATE TABLE users (
    user_id INT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(150) NOT NULL UNIQUE,
    password_hash VARCHAR(128) NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'CLIENT',
    display_name VARCHAR(120) NOT NULL,
    client_id INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 2. Verified private patron profiles
CREATE TABLE clients (
    client_id INT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(120) NOT NULL,
    membership_tier VARCHAR(60) NOT NULL DEFAULT 'Sovereign Founders Circle',
    encrypted_contact VARCHAR(150) NOT NULL UNIQUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 3. Cleared syndicate logistics & security partners
CREATE TABLE elite_vendors (
    vendor_id INT AUTO_INCREMENT PRIMARY KEY,
    vendor_name VARCHAR(120) NOT NULL,
    specialty VARCHAR(100) NOT NULL,
    clearance_level VARCHAR(60) NOT NULL DEFAULT 'Maximum Discretion',
    contact_email VARCHAR(150) NOT NULL UNIQUE,
    clearance_verified BOOLEAN DEFAULT TRUE
);

-- 4. Commissioned private engagements, vendor lock state & escrow status
CREATE TABLE exclusive_events (
    event_id INT AUTO_INCREMENT PRIMARY KEY,
    client_id INT NOT NULL DEFAULT 1,
    event_title VARCHAR(150) NOT NULL,
    event_type VARCHAR(30) NOT NULL DEFAULT 'GALA',
    venue_location VARCHAR(150) NOT NULL,
    event_date DATE NOT NULL,
    security_level VARCHAR(60) NOT NULL,
    vip_guests INT NOT NULL DEFAULT 50,
    vendor_status VARCHAR(80) NOT NULL DEFAULT 'Pending Vendor Acceptance',
    claimed_by_vendor VARCHAR(150) DEFAULT NULL,
    payment_status VARCHAR(60) NOT NULL DEFAULT 'Awaiting Escrow Deposit',
    transaction_ref VARCHAR(100) DEFAULT 'PENDING',
    voucher_code VARCHAR(60) DEFAULT 'UNISSUED',
    concierge_notes VARCHAR(500) DEFAULT 'Standard sovereign perimeter protocol active.',
    CONSTRAINT fk_event_client FOREIGN KEY (client_id) REFERENCES clients(client_id) ON DELETE CASCADE
);

-- 5. Sovereign Escrow settlement audit ledger & Royal Access Pass vouchers
CREATE TABLE event_payments (
    payment_id INT AUTO_INCREMENT PRIMARY KEY,
    event_id INT NOT NULL,
    client_id INT NOT NULL,
    amount_usd DECIMAL(12, 2) NOT NULL,
    payment_method VARCHAR(50) NOT NULL DEFAULT 'Sovereign QR / Wire Escrow',
    transaction_ref VARCHAR(100) NOT NULL,
    voucher_code VARCHAR(60) NOT NULL,
    escrow_status VARCHAR(60) NOT NULL DEFAULT 'Settled - Royal Pass Issued',
    paid_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_payment_event FOREIGN KEY (event_id) REFERENCES exclusive_events(event_id) ON DELETE CASCADE
);

-- 6. Role-tagged Client-Vendor encrypted logistics dispatch log
CREATE TABLE concierge_messages (
    message_id INT AUTO_INCREMENT PRIMARY KEY,
    event_id INT NOT NULL,
    sender_role VARCHAR(30) NOT NULL,
    message_text VARCHAR(400) NOT NULL,
    sent_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_msg_event FOREIGN KEY (event_id) REFERENCES exclusive_events(event_id) ON DELETE CASCADE
);