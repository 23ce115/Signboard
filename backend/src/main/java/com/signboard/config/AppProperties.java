package com.signboard.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * App settings bound from application.properties (which reads environment variables).
 *
 * @param uploadDir    where uploaded files are stored; outside the web root
 * @param corsOrigins  browser origins allowed to call the API in development
 * @param maxFileBytes per-file upload limit (10 MB by spec)
 */
@ConfigurationProperties(prefix = "signboard")
public record AppProperties(String uploadDir, List<String> corsOrigins, long maxFileBytes) {
    public AppProperties {
        if (uploadDir == null || uploadDir.isBlank()) uploadDir = "uploads";
        if (corsOrigins == null) corsOrigins = List.of("http://localhost:5173");
        if (maxFileBytes <= 0) maxFileBytes = 10L * 1024 * 1024;
    }
}
