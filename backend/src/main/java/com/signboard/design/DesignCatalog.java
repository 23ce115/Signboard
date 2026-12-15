package com.signboard.design;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The fixed design options a site can use. Gemini only picks from these; DesignValidator checks every pick.
 *
 * Each "look" is a complete design direction adapted from the Hallmark design skill's themes (paper, ink,
 * one accent, a display face over a body face, how surfaces and controls behave) and written so it suits a
 * small local business. Colours are sRGB hex so code can check WCAG contrast. The frontend renders each look
 * from these values (frontend/src/site/), so the two lists must stay in step: DesignCatalogTest guards this side.
 */
public final class DesignCatalog {
    private DesignCatalog() {}

    /** One accent option: the accent colour and the text colour that sits on it. */
    public record Accent(String id, String label, String accent, String accentInk) {}

    public record Look(
            String id,
            String label,
            /** One line for Gemini: which businesses this look suits and why. */
            String fit,
            /** paper, paper2, ink, ink2, muted, rule */
            Map<String, String> base,
            List<Accent> accents,
            /** Allowed display faces; the first is the default. */
            List<String> displayFonts,
            String bodyFont,
            String defaultRadius,
            String defaultHero) {

        public Accent accent(String id) {
            return accents.stream().filter(a -> a.id().equals(id)).findFirst().orElse(null);
        }
    }

    public static final List<String> HERO_STYLES = List.of("overlay", "split", "center");
    public static final List<String> GALLERY_LAYOUTS = List.of("grid", "strip", "mosaic");
    /** Corner radius names and their pixel values. One radius per site. */
    public static final Map<String, Integer> RADII = orderedMap("square", 0, "soft", 6, "round", 14);
    /** Sections that can be reordered. The hero always comes first and the footer last. */
    public static final List<String> SECTIONS = List.of("about", "menu", "gallery", "team", "contact");

    private static Map<String, String> base(String paper, String paper2, String ink, String ink2, String muted, String rule) {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("paper", paper);
        m.put("paper2", paper2);
        m.put("ink", ink);
        m.put("ink2", ink2);
        m.put("muted", muted);
        m.put("rule", rule);
        return m;
    }

    public static final List<Look> LOOKS = List.of(
            new Look("garden", "Garden",
                    "Bakeries, tea and sweet shops, grocers, florists, organic and farm shops, home kitchens. Warm oat paper, green ink, a sturdy serif; honest and seasonal.",
                    base("#F7F1DF", "#EEE6D1", "#072311", "#223C28", "#4D5D4C", "#C7C9B8"),
                    List.of(new Accent("leaf", "Leaf green", "#1F6A19", "#F8F5EA"),
                            new Accent("plum", "Plum", "#7A2B56", "#F8F5EA"),
                            new Accent("marigold", "Marigold", "#D99A1E", "#072311")),
                    List.of("Vollkorn", "Fraunces"), "Hanken Grotesk", "soft", "split"),
            new Look("cellar", "Cellar",
                    "Restaurants, cafes open into the evening, bars, dessert and wine places, fine dining. A dark warm room, parchment type, a friendly serif and one soft accent.",
                    base("#0F0A06", "#19120E", "#EFE7D8", "#D3C9BB", "#9D9388", "#372F28"),
                    List.of(new Accent("rose", "Rose", "#E89F92", "#0F0A06"),
                            new Accent("ochre", "Ochre", "#D5A13C", "#0F0A06"),
                            new Accent("sage", "Sage", "#8DC096", "#0F0A06")),
                    List.of("Young Serif", "DM Serif Display"), "Instrument Sans", "round", "overlay"),
            new Look("stall", "Stall",
                    "Street food, chaat and snack counters, juice and ice-cream shops, fast food, sweets sold over the counter. Loud slab type on cream with one printed spot colour.",
                    base("#F9F3DB", "#F1E6C4", "#2D160F", "#492D24", "#694A3D", "#D2C2A6"),
                    List.of(new Accent("vermilion", "Vermilion", "#D01A00", "#FAF5E5"),
                            new Accent("cobalt", "Cobalt", "#1D54C1", "#FAF5E5"),
                            new Accent("green", "Green", "#00792F", "#FAF5E5")),
                    List.of("Ultra", "Alfa Slab One"), "Chivo", "square", "center"),
            new Look("notice", "Notice board",
                    "Services and offices: repairs, tuition and coaching, printing, electronics, travel agents, accountants, consultants, any shop people call before they visit. Plain white, black type, one clear colour; competent and easy to scan.",
                    base("#FEFDFB", "#F6F5F2", "#0D0D0D", "#292929", "#525252", "#DBDBD8"),
                    List.of(new Accent("teal", "Teal", "#00746D", "#FEFDFB"),
                            new Accent("blue", "Blue", "#1762B6", "#FEFDFB"),
                            new Accent("red", "Signal red", "#BA2B2E", "#FEFDFB")),
                    List.of("Epilogue", "Bricolage Grotesque"), "Epilogue", "round", "split"),
            new Look("clinic", "Clinic",
                    "Clinics, doctors, dentists, pharmacies, physiotherapy, diagnostics labs, opticians, yoga and wellness. Calm warm white, mint tints, a confident grotesk; trustworthy, never clinical grey.",
                    base("#FAF7EF", "#E9F8EF", "#0C1C16", "#26342F", "#54655D", "#CBD6C9"),
                    List.of(new Accent("green", "Green", "#007948", "#F8FDFA"),
                            new Accent("blue", "Blue", "#0068A7", "#F8FDFA"),
                            new Accent("plum", "Plum", "#7B4487", "#F8FDFA")),
                    List.of("Schibsted Grotesk", "Onest"), "Instrument Sans", "round", "split"),
            new Look("atelier", "Atelier",
                    "Salons, spas, boutiques, tailors and fashion, jewellers, photographers, studios, gift and home shops. Cool pale paper, a refined serif, generous space and one warm accent.",
                    base("#F1F7F8", "#E5EDEF", "#030E1A", "#2F3943", "#58626A", "#C4CCCF"),
                    List.of(new Accent("orange", "Orange", "#E97219", "#030E1A"),
                            new Accent("rose", "Rose", "#E48393", "#030E1A"),
                            new Accent("gold", "Gold", "#E3AD4B", "#030E1A")),
                    List.of("Hedvig Letters Serif", "Instrument Serif"), "Geist", "square", "overlay"),
            new Look("workshop", "Workshop",
                    "Hardware and building supplies, garages and auto repair, electricians and plumbers, contractors, gyms, printing presses, anything industrial. Concrete grey, heavy condensed type, hard edges and one safety colour.",
                    base("#ADAAA5", "#9E9B95", "#111114", "#262421", "#2D2B27", "#898680"),
                    List.of(new Accent("orange", "Safety orange", "#F65311", "#111114"),
                            new Accent("yellow", "Yellow", "#EBC831", "#111114"),
                            new Accent("blue", "Blue", "#359BD9", "#111114")),
                    List.of("Oswald", "Barlow Condensed"), "Archivo", "square", "split"));

