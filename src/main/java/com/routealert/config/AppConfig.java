package com.routealert.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Application-level Spring configuration, including static serving of uploaded event images
 * and threshold constants for duplicate detection and file uploads.
 */
@Configuration
public class AppConfig implements WebMvcConfigurer {

    @Value("${routealert.upload.dir:uploads/events}")
    private String uploadDir;

    @Value("${routealert.upload.max-bytes:5242880}")
    private long maxUploadBytes;

    @Value("${routealert.duplicate.radius-km:0.75}")
    private double duplicateRadiusKm;

    @Value("${routealert.duplicate.window-hours:6}")
    private int duplicateWindowHours;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path uploadPath = Paths.get(uploadDir).toAbsolutePath().normalize();
        String resourceLocation = uploadPath.toUri().toString();
        registry.addResourceHandler("/uploads/events/**")
                .addResourceLocations(resourceLocation);
    }

    public String getUploadDir() {
        return uploadDir;
    }

    public long getMaxUploadBytes() {
        return maxUploadBytes;
    }

    public double getDuplicateRadiusKm() {
        return duplicateRadiusKm;
    }

    public int getDuplicateWindowHours() {
        return duplicateWindowHours;
    }
}
