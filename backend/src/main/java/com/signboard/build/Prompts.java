package com.signboard.build;

import com.signboard.design.DesignCatalog;

import java.util.List;
import java.util.Map;

/** Prompts and JSON schemas for each Gemini step, kept in one place. */
final class Prompts {
    private Prompts() {}

    static final String MENU_VISION = """
            Transcribe this menu or price list exactly as printed.
            Write each section heading on its own line starting with "## ".
            Write each item on its own line as: item name | price | short description (if printed).
            Copy spelling, prices, currency symbols and units exactly. Do not translate, correct or add anything.
            If a price is not printed, leave that part empty.
            If the image is not a menu or price list, reply with exactly NOT_A_MENU.
            If it cannot be read, reply with exactly UNREADABLE.""";

    static String research(String name, String city, List<String> links, String identityHint) {
        StringBuilder sb = new StringBuilder();
        sb.append("Research the business named \"").append(name).append("\" in ").append(city).append(".\n");
        if (identityHint != null && !identityHint.isBlank()) {
            sb.append("The owner confirmed it is this one: ").append(identityHint).append(". Ignore other businesses with a similar name.\n");
        }
        if (!links.isEmpty()) sb.append("The owner's own links: ").append(String.join(", ", links)).append("\n");
        sb.append("""
                Report only facts that you found in sources, each followed by the website it came from in brackets, e.g. (justdial.com):
                - the business name exactly as each source writes it
                - what kind of business it is and what it offers
                - street address
                - phone numbers
                - email address
                - opening hours
                - website and social media profiles
                - menu items, products or services with prices, only if a source lists them
                If more than one different business with this name exists in this city, add a section titled
                DISTINCT BUSINESSES listing each one with its address and what it does.
                If you cannot find the business at all, reply with NOT FOUND.
                Never guess or fill gaps. Leave out anything you did not find.""");
        return sb.toString();
    }

    static final String EXTRACT_SYSTEM = """
            You extract facts about one small business from labelled source documents.
            Rules:
            - Copy values exactly as written in a source. Never guess, complete, reformat or invent anything.
            - Every value must list the ids of the documents that state it, e.g. ["S2","R1"].
            - If different documents give different values for the same fact, return each value as a separate candidate.
            - For facts from [R1] (web research), put the website named in brackets after the fact in "via".
            - Leave a list empty when no document states the fact.
            - Menu items and prices must come only from documents; never estimate a price.
            - "distinctBusinesses": only fill this when the sources clearly describe two or more DIFFERENT businesses
              sharing the name in the city (different addresses or trades). Otherwise return an empty list.
            - "description": two or three plain factual sentences about what the business does, based only on the documents.""";

    static String extract(String name, String city, String corpus) {
        return "The owner's business is \"" + name + "\" in " + city + ".\n\nDocuments:\n\n" + corpus;
    }

    private static Map<String, Object> str() {
        return Map.of("type", "STRING");
    }

    private static Map<String, Object> arr(Map<String, Object> items) {
        return Map.of("type", "ARRAY", "items", items);
    }

    private static Map<String, Object> obj(Map<String, Object> props, List<String> required) {
        return Map.of("type", "OBJECT", "properties", props, "required", required);
    }

    private static final Map<String, Object> CANDIDATES = arr(obj(Map.of(
            "value", str(), "sourceIds", arr(str()), "via", str()), List.of("value", "sourceIds")));

    static final Map<String, Object> EXTRACT_SCHEMA = obj(Map.ofEntries(
            Map.entry("businessType", str()),
            Map.entry("description", str()),
            Map.entry("namesUsed", arr(obj(Map.of("name", str(), "sourceIds", arr(str())), List.of("name", "sourceIds")))),
            Map.entry("distinctBusinesses", arr(obj(Map.of("name", str(), "address", str(), "detail", str(),
                    "sourceIds", arr(str())), List.of("name", "sourceIds")))),
            Map.entry("phone", CANDIDATES),
            Map.entry("email", CANDIDATES),
            Map.entry("address", CANDIDATES),
            Map.entry("hours", CANDIDATES),
            Map.entry("website", CANDIDATES),
            Map.entry("menu", arr(obj(Map.of(
                    "category", str(),
                    "items", arr(obj(Map.of("name", str(), "price", str(), "description", str(), "sourceIds", arr(str())),
                            List.of("name", "sourceIds")))), List.of("category", "items"))))
    ), List.of("businessType", "description", "namesUsed", "distinctBusinesses", "phone", "email", "address", "hours", "website", "menu"));

