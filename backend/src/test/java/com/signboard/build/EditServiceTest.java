package com.signboard.build;

import com.signboard.common.ApiException;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class EditServiceTest {

    @Test
    void ownerCopyIsPlainTextAndBlankHeadingsFallBack() {
        Map<String, String> in = new LinkedHashMap<>();
        in.put("heroHeadline", "  Fresh   bread\nevery morning ");
        in.put("aboutText", "First line.\n\n\n\nSecond  line.\u0007");
        in.put("menuTitle", "   ");
        in.put("heroSubheadline", "");
        Map<String, String> out = EditService.ownerCopy(in, "Bake House");
        assertEquals("Fresh bread every morning", out.get("heroHeadline"));
        assertEquals("First line.\n\nSecond line.", out.get("aboutText"));
        assertEquals("Menu", out.get("menuTitle"));
        assertEquals("", out.get("heroSubheadline"));
        assertEquals("Bake House", EditService.ownerCopy(Map.of("heroHeadline", " "), "Bake House").get("heroHeadline"));
    }

    @Test
    void ownerCopyRejectsUnknownFieldsAndOverlongText() {
        assertThrows(ApiException.class, () -> EditService.ownerCopy(Map.of("price", "10"), "X"));
        assertThrows(ApiException.class, () -> EditService.ownerCopy(Map.of("menuTitle", "x".repeat(41)), "X"));
    }

    @Test
    void ownerFactsAreCheckedButKeptAsTyped() {
        Map<String, String> out = EditService.ownerFacts(Map.of("phone", "+91 98765 43210", "email", "hi@bake.in", "address", ""));
        assertEquals("+91 98765 43210", out.get("phone"));
        assertEquals("", out.get("address"));
        assertThrows(ApiException.class, () -> EditService.ownerFacts(Map.of("phone", "call me")));
        assertThrows(ApiException.class, () -> EditService.ownerFacts(Map.of("email", "not an email")));
        assertThrows(ApiException.class, () -> EditService.ownerFacts(Map.of("menu", "anything")));
    }

    @Test
    void sectionOrderKeepsContactLastAndFillsGaps() {
        assertEquals(List.of("menu", "about", "gallery", "team", "contact"),
                EditService.sectionOrder(List.of("contact", "menu", "about", "menu")));
        assertThrows(ApiException.class, () -> EditService.sectionOrder(List.of("hero")));
    }
}
