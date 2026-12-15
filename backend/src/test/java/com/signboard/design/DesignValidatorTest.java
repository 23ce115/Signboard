package com.signboard.design;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DesignValidatorTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final DesignValidator.Context CAFE = new DesignValidator.Context("Cafe", List.of(11L, 12L, 13L, 14L, 15L), List.of(21L));

    private static JsonNode json(String s) throws Exception {
        return JSON.readTree(s);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, String> palette(Map<String, Object> d) {
        return (Map<String, String>) d.get("palette");
    }

    @Test
    void keepsAValidPick() throws Exception {
        Map<String, Object> d = DesignValidator.validate(json("""
                {"look":"garden","accent":"plum","displayFont":"Fraunces","heroStyle":"overlay","galleryLayout":"mosaic",
                 "radius":"round","coverPhotoId":"13","aboutPhotoId":"21","photoOrder":["13","11"],
                 "sectionOrder":["menu","about","gallery"],"reason":"A bakery."}"""), CAFE);
        assertEquals("garden", d.get("look"));
        assertEquals("plum", d.get("accent"));
        assertEquals("#7A2B56", palette(d).get("accent"));
        assertEquals(Map.of("display", "Fraunces", "body", "Hanken Grotesk"), d.get("fonts"));
        assertEquals("overlay", d.get("heroStyle"));
        assertEquals("mosaic", d.get("galleryLayout"));
        assertEquals(14, d.get("radiusPx"));
        assertEquals(13L, d.get("coverPhotoId"));
        assertEquals(21L, d.get("aboutPhotoId"));
        assertEquals(List.of(13L, 11L, 12L, 14L, 15L), d.get("photoOrder"));
        assertEquals(List.of("menu", "about", "gallery", "team", "contact"), d.get("sectionOrder"));
        assertEquals("ai", d.get("source"));
        assertEquals(List.of(), d.get("fixes"));
    }

    @Test
    void replacesAnythingOutsideTheWhitelists() throws Exception {
        Map<String, Object> d = DesignValidator.validate(json("""
                {"look":"neon-cyberpunk","accent":"hotpink","displayFont":"Comic Sans MS","heroStyle":"parallax",
                 "galleryLayout":"carousel","radius":"blob","sectionOrder":["hero","pricing","contact","about"]}"""), CAFE);
        assertEquals("cellar", d.get("look"), "a cafe falls back to the Cellar look by keyword");
        assertEquals("rose", d.get("accent"));
        assertEquals("Young Serif", ((Map<?, ?>) d.get("fonts")).get("display"));
        assertTrue(DesignCatalog.HERO_STYLES.contains((String) d.get("heroStyle")));
        assertEquals("grid", d.get("galleryLayout"));
        assertEquals("round", d.get("radius"));
        assertEquals(List.of("about", "menu", "gallery", "team", "contact"), d.get("sectionOrder"),
                "unknown sections dropped, contact moved to the end");
        assertFalse(((List<?>) d.get("fixes")).isEmpty());
    }

    @Test
    void accentMustBelongToTheChosenLook() throws Exception {
        // "ochre" exists, but only in Cellar.
        Map<String, Object> d = DesignValidator.validate(json("{\"look\":\"notice\",\"accent\":\"ochre\"}"), CAFE);
        assertEquals("teal", d.get("accent"));
    }

    @Test
    void ignoresPhotoIdsThatAreNotThisSitesPhotos() throws Exception {
        Map<String, Object> d = DesignValidator.validate(json("""
                {"look":"cellar","coverPhotoId":"999","aboutPhotoId":"999","photoOrder":["999","12","12","abc"]}"""), CAFE);
        assertEquals(12L, d.get("coverPhotoId"), "falls back to the best-ranked real photo");
        assertEquals(List.of(12L, 11L, 13L, 14L, 15L), d.get("photoOrder"), "no strangers, no duplicates, nothing lost");
        assertNotEquals(d.get("coverPhotoId"), d.get("aboutPhotoId"));
    }

    @Test
    void aPhotoHeroNeedsAPhoto() throws Exception {
        var noPhotos = new DesignValidator.Context("Repair shop", List.of(), List.of());
        Map<String, Object> d = DesignValidator.validate(json("{\"look\":\"notice\",\"heroStyle\":\"overlay\",\"galleryLayout\":\"mosaic\"}"), noPhotos);
        assertEquals("center", d.get("heroStyle"));
        assertNull(d.get("coverPhotoId"));
        assertNull(d.get("aboutPhotoId"));
        assertEquals("strip", d.get("galleryLayout"), "a mosaic needs five photos");
    }

    @Test
    void noAnswerAtAllStillGivesACompleteDesign() {
        Map<String, Object> d = DesignValidator.validate(null, new DesignValidator.Context("Hardware store", List.of(1L), List.of()));
        assertEquals("workshop", d.get("look"));
        assertEquals("fallback", d.get("source"));
        assertEquals(1L, d.get("coverPhotoId"));
        assertNotNull(palette(d).get("accentText"));
    }

    @Test
    void everyLookAndAccentPassesContrast() {
        for (DesignCatalog.Look look : DesignCatalog.LOOKS) {
            for (DesignCatalog.Accent a : look.accents()) {
                List<String> fixes = new ArrayList<>();
                Map<String, String> p = DesignValidator.palette(look, a, fixes);
                String where = look.id() + "/" + a.id();
                assertEquals(List.of(), fixes, where + " needed fixes");
                assertTrue(Contrast.ratio(p.get("ink"), p.get("paper")) >= 7, where + " ink");
                assertTrue(Contrast.ratio(p.get("muted"), p.get("paper2")) >= Contrast.TEXT, where + " muted");
                assertTrue(Contrast.ratio(p.get("accentInk"), p.get("accent")) >= Contrast.TEXT, where + " text on accent");
                assertTrue(Contrast.ratio(p.get("accentText"), p.get("paper")) >= Contrast.TEXT, where + " accent as text");
                assertTrue(Contrast.ratio(p.get("focus"), p.get("paper")) >= Contrast.UI, where + " focus ring");
            }
        }
    }

    @Test
    void anUnreadableAccentFallsBackToReadableColours() {
        DesignCatalog.Look look = DesignCatalog.look("notice");
        List<String> fixes = new ArrayList<>();
        // Pale yellow with white text: unreadable. Code must swap the text to the ink and keep links in ink.
        Map<String, String> p = DesignValidator.palette(look, new DesignCatalog.Accent("x", "X", "#FFF59D", "#FFFFFF"), fixes);
        assertEquals("#0D0D0D", p.get("accentInk"));
        assertEquals("#0D0D0D", p.get("accentText"));
        assertEquals("#0D0D0D", p.get("focus"));
        assertFalse(fixes.isEmpty());

        fixes.clear();
        Map<String, String> bad = DesignValidator.palette(look, new DesignCatalog.Accent("x", "X", "red", "#FFFFFF"), fixes);
        assertEquals("#0D0D0D", bad.get("accent"), "a value that is not hex never reaches the page");
    }

    @Test
    void picksALookFromTheBusinessType() {
        assertEquals("stall", DesignCatalog.lookForBusinessType("Chaat and pani puri stall"));
        assertEquals("garden", DesignCatalog.lookForBusinessType("Bakery and cafe"));
        assertEquals("cellar", DesignCatalog.lookForBusinessType("North Indian restaurant"));
        assertEquals("clinic", DesignCatalog.lookForBusinessType("Dental clinic"));
        assertEquals("atelier", DesignCatalog.lookForBusinessType("Barber shop"));
        assertEquals("workshop", DesignCatalog.lookForBusinessType("Auto repair garage"));
        assertEquals("cellar", DesignCatalog.lookForBusinessType("Steakhouse"), "\"tea\" inside a word is not tea");
        assertEquals("notice", DesignCatalog.lookForBusinessType("Chartered accountant"));
        assertEquals("notice", DesignCatalog.lookForBusinessType(null));
    }
}
