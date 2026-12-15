package com.signboard.build;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Normalising and checking facts. Pure functions so the rules are easy to test.
 */
public final class Facts {
    private Facts() {}

    /** Single-valued facts that the AI may extract but never write. Order is the order of questions. */
    public static final List<String> FIELDS = List.of("phone", "email", "address", "hours", "website");

    private static final Pattern NUMBER = Pattern.compile("\\d+(?:[.,]\\d+)?");

    /** A comparison key: two values with the same key are the same fact written differently. */
    public static String key(String field, String value) {
        if (value == null) return "";
        String v = value.strip().toLowerCase(Locale.ROOT);
        return switch (field) {
            case "phone" -> {
                String d = v.replaceAll("\\D", "");
                yield d.length() > 10 ? d.substring(d.length() - 10) : d;
            }
            case "email" -> v;
            case "website" -> v.replaceFirst("^[a-z]+://", "").replaceFirst("^www\\.", "").replaceAll("/+$", "");
            case "hours" -> v.replaceAll("[–—−]", "-").replaceAll("\\bto\\b", "-").replaceAll(":00\\b", "")
                    .replaceAll("[\\s.]", "");
            default -> String.join(" ", tokens(v));
        };
    }

    /** Address-like values match when every word of the shorter one is in the longer one. */
    public static boolean sameFact(String field, String a, String b) {
        String ka = key(field, a), kb = key(field, b);
        if (ka.equals(kb)) return true;
        if (field.equals("address")) {
            Set<String> ta = new TreeSet<>(tokens(a)), tb = new TreeSet<>(tokens(b));
            if (ta.isEmpty() || tb.isEmpty()) return false;
            return ta.size() <= tb.size() ? tb.containsAll(ta) && ta.size() >= 3 : ta.containsAll(tb) && tb.size() >= 3;
        }
        return false;
    }

    /** Words, lower case, with common address abbreviations expanded. */
    public static List<String> tokens(String s) {
        if (s == null) return List.of();
        return java.util.Arrays.stream(s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim().split("\\s+"))
                .filter(t -> !t.isEmpty())
                .map(t -> switch (t) {
                    case "st" -> "street";
                    case "rd" -> "road";
                    case "ave", "av" -> "avenue";
                    case "ln" -> "lane";
                    case "nr" -> "near";
                    case "opp" -> "opposite";
                    default -> t;
                })
                .toList();
    }

    /**
     * Golden rule check: is this value really written in the source text?
     * Phones by their digits, emails and websites literally, everything else by most of its words.
     */
    public static boolean appearsIn(String field, String value, String sourceText) {
        if (value == null || value.isBlank() || sourceText == null || sourceText.isBlank()) return false;
        String text = sourceText.toLowerCase(Locale.ROOT);
        String v = value.strip().toLowerCase(Locale.ROOT);
        switch (field) {
            case "phone": {
                String digits = v.replaceAll("\\D", "");
                if (digits.length() < 6) return false;
                String tail = digits.length() > 10 ? digits.substring(digits.length() - 10) : digits;
                return text.replaceAll("\\D", "").contains(tail);
            }
            case "email":
                return text.contains(v);
            case "website": {
                String host = key("website", v).split("/")[0];
                return !host.isEmpty() && text.contains(host);
            }
            default:
                return mostWordsIn(v, text, 0.6);
        }
    }

    public static boolean mostWordsIn(String value, String text, double share) {
        List<String> words = tokens(value).stream().filter(w -> w.length() >= 2 || w.matches("\\d")).toList();
        if (words.isEmpty()) return false;
        Set<String> have = new java.util.HashSet<>(tokens(text));
        long found = words.stream().filter(have::contains).count();
        return found >= Math.ceil(words.size() * share);
    }

    /** Every number in the price must appear in the source (so "₹120" needs a "120" there). */
    public static boolean priceAppearsIn(String price, String sourceText) {
        if (price == null || price.isBlank()) return true;
        Matcher m = NUMBER.matcher(price);
        Set<String> have = new java.util.HashSet<>();
        Matcher t = NUMBER.matcher(sourceText == null ? "" : sourceText);
        while (t.find()) have.add(t.group().replace(',', '.'));
        boolean any = false;
        while (m.find()) {
            any = true;
            if (!have.contains(m.group().replace(',', '.'))) return false;
        }
        return any;
    }
}
