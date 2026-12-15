package com.signboard.gemini;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GeminiRetryTest {

    @Test
    void usesGeminisOwnRetryDelay() {
        String body = "{\"error\":{\"details\":[{\"@type\":\"type.googleapis.com/google.rpc.RetryInfo\",\"retryDelay\":\"17s\"}]}}";
        assertEquals(17_500, GeminiClient.retryDelayMillis(body, null, 1));
    }

    @Test
    void thenTheRetryAfterHeaderThenBackoff() {
        assertEquals(9_500, GeminiClient.retryDelayMillis("{}", "9", 1));
        assertEquals(4_000, GeminiClient.retryDelayMillis("{}", null, 1));
        assertEquals(8_000, GeminiClient.retryDelayMillis("{}", null, 2));
        assertEquals(32_000, GeminiClient.retryDelayMillis("{}", null, 9), "capped");
        assertEquals(60_000, GeminiClient.retryDelayMillis("\"retryDelay\": \"600s\"", null, 1), "never more than a minute");
    }

    @Test
    void dailyQuotaIsNotRetried() {
        assertTrue(GeminiClient.isDailyQuota("{\"quotaId\":\"GenerateRequestsPerDayPerProjectPerModel-FreeTier\"}"));
        assertFalse(GeminiClient.isDailyQuota("{\"quotaId\":\"GenerateRequestsPerMinutePerProjectPerModel-FreeTier\"}"));
    }
}
