package com.signboard.build;

import com.fasterxml.jackson.databind.JsonNode;
import com.signboard.gemini.GeminiClient;
import com.signboard.gemini.GeminiRequest;
import org.springframework.stereotype.Component;

import java.util.*;

/** Asks Gemini for wording only, then cleans it in code. Used by the build and (Phase 4) by single-section rewrites. */
@Component
public class CopyWriter {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(CopyWriter.class);

    static final Map<String, Integer> MAX = Map.of(
            "heroHeadline", 80, "heroSubheadline", 180, "aboutHeading", 50, "aboutText", 900,
            "menuTitle", 30, "contactHeading", 30, "galleryHeading", 40, "teamHeading", 40);

    static final Map<String, String> FALLBACK = Map.of(
            "aboutHeading", "About us", "menuTitle", "Menu", "contactHeading", "Contact us",
            "galleryHeading", "Gallery", "teamHeading", "Our team");

    private final GeminiClient gemini;

    public CopyWriter(GeminiClient gemini) {
        this.gemini = gemini;
    }

    /**
     * @param fields which copy fields to write (all of Prompts.COPY_FIELDS for a full build)
     * @param otherNames other spellings of the name seen in sources; replaced by the exact name
     */
    public Map<String, String> write(String exactName, Map<String, Object> context, List<String> fields,
                                     Collection<String> otherNames) {
        Map<String, String> out = ask(Prompts.copy(context), exactName, context, fields, otherNames);
        // The design skills' writing rules, checked in code. One more try if the answer broke them.
        List<String> problems = CopyRules.violations(out, exactName);
        if (!problems.isEmpty()) {
            log.info("Copy broke {} rule(s), asking again: {}", problems.size(), problems);
            Map<String, String> second = ask(Prompts.copyRetry(context, problems), exactName, context, fields, otherNames);
            if (CopyRules.violations(second, exactName).size() < problems.size()) out = second;
        }
        return out;
    }

    private Map<String, String> ask(String prompt, String exactName, Map<String, Object> context, List<String> fields,
                                    Collection<String> otherNames) {
        JsonNode json = gemini.generateJson(GeminiRequest.of(prompt)
                .system(Prompts.COPY_SYSTEM)
                .json(Prompts.copySchema(fields))
                .temperature(0.7)
                .light());
        Map<String, String> out = new LinkedHashMap<>();
        for (String f : fields) {
            String raw = CopyRules.tidy(json.path(f).asText(""), exactName);
            String clean = CopySanitizer.clean(raw, MAX.getOrDefault(f, 200), exactName, otherNames);
            if (clean.isBlank()) clean = fallback(f, exactName, context);
            out.put(f, clean);
        }
        return out;
    }

    static String fallback(String field, String name, Map<String, Object> ctx) {
        return switch (field) {
            case "heroHeadline" -> name;
            case "heroSubheadline" -> "In " + ctx.getOrDefault("City", "your city") + ".";
            case "aboutText" -> String.valueOf(ctx.getOrDefault("What the sources say", ""));
            default -> FALLBACK.getOrDefault(field, "");
        };
    }
}
