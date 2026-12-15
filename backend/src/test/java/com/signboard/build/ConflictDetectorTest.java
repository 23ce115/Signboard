package com.signboard.build;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ConflictDetectorTest {

    private static Candidate c(String value, String... sources) {
        return new Candidate(value, List.of(sources));
    }

    @Test
    void samePhoneWrittenDifferentlyIsNotAConflict() {
        var r = ConflictDetector.detect(Map.of("phone", List.of(
                c("+91 98250 12345", "Web research (justdial.com)"),
                c("098250-12345", "Your notes"))));
        assertTrue(r.conflicts().isEmpty());
        assertEquals("+91 98250 12345", r.agreed().get("phone").value(), "keeps the longest spelling");
        assertEquals(List.of("Web research (justdial.com)", "Your notes"), r.agreed().get("phone").sources());
    }

    @Test
    void differentPhonesFromDifferentSourcesMustBeAsked() {
        var r = ConflictDetector.detect(Map.of("phone", List.of(
                c("0113 496 0000", "Your notes"),
                c("0113 496 0999", "Web research"))));
        assertEquals(1, r.conflicts().size());
        assertEquals("phone", r.conflicts().get(0).field());
        assertEquals(2, r.conflicts().get(0).options().size());
        assertFalse(r.agreed().containsKey("phone"));
    }

    @Test
    void twoNumbersInTheOwnersOwnNotesAreNotADisagreement() {
        var r = ConflictDetector.detect(Map.of("phone", List.of(
                c("0113 496 0000", "Your notes"),
                c("07700 900123", "Your notes"))));
        assertTrue(r.conflicts().isEmpty());
        assertEquals("0113 496 0000", r.agreed().get("phone").value());
    }

    @Test
    void shortAndFullAddressAreTheSamePlace() {
        var r = ConflictDetector.detect(Map.of("address", List.of(
                c("12 High St, Leeds", "Your notes"),
                c("12 High Street, Leeds LS1 4AB", "Web research"))));
        assertTrue(r.conflicts().isEmpty());
        assertEquals("12 High Street, Leeds LS1 4AB", r.agreed().get("address").value());
    }

    @Test
    void differentAddressesConflict() {
        var r = ConflictDetector.detect(Map.of("address", List.of(
                c("12 High Street, Leeds", "Your notes"),
                c("40 Station Road, Leeds", "Web research"))));
        assertEquals(1, r.conflicts().size());
    }

    @Test
    void websitesIgnoreSchemeAndWww() {
        var r = ConflictDetector.detect(Map.of("website", List.of(
                c("https://www.rosabakery.co.uk/", "Web research"),
                c("rosabakery.co.uk", "Your links"))));
        assertTrue(r.conflicts().isEmpty());
    }

    @Test
    void emptyFieldsAreSimplyMissing() {
        var r = ConflictDetector.detect(Map.of());
        assertTrue(r.agreed().isEmpty());
        assertTrue(r.conflicts().isEmpty());
    }
}
