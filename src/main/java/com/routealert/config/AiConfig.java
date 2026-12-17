package com.routealert.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

/**
 * Server-side configuration for the RouteAlert AI assistant.
 * API credentials stay strictly on the server and are never sent to browser scripts.
 */
@Configuration
public class AiConfig {

    @Value("${routealert.ai.provider:gemini}")
    private String provider;

    @Value("${routealert.ai.api-key:}")
    private String apiKey;

    @Value("${routealert.ai.model:gemini-2.0-flash}")
    private String model;

    @Value("${routealert.ai.api-url:}")
    private String apiUrl;

    public String getProvider() {
        return provider;
    }

    public String getApiKey() {
        return apiKey;
    }

    public String getModel() {
        return model;
    }

    public String getApiUrl() {
        return apiUrl;
    }

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }
}
