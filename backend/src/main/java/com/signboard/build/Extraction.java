package com.signboard.build;

import com.fasterxml.jackson.databind.JsonNode;
import com.signboard.reader.LinkReader;
import com.signboard.site.Site;

import java.util.*;

/**
 * Turns Gemini's extraction JSON into checked data. A value is kept only if it is actually written
 * in a source document; everything else is dropped. Stored in content.extraction as plain maps.
 */
final class Extraction {
    private Extraction() {}

    static Map<String, Object> verify(JsonNode json, Corpus corpus, String typedName, List<String> ownerLinks,
                                      List<String> warnings) {
        int dropped = 0;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("businessType", text(json, "businessType", 60));
        out.put("description", text(json, "description", 800));

        // Facts: keep a value only when a source really states it.
        Map<String, Object> fields = new LinkedHashMap<>();
        for (String field : Facts.FIELDS) {
            List<Map<String, Object>> list = new ArrayList<>();
            for (JsonNode c : json.path(field)) {
                String value = c.path("value").asText("").strip();
                if (value.isEmpty()) continue;
                List<String> labels = verifiedLabels(field, value, ids(c), c.path("via").asText(""), corpus);
                if (labels.isEmpty()) { dropped++; continue; }
                list.add(Map.of("value", value, "sources", labels));
            }
            if (field.equals("website")) {
                for (String url : ownerLinks) {
                    if (LinkReader.siteName(url) == null) list.add(Map.of("value", url, "sources", List.of("Your links")));
                }
            }
            if (!list.isEmpty()) fields.put(field, list);
        }
        out.put("fields", fields);

        // Menu: item names must appear in a source; a price is kept only if its numbers appear there too.
        List<Map<String, Object>> menu = new ArrayList<>();
        for (JsonNode cat : json.path("menu")) {
            List<Map<String, Object>> items = new ArrayList<>();
            for (JsonNode it : cat.path("items")) {
                String name = it.path("name").asText("").strip();
                if (name.isEmpty()) continue;
                Corpus.Doc doc = docStating(name, ids(it), corpus);
                if (doc == null) { dropped++; continue; }
                String price = it.path("price").asText("").strip();
                if (!price.isEmpty() && !Facts.priceAppearsIn(price, doc.text())) { price = ""; dropped++; }
                String desc = it.path("description").asText("").strip();
                if (!desc.isEmpty() && !Facts.mostWordsIn(desc, doc.text(), 0.6)) desc = "";
                items.add(Map.of("name", name, "price", price, "description", desc));
            }
            if (!items.isEmpty()) menu.add(Map.of("title", cat.path("category").asText("Menu"), "items", items));
        }
        out.put("menu", menu);

        // Names the sources use. The site always uses the owner's exact name; we only warn.
        List<String> names = new ArrayList<>();
        for (JsonNode n : json.path("namesUsed")) {
            String name = n.path("name").asText("").strip();
            if (name.isEmpty() || CopySanitizer.sameName(name, typedName)) continue;
            boolean seen = corpus.all().stream().anyMatch(d -> Facts.mostWordsIn(name, d.text(), 1.0));
            if (seen && names.stream().noneMatch(x -> CopySanitizer.sameName(x, name))) names.add(name);
        }
        out.put("namesUsed", names);
        for (String n : names) {
            warnings.add("Some sources call the business “" + n + "”. Your site uses “" + typedName
                    + "” exactly as you typed it.");
        }

        // Two different businesses with the same name?
        List<Map<String, Object>> businesses = new ArrayList<>();
        for (JsonNode b : json.path("distinctBusinesses")) {
            String name = b.path("name").asText("").strip();
            if (name.isEmpty()) continue;
            String address = b.path("address").asText("").strip();
            String detail = b.path("detail").asText("").strip();
            String value = name + (address.isEmpty() ? "" : " — " + address) + (detail.isEmpty() ? "" : " (" + detail + ")");
            List<String> labels = new ArrayList<>();
            for (String id : ids(b)) {
                Corpus.Doc d = corpus.get(id);
                if (d != null && !labels.contains(d.label())) labels.add(d.label());
            }
            businesses.add(Map.of("value", value, "sources", labels));
        }
        out.put("businesses", businesses.size() >= 2 ? businesses : List.of());

        out.put("dropped", dropped);
        if (dropped > 0) {
            warnings.add(dropped + " detail" + (dropped == 1 ? " was" : "s were")
                    + " left out because we could not find them written in any of your sources.");
        }
        return out;
    }

