package com.signboard.gemini;

/** A Gemini failure with a message that can be shown to the owner as-is. */
public class GeminiException extends RuntimeException {
    private final boolean quota;

    public GeminiException(String message) {
        this(message, null, false);
    }

    public GeminiException(String message, Throwable cause) {
        this(message, cause, false);
    }

    public GeminiException(String message, Throwable cause, boolean quota) {
        super(message, cause);
        this.quota = quota;
    }

    /** True for HTTP 429: the key's rate limit or free quota, not a broken request. */
    public boolean isQuota() {
        return quota;
    }
}
