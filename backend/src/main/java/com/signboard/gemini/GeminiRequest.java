package com.signboard.gemini;

import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One generateContent call. Build with the fluent methods, e.g.
 * GeminiRequest.of("Summarise this").system("You are…").json(schema)
 */
public class GeminiRequest {
    final List<Map<String, Object>> parts = new ArrayList<>();
    String system;
    boolean googleSearch;
    Map<String, Object> jsonSchema;
    double temperature = 0.2;
    boolean light;

    public static GeminiRequest of(String prompt) {
        return new GeminiRequest().text(prompt);
    }

    public GeminiRequest text(String text) {
        parts.add(Map.of("text", text));
        return this;
    }

    /** Image or PDF bytes sent inline (files are at most 10 MB, under Gemini's inline limit). */
    public GeminiRequest inline(String mimeType, byte[] data) {
        parts.add(Map.of("inline_data", Map.of("mime_type", mimeType, "data", Base64.getEncoder().encodeToString(data))));
        return this;
    }

    public GeminiRequest system(String system) {
        this.system = system;
        return this;
    }

    /** Ground the answer with Google Search. Cannot be combined with json(). */
    public GeminiRequest googleSearch() {
        this.googleSearch = true;
        return this;
    }

    /** Ask for JSON matching this OpenAPI-style schema. */
    public GeminiRequest json(Map<String, Object> schema) {
        this.jsonSchema = schema;
        return this;
    }

    /** Use the lighter model (GEMINI_MODEL_LIGHT) for this call. */
    public GeminiRequest light() {
        this.light = true;
        return this;
    }

    public GeminiRequest temperature(double t) {
        this.temperature = t;
        return this;
    }

    Map<String, Object> body() {
        Map<String, Object> body = new LinkedHashMap<>();
        if (system != null) body.put("systemInstruction", Map.of("parts", List.of(Map.of("text", system))));
        body.put("contents", List.of(Map.of("role", "user", "parts", parts)));
        if (googleSearch) body.put("tools", List.of(Map.of("google_search", Map.of())));
        Map<String, Object> config = new LinkedHashMap<>();
        config.put("temperature", temperature);
        if (jsonSchema != null) {
            config.put("responseMimeType", "application/json");
            config.put("responseSchema", jsonSchema);
        }
        body.put("generationConfig", config);
        return body;
    }
}
