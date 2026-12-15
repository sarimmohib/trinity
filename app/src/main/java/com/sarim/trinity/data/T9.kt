package com.sarim.trinity.data

import java.text.Normalizer

/** Result of matching a digit query against a contact or call entry. */
data class T9Match(
    val score: Int,
    /** Character positions in the display name matched by T9, for UI highlighting. */
    val nameMatchIndices: Set<Int> = emptySet(),
    /** True when the digit query matched one of the entry's phone numbers. */
    val matchedNumber: Boolean = false,
)

/**
 * Pure-JVM ITU E.161 (T9) keypad matching for the dialpad, call log, contacts and search.
 * Accented Latin letters are decomposed before mapping so names like "José" match "5673".
 */
object T9 {

    const val SCORE_EXACT_NUMBER = 600
    const val SCORE_NAME_PREFIX = 500
    const val SCORE_WORD_BOUNDARY = 400
    const val SCORE_NUMBER_PREFIX = 350
    const val SCORE_INITIALS = 300
    const val SCORE_NAME_SUBSTRING = 200
    const val SCORE_NUMBER_SUBSTRING = 150

    /** Maps a single character to its keypad digit ('0'..'9'), or null for separators. */
    fun digitFor(ch: Char): Char? {
        if (ch in '0'..'9') return ch
        val ascii = asciiLetter(ch) ?: return null
        return when (ascii) {
            'a', 'b', 'c' -> '2'
            'd', 'e', 'f' -> '3'
            'g', 'h', 'i' -> '4'
            'j', 'k', 'l' -> '5'
            'm', 'n', 'o' -> '6'
            'p', 'q', 'r', 's' -> '7'
            't', 'u', 'v' -> '8'
            'w', 'x', 'y', 'z' -> '9'
            else -> null
        }
    }

    /** Encodes all letters and digits in [text] into a compact T9 digit sequence. */
    fun encode(text: String): String = buildString(text.length) {
        for (ch in text) {
            digitFor(ch)?.let { append(it) }
        }
    }

    /** True when [query] consists solely of T9 letter-bearing keypad digits ('2'..'9'). */
    fun isT9NameQuery(query: String): Boolean {
        val trimmed = query.trim()
        return trimmed.isNotEmpty() && trimmed.all { it in '2'..'9' }
    }

    /**
     * Matches a T9 digit query against [name] and returns the best score along with the
     * exact character indices in [name] that earned the match.
     */
    fun matchName(digitsQuery: String, name: String): T9Match? {
        if (!isT9NameQuery(digitsQuery) || name.isBlank()) return null
        val q = digitsQuery.trim()

        val encoded = StringBuilder(name.length)
        val charIndices = ArrayList<Int>(name.length)
        val wordStarts = ArrayList<Int>()
        var atWordStart = true

        for (i in name.indices) {
            val ch = name[i]
            val d = digitFor(ch)
            if (d != null) {
                if (atWordStart) {
                    wordStarts += encoded.length
                    atWordStart = false
                }
                encoded.append(d)
                charIndices += i
            } else {
                atWordStart = true
            }
        }

        if (encoded.isEmpty()) return null
        val code = encoded.toString()

        // Tier 1: Prefix of the full name.
        if (code.startsWith(q)) {
            return T9Match(
                score = SCORE_NAME_PREFIX,
                nameMatchIndices = (0 until q.length).mapTo(HashSet()) { charIndices[it] },
            )
        }

        // Tier 2: Prefix of any word inside the name.
        for (startPos in wordStarts) {
            if (startPos == 0) continue
            if (code.startsWith(q, startIndex = startPos)) {
                return T9Match(
                    score = SCORE_WORD_BOUNDARY,
                    nameMatchIndices = (startPos until startPos + q.length).mapTo(HashSet()) { charIndices[it] },
                )
            }
        }

        // Tier 3: Consecutive word initials (e.g., "25" -> "Ali Khan").
        if (q.length >= 2 && wordStarts.size >= q.length) {
            val initials = buildString(wordStarts.size) {
                wordStarts.forEach { append(code[it]) }
            }
            val at = initials.indexOf(q)
            if (at >= 0) {
                val matched = HashSet<Int>(q.length)
                for (offset in 0 until q.length) {
                    matched += charIndices[wordStarts[at + offset]]
                }
                return T9Match(score = SCORE_INITIALS, nameMatchIndices = matched)
            }
        }

        // Tier 4: Contiguous substring anywhere in the encoded name.
        val subAt = code.indexOf(q)
        if (subAt >= 0) {
            return T9Match(
                score = SCORE_NAME_SUBSTRING,
                nameMatchIndices = (subAt until subAt + q.length).mapTo(HashSet()) { charIndices[it] },
            )
        }

        return null
    }

