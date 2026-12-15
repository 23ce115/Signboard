package com.signboard.gemini;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.net.ProxySelector;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Calls the Gemini REST API (generateContent). The key travels only in the x-goog-api-key header,
 * and only from this server, never from the browser.
 */
@Component
public class GeminiClient {

    private static final Logger log = LoggerFactory.getLogger(GeminiClient.class);
    private static final Pattern RETRY_DELAY = Pattern.compile("\"retryDelay\"\\s*:\\s*\"(\\d+)(?:\\.\\d+)?s\"");

    private final GeminiProperties props;
    private final RestClient http;
    private final ObjectMapper mapper;

    public GeminiClient(GeminiProperties props, ObjectMapper mapper) {
        this.props = props;
        this.mapper = mapper;
        HttpClient jdk = HttpClient.newBuilder()
                // HTTP/1.1: large request bodies (menu photos, PDFs) can stall on the JDK's HTTP/2 flow control.
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(15))
                .proxy(ProxySelector.getDefault())
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(jdk);
        factory.setReadTimeout(Duration.ofSeconds(props.timeoutSeconds()));
        this.http = RestClient.builder().requestFactory(factory).baseUrl(props.baseUrl()).build();
    }

    public String model() {
        return props.model();
    }

    /** Throws a clear message when the key is missing or still a placeholder. Gemini itself judges real keys. */
    public void checkConfigured() {
        String key = props.apiKey();
        if (key.isEmpty()) {
            throw new GeminiException("GEMINI_API_KEY is not set. Add it to your .env file and restart the backend.");
        }
        // Key formats change ("AIza…", "AQ.…"), so only obvious placeholders are rejected here.
        String lower = key.toLowerCase(java.util.Locale.ROOT);
        if (key.length() < 20 || key.contains(" ") || lower.contains("your") || lower.contains("xxx")
                || lower.contains("changeme") || lower.contains("placeholder") || lower.startsWith("<")) {
            throw new GeminiException("GEMINI_API_KEY looks like a placeholder, not a real key. "
                    + "Paste the key from https://aistudio.google.com/apikey into your .env file and restart the backend.");
        }
    }

    private final Object gapLock = new Object();
    private long lastCall;

    /** Free keys allow only a few requests a minute; calls are spaced at least minGapMillis apart. */
    private void waitForGap() {
        if (props.minGapMillis() <= 0) return;
        synchronized (gapLock) {
            long wait = lastCall + props.minGapMillis() - System.currentTimeMillis();
            if (wait > 0) sleep(wait);
            lastCall = System.currentTimeMillis();
        }
    }

    public GeminiResponse generate(GeminiRequest request) {
        checkConfigured();
        String model = request.light ? props.modelLight() : props.model();
        byte[] body;
        try {
            body = mapper.writeValueAsBytes(request.body());
        } catch (Exception e) {
            throw new GeminiException("Could not prepare the Gemini request.", e);
        }
        int attempts = props.maxRetries() + 1;
        for (int attempt = 1; ; attempt++) {
            try {
                waitForGap();
                String raw = http.post()
                        .uri("/models/{model}:generateContent", model)
                        .header("x-goog-api-key", props.apiKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .contentLength(body.length)
                        .body(body)
                        .retrieve()
                        .body(String.class);
                return parse(raw);
            } catch (RestClientResponseException e) {
                HttpStatusCode status = e.getStatusCode();
                String err = e.getResponseBodyAsString();
                if (status.value() == 404 && !model.equals(props.model())) {
                    log.warn("Light model {} not found; using {} instead", model, props.model());
                    model = props.model();
                    continue;
                }
                boolean daily = status.value() == 429 && isDailyQuota(err);
                boolean retryable = !daily && (status.value() == 429 || status.value() == 500 || status.value() == 503);
                if (retryable && attempt < attempts) {
                    long wait = retryDelayMillis(err, e.getResponseHeaders() == null ? null
                            : e.getResponseHeaders().getFirst("Retry-After"), attempt);
                    log.warn("Gemini returned {} (attempt {}/{}), retrying in {} ms", status.value(), attempt, attempts, wait);
                    sleep(wait);
                    continue;
                }
                throw friendly(status.value(), err, model, daily);
            } catch (ResourceAccessException e) {
                if (attempt < attempts && !(e.getCause() instanceof java.net.http.HttpTimeoutException)) {
                    sleep(1500L * attempt);
                    continue;
                }
                if (e.getCause() instanceof java.net.http.HttpTimeoutException) {
                    throw new GeminiException("Gemini took longer than " + props.timeoutSeconds()
                            + " seconds to answer. Please try again.", e);
                }
                throw new GeminiException("Could not reach Gemini. Check the server's internet connection and try again.", e);
            }
        }
    }

    /** Like generate(), but parses the answer as JSON. Retries once if Gemini returns broken JSON. */
    public JsonNode generateJson(GeminiRequest request) {
        GeminiException last = null;
        for (int i = 0; i < 2; i++) {
            String text = generate(request).text();
            try {
                return mapper.readTree(stripFences(text));
            } catch (Exception e) {
                log.warn("Gemini returned invalid JSON: {}", text.length() > 300 ? text.substring(0, 300) : text);
                last = new GeminiException("Gemini returned an answer we could not read. Please try again.", e);
            }
        }
        throw last;
    }

    static String stripFences(String s) {
        String t = s.strip();
        if (t.startsWith("```")) {
            t = t.replaceFirst("^```[a-zA-Z]*\\s*", "").replaceFirst("\\s*```$", "");
        }
        return t;
    }

    private GeminiResponse parse(String raw) {
        JsonNode root;
        try {
            root = mapper.readTree(raw);
        } catch (Exception e) {
            throw new GeminiException("Gemini sent a response we could not read.", e);
        }
        String blocked = root.path("promptFeedback").path("blockReason").asText("");
        if (!blocked.isEmpty()) {
            throw new GeminiException("Gemini refused this request (" + blocked + "). Try changing your notes or files.");
        }
        JsonNode cand = root.path("candidates").path(0);
        if (cand.isMissingNode()) throw new GeminiException("Gemini returned no answer. Please try again.");
        String finish = cand.path("finishReason").asText("");
        StringBuilder text = new StringBuilder();
        for (JsonNode part : cand.path("content").path("parts")) {
            if (part.path("thought").asBoolean(false)) continue;
            text.append(part.path("text").asText(""));
        }
        if (text.isEmpty()) {
            if ("SAFETY".equals(finish) || "RECITATION".equals(finish) || "PROHIBITED_CONTENT".equals(finish)) {
                throw new GeminiException("Gemini stopped for safety reasons (" + finish + ").");
            }
            if ("MAX_TOKENS".equals(finish)) throw new GeminiException("Gemini's answer was too long. Please try again.");
            throw new GeminiException("Gemini returned an empty answer. Please try again.");
        }
        List<GeminiResponse.WebSource> sources = new ArrayList<>();
        Map<String, Boolean> seen = new LinkedHashMap<>();
        for (JsonNode chunk : cand.path("groundingMetadata").path("groundingChunks")) {
            JsonNode web = chunk.path("web");
            String uri = web.path("uri").asText("");
            if (uri.isEmpty() || seen.put(uri, true) != null) continue;
            sources.add(new GeminiResponse.WebSource(web.path("title").asText(uri), uri));
        }
        return new GeminiResponse(text.toString(), sources);
    }

    /**
     * How long to wait before retrying: Gemini's own retryDelay, else the Retry-After header, else exponential
     * backoff. Capped at a minute so a build never hangs for long.
     */
    static long retryDelayMillis(String errorBody, String retryAfter, int attempt) {
        Matcher m = RETRY_DELAY.matcher(errorBody == null ? "" : errorBody);
        if (m.find()) return Math.min(Long.parseLong(m.group(1)) * 1000 + 500, 60_000);
        if (retryAfter != null && retryAfter.strip().matches("\\d+")) {
            return Math.min(Long.parseLong(retryAfter.strip()) * 1000 + 500, 60_000);
        }
        return Math.min(4000L * (1L << (attempt - 1)), 32_000);
    }

    /** A per-day quota will not come back by waiting a minute, so it is not retried. */
    static boolean isDailyQuota(String errorBody) {
        String b = errorBody == null ? "" : errorBody;
        return b.contains("PerDay") || b.toLowerCase(java.util.Locale.ROOT).contains("per day");
    }

    private GeminiException friendly(int status, String body, String model, boolean daily) {
        String msg = "";
        try {
            msg = mapper.readTree(body).path("error").path("message").asText("");
        } catch (Exception ignored) {
            // not JSON
        }
        log.warn("Gemini error {} from {}: {}", status, model, msg);
        return switch (status) {
            case 429 -> new GeminiException(daily
                    ? "The free daily Gemini quota for " + model + " is used up (HTTP 429). It resets at midnight "
                    + "Pacific time (1:30 pm in India). Press Build again after that, or use a key with billing turned on."
                    : "Gemini's free rate limit was reached for " + model + " (HTTP 429), even after waiting. "
                    + "Wait a minute and press Build again.", null, true);
            case 400 -> msg.toLowerCase(java.util.Locale.ROOT).contains("api key")
                    ? new GeminiException("Gemini rejected the API key (" + msg + "). Check GEMINI_API_KEY in your .env file.")
                    : new GeminiException("Gemini could not process the request: " + msg);
            case 401, 403 -> new GeminiException("Gemini rejected the API key (HTTP " + status
                    + (msg.isBlank() ? "" : ": " + msg) + "). Check that GEMINI_API_KEY is correct and that the "
                    + "Generative Language API is enabled for it.");
            case 404 -> new GeminiException("Gemini model \"" + model + "\" was not found. Set GEMINI_MODEL (or GEMINI_MODEL_LIGHT) in .env "
                    + "to a current model (gemini-flash-latest always works) and restart the backend.");
            default -> new GeminiException("Gemini had a problem (HTTP " + status + "). Please try again in a moment.");
        };
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GeminiException("The build was interrupted.");
        }
    }
}