    /**
     * The copy rulebook, condensed from the design skills Shrey installed (Hallmark, design-taste-frontend,
     * impeccable, unslop-anything, frontend-design). CopyRules checks the result again in code.
     */
    static final String COPY_SYSTEM = """
            You write the words on a small local business's website, the way the owner would say them to a regular customer.
            Facts:
            - Always use the business name exactly as given, with the same spelling and capitals.
            - Use only the facts provided. Do not invent awards, years, history, staff names, numbers, reviews or promises.
            - Never include phone numbers, email addresses, street addresses, opening hours, web addresses or prices.
              The website shows those separately.
            Voice:
            - Plain, specific and calm. Name real things from the facts: the dishes, the services, the street or the city.
            - Short sentences, active verbs, sentence case. Say what the place is and does; do not sell.
            - No superlatives the sources do not state (best, finest, famous, number one).
            - No exclamation marks, no em dashes, no rhetorical questions, no puns unless the business name is one,
              no hashtags, no emojis, no words in capitals.
            - Never use these phrases: welcome to, look no further, hidden gem, nestled, in the heart of, elevate,
              unleash, unlock, seamless, curated, vibrant, bustling, culinary journey, delights, tantalizing,
              mouth-watering, delectable, indulge, exquisite, one-stop shop, world-class, state-of-the-art,
              unparalleled, a testament, embark, journey, passion for, we pride ourselves, discover the, experience the.
            Headings:
            - Section headings are plain labels a visitor expects, not slogans: "Menu", "Visit us", "Our work".""";

    static String copy(Map<String, Object> ctx) {
        StringBuilder sb = new StringBuilder("Write the website wording for this business.\n\n");
        ctx.forEach((k, v) -> sb.append(k).append(": ").append(v).append('\n'));
        sb.append("""

                Fields:
                - heroHeadline: up to 7 words. Says what this place is or does, in a customer's words.
                  Not the business name alone, and never a greeting.
                - heroSubheadline: one sentence, up to 14 words, adding one concrete fact (what, for whom, or where).
                - aboutHeading: up to 5 words.
                - aboutText: 2 short paragraphs, up to 90 words in total. The first says what the business does and
                  for whom; the second says how or where, using only the facts given.
                - menuTitle: 1 to 3 words naming the menu, product or price section, suited to the business type
                  (for example "Menu" for a cafe, "Price list" for a shop, "Services and rates" for a service business).
                  It is also the navigation label.
                - contactHeading: 2 to 3 words suited to how customers reach this business
                  (for example "Visit us" for a cafe or shop people walk into, "Contact us" for an office or service).
                - galleryHeading: up to 4 words.
                - teamHeading: up to 4 words.""");
        return sb.toString();
    }

    /** A second try after CopyRules found problems in the first answer. */
    static String copyRetry(Map<String, Object> ctx, List<String> problems) {
        StringBuilder sb = new StringBuilder(copy(ctx));
        sb.append("\n\nYour previous answer broke these rules, so write every field again without them:\n");
        problems.forEach(p -> sb.append("- ").append(p).append('\n'));
        return sb.toString();
    }

    static final List<String> COPY_FIELDS = List.of("heroHeadline", "heroSubheadline", "aboutHeading", "aboutText",
            "menuTitle", "contactHeading", "galleryHeading", "teamHeading");

    static Map<String, Object> copySchema(List<String> fields) {
        Map<String, Object> props = new java.util.LinkedHashMap<>();
        for (String f : fields) props.put(f, str());
        return obj(props, fields);
    }

    // ------------------------------------------------------------------ design