    static String summary(Map<String, Object> extraction) {
        Map<String, List<Candidate>> fields = fields(extraction);
        int menuItems = menu(extraction).stream().mapToInt(s -> s.items().size()).sum();
        List<String> parts = new ArrayList<>();
        if (!fields.isEmpty()) parts.add(fields.size() + " fact" + (fields.size() == 1 ? "" : "s"));
        if (menuItems > 0) parts.add(menuItems + " menu item" + (menuItems == 1 ? "" : "s"));
        return parts.isEmpty() ? "No contact details or menu found" : "Found " + String.join(" and ", parts);
    }

    @SuppressWarnings("unchecked")
    static Map<String, List<Candidate>> fields(Map<String, Object> extraction) {
        Map<String, List<Candidate>> out = new LinkedHashMap<>();
        Object f = extraction.get("fields");
        if (!(f instanceof Map<?, ?> map)) return out;
        for (var e : ((Map<String, Object>) map).entrySet()) {
            List<Candidate> list = new ArrayList<>();
            for (Object o : (List<Object>) e.getValue()) {
                Map<String, Object> m = (Map<String, Object>) o;
                list.add(new Candidate(String.valueOf(m.get("value")), (List<String>) m.get("sources")));
            }
            out.put(e.getKey(), list);
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    static List<TextTidy.Section> menu(Map<String, Object> extraction) {
        List<TextTidy.Section> out = new ArrayList<>();
        for (Object o : (List<Object>) extraction.getOrDefault("menu", List.of())) {
            Map<String, Object> s = (Map<String, Object>) o;
            List<TextTidy.Item> items = new ArrayList<>();
            for (Object i : (List<Object>) s.getOrDefault("items", List.of())) {
                Map<String, Object> m = (Map<String, Object>) i;
                items.add(new TextTidy.Item(str(m.get("name")), str(m.get("price")), str(m.get("description"))));
            }
            out.add(new TextTidy.Section(str(s.get("title")), items));
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    static List<Map<String, Object>> businesses(Map<String, Object> extraction) {
        return (List<Map<String, Object>>) extraction.getOrDefault("businesses", List.of());
    }

    @SuppressWarnings("unchecked")
    static List<String> otherNames(Map<String, Object> extraction, String typedName) {
        return ((List<String>) extraction.getOrDefault("namesUsed", List.of())).stream()
                .filter(n -> !CopySanitizer.sameName(n, typedName)).toList();
    }

    /** Social profiles and a maps link come straight from what the owner typed. */
    @SuppressWarnings("unchecked")
    static void ownerLinks(Site site, Map<String, Object> facts) {
        List<Map<String, String>> socials = new ArrayList<>();
        Object links = site.getInputs() == null ? null : site.getInputs().get("links");
        if (links instanceof List<?> list) {
            for (Object o : list) {
                String url = String.valueOf(o);
                String name = LinkReader.siteName(url);
                if (name == null) continue;
                if (name.equals("Google Maps")) facts.putIfAbsent("mapsUrl", url);
                else socials.add(Map.of("network", name, "url", url));
            }
        }
        if (!socials.isEmpty()) facts.put("socials", socials);
    }

    // ---------------------------------------------------------------- helpers

    private static List<String> verifiedLabels(String field, String value, List<String> ids, String via, Corpus corpus) {
        LinkedHashSet<String> labels = new LinkedHashSet<>();
        for (String id : ids) {
            Corpus.Doc d = corpus.get(id);
            if (d != null && Facts.appearsIn(field, value, d.text())) labels.add(label(d, via));
        }
        if (labels.isEmpty()) { // the model may have cited the wrong document
            for (Corpus.Doc d : corpus.all()) {
                if (Facts.appearsIn(field, value, d.text())) labels.add(label(d, via));
            }
        }
        return new ArrayList<>(labels);
    }

    private static Corpus.Doc docStating(String name, List<String> ids, Corpus corpus) {
        for (String id : ids) {
            Corpus.Doc d = corpus.get(id);
            if (d != null && Facts.mostWordsIn(name, d.text(), 0.6)) return d;
        }
        for (Corpus.Doc d : corpus.all()) {
            if (Facts.mostWordsIn(name, d.text(), 0.6)) return d;
        }
        return null;
    }

    private static String label(Corpus.Doc d, String via) {
        if (d.id().equals("R1") && via != null && !via.isBlank()) {
            String v = via.strip().replaceAll("^[(\\[]|[)\\]]$", "");
            if (v.length() <= 60) return "Web research (" + v + ")";
        }
        return d.label();
    }

    private static List<String> ids(JsonNode n) {
        List<String> out = new ArrayList<>();
        for (JsonNode id : n.path("sourceIds")) out.add(id.asText(""));
        return out;
    }

    private static String text(JsonNode json, String field, int max) {
        String s = json.path(field).asText("").strip();
        return s.length() > max ? s.substring(0, max) : s;
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }
}
