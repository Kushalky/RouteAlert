package com.routealert.config;

import com.routealert.dao.EventDAO;
import com.routealert.dao.UserDAO;
import com.routealert.model.User;
import com.routealert.security.PasswordUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Runs on application startup to:
 * 1. Initialize BCrypt password hashes for seeded demo records created by routealert.sql.
 * 2. Perform an immediate expiration sweep for any past-due events.
 */
@Component
public class DemoDataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataInitializer.class);

    private final UserDAO userDAO;
    private final EventDAO eventDAO;
    private final PasswordUtil passwordUtil;

    public DemoDataInitializer(UserDAO userDAO, EventDAO eventDAO, PasswordUtil passwordUtil) {
        this.userDAO = userDAO;
        this.eventDAO = eventDAO;
        this.passwordUtil = passwordUtil;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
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
}