    /**
     * The design rulebook. Gemini only picks from DesignCatalog; the looks themselves were built by hand from
     * the Hallmark themes, and DesignValidator checks every pick (whitelists, photo ids, WCAG contrast).
     */
    static String designSystem() {
        StringBuilder sb = new StringBuilder("""
                You are the art director for a small local business's one-page website. You do not write code or colours:
                you pick from fixed, hand-built options, and code checks every pick.

                Looks (pick one id):
                """);
        for (DesignCatalog.Look l : DesignCatalog.LOOKS) {
            sb.append("- ").append(l.id()).append(": ").append(l.fit()).append(" Accents: ");
            sb.append(String.join(", ", l.accents().stream().map(a -> a.id() + " (" + a.label() + ")").toList()));
            sb.append(". Display fonts: ").append(String.join(" or ", l.displayFonts())).append(".\n");
        }
        sb.append("""

                Rules:
                - Pick the look whose world a regular customer would recognise from the place itself, not what is fashionable.
                  When the business type is unclear, prefer notice.
                - accent: one of the chosen look's accents. If the sources mention the business's own colours
                  (signboard, logo, uniform, packaging), pick the closest; otherwise the first.
                - displayFont: the look's first font unless the second clearly suits the business better.
                - coverPhotoId: the photo that shows the thing itself: the room, the counter, the food, the shopfront or the
                  work, sharp and well lit, landscape if possible. Never a photo of text, a menu card, a logo, a screenshot,
                  a collage or a posed selfie. If no photo qualifies, leave it empty.
                - heroStyle: overlay when the cover photo is strong, wide and has a calm area for text; split when it is good
                  but busy or upright; center when there is no good photo (the name is then set large in type).
                - aboutPhotoId: people at work, hands, or the interior; never the same photo as the cover. May be a team photo.
                - photoOrder: every gallery photo id, best first; blurry, dark or near-duplicate photos last.
                - galleryLayout: strip for 1 to 3 photos, grid for an even set, mosaic for 5 or more of mixed shapes.
                - radius: square for loud, printed or industrial looks; soft for crafted ones; round for friendly or caring ones.
                - sectionOrder: from about, menu, gallery, team, contact. Lead with what visitors come for: food and shops
                  put the menu or price list straight after the hero; services and clinics put about first. Contact ends the page.
                - reason: one plain sentence on why this look suits the business.""");
        return sb.toString();
    }

    static String design(Map<String, Object> ctx, List<String> photoLines, String avoidLook) {
        StringBuilder sb = new StringBuilder("Pick the design for this business.\n\n");
        ctx.forEach((k, v) -> sb.append(k).append(": ").append(v).append('\n'));
        sb.append("\nPhotos (the images follow in this order):\n");
        if (photoLines.isEmpty()) sb.append("none\n");
        photoLines.forEach(l -> sb.append("- ").append(l).append('\n'));
        if (avoidLook != null) {
            sb.append("\nThe owner asked for a new look. Do not pick ").append(avoidLook).append(" again.\n");
        }
        return sb.toString();
    }

    private static Map<String, Object> strEnum(List<String> values) {
        return Map.of("type", "STRING", "enum", values);
    }

    static Map<String, Object> designSchema() {
        List<String> accents = DesignCatalog.LOOKS.stream().flatMap(l -> l.accents().stream().map(DesignCatalog.Accent::id))
                .distinct().toList();
        Map<String, Object> props = new java.util.LinkedHashMap<>();
        props.put("look", strEnum(DesignCatalog.lookIds()));
        props.put("accent", strEnum(accents));
        props.put("displayFont", strEnum(DesignCatalog.LOOKS.stream().flatMap(l -> l.displayFonts().stream()).distinct().toList()));
        props.put("heroStyle", strEnum(DesignCatalog.HERO_STYLES));
        props.put("galleryLayout", strEnum(DesignCatalog.GALLERY_LAYOUTS));
        props.put("radius", strEnum(List.copyOf(DesignCatalog.RADII.keySet())));
        props.put("coverPhotoId", str());
        props.put("aboutPhotoId", str());
        props.put("photoOrder", arr(str()));
        props.put("sectionOrder", arr(strEnum(DesignCatalog.SECTIONS)));
        props.put("reason", str());
        return obj(props, List.of("look", "accent", "displayFont", "heroStyle", "galleryLayout", "radius", "sectionOrder", "reason"));
    }
}
