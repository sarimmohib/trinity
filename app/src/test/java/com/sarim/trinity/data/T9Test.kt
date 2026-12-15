package com.sarim.trinity.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class T9Test {

    @Test
    fun encode_mapsLettersDigitsAndAccents() {
        assertEquals("2545426", T9.encode("Ali Khan"))
        assertEquals("5673", T9.encode("José"))
        assertEquals("727462", T9.encode("Sarim2"))
    }

    @Test
    fun matchName_ranksPrefixOverWordBoundaryOverInitialsOverSubstring() {
        val prefix = T9.matchName("254", "Ali Khan")
        val boundary = T9.matchName("542", "Ali Khan")
        val initials = T9.matchName("57", "John Smith")
        val substring = T9.matchName("646", "John")

        assertNotNull(prefix)
        assertNotNull(boundary)
        assertNotNull(initials)
        assertNotNull(substring)

        assertTrue(prefix!!.score > boundary!!.score)
        assertTrue(boundary.score > initials!!.score)
        assertTrue(initials.score > substring!!.score)

        assertEquals(setOf(0, 1, 2), prefix.nameMatchIndices)
        assertEquals(setOf(4, 5, 6), boundary.nameMatchIndices)
        assertEquals(setOf(0, 5), initials.nameMatchIndices)
        assertEquals(setOf(1, 2, 3), substring.nameMatchIndices)
    }

    @Test
    fun matchName_rejectsZeroAndOne() {
        assertNull(T9.matchName("0300", "Ali Khan"))
        assertNull(T9.matchName("123", "Ali Khan"))
    }

    @Test
    fun filterContacts_ordersExactNumberAboveNamePrefixAndStarredBreaksTies() {
        val people = listOf(
            Person(id = 1L, name = "Ali Raza", number = "03001112222", starred = false),
            Person(id = 2L, name = "Ali Khan", number = "03003334444", starred = true),
            Person(id = 3L, name = "Zaid", number = "03005556666", numbers = emptyList()),
        )
        val t9Hits = T9.filterContacts("254", people)
        assertEquals(listOf(2L, 1L), t9Hits.map { it.first.id })

        val numHits = T9.filterContacts("5556666", people)
        assertEquals(listOf(3L), numHits.map { it.first.id })
        assertEquals(T9.SCORE_EXACT_NUMBER, numHits.first().second.score)
    }

    @Test
    fun filterCalls_ranksByScoreThenNewestFirst() {
        val calls = listOf(
            call(1L, "Ali", "03001112222", 100L),
            call(2L, "Alicia", "03003334444", 300L),
            call(3L, "Bob Ali", "03005556666", 500L),
        )
        assertEquals(listOf(2L, 1L, 3L), T9.filterCalls("254", calls).map { it.first.id })
    }

    private fun call(id: Long, name: String, number: String, date: Long) = CallEntry(
        id = id,
        number = number,
        name = name,
        outgoing = false,
        missed = false,
        date = date,
        durationSeconds = 0L,
        rule = null,
    )
}
