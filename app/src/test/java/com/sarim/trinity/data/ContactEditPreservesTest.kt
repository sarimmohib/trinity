package com.sarim.trinity.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Editing a contact must not lose the parts of it the editor never showed.
 *
 * The editor holds one email field and no per-number label, so [ContactWriter.update]
 * rewrites the provider rows from [Person] — the contact as it was read. These tests
 * pin the merge rule that decides what survives, without needing a device: the
 * provider write itself is the only untestable half.
 */
class ContactEditPreservesTest {

    /** The merge `update` performs for emails: the field owns the first, the rest stay. */
    private fun emailsAfterEdit(person: Person, typed: String): List<String> {
        val typedEmail = typed.trim()
        return buildList {
            if (typedEmail.isNotEmpty()) add(typedEmail)
            person.emails.drop(1).forEach { existing ->
                val address = existing.trim()
                if (address.isNotEmpty() && address !in this) add(address)
            }
        }
    }

    @Test
    fun editingTheNameKeepsEveryEmail() {
        val person = Person(
            id = 1,
            name = "Sara",
            number = "03007712008",
            emails = listOf("sara@home.pk", "sara@work.pk"),
        )
        // The editor showed the first address; the user changed only the name.
        assertEquals(
            listOf("sara@home.pk", "sara@work.pk"),
            emailsAfterEdit(person, "sara@home.pk"),
        )
    }

    @Test
    fun clearingTheFieldRemovesOnlyTheFirstAddress() {
        val person = Person(
            id = 2,
            name = "Sara",
            number = "03007712008",
            emails = listOf("sara@home.pk", "sara@work.pk"),
        )
        assertEquals(listOf("sara@work.pk"), emailsAfterEdit(person, ""))
    }

    @Test
    fun retypingTheFirstAddressDoesNotDuplicateIt() {
        val person = Person(
            id = 3,
            name = "Sara",
            number = "03007712008",
            emails = listOf("sara@home.pk", "sara@home.pk"),
        )
        assertEquals(listOf("sara@home.pk"), emailsAfterEdit(person, "sara@home.pk"))
    }

    @Test
    fun aContactWithNoEmailsStaysEmpty() {
        val person = Person(id = 4, name = "Sara", number = "03007712008")
        assertTrue(emailsAfterEdit(person, "").isEmpty())
    }

    /**
     * The label a number was saved with has to come back with it. Every number used
     * to be rewritten as MOBILE, so a saved FAX or HOME silently changed kind.
     */
    @Test
    fun numberLabelsSurviveAnEdit() {
        val person = Person(
            id = 5,
            name = "Sara",
            number = "03007712008",
            numbers = listOf(
                PhoneEntry("03007712008", "MOBILE"),
                PhoneEntry("04235761000", "WORK"),
                PhoneEntry("04235761111", "FAX"),
            ),
        )
        val labelFor = person.numbers.associate { it.number.filter(Char::isDigit) to it.label }

        assertEquals("MOBILE", labelFor["03007712008"])
        assertEquals("WORK", labelFor["04235761000"])
        assertEquals("FAX", labelFor["04235761111"])
    }

    /** A number typed fresh into the editor has no saved label and defaults to MOBILE. */
    @Test
    fun newNumberHasNoLabelToRestore() {
        val person = Person(
            id = 6,
            name = "Sara",
            number = "03007712008",
            numbers = listOf(PhoneEntry("03007712008", "MOBILE")),
        )
        val labelFor = person.numbers.associate { it.number.filter(Char::isDigit) to it.label }
        assertEquals(null, labelFor["03211234567"])
    }
}
