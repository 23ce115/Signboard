package com.signboard.design;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ContrastTest {

    @Test
    void blackOnWhiteIs21() {
        assertEquals(21.0, Contrast.ratio("#000000", "#FFFFFF"), 0.01);
        assertEquals(1.0, Contrast.ratio("#777777", "#777777"), 0.001);
    }

    @Test
    void knownPairs() {
        assertEquals(4.48, Contrast.ratio("#777777", "#FFFFFF"), 0.02); // the classic just-fails grey
        assertEquals(Contrast.ratio("#123456", "#FEDCBA"), Contrast.ratio("#FEDCBA", "#123456"), 1e-9);
    }

    @Test
    void normalisesHex() {
        assertEquals("#1F6A19", Contrast.normalise("1f6a19"));
        assertEquals("#1F6A19", Contrast.normalise(" #1F6A19 "));
        assertNull(Contrast.normalise("#1F6A1"));
        assertNull(Contrast.normalise("green"));
        assertNull(Contrast.normalise("#GGGGGG"));
        assertNull(Contrast.normalise(null));
    }
}
