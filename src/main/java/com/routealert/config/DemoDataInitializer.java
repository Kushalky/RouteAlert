package com.routealert.config;

import com.routealert.dao.DatabaseConnection;
import com.routealert.dao.EventDAO;
import com.routealert.dao.UserDAO;
import com.routealert.model.User;
import com.routealert.security.PasswordUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

/**
 * Runs on application startup to:
 * 1. Safely ensure new columns/tables (`users.reward_points`, `feedback`, `reward_transactions`) exist without altering existing data.
 * 2. Initialize BCrypt password hashes for seeded demo records created by routealert.sql.
 * 3. Perform an immediate expiration sweep for any past-due events.
 */
@Component
public class DemoDataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataInitializer.class);

    private final DatabaseConnection db;
    private final UserDAO userDAO;
    private final EventDAO eventDAO;
    private final PasswordUtil passwordUtil;

    public DemoDataInitializer(DatabaseConnection db,
                               UserDAO userDAO,
                               EventDAO eventDAO,
                               PasswordUtil passwordUtil) {
        this.db = db;
        this.userDAO = userDAO;
        this.eventDAO = eventDAO;
        this.passwordUtil = passwordUtil;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            ensureIncrementalSchema();

            List<User> users = userDAO.findAll();
            for (User user : users) {
                if ("__BOOTSTRAP_ADMIN__".equals(user.getPasswordHash())) {
                    userDAO.updatePasswordHash(user.getUserId(), passwordUtil.hash("Admin@123"));
                    log.info("Initialized BCrypt hash for seeded admin account: {}", user.getEmail());
                } else if ("__BOOTSTRAP_USER__".equals(user.getPasswordHash())) {
                    userDAO.updatePasswordHash(user.getUserId(), passwordUtil.hash("User@123"));
                    log.info("Initialized BCrypt hash for seeded contributor account: {}", user.getEmail());
                }
            }
            int expired = eventDAO.markExpiredEvents();
            if (expired > 0) {
                log.info("Startup expiration sweep transitioned {} expired event(s).", expired);
            }
        } catch (Exception ex) {
            log.warn("Startup DB check skipped or failed (ensure MySQL routealert_db is initialized): {}", ex.getMessage());
        }
    }

    private void ensureIncrementalSchema() throws SQLException {
        try (Connection conn = db.getConnection()) {
            if (!columnExists(conn, "users", "reward_points")) {
                try (Statement st = conn.createStatement()) {
                    st.execute("ALTER TABLE users ADD COLUMN reward_points INT NOT NULL DEFAULT 0 AFTER role");
                    st.execute("CREATE INDEX idx_users_reward_points ON users (reward_points)");
                    log.info("Added users.reward_points column for RouteAlert Rewards.");
                }
            }

            try (Statement st = conn.createStatement()) {
                st.execute("""
                        CREATE TABLE IF NOT EXISTS feedback (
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
                        ) ENGINE=InnoDB
                        """);

                st.execute("""
                        CREATE TABLE IF NOT EXISTS reward_transactions (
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
                        ) ENGINE=InnoDB
                        """);
            }
        }
    }

    private boolean columnExists(Connection conn, String tableName, String columnName) throws SQLException {
        String sql = """
                SELECT 1
                FROM INFORMATION_SCHEMA.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE()
                  AND TABLE_NAME = ?
                  AND COLUMN_NAME = ?
                LIMIT 1
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tableName);
            ps.setString(2, columnName);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }
}