    /** Scores a digit query against a phone number. */
    fun matchNumber(digitsQuery: String, number: String): Int {
        val q = digitsQuery.filter { it.isDigit() }
        if (q.isEmpty()) return 0
        val target = number.filter { it.isDigit() }
        if (target.isEmpty()) return 0

        if (q.length >= 5 && BlockMatcher.sameNumber(q, target)) return SCORE_EXACT_NUMBER
        if (target.startsWith(q)) return SCORE_NUMBER_PREFIX
        if (target.contains(q)) return SCORE_NUMBER_SUBSTRING
        return 0
    }

    /** Best T9 / number match for one contact across its name and every stored number. */
    fun rankContact(rawQuery: String, person: Person): T9Match? {
        val qDigits = rawQuery.filter { it.isDigit() }
        if (qDigits.isEmpty()) return null

        val numberScore = person.allNumbers.maxOfOrNull { matchNumber(qDigits, it.number) } ?: 0
        val nameMatch = matchName(qDigits, person.name)
        val best = maxOf(numberScore, nameMatch?.score ?: 0)
        if (best == 0) return null

        return T9Match(
            score = best,
            nameMatchIndices = nameMatch?.nameMatchIndices ?: emptySet(),
            matchedNumber = numberScore > 0,
        )
    }

    /** Best T9 / number match for one call-log entry. */
    fun rankCall(rawQuery: String, entry: CallEntry): T9Match? {
        val qDigits = rawQuery.filter { it.isDigit() }
        if (qDigits.isEmpty()) return null

        val numberScore = matchNumber(qDigits, entry.number)
        val nameMatch = entry.name?.let { matchName(qDigits, it) }
        val best = maxOf(numberScore, nameMatch?.score ?: 0)
        if (best == 0) return null

        return T9Match(
            score = best,
            nameMatchIndices = nameMatch?.nameMatchIndices ?: emptySet(),
            matchedNumber = numberScore > 0,
        )
    }

    /** Filters and ranks contacts for a dialpad digit sequence. */
    fun filterContacts(rawQuery: String, contacts: List<Person>): List<Pair<Person, T9Match>> =
        contacts.mapNotNull { person ->
            rankContact(rawQuery, person)?.let { person to it }
        }.sortedWith(
            compareByDescending<Pair<Person, T9Match>> { it.second.score }
                .thenByDescending { it.first.starred }
                .thenBy { it.first.name.lowercase() },
        )

    /** Filters and ranks recent calls for a dialpad digit sequence. */
    fun filterCalls(rawQuery: String, calls: List<CallEntry>): List<Pair<CallEntry, T9Match>> =
        calls.mapNotNull { entry ->
            rankCall(rawQuery, entry)?.let { entry to it }
        }.sortedWith(
            compareByDescending<Pair<CallEntry, T9Match>> { it.second.score }
                .thenByDescending { it.first.date },
        )

    private fun asciiLetter(ch: Char): Char? {
        val lower = ch.lowercaseChar()
        if (lower in 'a'..'z') return lower
        if (!ch.isLetter()) return null
        val decomposed = Normalizer.normalize(ch.toString(), Normalizer.Form.NFD)
        for (c in decomposed) {
            val l = c.lowercaseChar()
            if (l in 'a'..'z') return l
        }
        return null
    }
}
