package com.signboard.build;

import com.signboard.common.ApiException;
import com.signboard.design.DesignCatalog;
import com.signboard.gemini.GeminiClient;
import com.signboard.site.Site;
import com.signboard.site.SiteRepository;
import com.signboard.site.SiteResponse;
import com.signboard.site.SiteService;
import com.signboard.site.SiteStatus;
import com.signboard.source.SourceRole;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.*;
import java.util.regex.Pattern;

/**
 * The live editor's two server calls.
 * save: the owner's own wording, contact details, section order and look, stored as they typed them.
 * rewrite: new AI wording for one section, returned (not saved) so the editor can show it, undo it or keep it.
 * Golden rule: the AI only ever writes wording. Contact details change only when the owner types them.
 */
@Service
public class EditService {

    /** Which copy fields each section's "Rewrite with AI" may change. Everything else stays as it is. */
    public static final Map<String, List<String>> SECTION_FIELDS = orderedSections();

    /** Facts the owner may type in the editor. The owner is a real source, so these are kept as typed. */
    public static final List<String> EDITABLE_FACTS = List.of("phone", "email", "address", "hours", "website");

    static final String OWNER_SOURCE = "You, in the editor";

    /** Owner-typed limits are looser than the AI's, but a page still needs a ceiling. */
    static final Map<String, Integer> OWNER_MAX = Map.of(
            "heroHeadline", 140, "heroSubheadline", 300, "aboutHeading", 80, "aboutText", 2400,
            "menuTitle", 40, "contactHeading", 40, "galleryHeading", 60, "teamHeading", 60);

    private static final Pattern EMAIL = Pattern.compile("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$");

    public record SaveRequest(Map<String, String> copy, Map<String, String> facts, List<String> sectionOrder,
                              String look, Boolean publish) {}

    public record RewriteRequest(Map<String, String> current) {}

    public record RewriteResponse(String section, Map<String, String> copy) {}

    private final ContentStore store;
    private final SiteService siteService;
    private final SiteRepository sites;
    private final BuildService builds;
    private final CopyWriter copyWriter;
    private final DesignService designs;
    private final GeminiClient gemini;
    private final TransactionTemplate tx;

    public EditService(ContentStore store, SiteService siteService, SiteRepository sites, BuildService builds,
                       CopyWriter copyWriter, DesignService designs, GeminiClient gemini, TransactionTemplate tx) {
        this.store = store;
        this.siteService = siteService;
        this.sites = sites;
        this.builds = builds;
        this.copyWriter = copyWriter;
        this.designs = designs;
        this.gemini = gemini;
        this.tx = tx;
    }

    // ------------------------------------------------------------------ save

