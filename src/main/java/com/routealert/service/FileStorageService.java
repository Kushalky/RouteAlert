package com.routealert.service;

import com.routealert.config.AppConfig;
import com.routealert.exceptions.InvalidEventException;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import java.util.UUID;

/**
 * Handles secure File I/O for optional event image uploads with type and size validation.
 */
@Service
public class FileStorageService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".png", ".jpg", ".jpeg", ".webp");

    private final AppConfig appConfig;

    public FileStorageService(AppConfig appConfig) {
        this.appConfig = appConfig;
    }

    public String storeEventImage(String originalFileName, InputStream inputStream, long sizeBytes) {
        if (inputStream == null || originalFileName == null || originalFileName.isBlank()) {
            throw new InvalidEventException("Invalid image upload.");
        }
        if (sizeBytes > appConfig.getMaxUploadBytes()) {
            throw new InvalidEventException("Uploaded image exceeds the maximum allowed size of 5 MB.");
        }

        String lowerName = originalFileName.trim().toLowerCase();
        String extension = extractExtension(lowerName);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new InvalidEventException("Only PNG, JPG, JPEG, and WEBP image files are supported.");
        }

        try {
            Path uploadDir = Paths.get(appConfig.getUploadDir()).toAbsolutePath().normalize();
            Files.createDirectories(uploadDir);

            String storedFileName = UUID.randomUUID() + extension;
            Path targetPath = uploadDir.resolve(storedFileName).normalize();
            if (!targetPath.startsWith(uploadDir)) {
                throw new InvalidEventException("Invalid file path.");
            }

            long copied = Files.copy(inputStream, targetPath, StandardCopyOption.REPLACE_EXISTING);
            if (copied > appConfig.getMaxUploadBytes()) {
                Files.deleteIfExists(targetPath);
                throw new InvalidEventException("Uploaded image exceeds the maximum allowed size of 5 MB.");
            }

            return "/uploads/events/" + storedFileName;
        } catch (IOException ex) {
            throw new InvalidEventException("Failed to save uploaded image file.", ex);
        }
    }

    public void deleteQuietly(String publicPath) {
        if (publicPath == null || !publicPath.startsWith("/uploads/events/")) {
            return;
        }
        try {
            String fileName = publicPath.substring("/uploads/events/".length());
            Path uploadDir = Paths.get(appConfig.getUploadDir()).toAbsolutePath().normalize();
            Path file = uploadDir.resolve(fileName).normalize();
            if (file.startsWith(uploadDir)) {
                Files.deleteIfExists(file);
            }
        } catch (IOException ignored) {
            // Cleanup best-effort only
        }
    }

    private String extractExtension(String filename) {
        int idx = filename.lastIndexOf('.');
        return idx >= 0 ? filename.substring(idx) : "";
    }
}