    public static Look look(String id) {
        return LOOKS.stream().filter(l -> l.id().equals(id)).findFirst().orElse(null);
    }

    public static List<String> lookIds() {
        return LOOKS.stream().map(Look::id).toList();
    }

    /** Every font any look may use; the frontend loads only these from Google Fonts. */
    public static List<String> allFonts() {
        java.util.LinkedHashSet<String> s = new java.util.LinkedHashSet<>();
        for (Look l : LOOKS) {
            s.addAll(l.displayFonts());
            s.add(l.bodyFont());
        }
        return List.copyOf(s);
    }

    /**
     * A look chosen by keywords, used when Gemini is unavailable or answers badly.
     * Restaurants and cafes go to Cellar, counters to Stall, and so on; anything else gets Notice board.
     */
    public static String lookForBusinessType(String businessType) {
        String t = businessType == null ? "" : businessType.toLowerCase(java.util.Locale.ROOT);
        if (t.matches(".*(chaat|street food|snack|juice|ice ?cream|fast food|kulfi|pani ?puri|vada ?pav|momo|shawarma|burger|pizza|food truck|dhaba).*")) return "stall";
        if (t.matches(".*(bakery|bakes|cake|\\btea\\b|sweet|mithai|grocer|grocery|kirana|florist|flower|organic|farm|dairy|home ?kitchen|tiffin|chocolat|confection|bake).*")) return "garden";
        if (t.matches(".*(restaurant|steak|grill|biryani|thali|cafe|café|coffee|\\bbar\\b|bistro|\\bpub\\b|lounge|brewery|wine|dining|eatery|kitchen|diner|food).*")) return "cellar";
        if (t.matches(".*(clinic|doctor|dent|pharm|chemist|physio|hospital|\\blab\\b|diagnos|optic|yoga|wellness|ayurved|homeopath|health|medical|\\bvet\\b).*")) return "clinic";
        if (t.matches(".*(salon|\\bspa\\b|beauty|parlou?r|boutique|tailor|fashion|jewel|photo|studio|gift|decor|bridal|makeup|nail|barber).*")) return "atelier";
        if (t.matches(".*(hardware|garage|auto|motor|mechanic|electric|plumb|contract|construct|\\bgym\\b|fitness|steel|timber|tyre|tire|workshop|industr|fabricat|welding).*")) return "workshop";
        return "notice";
    }

    private static Map<String, Integer> orderedMap(Object... kv) {
        Map<String, Integer> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], (Integer) kv[i + 1]);
        return java.util.Collections.unmodifiableMap(m);
    }
}