    public SiteResponse save(long siteId, SaveRequest req) {
        if (req == null) throw ApiException.badRequest("Nothing to save.");
        guard(siteId);
        Map<String, Object> current = store.content(siteId);

        Map<String, String> copy = req.copy() == null ? null : ownerCopy(req.copy(), store.site(siteId).getBusinessName());
        Map<String, String> facts = req.facts() == null ? null : ownerFacts(req.facts());
        List<String> order = req.sectionOrder() == null ? null : sectionOrder(req.sectionOrder());
        String look = req.look() == null || req.look().isBlank() ? null : req.look().strip();
        if (look != null && DesignCatalog.look(look) == null) throw ApiException.badRequest("“" + look + "” is not one of the looks.");

        Map<String, Object> design = currentDesign(current);
        if (look != null && !look.equals(design.get("look"))) design = designs.withLook(siteId, design, look);
        if (order != null) {
            design.put("sectionOrder", order);
            design.put("sectionOrderBy", "owner");
        }
        Map<String, Object> finalDesign = design;

        tx.executeWithoutResult(s -> {
            store.update(siteId, c -> {
                if (copy != null) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> merged = c.get("copy") instanceof Map<?, ?> m
                            ? new LinkedHashMap<>((Map<String, Object>) m) : new LinkedHashMap<>();
                    merged.putAll(copy);
                    c.put("copy", merged);
                }
                if (facts != null) applyFacts(c, facts);
                c.put("design", finalDesign);
            });
            if (Boolean.TRUE.equals(req.publish())) {
                Site site = store.site(siteId);
                site.setStatus(SiteStatus.published);
                sites.save(site);
            }
        });
        return siteService.get(siteId);
    }

    /** Owner wording: known fields only, plain text, trimmed. A blank heading falls back to a plain one. */
    static Map<String, String> ownerCopy(Map<String, String> in, String businessName) {
        Map<String, String> out = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : in.entrySet()) {
            String field = e.getKey();
            if (!Prompts.COPY_FIELDS.contains(field)) throw ApiException.badRequest("“" + field + "” is not a text you can edit.");
            String v = plain(e.getValue(), field.equals("aboutText"));
            int max = OWNER_MAX.getOrDefault(field, 200);
            if (v.length() > max) {
                throw ApiException.badRequest(label(field) + " is too long (" + v.length() + " characters, the most is " + max + ").");
            }
            if (v.isEmpty()) {
                v = switch (field) {
                    case "heroHeadline" -> businessName;
                    case "heroSubheadline", "aboutText" -> "";
                    default -> CopyWriter.FALLBACK.getOrDefault(field, "");
                };
            }
            out.put(field, v);
        }
        return out;
    }

    /** Owner facts: blank removes the fact; anything typed must at least look like what it claims to be. */
    static Map<String, String> ownerFacts(Map<String, String> in) {
        Map<String, String> out = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : in.entrySet()) {
            String field = e.getKey();
            if (!EDITABLE_FACTS.contains(field)) throw ApiException.badRequest("“" + field + "” is not a detail you can edit here.");
            String v = plain(e.getValue(), field.equals("hours"));
            if (v.length() > 300) throw ApiException.badRequest(label(field) + " is too long.");
            if (!v.isEmpty()) {
                switch (field) {
                    case "phone" -> {
                        int digits = v.replaceAll("\\D", "").length();
                        if (digits < 6 || digits > 15 || !v.matches("[\\d\\s()+./-]+")) {
                            throw ApiException.badRequest("The phone number “" + v + "” does not look right. Use digits, spaces and + only.");
                        }
                    }
                    case "email" -> {
                        if (!EMAIL.matcher(v).matches()) throw ApiException.badRequest("The email “" + v + "” does not look right.");
                    }
                    case "website" -> {
                        if (v.contains(" ") || !v.contains(".")) throw ApiException.badRequest("The website “" + v + "” does not look right.");
                    }
                    default -> { }
                }
            }
            out.put(field, v);
        }
        return out;
    }

    /** Known sections once each, missing ones appended, contact always last (visitors look for it there). */
    static List<String> sectionOrder(List<String> in) {
        List<String> out = new ArrayList<>();
        for (String s : in) {
            if (s == null || !DesignCatalog.SECTIONS.contains(s)) throw ApiException.badRequest("“" + s + "” is not a section.");
            if (!out.contains(s)) out.add(s);
        }
        for (String s : DesignCatalog.SECTIONS) if (!out.contains(s)) out.add(s);
        out.remove("contact");
        out.add("contact");
        return out;
    }

    @SuppressWarnings("unchecked")
    private static void applyFacts(Map<String, Object> content, Map<String, String> facts) {
        Map<String, Object> f = content.get("facts") instanceof Map<?, ?> m ? new LinkedHashMap<>((Map<String, Object>) m) : new LinkedHashMap<>();
        Map<String, Object> src = content.get("factSources") instanceof Map<?, ?> m ? new LinkedHashMap<>((Map<String, Object>) m) : new LinkedHashMap<>();
        for (Map.Entry<String, String> e : facts.entrySet()) {
            Object before = f.get(e.getKey());
            if (e.getValue().equals(before == null ? "" : String.valueOf(before))) continue; // unchanged: keep its source
            if (e.getValue().isEmpty()) {
                f.remove(e.getKey());
                src.remove(e.getKey());
            } else {
                f.put(e.getKey(), e.getValue());
                src.put(e.getKey(), List.of(OWNER_SOURCE));
            }
        }
        content.put("facts", f);
        content.put("factSources", src);
    }

    // ------------------------------------------------------------------ rewrite

    /**
     * New AI wording for one section. Nothing is saved: the editor applies it as an edit the owner can undo.
     * @param current the editor's wording now (it may not be saved yet), so the AI writes something different
     */
    public RewriteResponse rewrite(long siteId, String section, Map<String, String> current) {
        List<String> fields = SECTION_FIELDS.get(section);
        if (fields == null) throw ApiException.badRequest("“" + section + "” has no AI wording to rewrite. Try "
                + String.join(", ", SECTION_FIELDS.keySet()) + ".");
        guard(siteId);
        gemini.checkConfigured();

        Site site = store.site(siteId);
        Map<String, Object> content = store.content(siteId);
        @SuppressWarnings("unchecked")
        Map<String, Object> extraction = content.get("extraction") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
        @SuppressWarnings("unchecked")
        Map<String, Object> saved = content.get("copy") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();

        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("Business name (use exactly)", site.getBusinessName());
        ctx.put("City", site.getCity());
        ctx.put("Business type", content.getOrDefault("businessType", extraction.getOrDefault("businessType", "")));
        ctx.put("What the sources say", extraction.getOrDefault("description", ""));
        Object menu = content.get("menu") instanceof Map<?, ?> mm ? mm.get("sections") : null;
        List<String> menuTitles = new ArrayList<>();
        if (menu instanceof List<?> l) for (Object o : l) if (o instanceof Map<?, ?> s && s.get("title") != null) menuTitles.add(String.valueOf(s.get("title")));
        ctx.put("Menu or price list sections", menuTitles.isEmpty() ? "none" : String.join(", ", menuTitles));
        ctx.put("Has gallery photos", store.sources(siteId).stream().anyMatch(s -> s.getRole() == SourceRole.gallery));
        ctx.put("Has team photos", store.sources(siteId).stream().anyMatch(s -> s.getRole() == SourceRole.team));
        for (String f : fields) {
            String now = current != null && current.get(f) != null ? current.get(f) : String.valueOf(saved.getOrDefault(f, ""));
            if (!now.isBlank()) ctx.put("Current " + f + " (the owner wants new wording; do not repeat it)", now);
        }
        ctx.put("Only these fields matter now", String.join(", ", fields) + ". Write the others briefly; they are thrown away.");

        Map<String, String> written = copyWriter.write(site.getBusinessName(), ctx, Prompts.COPY_FIELDS,
                Extraction.otherNames(extraction, site.getBusinessName()));
        Map<String, String> out = new LinkedHashMap<>();
        for (String f : fields) out.put(f, written.get(f));
        return new RewriteResponse(section, out);
    }

    // ------------------------------------------------------------------ helpers

    private void guard(long siteId) {
        if (builds.isRunning(siteId)) throw new ApiException(HttpStatus.CONFLICT, "This site is still building. Wait for it to finish.");
        if (!(store.content(siteId).get("copy") instanceof Map<?, ?>)) throw ApiException.badRequest("Build the site before editing it.");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> currentDesign(Map<String, Object> content) {
        if (content.get("design") instanceof Map<?, ?> d) return new LinkedHashMap<>((Map<String, Object>) d);
        return new LinkedHashMap<>();
    }

    /** Plain text: no control characters, single spaces, and line breaks only where they are allowed. */
    static String plain(String s, boolean multiline) {
        if (s == null) return "";
        String t = s.replace("\r\n", "\n").replace('\r', '\n').replace(' ', ' ')
                .replaceAll("[\\p{Cntrl}&&[^\\n]]", "");
        if (!multiline) return t.replace('\n', ' ').replaceAll(" {2,}", " ").strip();
        return Arrays.stream(t.split("\n")).map(l -> l.replaceAll(" {2,}", " ").strip())
                .reduce((a, b) -> a + "\n" + b).orElse("").replaceAll("\n{3,}", "\n\n").strip();
    }

    private static String label(String field) {
        return switch (field) {
            case "heroHeadline" -> "The headline";
            case "heroSubheadline" -> "The line under the headline";
            case "aboutHeading" -> "The about heading";
            case "aboutText" -> "The about text";
            case "menuTitle" -> "The menu title";
            case "contactHeading" -> "The contact heading";
            case "galleryHeading" -> "The gallery heading";
            case "teamHeading" -> "The team heading";
            case "phone" -> "The phone number";
            case "email" -> "The email";
            case "address" -> "The address";
            case "hours" -> "The opening hours";
            case "website" -> "The website";
            default -> field;
        };
    }

    private static Map<String, List<String>> orderedSections() {
        Map<String, List<String>> m = new LinkedHashMap<>();
        m.put("hero", List.of("heroHeadline", "heroSubheadline"));
        m.put("about", List.of("aboutHeading", "aboutText"));
        m.put("menu", List.of("menuTitle"));
        m.put("gallery", List.of("galleryHeading"));
        m.put("team", List.of("teamHeading"));
        m.put("contact", List.of("contactHeading"));
        return Collections.unmodifiableMap(m);
    }
}
