package com.sarim.trinity.ui.v3

import com.sarim.trinity.data.Person
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DialSuggestionTest {

    @Test
    fun suggestionQuery_acceptsDigitsAndLeadingPlus() {
        assertEquals("499", dialSuggestionQuery("499"))
        assertEquals("+923001234567", dialSuggestionQuery("+923001234567"))
    }

    @Test
    fun suggestionQuery_skipsServiceCodesAndIncompleteInput() {
        assertNull(dialSuggestionQuery(""))
        assertNull(dialSuggestionQuery("+"))
        assertNull(dialSuggestionQuery("*747#"))
        assertNull(dialSuggestionQuery("*499"))
        assertNull(dialSuggestionQuery("4#9"))
        assertNull(dialSuggestionQuery("4+99"))
    }

    @Test
    fun contactSuggestions_returnsEveryMatchingContact() {
        val people = (1..6).map { i ->
            Person(id = i.toLong(), name = "Contact $i", number = "0300499${1000 + i}")
        } + listOf(
            // Matches by T9 name ("Gwyn" -> 4996) even though the number does not contain 499.
            Person(id = 7L, name = "Gwyn", number = "03001112222"),
            // Matches neither the name nor the number.
            Person(id = 8L, name = "Alice", number = "03002223333"),
        )

        val matches = dialContactSuggestions("499", people)

        assertEquals(setOf(1L, 2L, 3L, 4L, 5L, 6L, 7L), matches.map { it.first.id }.toSet())
        assertEquals(7, matches.size)
        assertTrue(dialContactSuggestions("+499", people).map { it.first.id }.toSet() == matches.map { it.first.id }.toSet())
    }

    @Test
    fun contactSuggestions_areSuppressedForServiceCodes() {
        val people = listOf(
            Person(id = 1L, name = "Ali", number = "03004991111"),
        )

        assertTrue(dialContactSuggestions("*499#", people).isEmpty())
        assertTrue(dialContactSuggestions("*747#", people).isEmpty())
    }
}
