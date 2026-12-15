package com.signboard.gemini;

import java.util.List;

/** The text Gemini returned, plus the web pages it used when Google Search grounding was on. */
public record GeminiResponse(String text, List<WebSource> webSources) {
    public record WebSource(String title, String uri) {}
}
