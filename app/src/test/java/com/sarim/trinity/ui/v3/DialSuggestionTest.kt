package com.sarim.trinity.ui.v3

import com.sarim.trinity.data.Person
import com.sarim.trinity.data.PhoneEntry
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
        assertEquals(
            matches.map { it.first.id }.toSet(),
            dialContactSuggestions("+499", people).map { it.first.id }.toSet(),
        )
    }

    @Test
    fun contactSuggestions_areSuppressedForServiceCodes() {
        val people = listOf(
            Person(id = 1L, name = "Ali", number = "03004991111"),
        )

        assertTrue(dialContactSuggestions("*499#", people).isEmpty())
        assertTrue(dialContactSuggestions("*747#", people).isEmpty())
    }

    @Test
    fun suggestionNumber_usesMatchingStoredNumberInsteadOfPrimary() {
        val person = Person(
            id = 1L,
            name = "House",
            number = "03000000449",
            numbers = listOf(
                PhoneEntry("03000000449", "HOME"),
                PhoneEntry("03000000499", "WORK"),
            ),
        )

        // The name does not encode 499; the second stored number does.
        assertTrue(dialContactSuggestions("499", listOf(person)).isNotEmpty())
        assertEquals("03000000499", dialSuggestionNumber("499", person))
    }

    @Test
    fun suggestionNumber_keepsPrimaryWhenOnlyTheNameMatches() {
        val person = Person(id = 2L, name = "Gwyn", number = "03001112222")

        assertTrue(dialContactSuggestions("499", listOf(person)).isNotEmpty())
        assertEquals("03001112222", dialSuggestionNumber("499", person))
    }

    @Test
    fun suggestionNumber_prefersPrimaryWhenNumbersScoreEqually() {
        val person = Person(
            id = 3L,
            name = "House",
            number = "03004990000",
            numbers = listOf(
                PhoneEntry("03009994900"),
                PhoneEntry("03004990000"),
            ),
        )

        assertEquals("03004990000", dialSuggestionNumber("499", person))
    }
}
