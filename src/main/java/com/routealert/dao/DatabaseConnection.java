package com.routealert.dao;

import com.routealert.config.DatabaseConfig;
import com.routealert.exceptions.DatabaseOperationException;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Central JDBC connection provider backed by {@link DatabaseConfig}.
 * Ensures MySQL JDBC driver registration and clean transaction helpers.
 */
@Component
public class DatabaseConnection {

    private final DatabaseConfig databaseConfig;

    public DatabaseConnection(DatabaseConfig databaseConfig) {
        this.databaseConfig = databaseConfig;
        try {
            Class.forName(databaseConfig.getDriverClassName());
        } catch (ClassNotFoundException ex) {
            throw new DatabaseOperationException("MySQL JDBC Driver could not be loaded.", ex);
        }
    }

    /**
     * Opens a new JDBC {@link Connection} to the configured MySQL database.
     */
    public Connection getConnection() {
        try {
            return DriverManager.getConnection(
                    databaseConfig.getUrl(),
                    databaseConfig.getUsername(),
                    databaseConfig.getPassword()
            );
        } catch (SQLException ex) {
            throw new DatabaseOperationException(
                    "Unable to connect to the database. Please verify database availability.", ex);
        }
    }

    /**
     * Safely rolls back an active JDBC transaction without masking the primary exception.
     */
    public void rollbackQuietly(Connection conn) {
        if (conn != null) {
            try {
                if (!conn.getAutoCommit()) {
                    conn.rollback();
                }
            } catch (SQLException ignored) {
                // Intentionally suppressed so original exception propagates cleanly
            }
        }
    }

    /**
     * Restores auto-commit and closes a manually managed transactional connection.
     */
    public void closeQuietly(Connection conn) {
        if (conn != null) {
            try {
                conn.setAutoCommit(true);
            } catch (SQLException ignored) {
                // Ignore during cleanup
            }
            try {
                conn.close();
            } catch (SQLException ignored) {
                // Ignore during cleanup
            }
        }
    }
}
