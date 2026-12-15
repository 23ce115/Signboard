package com.signboard.build;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Everything we know about the business, as labelled documents. The AI cites documents by id
 * ("S3", "R1"); the owner sees the label ("Your notes", "Web research").
 */
public class Corpus {

    public record Doc(String id, String label, String text) {}

    private static final int MAX_DOC = 15_000;
    private final Map<String, Doc> docs = new LinkedHashMap<>();

    public void add(String id, String label, String text) {
        if (text == null || text.isBlank()) return;
        String t = text.strip();
        docs.put(id, new Doc(id, label, t.length() > MAX_DOC ? t.substring(0, MAX_DOC) : t));
    }

    public Doc get(String id) {
        return docs.get(id == null ? null : id.strip().replaceAll("[\\[\\]]", ""));
    }

    public List<Doc> all() {
        return new ArrayList<>(docs.values());
    }

    public boolean isEmpty() {
        return docs.isEmpty();
    }

    /** The text block given to the model. */
    public String render() {
        StringBuilder sb = new StringBuilder();
        for (Doc d : docs.values()) {
            sb.append("=== [").append(d.id()).append("] ").append(d.label()).append(" ===\n")
              .append(d.text()).append("\n\n");
        }
        return sb.toString();
    }
}
