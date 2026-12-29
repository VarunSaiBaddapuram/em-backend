-- ====================================================================
-- Event Management & Booking Platform - PostgreSQL DDL Schema & Seed Dump
-- ====================================================================

-- 1. Extensions
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- 2. Drop existing tables if re-initializing
DROP TABLE IF EXISTS bookings CASCADE;
DROP TABLE IF EXISTS events CASCADE;
DROP TABLE IF EXISTS users CASCADE;

-- ====================================================================
-- Table: users
-- Represents system accounts (USER and ADMIN roles).
-- Passwords are encrypted with BCrypt.
-- ====================================================================
CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL,
    password VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'USER',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT chk_users_role CHECK (role IN ('USER', 'ADMIN'))
);

CREATE INDEX idx_users_email ON users(email);

-- ====================================================================
-- Table: events
-- Represents schedulable events with capacity tracking.
-- ====================================================================
CREATE TABLE events (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    category VARCHAR(255) NOT NULL,
    location VARCHAR(255) NOT NULL,
    start_date_time TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    end_date_time TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    total_seats INTEGER NOT NULL,
    available_seats INTEGER NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE DEFAULT NOW(),
    CONSTRAINT chk_events_seats_positive CHECK (total_seats > 0),
    CONSTRAINT chk_events_available_seats CHECK (available_seats >= 0 AND available_seats <= total_seats),
    CONSTRAINT chk_events_date_range CHECK (end_date_time > start_date_time)
);

CREATE INDEX idx_events_category ON events(category);
CREATE INDEX idx_events_location ON events(location);
CREATE INDEX idx_events_start_date ON events(start_date_time);

-- ====================================================================
-- Table: bookings
-- Records reservations and waitlist status for events.
-- ====================================================================
CREATE TABLE bookings (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    event_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    booked_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE DEFAULT NOW(),
    CONSTRAINT fk_bookings_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_bookings_event FOREIGN KEY (event_id) REFERENCES events(id) ON DELETE RESTRICT,
    CONSTRAINT chk_bookings_status CHECK (status IN ('CONFIRMED', 'WAITLISTED', 'CANCELLED'))
);

CREATE INDEX idx_bookings_user_id ON bookings(user_id);
CREATE INDEX idx_bookings_event_id ON bookings(event_id);
CREATE INDEX idx_bookings_user_event ON bookings(user_id, event_id);
CREATE INDEX idx_bookings_fifo_promotion ON bookings(event_id, status, booked_at, id);

-- ====================================================================
-- Sample Seed Data / Initial Dump
-- Passwords below are BCrypt hashes of:
--   admin@eventmanagement.com -> Admin@1234
--   user1@example.com         -> UserPass123!
--   user2@example.com         -> UserPass123!
-- ====================================================================

-- Seed Users
INSERT INTO users (id, name, email, password, role, created_at) VALUES
(1, 'System Administrator', 'admin@eventmanagement.com', '$2a$10$w6HkH20iF8q7l99M6rY2ee3tX9v1v5Hq1X8i7yXl1r5Nq.oUuS/9K', 'ADMIN', NOW()),
(2, 'Alice Johnson', 'alice@example.com', '$2a$10$w6HkH20iF8q7l99M6rY2ee3tX9v1v5Hq1X8i7yXl1r5Nq.oUuS/9K', 'USER', NOW()),
(3, 'Bob Smith', 'bob@example.com', '$2a$10$w6HkH20iF8q7l99M6rY2ee3tX9v1v5Hq1X8i7yXl1r5Nq.oUuS/9K', 'USER', NOW())
ON CONFLICT (email) DO NOTHING;

SELECT setval('users_id_seq', (SELECT MAX(id) FROM users));

-- Seed Events
INSERT INTO events (id, title, description, category, location, start_date_time, end_date_time, total_seats, available_seats, created_at, updated_at) VALUES
(1, 'Cloud Architecture Summit 2026', 'Premier deep dive into distributed cloud patterns and Kubernetes orchestration.', 'TECHNOLOGY', 'Hyderabad / Hybrid', '2026-11-15 09:30:00', '2026-11-15 17:30:00', 100, 99, NOW(), NOW()),
(2, 'Hands-on Spring Boot 4 Masterclass', 'Intensive workshop building reactive and enterprise REST microservices.', 'WORKSHOP', 'Bengaluru / Online', '2026-11-20 10:00:00', '2026-11-20 14:00:00', 50, 50, NOW(), NOW()),
(3, 'Exclusive AI Founders Roundtable', 'Invitation-only fireside chat on generative AI pipelines and vector databases.', 'NETWORKING', 'Online', '2026-12-05 18:00:00', '2026-12-05 20:00:00', 1, 0, NOW(), NOW())
ON CONFLICT (id) DO NOTHING;

SELECT setval('events_id_seq', (SELECT MAX(id) FROM events));

-- Seed Bookings
-- Event 1 has 1 confirmed booking (Alice) -> available_seats is 99
INSERT INTO bookings (id, user_id, event_id, status, booked_at, updated_at) VALUES
(1, 2, 1, 'CONFIRMED', NOW() - INTERVAL '2 days', NOW() - INTERVAL '2 days');

-- Event 3 has total_seats = 1, available_seats = 0
-- Alice got the only seat (CONFIRMED), Bob is queued (WAITLISTED)
INSERT INTO bookings (id, user_id, event_id, status, booked_at, updated_at) VALUES
(2, 2, 3, 'CONFIRMED', NOW() - INTERVAL '1 day', NOW() - INTERVAL '1 day'),
(3, 3, 3, 'WAITLISTED', NOW() - INTERVAL '12 hours', NOW() - INTERVAL '12 hours');

SELECT setval('bookings_id_seq', (SELECT MAX(id) FROM bookings));
