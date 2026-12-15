package com.signboard.build;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CopySanitizerTest {

    @Test
    void stripsContactDetailsAndPricesFromAiText() {
        String out = CopySanitizer.clean("Call 0113 496 0000 or email hi@x.com. Coffee from £2.50 at www.x.com!",
                500, "Rosa Bakery", List.of());
        assertFalse(out.contains("0113"));
        assertFalse(out.contains("@"));
        assertFalse(out.contains("2.50"));
        assertFalse(out.contains("www"));
    }

    @Test
    void dropsWholeSentencesThatCarriedDetails() {
        String out = CopySanitizer.clean("We bake by hand. Loaves from £4.50. Come early!", 500, "X", List.of());
        assertEquals("We bake by hand. Come early!", out);
    }

    @Test
    void usesTheExactNameTheOwnerTyped() {
        String out = CopySanitizer.clean("Welcome to Rosas Bakery Ltd in Leeds.", 500, "Rosa Bakery",
                List.of("Rosas Bakery Ltd"));
        assertEquals("Welcome to Rosa Bakery in Leeds.", out);
    }

    @Test
    void limitsLength() {
        String out = CopySanitizer.clean("word ".repeat(100), 40, "X", List.of());
        assertTrue(out.length() <= 41);
        assertTrue(out.endsWith("…"));
    }
}
