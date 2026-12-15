package com.signboard.gemini;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "gemini")
public record GeminiProperties(String apiKey, String model, String baseUrl, int timeoutSeconds, int maxRetries) {
    public GeminiProperties {
        apiKey = apiKey == null ? "" : apiKey.trim();
        if (model == null || model.isBlank()) model = "gemini-flash-latest";
        if (baseUrl == null || baseUrl.isBlank()) baseUrl = "https://generativelanguage.googleapis.com/v1beta";
        baseUrl = baseUrl.replaceAll("/+$", "");
        if (timeoutSeconds <= 0) timeoutSeconds = 90;
        if (maxRetries < 0) maxRetries = 3;
    }
}
