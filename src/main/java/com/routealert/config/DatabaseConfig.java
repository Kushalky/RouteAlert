package com.routealert.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

/**
 * Holds JDBC database connection settings loaded from application.properties.
 */
@Configuration
public class DatabaseConfig {

    @Value("${routealert.db.url}")
    private String url;

    @Value("${routealert.db.username}")
    private String username;

    @Value("${routealert.db.password}")
    private String password;

    @Value("${routealert.db.driver:com.mysql.cj.jdbc.Driver}")
    private String driverClassName;

    public String getUrl() {
        return url;
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return password;
    }

    public String getDriverClassName() {
        return driverClassName;
    }
}
