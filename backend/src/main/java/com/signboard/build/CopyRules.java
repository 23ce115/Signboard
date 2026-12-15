package com.signboard.build;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * The writing rules from the design skills (Hallmark, taste, unslop, impeccable, frontend-design), applied in
 * code after Gemini writes. tidy() fixes punctuation tells; violations() finds phrases that make a page read
 * as AI-written, so CopyWriter can ask once more.
 */
public final class CopyRules {
    private CopyRules() {}

    /** Phrases that mark generated marketing copy. Matched as whole words, ignoring case. */
    static final List<String> BANNED = List.of(
            "welcome to", "look no further", "hidden gem", "nestled", "elevate", "elevated", "unleash", "unlock",
            "seamless", "seamlessly", "curated", "vibrant", "bustling", "culinary journey", "culinary delights",
            "gastronomic", "tantalizing", "tantalising", "mouth-watering", "mouthwatering", "delectable",
            "one-stop", "one stop shop", "world-class", "state-of-the-art", "cutting-edge", "unparalleled",
            "second to none", "best in town", "finest", "a testament", "embark", "journey", "symphony",
            "tapestry", "treasure trove", "passion for", "passionate about", "we pride ourselves",
            "experience the", "discover the", "indulge", "haven", "oasis", "elevating", "exquisite",
            "immerse", "realm", "in the heart of", "game-changer", "next level", "next-level");

    private static final List<Pattern> PATTERNS = BANNED.stream()
            .map(b -> Pattern.compile("(?<![\\p{L}])" + Pattern.quote(b) + "(?![\\p{L}])", Pattern.CASE_INSENSITIVE))
            .toList();

    /** Plain punctuation: no em or en dashes as pauses, no exclamation marks, no shouting. */
    public static String tidy(String text, String exactName) {
        if (text == null) return "";
        String t = text
                .replaceAll("\\s*[—–]\\s*", ", ")
                .replaceAll("\\s+-\\s+", ", ")
                .replaceAll("!+", ".")
                .replaceAll("\\.{2,}", ".")
                .replaceAll(",\\s*([.,])", "$1")
                .replaceAll("[ \\t]{2,}", " ");
        // Shouted words (all capitals, 4+ letters) back to normal case, unless the owner's name is written that way.
        StringBuilder sb = new StringBuilder();
        var m = Pattern.compile("\\b\\p{Lu}{4,}\\b").matcher(t);
        while (m.find()) {
            String w = m.group();
            boolean ownName = exactName != null && exactName.contains(w);
            String before = t.substring(0, m.start()).stripTrailing();
            boolean startsSentence = before.isEmpty() || before.endsWith(".") || before.endsWith("?");
            String lower = w.toLowerCase(Locale.ROOT);
            m.appendReplacement(sb, ownName ? w : startsSentence ? w.charAt(0) + lower.substring(1) : lower);
        }
        m.appendTail(sb);
        return sb.toString().strip();
    }

    /** The banned phrases found in the given fields, as "field: phrase". Also flags over-long headlines. */
    public static List<String> violations(Map<String, String> copy, String exactName) {
        List<String> out = new ArrayList<>();
        for (var e : copy.entrySet()) {
            String v = e.getValue() == null ? "" : e.getValue();
            // The owner's own business name may contain any word ("Hidden Gem Cafe"); ignore it.
            String check = exactName == null || exactName.isBlank() ? v
                    : v.replaceAll("(?i)" + Pattern.quote(exactName), " ");
            for (int i = 0; i < PATTERNS.size(); i++) {
                if (PATTERNS.get(i).matcher(check).find()) out.add(e.getKey() + ": \"" + BANNED.get(i) + "\"");
            }
        }
        String headline = copy.get("heroHeadline");
        if (headline != null && words(headline) > 8) out.add("heroHeadline: longer than 7 words");
        String sub = copy.get("heroSubheadline");
        if (sub != null && words(sub) > 18) out.add("heroSubheadline: longer than 14 words");
        return out;
    }

    static int words(String s) {
        String t = s.strip();
        return t.isEmpty() ? 0 : t.split("\\s+").length;
    }
}
