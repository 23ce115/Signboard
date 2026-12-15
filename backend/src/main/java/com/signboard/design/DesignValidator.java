package com.signboard.design;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.MissingNode;

import java.util.*;

/**
 * Turns Gemini's design answer into a design the public page can always render.
 * Every value is checked against DesignCatalog; anything missing, unknown or unreadable falls back to a safe
 * choice, and colours are checked for WCAG contrast. A bad AI answer can never break the page.
 * Pure function, so the rules are easy to test.
 */
public final class DesignValidator {
    private DesignValidator() {}

    /** What the validator needs to know about the site. Photo ids are source ids in upload order. */
    public record Context(String businessType, List<Long> galleryPhotos, List<Long> teamPhotos) {
        public Context {
            galleryPhotos = galleryPhotos == null ? List.of() : List.copyOf(galleryPhotos);
            teamPhotos = teamPhotos == null ? List.of() : List.copyOf(teamPhotos);
        }
    }

    /**
     * @param ai Gemini's JSON answer (may be null or missing fields)
     * @return the design to store at content.design
     */
    public static Map<String, Object> validate(JsonNode ai, Context ctx) {
        JsonNode in = ai == null ? MissingNode.getInstance() : ai;
        List<String> fixes = new ArrayList<>();

        // Look
        String lookId = text(in, "look");
        DesignCatalog.Look look = DesignCatalog.look(lookId);
        if (look == null) {
            look = DesignCatalog.look(DesignCatalog.lookForBusinessType(ctx.businessType()));
            if (lookId != null) fixes.add("Unknown look \"" + lookId + "\"; used " + look.id() + ".");
        }

        // Accent
        String accentId = text(in, "accent");
        DesignCatalog.Accent accent = look.accent(accentId);
        if (accent == null) {
            accent = look.accents().get(0);
            if (accentId != null) fixes.add("Accent \"" + accentId + "\" is not offered by " + look.id() + "; used " + accent.id() + ".");
        }

        Map<String, String> palette = palette(look, accent, fixes);

        // Fonts
        String display = text(in, "displayFont");
        if (display == null || !look.displayFonts().contains(display)) {
            if (display != null) fixes.add("Font \"" + display + "\" is not allowed for " + look.id() + ".");
            display = look.displayFonts().get(0);
        }

        // Photos: only ids that really are this site's gallery or team photos.
        List<Long> gallery = ctx.galleryPhotos();
        List<Long> order = new ArrayList<>();
        for (JsonNode n : in.path("photoOrder")) {
            Long id = asId(n);
            if (id != null && gallery.contains(id) && !order.contains(id)) order.add(id);
        }
        for (Long id : gallery) if (!order.contains(id)) order.add(id);

        Long cover = asId(in.path("coverPhotoId"));
        if (cover != null && !gallery.contains(cover)) {
            fixes.add("Cover photo " + cover + " is not one of this site's gallery photos.");
            cover = null;
        }
        if (cover == null && !order.isEmpty()) cover = order.get(0);

        Long about = asId(in.path("aboutPhotoId"));
        boolean aboutOk = about != null && (gallery.contains(about) || ctx.teamPhotos().contains(about)) && !about.equals(cover);
        if (!aboutOk) {
            if (about != null) fixes.add("About photo " + about + " was not usable.");
            Long c = cover;
            about = order.stream().filter(id -> !id.equals(c)).findFirst()
                    .orElse(ctx.teamPhotos().isEmpty() ? null : ctx.teamPhotos().get(0));
        }

        // Hero: a photo hero needs a photo.
        String hero = text(in, "heroStyle");
        if (hero == null || !DesignCatalog.HERO_STYLES.contains(hero)) hero = look.defaultHero();
        if (cover == null && !hero.equals("center")) {
            hero = "center";
            fixes.add("No photos yet, so the hero is set in type.");
        }

        // Gallery
        String layout = text(in, "galleryLayout");
        if (layout == null || !DesignCatalog.GALLERY_LAYOUTS.contains(layout)) layout = order.size() <= 3 ? "strip" : "grid";
        if (layout.equals("mosaic") && order.size() < 5) layout = order.size() <= 3 ? "strip" : "grid";

        // Radius
        String radius = text(in, "radius");
        if (radius == null || !DesignCatalog.RADII.containsKey(radius)) radius = look.defaultRadius();

        // Section order: known names once each, then the rest in the default order.
        List<String> sections = new ArrayList<>();
        for (JsonNode n : in.path("sectionOrder")) {
            String s = n.asText("");
            if (DesignCatalog.SECTIONS.contains(s) && !sections.contains(s)) sections.add(s);
        }
        for (String s : DesignCatalog.SECTIONS) if (!sections.contains(s)) sections.add(s);
        // Contact details always close the page, where visitors look for them.
        sections.remove("contact");
        sections.add("contact");

        String reason = text(in, "reason");
        if (reason != null && reason.length() > 240) reason = reason.substring(0, 240).replaceAll("\\s+\\S*$", "") + "…";

        Map<String, Object> d = new LinkedHashMap<>();
        d.put("look", look.id());
        d.put("lookLabel", look.label());
        d.put("accent", accent.id());
        d.put("palette", palette);
        d.put("fonts", Map.of("display", display, "body", look.bodyFont()));
        d.put("heroStyle", hero);
        d.put("galleryLayout", layout);
        d.put("radius", radius);
        d.put("radiusPx", DesignCatalog.RADII.get(radius));
        d.put("coverPhotoId", cover);
        d.put("aboutPhotoId", about);
        d.put("photoOrder", order);
        d.put("sectionOrder", sections);
        d.put("reason", reason == null ? "" : reason);
        d.put("source", ai == null || ai.isMissingNode() || ai.isNull() ? "fallback" : "ai");
        d.put("fixes", fixes);
        return d;
    }

