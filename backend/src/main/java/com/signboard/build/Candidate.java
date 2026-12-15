package com.signboard.build;

import java.util.List;

/**
 * One possible value for a fact, and the sources (labels shown to the owner) that state it.
 */
public record Candidate(String value, List<String> sources) {
    public Candidate {
        value = value == null ? "" : value.strip();
        sources = sources == null ? List.of() : List.copyOf(sources);
    }
}
