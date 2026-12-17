-- ============================================================================
-- RouteAlert – Real-Time Road Disruption & Event Awareness System
-- MySQL 8.0 Database Creation Script & Seed Data
-- ============================================================================

CREATE DATABASE IF NOT EXISTS routealert_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE routealert_db;

-- Drop tables in reverse dependency order for clean re-initialization
DROP TABLE IF EXISTS reward_transactions;
DROP TABLE IF EXISTS feedback;
DROP TABLE IF EXISTS event_images;
DROP TABLE IF EXISTS notifications;
DROP TABLE IF EXISTS confirmations;
DROP TABLE IF EXISTS reports;
DROP TABLE IF EXISTS road_closures;
DROP TABLE IF EXISTS events;
DROP TABLE IF EXISTS users;

-- ----------------------------------------------------------------------------
-- 1. USERS TABLE
-- ----------------------------------------------------------------------------
CREATE TABLE users (
    user_id       BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name     VARCHAR(120) NOT NULL,
    email         VARCHAR(160) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    phone         VARCHAR(25)  NULL,
    role          ENUM('CONTRIBUTOR', 'ADMIN') NOT NULL DEFAULT 'CONTRIBUTOR',
    reward_points INT NOT NULL DEFAULT 0,
    created_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_users_email UNIQUE (email),
    INDEX idx_users_role (role),
    INDEX idx_users_reward_points (reward_points)
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- 2. EVENTS TABLE
-- ----------------------------------------------------------------------------
CREATE TABLE events (
    event_id      BIGINT AUTO_INCREMENT PRIMARY KEY,
    title         VARCHAR(180) NOT NULL,
    category      ENUM(
                      'RELIGIOUS_PROCESSION',
                      'POLITICAL_RALLY',
                      'PUBLIC_GATHERING',
                      'ROAD_CONSTRUCTION',
                      'ROAD_REPAIRS',
                      'ACCIDENT_EMERGENCY',
                      'PARADE_CULTURAL',
                      'OTHER_DISRUPTION'
                  ) NOT NULL,
    description   TEXT NOT NULL,
    location_name VARCHAR(180) NOT NULL,
    latitude      DECIMAL(10, 7) NOT NULL,
    longitude     DECIMAL(10, 7) NOT NULL,
    start_time    DATETIME NOT NULL,
    end_time      DATETIME NOT NULL,
    status        ENUM('PENDING', 'APPROVED', 'REJECTED', 'RESOLVED', 'EXPIRED') NOT NULL DEFAULT 'PENDING',
    created_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_events_status (status),
    INDEX idx_events_category (category),
    INDEX idx_events_location (location_name),
    INDEX idx_events_time_window (start_time, end_time),
    INDEX idx_events_coords (latitude, longitude)
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- 3. ROAD CLOSURES TABLE (1-to-1 / 1-to-Many with Events)
-- ----------------------------------------------------------------------------
CREATE TABLE road_closures (
    closure_id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_id          BIGINT NOT NULL,
    road_name         VARCHAR(180) NOT NULL,
    disruption_level  ENUM('LOW', 'MODERATE', 'HIGH', 'SEVERE') NOT NULL DEFAULT 'MODERATE',
    alternative_route VARCHAR(255) NULL,
    route_description TEXT NULL,
    CONSTRAINT fk_road_closures_event
        FOREIGN KEY (event_id) REFERENCES events(event_id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    INDEX idx_road_closures_road_name (road_name),
    INDEX idx_road_closures_event (event_id)
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- 4. REPORTS TABLE
-- ----------------------------------------------------------------------------
CREATE TABLE reports (
    report_id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id            BIGINT NOT NULL,
    event_id           BIGINT NULL,
    report_description TEXT NOT NULL,
    report_status      ENUM('PENDING', 'APPROVED', 'REJECTED', 'RESOLVED', 'EXPIRED') NOT NULL DEFAULT 'PENDING',
    admin_remarks      VARCHAR(500) NULL,
    submitted_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_at        DATETIME NULL,
    CONSTRAINT fk_reports_user
        FOREIGN KEY (user_id) REFERENCES users(user_id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_reports_event
        FOREIGN KEY (event_id) REFERENCES events(event_id)
        ON DELETE SET NULL ON UPDATE CASCADE,
    INDEX idx_reports_status (report_status),
    INDEX idx_reports_user (user_id),
    INDEX idx_reports_event (event_id)
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- 5. CONFIRMATIONS TABLE (Prevents duplicate votes per user + event)
-- ----------------------------------------------------------------------------
CREATE TABLE confirmations (
    confirmation_id     BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id             BIGINT NOT NULL,
    event_id            BIGINT NOT NULL,
    confirmation_status ENUM('CONFIRMED', 'FLAGGED') NOT NULL,
    created_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_confirmations_user_event UNIQUE (user_id, event_id),
    CONSTRAINT fk_confirmations_user
        FOREIGN KEY (user_id) REFERENCES users(user_id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_confirmations_event
        FOREIGN KEY (event_id) REFERENCES events(event_id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    INDEX idx_confirmations_event_status (event_id, confirmation_status)
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- 6. NOTIFICATIONS TABLE
-- ----------------------------------------------------------------------------
CREATE TABLE notifications (
    notification_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT NOT NULL,
    message         VARCHAR(500) NOT NULL,
    is_read         BOOLEAN NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notifications_user
        FOREIGN KEY (user_id) REFERENCES users(user_id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    INDEX idx_notifications_user_read (user_id, is_read)
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- 7. EVENT IMAGES TABLE
-- ----------------------------------------------------------------------------
CREATE TABLE event_images (
    image_id    BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_id    BIGINT NOT NULL,
    image_path  VARCHAR(500) NOT NULL,
    uploaded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_event_images_event
        FOREIGN KEY (event_id) REFERENCES events(event_id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    INDEX idx_event_images_event (event_id)
) ENGINE=InnoDB;

-- ============================================================================
-- SAMPLE SEED DATA
-- Note: '__BOOTSTRAP_ADMIN__' and '__BOOTSTRAP_USER__' markers are replaced
-- automatically on first application boot with BCrypt hashes by DemoDataInitializer.
-- Demo logins after app startup:
--   Admin:       admin@routealert.org  / Admin@123
--   Contributor: aarav@routealert.org  / User@123
--   Contributor: priya@routealert.org  / User@123
-- ============================================================================

INSERT INTO users (full_name, email, password_hash, phone, role) VALUES
('RouteAlert Administrator', 'admin@routealert.org', '__BOOTSTRAP_ADMIN__', '+91-98000-00001', 'ADMIN'),
('Aarav Sharma',             'aarav@routealert.org', '__BOOTSTRAP_USER__',  '+91-98000-00002', 'CONTRIBUTOR'),
('Priya Nair',               'priya@routealert.org', '__BOOTSTRAP_USER__',  '+91-98000-00003', 'CONTRIBUTOR'),
('Rohan Verma',              'rohan@routealert.org', '__BOOTSTRAP_USER__',  '+91-98000-00004', 'CONTRIBUTOR');

-- Events (relative to NOW() so sample dataset remains live whenever tested)
INSERT INTO events (title, category, description, location_name, latitude, longitude, start_time, end_time, status) VALUES
(
    'Annual Temple Chariot Procession',
    'RELIGIOUS_PROCESSION',
    'Traditional evening chariot procession with pedestrian devotees occupying both eastbound lanes. Heavy slowdowns expected around temple square.',
    'Malleshwaram 8th Cross, Bengaluru',
    13.0031000, 77.5643000,
    DATE_SUB(NOW(), INTERVAL 1 HOUR), DATE_ADD(NOW(), INTERVAL 5 HOUR),
    'APPROVED'
),
(
    'Metro Pillar Girder Placement Work',
    'ROAD_CONSTRUCTION',
    'Crane setup for elevated metro viaduct girder launching. Full overnight and morning carriageway closure along the main junction.',
    'Silk Board Junction, Bengaluru',
    12.9177000, 77.6238000,
    DATE_SUB(NOW(), INTERVAL 3 HOUR), DATE_ADD(NOW(), INTERVAL 12 HOUR),
    'APPROVED'
),
(
    'Water Main Pipeline Emergency Repair',
    'ROAD_REPAIRS',
    'Excavation crew repairing a ruptured 600mm municipal water main. Right two lanes barricaded with temporary traffic cones.',
    'Indiranagar 100 Feet Road, Bengaluru',
    12.9784000, 77.6408000,
    DATE_SUB(NOW(), INTERVAL 2 HOUR), DATE_ADD(NOW(), INTERVAL 8 HOUR),
    'APPROVED'
),
(
    'Multi-Vehicle Breakdown on Flyover Ramp',
    'ACCIDENT_EMERGENCY',
    'Two commercial trucks stalled on the northbound flyover approach ramp. Recovery tow vehicle on site; single-lane bottleneck.',
    'Hebbal Flyover, Bengaluru',
    13.0358000, 77.5970000,
    DATE_SUB(NOW(), INTERVAL 30 MINUTE), DATE_ADD(NOW(), INTERVAL 3 HOUR),
    'APPROVED'
),
(
    'Civic Heritage Walk & Cultural Parade',
    'PARADE_CULTURAL',
    'Scheduled weekend cultural parade with brass bands and floats moving from Cubbon Park gate towards MG Road Boulevard.',
    'MG Road & Brigade Road Junction, Bengaluru',
    12.9756000, 77.6066000,
    DATE_ADD(NOW(), INTERVAL 1 DAY), DATE_ADD(NOW(), INTERVAL 28 HOUR),
    'APPROVED'
),
(
    'Town Hall Civic Rally & Assembly',
    'POLITICAL_RALLY',
    'Public address and stage setup outside Town Hall courtyard causing diversions along JC Road and Hudson Circle.',
    'Town Hall / JC Road, Bengaluru',
    12.9634000, 77.5855000,
    DATE_ADD(NOW(), INTERVAL 2 DAY), DATE_ADD(NOW(), INTERVAL 54 HOUR),
    'APPROVED'
),
(
    'Marathon Finish Line Community Gathering',
    'PUBLIC_GATHERING',
    'Morning community run assembly and hydration booths cleared earlier today; barricades removed and lanes reopened.',
    'Kanteerava Stadium Perimeter, Bengaluru',
    12.9698000, 77.5936000,
    DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY),
    'RESOLVED'
),
(
    'Unplanned Cable Trenching Near Market Circle',
    'ROAD_CONSTRUCTION',
    'Fiber-optic duct trenching reported by commuter; awaiting admin verification of barricade extent and timings.',
    'Jayanagar 4th Block Complex, Bengaluru',
    12.9299000, 77.5838000,
    NOW(), DATE_ADD(NOW(), INTERVAL 6 HOUR),
    'PENDING'
),
(
    'Fallen Tree Branch Blocking Service Lane',
    'OTHER_DISRUPTION',
    'Large rain-soaked branch blocking the left service lane near Sony World signal; civic clearance requested.',
    'Koramangala 80 Feet Road, Bengaluru',
    12.9352000, 77.6245000,
    NOW(), DATE_ADD(NOW(), INTERVAL 4 HOUR),
    'PENDING'
);

-- Road Closures & Alternative Routes
INSERT INTO road_closures (event_id, road_name, disruption_level, alternative_route, route_description) VALUES
(1, 'Sampige Road (8th Cross to 15th Cross)', 'HIGH', 'Margosa Road via 18th Cross', 'Take Margosa Road parallel to Sampige Road or divert via Sankey Tank Road to avoid procession crowd.'),
(2, 'Outer Ring Road / Hosur Road Loop', 'SEVERE', 'BTM 29th Main -> HSR 27th Main Bypass', 'Heavy vehicles prohibited on the main loop. Commuters heading toward Electronic City should take HSR 27th Main or Bannerghatta Road.'),
(3, '100 Feet Road (CMH Road to 12th Main)', 'MODERATE', '12th Main Road -> 80 Feet Road Indiranagar', 'Use 12th Main internal residential parallel road or Old Airport Road via Domlur Flyover.'),
(4, 'Bellary Road Northbound Ramp (NH-44)', 'HIGH', 'Outer Ring Road -> Nagawara -> Jakkur Service Road', 'Expect 20-30 min delay on ramp. Airport-bound traffic can detour via Hennur-Bagalur alternative corridor.'),
(5, 'MG Road & Brigade Road Stretch', 'MODERATE', 'Residency Road -> Richmond Road', 'Parade occupies MG Road eastbound lane from 07:00 to 11:00. Use Residency Road or Kasturba Road.'),
(6, 'JC Road (Minerva Circle to Hudson Circle)', 'HIGH', 'Lalbagh Road -> Mission Road -> Richmond Circle', 'Diversion active around Town Hall. Public transit buses rerouted via Subbaiah Circle.'),
(7, 'Kasturba Road & Vittal Mallya Road', 'LOW', 'All lanes open', 'Event concluded and municipal sweepers cleared barricades.'),
(8, '11th Main Road, Jayanagar 4th Block', 'MODERATE', '9th Main Road -> 33rd Cross', 'Single-lane diversion around market bus stop.'),
(9, 'Koramangala 80 Feet Service Road', 'MODERATE', 'Koramangala 1st Block Inner Ring Road', 'Main carriageway remains passable; avoid service lane near Sony World signal.');

-- Reports linked to Users and Events
INSERT INTO reports (user_id, event_id, report_description, report_status, admin_remarks, submitted_at, reviewed_at) VALUES
(2, 1, 'Procession barricades placed from 8th Cross onwards; police diverting two-wheelers.', 'APPROVED', 'Verified with local traffic advisory schedule.', DATE_SUB(NOW(), INTERVAL 2 HOUR), DATE_SUB(NOW(), INTERVAL 1 HOUR)),
(3, 2, 'Two heavy cranes parked across Silk Board ramp; total block expected overnight.', 'APPROVED', 'Confirmed via metro contractor notice.', DATE_SUB(NOW(), INTERVAL 4 HOUR), DATE_SUB(NOW(), INTERVAL 3 HOUR)),
(4, 3, 'Water board digging near 12th Main signal; traffic backing up to CMH road.', 'APPROVED', 'Approved and marked MODERATE disruption.', DATE_SUB(NOW(), INTERVAL 3 HOUR), DATE_SUB(NOW(), INTERVAL 2 HOUR)),
(2, 4, 'Two trucks broken down on Hebbal northbound ramp causing long queue.', 'APPROVED', 'Verified via multiple commuter confirmations.', DATE_SUB(NOW(), INTERVAL 40 MINUTE), DATE_SUB(NOW(), INTERVAL 25 MINUTE)),
(3, 5, 'Scheduled heritage parade route permit approved for weekend morning.', 'APPROVED', 'Pre-approved scheduled cultural event.', DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 20 HOUR)),
(4, 6, 'Stage and barricades scheduled outside Town Hall.', 'APPROVED', 'Approved with alternate Mission Road route.', DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 18 HOUR)),
(2, 7, 'Morning marathon barricades around Kanteerava stadium.', 'RESOLVED', 'Marked resolved after event end.', DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY)),
(3, 8, 'Cable trenching started near Jayanagar complex without clear signage.', 'PENDING', NULL, DATE_SUB(NOW(), INTERVAL 20 MINUTE), NULL),
(4, 9, 'Tree branch fell onto left service road after evening squall.', 'PENDING', NULL, DATE_SUB(NOW(), INTERVAL 10 MINUTE), NULL);

-- Community Confirmations
INSERT INTO confirmations (user_id, event_id, confirmation_status) VALUES
(3, 1, 'CONFIRMED'),
(4, 1, 'CONFIRMED'),
(2, 2, 'CONFIRMED'),
(4, 2, 'CONFIRMED'),
(2, 3, 'CONFIRMED'),
(3, 4, 'CONFIRMED'),
(4, 4, 'CONFIRMED');

-- User Notifications
INSERT INTO notifications (user_id, message, is_read) VALUES
(2, 'Your report "Annual Temple Chariot Procession" has been APPROVED and published to the Live Map.', FALSE),
(3, 'Your report "Metro Pillar Girder Placement Work" has been APPROVED and published to the Live Map.', TRUE),
(4, 'Your report "Water Main Pipeline Emergency Repair" has been APPROVED and published to the Live Map.', FALSE),
(2, 'Your report "Marathon Finish Line Community Gathering" was marked RESOLVED.', TRUE);

-- ----------------------------------------------------------------------------
-- 8. FEEDBACK TABLE (General, Route, Disruption, AI Assistant)
-- ----------------------------------------------------------------------------
CREATE TABLE feedback (
    feedback_id   BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id       BIGINT NULL,
    visitor_token VARCHAR(120) NULL,
    feedback_type ENUM('GENERAL', 'ROUTE', 'DISRUPTION', 'AI_ASSISTANT') NOT NULL,
    rating        INT NULL,
    category      VARCHAR(80) NULL,
    choice_value  VARCHAR(80) NULL,
    comment_text  TEXT NULL,
    target_ref    VARCHAR(255) NULL,
    event_id      BIGINT NULL,
    dedup_key     VARCHAR(255) NULL,
    created_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_feedback_user
        FOREIGN KEY (user_id) REFERENCES users(user_id)
        ON DELETE SET NULL ON UPDATE CASCADE,
    CONSTRAINT fk_feedback_event
        FOREIGN KEY (event_id) REFERENCES events(event_id)
        ON DELETE SET NULL ON UPDATE CASCADE,
    CONSTRAINT uq_feedback_dedup UNIQUE (dedup_key),
    INDEX idx_feedback_type (feedback_type),
    INDEX idx_feedback_created (created_at)
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- 9. REWARD TRANSACTIONS TABLE (Duplicate-safe point ledger)
-- ----------------------------------------------------------------------------
CREATE TABLE reward_transactions (
    transaction_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id        BIGINT NOT NULL,
    action_type    ENUM('APPROVED_REPORT', 'CONFIRMED_DISRUPTION', 'ROAD_STATUS_UPDATE', 'HELPFUL_FEEDBACK') NOT NULL,
    points_delta   INT NOT NULL,
    reference_key  VARCHAR(180) NOT NULL,
    description    VARCHAR(300) NOT NULL,
    created_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_reward_tx_user
        FOREIGN KEY (user_id) REFERENCES users(user_id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT uq_reward_tx_ref UNIQUE (reference_key),
    INDEX idx_reward_tx_user_time (user_id, created_at)
) ENGINE=InnoDB;
