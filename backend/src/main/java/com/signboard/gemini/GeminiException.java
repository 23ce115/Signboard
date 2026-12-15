package com.signboard.gemini;

/** A Gemini failure with a message that can be shown to the owner as-is. */
public class GeminiException extends RuntimeException {
    public GeminiException(String message) {
        super(message);
    }

    public GeminiException(String message, Throwable cause) {
        super(message, cause);
    }
}
