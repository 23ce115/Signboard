package com.signboard.build;

import java.util.*;

/**
 * Groups the candidate values for each fact. If the sources agree, the fact is settled.
 * If different sources give different values, the owner must choose.
 */
public final class ConflictDetector {
    private ConflictDetector() {}

    public record Option(String value, List<String> sources) {}

    public record Detected(String field, List<Option> options) {}

    public record Result(Map<String, Option> agreed, List<Detected> conflicts) {}

    public static Result detect(Map<String, List<Candidate>> fields) {
        Map<String, Option> agreed = new LinkedHashMap<>();
        List<Detected> conflicts = new ArrayList<>();
        for (String field : Facts.FIELDS) {
            List<Option> options = group(field, fields.getOrDefault(field, List.of()));
            if (options.isEmpty()) continue;
            if (options.size() == 1 || allFromOneSource(options)) {
                agreed.put(field, options.get(0));
            } else {
                conflicts.add(new Detected(field, options));
            }
        }
        return new Result(agreed, conflicts);
    }

    /** Merge values that are the same fact; keep the most complete spelling and all sources. */
    static List<Option> group(String field, List<Candidate> candidates) {
        List<String> values = new ArrayList<>();
        List<LinkedHashSet<String>> sources = new ArrayList<>();
        for (Candidate c : candidates) {
            if (c.value().isBlank()) continue;
            int match = -1;
            for (int i = 0; i < values.size(); i++) {
                if (Facts.sameFact(field, values.get(i), c.value())) { match = i; break; }
            }
            if (match < 0) {
                values.add(c.value());
                sources.add(new LinkedHashSet<>(c.sources()));
            } else {
                if (c.value().length() > values.get(match).length()) values.set(match, c.value());
                sources.get(match).addAll(c.sources());
            }
        }
        List<Option> out = new ArrayList<>();
        for (int i = 0; i < values.size(); i++) out.add(new Option(values.get(i), List.copyOf(sources.get(i))));
        return out;
    }

    /**
     * Two numbers in the owner's own notes (a mobile and a landline, say) are not a disagreement:
     * there is nothing to choose between when one source says both.
     */
    static boolean allFromOneSource(List<Option> options) {
        Set<String> first = new HashSet<>(options.get(0).sources());
        if (first.size() != 1) return false;
        return options.stream().allMatch(o -> new HashSet<>(o.sources()).equals(first));
    }
}
