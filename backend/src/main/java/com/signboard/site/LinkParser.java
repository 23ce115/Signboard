package com.signboard.site;

import com.signboard.common.ApiException;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

/** Turns the owner's "one link per line" text into a clean list of http(s) URLs. */
public final class LinkParser {
    private LinkParser() {}

    public static final int MAX_LINKS = 20;

    public static List<String> parse(String text) {
        if (text == null || text.isBlank()) return List.of();
        LinkedHashSet<String> out = new LinkedHashSet<>();
        List<String> bad = new ArrayList<>();
        for (String raw : text.split("\\R")) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            String url = normalise(line);
            if (url == null) bad.add(line); else out.add(url);
        }
        if (!bad.isEmpty()) {
            throw ApiException.badRequest("These links are not valid web addresses: " + String.join(", ", bad)
                    + ". Put one link per line, for example https://example.com.");
        }
        if (out.size() > MAX_LINKS) {
            throw ApiException.badRequest("Please add at most " + MAX_LINKS + " links.");
        }
        return List.copyOf(out);
    }

    /** "instagram.com/joescafe" -> "https://instagram.com/joescafe"; returns null when not a web address. */
    static String normalise(String line) {
        if (line.contains(" ") || line.length() > 500) return null;
        String candidate = line.matches("(?i)^[a-z][a-z0-9+.-]*://.*") ? line : "https://" + line;
        try {
            URI uri = new URI(candidate);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            String host = uri.getHost();
            if (!scheme.equals("http") && !scheme.equals("https")) return null;
            if (host == null || !host.contains(".") || host.startsWith(".") || host.endsWith(".")) return null;
            return uri.toString();
        } catch (URISyntaxException e) {
            return null;
        }
    }
}
