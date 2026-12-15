package com.signboard.build;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CopyRulesTest {

    @Test
    void plainPunctuation() {
        assertEquals("Fresh bread every morning, baked here.", CopyRules.tidy("Fresh bread every morning — baked here!", "X"));
        assertEquals("Open late. Come in.", CopyRules.tidy("Open late!! Come in!", "X"));
        assertEquals("The best dosa", CopyRules.tidy("The BEST dosa", "X"));
        assertEquals("Lunch at SAGAR RATNA", CopyRules.tidy("Lunch at SAGAR RATNA", "SAGAR RATNA"), "the owner's own capitals stay");
    }

    @Test
    void findsGeneratedPhrases() {
        Map<String, String> copy = new LinkedHashMap<>();
        copy.put("heroHeadline", "Welcome to Rosa Bakery");
        copy.put("aboutText", "Nestled in the heart of Leeds, a hidden gem for bread lovers.");
        copy.put("menuTitle", "Menu");
        List<String> v = CopyRules.violations(copy, "Rosa Bakery");
        assertTrue(v.contains("heroHeadline: \"welcome to\""));
        assertTrue(v.contains("aboutText: \"nestled\""));
        assertTrue(v.contains("aboutText: \"in the heart of\""));
        assertTrue(v.contains("aboutText: \"hidden gem\""));
        assertEquals(4, v.size());
    }

    @Test
    void theOwnersNameIsNeverAViolation() {
        Map<String, String> copy = Map.of("heroHeadline", "Hidden Gem Cafe, open from seven");
        assertEquals(List.of(), CopyRules.violations(copy, "Hidden Gem Cafe"));
    }

    @Test
    void wholeWordsOnly() {
        assertEquals(List.of(), CopyRules.violations(Map.of("aboutText", "We repair havenware and realms of paper."), "X"),
                "words that only contain a banned word are fine");
    }

    @Test
    void longHeadlinesAreFlagged() {
        List<String> v = CopyRules.violations(Map.of("heroHeadline", "Hot fresh bread and cakes baked every single morning here"), "X");
        assertEquals(List.of("heroHeadline: longer than 7 words"), v);
    }
}
