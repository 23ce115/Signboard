package com.signboard.gemini;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * model: the main model (menu photos and web research).
 * modelLight: a lighter model for extraction, wording and design. On free keys each model has its own quota,
 * so splitting the steps across two models makes a build far less likely to hit HTTP 429. Blank = use model.
 * minGapMillis: the least time between two calls, to stay under free-tier requests-per-minute limits.
 */
@ConfigurationProperties(prefix = "gemini")
public record GeminiProperties(String apiKey, String model, String modelLight, String baseUrl, int timeoutSeconds,
                               int maxRetries, long minGapMillis) {
    public GeminiProperties {
        apiKey = apiKey == null ? "" : apiKey.trim();
        if (model == null || model.isBlank()) model = "gemini-flash-latest";
        model = model.trim();
        modelLight = modelLight == null || modelLight.isBlank() ? model : modelLight.trim();
        if (baseUrl == null || baseUrl.isBlank()) baseUrl = "https://generativelanguage.googleapis.com/v1beta";
        baseUrl = baseUrl.replaceAll("/+$", "");
        if (timeoutSeconds <= 0) timeoutSeconds = 240;
        if (maxRetries < 0) maxRetries = 3;
        if (minGapMillis < 0) minGapMillis = 0;
    }
}