    /**
     * The look's colours with the chosen accent, after contrast checks. Text colours that fail 4.5:1 on the
     * paper are replaced by the ink; the accent's own text colour falls back to whichever of ink or paper reads.
     * accentText is the accent when it can be read as text on the paper, otherwise the ink.
     */
    static Map<String, String> palette(DesignCatalog.Look look, DesignCatalog.Accent accent, List<String> fixes) {
        Map<String, String> p = new LinkedHashMap<>();
        for (var e : look.base().entrySet()) p.put(e.getKey(), Contrast.normalise(e.getValue()));
        String paper = p.get("paper"), ink = p.get("ink");
        if (paper == null || ink == null || Contrast.ratio(ink, paper) < Contrast.TEXT) {
            // Never expected with the fixed catalog; still, the page must stay readable.
            fixes.add("The look's base colours failed the contrast check; used black on white.");
            paper = "#FFFFFF";
            ink = "#111111";
            p.put("paper", paper);
            p.put("ink", ink);
            p.put("paper2", "#F4F4F4");
            p.put("rule", "#D6D6D6");
        }
        if (p.get("paper2") == null) p.put("paper2", paper);
        if (p.get("rule") == null) p.put("rule", p.get("muted") == null ? ink : p.get("muted"));
        for (String role : List.of("ink2", "muted")) {
            String c = p.get(role);
            if (c == null || Contrast.ratio(c, paper) < Contrast.TEXT || Contrast.ratio(c, p.get("paper2")) < Contrast.TEXT) {
                fixes.add(role + " was too faint on the paper; used the ink.");
                p.put(role, ink);
            }
        }

        String a = Contrast.normalise(accent.accent());
        String ai = Contrast.normalise(accent.accentInk());
        if (a == null) {
            fixes.add("The accent colour was not a valid hex value; used the ink.");
            a = ink;
        }
        if (ai == null || Contrast.ratio(ai, a) < Contrast.TEXT) {
            ai = Contrast.ratio(ink, a) >= Contrast.ratio(paper, a) ? ink : paper;
            fixes.add("Text on the accent was hard to read; used " + ai + ".");
        }
        p.put("accent", a);
        p.put("accentInk", ai);
        p.put("accentText", Contrast.ratio(a, paper) >= Contrast.TEXT ? a : ink);
        p.put("focus", Contrast.ratio(a, paper) >= Contrast.UI ? a : ink);
        return p;
    }

    private static String text(JsonNode in, String field) {
        JsonNode n = in.path(field);
        if (n.isMissingNode() || n.isNull()) return null;
        String s = n.asText("").strip();
        return s.isEmpty() ? null : s;
    }

    private static Long asId(JsonNode n) {
        if (n == null || n.isMissingNode() || n.isNull()) return null;
        if (n.isIntegralNumber()) return n.asLong();
        String s = n.asText("").strip().replaceFirst("^[A-Za-z#]+", "");
        try {
            return s.isEmpty() ? null : Long.parseLong(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
