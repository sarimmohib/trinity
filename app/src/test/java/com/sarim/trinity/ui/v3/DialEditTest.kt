package com.sarim.trinity.ui.v3

import org.junit.Assert.assertEquals
import org.junit.Test

/** Cursor editing for the dialer number field. */
class DialEditTest {

    @Test
    fun insertsAtTheCaretInsteadOfAlwaysAppending() {
        // "2345" with the caret between 3 and 4 is index 2.
        assertEquals("23945" to 3, dialInsert("2345", 2, "9"))
        assertEquals("92345" to 1, dialInsert("2345", 0, "9"))
        assertEquals("23459" to 5, dialInsert("2345", 4, "9"))
        // A caret one boundary further sits between 4 and 5.
        assertEquals("23495" to 4, dialInsert("2345", 3, "9"))
    }

    @Test
    fun backspaceRemovesTheDigitBeforeTheCaret() {
        // Caret after the 3: the 3 itself goes, not the last digit.
        assertEquals("245" to 1, dialBackspace("2345", 2))
        assertEquals("235" to 2, dialBackspace("2345", 3))
        assertEquals("345" to 0, dialBackspace("2345", 1))
        assertEquals("234" to 3, dialBackspace("2345", 4))
    }

    @Test
    fun backspaceAtTheStartDeletesNothing() {
        assertEquals("2345" to 0, dialBackspace("2345", 0))
        assertEquals("" to 0, dialBackspace("", 0))
    }

    @Test
    fun outOfRangeCaretsClampAndOnlyDialCharactersAreInserted() {
        assertEquals("2349" to 4, dialInsert("234", 99, "9"))
        assertEquals("9234" to 1, dialInsert("234", -5, "9"))
        assertEquals("29345" to 2, dialInsert("2345", 1, "a9b"))
        assertEquals("2+345" to 2, dialInsert("2345", 1, "+"))
        assertEquals("23" to 2, dialBackspace("234", 99))
    }

    @Test
    fun serviceCodeSymbolsAreDialCharacters() {
        // USSD and MMI codes must survive the keypad filter and caret edits.
        assertEquals("*747#" to 5, dialInsert("", 0, "*747#"))
        assertEquals("*#06#" to 5, dialInsert("", 0, "*#06#"))
        assertEquals("*2244#" to 6, dialInsert("", 0, "*2244#"))
        assertEquals("*7#47" to 3, dialInsert("*747", 2, "#"))
        assertEquals("*747#" to 5, dialInsert("*747", 4, "#"))
        assertEquals("*74#" to 3, dialBackspace("*747#", 4))
    }
}
