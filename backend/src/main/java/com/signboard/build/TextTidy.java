package com.signboard.build;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Code-side clean-up of menu text: capitalised item names, consistent units, merged categories. */
public final class TextTidy {
    private TextTidy() {}

    private static final Set<String> SMALL = Set.of("a", "an", "and", "as", "at", "by", "de", "for", "in", "of",
            "on", "or", "the", "to", "with", "w/", "per");
    private static final Pattern UNIT = Pattern.compile("(?<=\\d|\\s|/|^)(kgs?|gms?|grams?|ltrs?|ml|pcs?)\\b",
            Pattern.CASE_INSENSITIVE);

    /** "masala CHAI  250 Gm" -> "Masala CHAI 250 g". Words already in mixed or upper case are left alone. */
    public static String itemName(String s) {
        if (s == null) return "";
        String t = s.strip().replaceAll("\\s+", " ");
        if (t.isEmpty()) return t;
        String[] words = t.split(" ");
        for (int i = 0; i < words.length; i++) {
            String w = words[i];
            if (!w.equals(w.toLowerCase(Locale.ROOT))) continue; // keep "BBQ", "iPhone", "McFlurry"
            if (i > 0 && SMALL.contains(w)) continue;
            words[i] = capitalise(w);
        }
        return units(String.join(" ", words));
    }

    /** Units in names and prices: Kg/KG/kgs -> kg, Gm/gms/grams -> g, Ltr -> L, ML -> ml, Pcs -> pcs. */
    public static String units(String s) {
        if (s == null) return null;
        Matcher m = UNIT.matcher(s);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String u = m.group(1).toLowerCase(Locale.ROOT);
            String rep = u.startsWith("kg") ? "kg"
                    : u.startsWith("gm") || u.startsWith("gram") ? "g"
                    : u.startsWith("ltr") ? "L"
                    : u.equals("ml") ? "ml"
                    : "pcs";
            m.appendReplacement(sb, Matcher.quoteReplacement(rep));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    public static String price(String s) {
        if (s == null) return "";
        return units(s.strip().replaceAll("\\s+", " "));
    }

    /** "HOT DRINKS" or "hot drinks" -> "Hot Drinks". */
    public static String category(String s) {
        if (s == null || s.isBlank()) return "Menu";
        String t = s.strip().replaceAll("\\s+", " ");
        if (t.equals(t.toUpperCase(Locale.ROOT)) && t.length() > 3) t = t.toLowerCase(Locale.ROOT);
        return itemName(t);
    }

    public record Item(String name, String price, String description) {}

    public record Section(String title, List<Item> items) {}

    /**
     * Tidies names, merges categories that differ only in case or spacing, drops duplicate items
     * and empty sections, and keeps "Other"/"Misc" sections last.
     */
    public static List<Section> menu(List<Section> raw) {
        Map<String, String> titles = new LinkedHashMap<>();
        Map<String, List<Item>> items = new LinkedHashMap<>();
        for (Section s : raw) {
            String title = category(s.title());
            String key = title.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
            titles.putIfAbsent(key, title);
            List<Item> list = items.computeIfAbsent(key, k -> new ArrayList<>());
            for (Item it : s.items()) {
                String name = itemName(it.name());
                if (name.isEmpty()) continue;
                boolean dup = list.stream().anyMatch(o -> o.name().equalsIgnoreCase(name));
                if (!dup) {
                    String desc = it.description() == null ? "" : it.description().strip();
                    list.add(new Item(name, price(it.price()), desc));
                }
            }
        }
        List<Section> out = new ArrayList<>();
        List<Section> last = new ArrayList<>();
        for (var e : items.entrySet()) {
            if (e.getValue().isEmpty()) continue;
            Section sec = new Section(titles.get(e.getKey()), List.copyOf(e.getValue()));
            if (e.getKey().matches("others?|misc|miscellaneous")) last.add(sec); else out.add(sec);
        }
        out.addAll(last);
        return out;
    }

    private static String capitalise(String w) {
        int i = 0;
        while (i < w.length() && !Character.isLetter(w.charAt(i))) i++;
        if (i >= w.length()) return w;
        return w.substring(0, i) + Character.toUpperCase(w.charAt(i)) + w.substring(i + 1);
    }
}
