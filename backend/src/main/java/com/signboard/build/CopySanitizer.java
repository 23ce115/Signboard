package com.signboard.build;

import java.util.Collection;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The AI writes wording only. This removes anything that looks like a contact detail or a price
 * from AI text, and puts the owner's exact business name back where the AI used another spelling.
 */
public final class CopySanitizer {
    private CopySanitizer() {}

    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+");
    private static final Pattern URL = Pattern.compile("(https?://\\S+|www\\.\\S+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern PHONE = Pattern.compile("\\+?\\d[\\d\\s().-]{6,}\\d");
    private static final Pattern PRICE = Pattern.compile(
            "([₹$£€]\\s?\\d[\\d,]*(\\.\\d+)?|\\b(rs\\.?|inr|usd|gbp|eur)\\s?\\d[\\d,]*(\\.\\d+)?|\\d[\\d,]*(\\.\\d+)?\\s?(rs|rupees|dollars|pounds|euros)\\b)",
            Pattern.CASE_INSENSITIVE);

    public static String clean(String text, int maxLength, String exactName, Collection<String> otherNames) {
        if (text == null) return "";
        // A sentence that mentions a contact detail or price is dropped whole, so no "Call us on ." is left behind.
        // If every sentence would go, only the details themselves are removed.
        StringBuilder kept = new StringBuilder();
        for (String paragraph : text.split("\\n", -1)) {
            StringBuilder p = new StringBuilder();
            for (String sentence : paragraph.split("(?<=[.!?])\\s+")) {
                if (!hasDetail(sentence)) p.append(p.isEmpty() ? "" : " ").append(sentence);
            }
            kept.append(kept.isEmpty() ? "" : "\n").append(p);
        }
        String t = kept.toString().isBlank() ? text : kept.toString();
        t = EMAIL.matcher(t).replaceAll("");
        t = URL.matcher(t).replaceAll("");
        t = PRICE.matcher(t).replaceAll("");
        t = PHONE.matcher(t).replaceAll("");
        if (exactName != null && otherNames != null) {
            for (String other : otherNames) {
                if (other == null || other.isBlank()) continue;
                String o = other.strip();
                if (o.equalsIgnoreCase(exactName) || exactName.toLowerCase(Locale.ROOT).contains(o.toLowerCase(Locale.ROOT))) continue;
                t = Pattern.compile(Pattern.quote(o), Pattern.CASE_INSENSITIVE).matcher(t).replaceAll(
                        java.util.regex.Matcher.quoteReplacement(exactName));
            }
        }
        t = t.replaceAll("\\(\\s*\\)", "").replaceAll("[ \\t]+([,.!?;:])", "$1").replaceAll("[ \\t]{2,}", " ")
                .replaceAll("(?m)^[ \\t]+|[ \\t]+$", "").replaceAll("\\n{3,}", "\n\n").strip();
        if (t.length() > maxLength) {
            int cut = t.lastIndexOf(' ', maxLength);
            t = t.substring(0, cut > maxLength / 2 ? cut : maxLength).replaceAll("[,;:\\s]+$", "") + "…";
        }
        return t;
    }

    private static boolean hasDetail(String s) {
        return EMAIL.matcher(s).find() || URL.matcher(s).find() || PRICE.matcher(s).find() || PHONE.matcher(s).find();
    }

    /** Names are compared without case, spaces and punctuation. */
    public static boolean sameName(String a, String b) {
        return norm(a).equals(norm(b));
    }

    private static String norm(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }
}
