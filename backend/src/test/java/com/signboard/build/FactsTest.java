package com.signboard.build;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FactsTest {

    @Test
    void phoneMustReallyBeInTheSource() {
        String src = "Call us on 0113 496 0000 any time.";
        assertTrue(Facts.appearsIn("phone", "+44 113 496 0000", src));
        assertFalse(Facts.appearsIn("phone", "0113 496 0999", src), "an invented number is rejected");
    }

    @Test
    void emailAndAddressChecks() {
        String src = "Email hello@rosa.co.uk. Find us at 12 High Street, Leeds.";
        assertTrue(Facts.appearsIn("email", "Hello@Rosa.co.uk", src));
        assertFalse(Facts.appearsIn("email", "info@rosa.co.uk", src));
        assertTrue(Facts.appearsIn("address", "12 High St, Leeds", src));
        assertFalse(Facts.appearsIn("address", "99 Park Lane, London", src));
    }

    @Test
    void pricesNeedTheirNumbersInTheSource() {
        String src = "Flat white | £3.20\nCroissant | £2,50";
        assertTrue(Facts.priceAppearsIn("£3.20", src));
        assertTrue(Facts.priceAppearsIn("2.50", src));
        assertFalse(Facts.priceAppearsIn("£3.50", src));
        assertFalse(Facts.priceAppearsIn("ask in store", src), "a price with no number is not kept");
    }
}
