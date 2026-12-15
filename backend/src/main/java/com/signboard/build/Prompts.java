package com.signboard.build;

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

    static final String COPY_SYSTEM = """
            You write short, warm, specific website wording for a small local business.
            Rules:
            - Always use the business name exactly as given, with the same spelling and capitals.
            - Use only the facts provided. Do not invent awards, years, history, staff names, numbers or promises.
            - Never include phone numbers, email addresses, street addresses, opening hours, web addresses or prices.
              The website shows those separately.
            - Plain, confident language. No hashtags or emojis.""";

    static String copy(Map<String, Object> ctx) {
        StringBuilder sb = new StringBuilder("Write the website wording for this business.\n\n");
        ctx.forEach((k, v) -> sb.append(k).append(": ").append(v).append('\n'));
        sb.append("""

                Fields:
                - heroHeadline: up to 8 words, specific to this business.
                - heroSubheadline: one sentence, up to 20 words.
                - aboutHeading: up to 5 words.
                - aboutText: 2 short paragraphs, up to 110 words in total.
                - menuTitle: 1 to 3 words naming the menu, product or price section, suited to the business type
                  (for example "Menu" for a cafe, "Price List" for a shop, "Services & Rates" for a service business).
                  It is also the navigation label.
                - contactHeading: 2 to 3 words suited to how customers reach this business
                  (for example "Visit us" for a cafe or shop people walk into, "Contact us" for an office or service).
                - galleryHeading: up to 4 words.
                - teamHeading: up to 4 words.""");
        return sb.toString();
    }

    static final List<String> COPY_FIELDS = List.of("heroHeadline", "heroSubheadline", "aboutHeading", "aboutText",
            "menuTitle", "contactHeading", "galleryHeading", "teamHeading");

    static Map<String, Object> copySchema(List<String> fields) {
        Map<String, Object> props = new java.util.LinkedHashMap<>();
        for (String f : fields) props.put(f, str());
        return obj(props, fields);
    }
}
