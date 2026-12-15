package com.signboard.build;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TextTidyTest {

    @Test
    void capitalisesItemNamesButKeepsAcronyms() {
        assertEquals("Masala Chai", TextTidy.itemName("masala chai"));
        assertEquals("Fish and Chips", TextTidy.itemName("fish and chips"));
        assertEquals("BBQ Chicken Wrap", TextTidy.itemName("BBQ chicken  wrap"));
        assertEquals("And More", TextTidy.itemName("and more"), "first word is always capitalised");
    }

    @Test
    void normalisesUnits() {
        assertEquals("Basmati Rice 5 kg", TextTidy.itemName("basmati rice 5 Kg"));
        assertEquals("₹120 / kg", TextTidy.price("₹120 / KG"));
        assertEquals("Paneer 250 g", TextTidy.itemName("paneer 250 Gms"));
        assertEquals("Kgf Special", TextTidy.itemName("kgf special"), "words that only start like a unit are untouched");
    }

    @Test
    void categoriesAreTidiedMergedAndOrdered() {
        var menu = TextTidy.menu(List.of(
                new TextTidy.Section("OTHERS", List.of(new TextTidy.Item("water", "1", ""))),
                new TextTidy.Section("HOT DRINKS", List.of(new TextTidy.Item("tea", "2", ""))),
                new TextTidy.Section("hot drinks", List.of(new TextTidy.Item("coffee", "3", ""), new TextTidy.Item("Tea", "2", ""))),
                new TextTidy.Section("Empty", List.of())));
        assertEquals(List.of("Hot Drinks", "Others"), menu.stream().map(TextTidy.Section::title).toList());
        assertEquals(List.of("Tea", "Coffee"), menu.get(0).items().stream().map(TextTidy.Item::name).toList());
    }
}
