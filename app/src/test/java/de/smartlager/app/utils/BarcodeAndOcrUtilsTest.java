package de.smartlager.app.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import de.smartlager.app.model.MhdEntry;
import org.junit.Test;

public class BarcodeAndOcrUtilsTest {
    @Test
    public void barcodeMatchesIgnoresWhitespaceAndLeadingZeroEan13() {
        assertTrue(BarcodeUtils.matches("400123456789", "0400123456789"));
        assertTrue(BarcodeUtils.matches("0400123456789", "400-123 456789"));
        assertFalse(BarcodeUtils.matches("", "400123456789"));
        assertFalse(BarcodeUtils.matches(null, "400123456789"));
    }

    @Test
    public void ocrFindDateInTextParsesValidDatesAndRejectsInvalidOnes() {
        assertEquals("25.12.2026", OcrUtils.findDateInText("MHD 25.12.2026"));
        assertEquals("05.03.2027", OcrUtils.findDateInText("Best before 05.03.27"));
        assertEquals("31.10.2026", OcrUtils.findDateInText("Exp: 2026-10-31"));
        assertEquals("01.08.2027", OcrUtils.findDateInText("08/2027"));
        assertNull(OcrUtils.findDateInText("99.99.2026"));
        assertNull(OcrUtils.findDateInText("no date here"));
    }

    @Test
    public void mhdEntryFormatsIsoDatesToGermanFormat() {
        MhdEntry entry = new MhdEntry(1, "500g", "2026-12-31", 2, "Kühlschrank", "123456");
        assertEquals("31.12.2026", entry.mhd);
        assertEquals("500g", entry.variant);
        assertEquals("Kühlschrank", entry.lagerort);
        assertEquals(2, entry.menge);
    }
}
