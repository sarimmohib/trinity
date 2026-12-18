package com.sarim.trinity.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** Display formatting must not eat the symbols in USSD/MMI service codes. */
class ServiceCodeTest {

    @Test
    fun serviceCodesAreShownExactlyAsTyped() {
        assertEquals("*747#", formatNumber("*747#"))
        assertEquals("*#06#", formatNumber("*#06#"))
        assertEquals("*2244#", formatNumber("*2244#"))
        assertEquals("#31#", formatNumber("#31#"))
    }

    @Test
    fun theCallLabelKeepsTheWholeCode() {
        // This is the exact text the CALL button uses for a code.
        assertEquals(
            "CALL · *747#",
            "CALL · " + formatNumber("*747#"),
        )
    }

    @Test
    fun whitespaceIsTrimmedButSymbolsStay() {
        assertEquals("*747#", formatNumber("  *747#  "))
        assertEquals("*#06#", formatNumber("\t*#06#\n"))
    }

    @Test
    fun ordinaryNumbersAreStillGrouped() {
        assertEquals("0300 771 2008", formatNumber("03007712008"))
        assertEquals("123", formatNumber("123"))
    }
}
