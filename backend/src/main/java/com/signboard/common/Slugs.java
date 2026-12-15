package com.signboard.common;

import java.text.Normalizer;
import java.util.Locale;

public final class Slugs {
    private Slugs() {}

    /** "Café Rosé", "São Paulo" -> "cafe-rose-sao-paulo". Never empty. */
    public static String slugify(String... parts) {
        String joined = String.join(" ", parts);
        String ascii = Normalizer.normalize(joined, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        String slug = ascii.toLowerCase(Locale.ROOT)
                .replace("&", " and ")
                .replaceAll("['’]", "")
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-+|-+$)", "");
        if (slug.length() > 120) slug = slug.substring(0, 120).replaceAll("-+$", "");
        return slug.isEmpty() ? "site" : slug;
    }
}
