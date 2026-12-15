package com.signboard.build;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.signboard.design.DesignCatalog;
import com.signboard.design.DesignValidator;
import com.signboard.design.PhotoThumbs;
import com.signboard.gemini.GeminiClient;
import com.signboard.gemini.GeminiException;
import com.signboard.gemini.GeminiRequest;
import com.signboard.site.Site;
import com.signboard.source.Source;
import com.signboard.source.SourceRole;
import com.signboard.source.SourceType;
import com.signboard.storage.StorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Picks the site's design. Gemini looks at the business and its photos and picks a look, accent, fonts, hero
 * style, gallery layout, radius, cover and about photos, photo order and section order from DesignCatalog;
 * DesignValidator then checks every pick. If Gemini fails, the validator's keyword-based fallback is used,
 * so a build never fails because of the design.
 */
@Service
public class DesignService {

    private static final Logger log = LoggerFactory.getLogger(DesignService.class);
    private static final int MAX_PHOTOS = 12;
    private static final int THUMB_SIDE = 640;

    private final GeminiClient gemini;
    private final ContentStore store;
    private final StorageService storage;

    public DesignService(GeminiClient gemini, ContentStore store, StorageService storage) {
        this.gemini = gemini;
        this.store = store;
        this.storage = storage;
    }

    /**
     * @param avoidLook a look the owner wants to move away from (Redesign), or null
     * @param strict    true to let a Gemini error reach the caller; false to fall back quietly (during a build)
     */
    public Map<String, Object> pick(long siteId, String avoidLook, boolean strict) {
        Site site = store.site(siteId);
        Map<String, Object> content = store.content(siteId);
        List<Source> sources = store.sources(siteId);
        List<Source> gallery = photos(sources, SourceRole.gallery);
        List<Source> team = photos(sources, SourceRole.team);
        String businessType = String.valueOf(content.getOrDefault("businessType", ""));
        DesignValidator.Context ctx = new DesignValidator.Context(businessType,
                gallery.stream().map(Source::getId).toList(), team.stream().map(Source::getId).toList());

        JsonNode answer = null;
        try {
            answer = ask(site, content, gallery, team, avoidLook);
        } catch (GeminiException e) {
            if (strict) throw e;
            log.info("Design pick for site {} fell back to defaults: {}", siteId, e.getMessage());
        }
        Map<String, Object> design = DesignValidator.validate(answer, ctx);
        if (avoidLook != null && avoidLook.equals(design.get("look"))) {
            // Gemini ignored the request for a new look; the owner still gets a different one.
            List<String> ids = DesignCatalog.lookIds();
            String next = ids.get((ids.indexOf(avoidLook) + 1) % ids.size());
            design = DesignValidator.validate(withLook(answer, next), ctx);
        }
        if (!((List<?>) design.get("fixes")).isEmpty()) log.info("Design for site {} corrected: {}", siteId, design.get("fixes"));
        return design;
    }

    /**
     * The owner picked another look in the editor: the same photos, hero style, layout and section order, in the
     * new look's own accent and fonts. Validated like any other design.
     */
    public Map<String, Object> withLook(long siteId, Map<String, Object> current, String look) {
        Map<String, Object> content = store.content(siteId);
        List<Source> sources = store.sources(siteId);
        DesignValidator.Context ctx = new DesignValidator.Context(String.valueOf(content.getOrDefault("businessType", "")),
                photos(sources, SourceRole.gallery).stream().map(Source::getId).toList(),
                photos(sources, SourceRole.team).stream().map(Source::getId).toList());
        ObjectNode node = new com.fasterxml.jackson.databind.ObjectMapper().valueToTree(current == null ? Map.of() : current);
        node.remove("palette");
        node.remove("fonts");
        node.remove("radius");
        Map<String, Object> design = DesignValidator.validate(withLook(node, look), ctx);
        design.put("source", "owner");
        if (current != null && current.get("sectionOrderBy") != null) design.put("sectionOrderBy", current.get("sectionOrderBy"));
        return design;
    }

    private static JsonNode withLook(JsonNode answer, String look) {
        ObjectNode node = answer != null && answer.isObject() ? ((ObjectNode) answer).deepCopy()
                : JsonNodeFactory.instance.objectNode();
        node.put("look", look);
        node.remove("accent");
        node.remove("displayFont");
        return node;
    }

    private JsonNode ask(Site site, Map<String, Object> content, List<Source> gallery, List<Source> team, String avoidLook) {
        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("Business name", site.getBusinessName());
        ctx.put("City", site.getCity());
        ctx.put("Business type", content.getOrDefault("businessType", ""));
        Object extraction = content.get("extraction");
        if (extraction instanceof Map<?, ?> ex) ctx.put("What the sources say", ex.get("description"));
        if (content.get("copy") instanceof Map<?, ?> copy) ctx.put("Headline", copy.get("heroHeadline"));
        boolean hasMenu = content.get("menu") instanceof Map<?, ?> m && m.get("sections") instanceof List<?> l && !l.isEmpty();
        ctx.put("Has a menu or price list", hasMenu);
        ctx.put("Owner's notes", Optional.ofNullable(site.getInputs()).map(i -> i.get("notes")).orElse(""));

        List<String> lines = new ArrayList<>();
        List<Source> all = new ArrayList<>(gallery);
        all.addAll(team);
        int sent = 0;
        List<PhotoThumbs.Thumb> thumbs = new ArrayList<>();
        for (Source s : all) {
            if (sent >= MAX_PHOTOS) break;
            Path p = storage.resolve(s.getPath());
            if (p == null || !Files.isRegularFile(p)) continue;
            PhotoThumbs.Thumb t = PhotoThumbs.thumb(p, THUMB_SIDE);
            int[] size = PhotoThumbs.size(p);
            String shape = size == null ? "" : size[0] > size[1] * 1.15 ? ", landscape" : size[1] > size[0] * 1.15 ? ", portrait" : ", square";
            String caption = s.getCaption() == null || s.getCaption().isBlank() ? "" : ", caption: \"" + s.getCaption() + "\"";
            lines.add(s.getId() + " (" + s.getRole() + shape + caption + (t == null ? ", image not attached" : "") + ")");
            if (t != null) {
                thumbs.add(t);
                sent++;
            }
        }
        GeminiRequest request = GeminiRequest.of(Prompts.design(ctx, lines, avoidLook));
        for (PhotoThumbs.Thumb t : thumbs) request.inline(t.mimeType(), t.data());
        return gemini.generateJson(request.system(Prompts.designSystem()).json(Prompts.designSchema()).temperature(0.4).light());
    }

    private static List<Source> photos(List<Source> sources, SourceRole role) {
        return sources.stream().filter(s -> s.getType() == SourceType.file && s.getRole() == role && s.getPath() != null)
                .filter(s -> s.getPath().matches("(?i).+\\.(jpe?g|png|webp)$")).toList();
    }
}
