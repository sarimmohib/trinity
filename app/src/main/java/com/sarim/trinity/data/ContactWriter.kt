package com.sarim.trinity.data

import android.content.ContentProviderOperation
import android.content.ContentUris
import android.content.Context
import android.provider.ContactsContract

/** Writes to the phone's own contacts provider. No private store. */
object ContactWriter {

    /**
     * Creates a contact with every number given. Returns the new contact id, or
     * null when the provider refused the write.
     */
    fun save(context: Context, name: String, numbers: List<String>, email: String): Long? {
        val clean = numbers.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (name.isBlank() && clean.isEmpty()) return null
        val ops = ArrayList<ContentProviderOperation>()
        ops.add(
            ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null)
                .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null)
                .build(),
        )
        if (name.isNotBlank()) {
            ops.add(nameInsert(name.trim()))
        }
        clean.forEach { number -> ops.add(phoneInsert(number)) }
        if (email.isNotBlank()) {
            ops.add(emailInsert(email.trim()))
        }
        return runCatching {
            val results = context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
            results.firstOrNull()?.uri?.let { android.content.ContentUris.parseId(it) }
        }.getOrNull()
    }

    /**
     * Rewrites one contact's name, numbers and email. The provider models these as
     * separate data rows, so they are replaced wholesale rather than diffed.
     *
     * [person] is the contact as it was read, and it is the only place the rows the
     * form does not show still exist: the editor holds a single email and no per-number
     * label. Everything the caller does not carry over is put back from [person], so
     * editing a name never silently drops a second email address or turns a HOME/FAX
     * number into a MOBILE one.
     */
    fun update(
        context: Context,
        person: Person,
        name: String,
        numbers: List<String>,
        email: String,
    ): Boolean {
        val clean = numbers.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (name.isBlank() && clean.isEmpty()) return false
        val rawId = rawContactId(context, person)
        if (rawId <= 0L) return false

        // Labels the form never showed, keyed by the number they belong to.
        val labelFor = person.numbers.associate { it.number.filter(Char::isDigit) to it.label }

        val ops = ArrayList<ContentProviderOperation>()
        ops.add(
            ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                .withSelection(
                    "${ContactsContract.Data.RAW_CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} IN (?,?,?)",
                    arrayOf(
                        rawId.toString(),
                        ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE,
                        ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE,
                        ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE,
                    ),
                )
                .build(),
        )
        if (name.isNotBlank()) {
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                    .withValue(
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE,
                    )
                    .withValue(
                        ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME,
                        name.trim(),
                    )
                    .build(),
            )
        }
        clean.forEach { number ->
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                    .withValue(
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE,
                    )
                    .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, number)
                    .withValue(
                        ContactsContract.CommonDataKinds.Phone.TYPE,
                        phoneTypeFor(labelFor[number.filter(Char::isDigit)]),
                    )
                    .build(),
            )
        }
        // The editor shows one email — the contact's first — so the form owns that
        // one: typing replaces it, clearing removes it. Any further addresses the
        // contact had were never on screen and are carried over untouched.
        val typedEmail = email.trim()
        val emails = buildList {
            if (typedEmail.isNotEmpty()) add(typedEmail)
            person.emails.drop(1).forEach { existing ->
                val address = existing.trim()
                if (address.isNotEmpty() && address !in this) add(address)
            }
        }
        emails.forEach { address ->
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                    .withValue(
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE,
                    )
                    .withValue(
                        ContactsContract.CommonDataKinds.Email.ADDRESS,
                        address,
                    )
                    .withValue(
                        ContactsContract.CommonDataKinds.Email.TYPE,
                        ContactsContract.CommonDataKinds.Email.TYPE_HOME,
                    )
                    .build(),
            )
        }
        return runCatching {
            context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
            true
        }.getOrDefault(false)
    }

    /**
     * The provider's own type constant for a stored label, so a number keeps the kind
     * it was saved with. An unknown or custom label falls back to MOBILE.
     */
    private fun phoneTypeFor(label: String?): Int = when (label?.uppercase()) {
        "HOME" -> ContactsContract.CommonDataKinds.Phone.TYPE_HOME
        "WORK" -> ContactsContract.CommonDataKinds.Phone.TYPE_WORK
        "FAX" -> ContactsContract.CommonDataKinds.Phone.TYPE_FAX_WORK
        "OTHER" -> ContactsContract.CommonDataKinds.Phone.TYPE_OTHER
        else -> ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
    }

    /** Removes a contact and everything hanging off it. */
    fun delete(context: Context, contactId: Long): Boolean = runCatching {
        context.contentResolver.delete(
            ContactsContract.RawContacts.CONTENT_URI,
            "${ContactsContract.RawContacts.CONTACT_ID} = ?",
            arrayOf(contactId.toString()),
        ) > 0
    }.getOrDefault(false)

    /**
     * Flips the provider's own STARRED column for one contact. Targets the contact by
     * id through a single update operation, so favourites survive restart and sync.
     */
    fun setStarred(context: Context, person: Person, starred: Boolean): Boolean = runCatching {
        val uri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, person.id)
        val op = ContentProviderOperation.newUpdate(uri)
            .withValue(ContactsContract.Contacts.STARRED, if (starred) 1 else 0)
            .build()
        context.contentResolver.applyBatch(ContactsContract.AUTHORITY, arrayListOf(op))
        true
    }.getOrDefault(false)

    /**
     * Joins two contacts into one aggregate with AggregationExceptions. This never
     * deletes either contact — the provider owns the merge and keeps both raw rows.
     */
    fun merge(context: Context, keep: Person, drop: Person): Boolean = runCatching {
        val keepRaw = rawContactId(context, keep)
        val dropRaw = rawContactId(context, drop)
        if (keepRaw <= 0L || dropRaw <= 0L) return@runCatching false
        val op = ContentProviderOperation
            .newInsert(ContactsContract.AggregationExceptions.CONTENT_URI)
            .withValue(
                ContactsContract.AggregationExceptions.TYPE,
                ContactsContract.AggregationExceptions.TYPE_KEEP_TOGETHER,
            )
            .withValue(ContactsContract.AggregationExceptions.RAW_CONTACT_ID1, keepRaw)
            .withValue(ContactsContract.AggregationExceptions.RAW_CONTACT_ID2, dropRaw)
            .build()
        context.contentResolver.applyBatch(ContactsContract.AUTHORITY, arrayListOf(op))
        true
    }.getOrDefault(false)

    fun rawContactId(context: Context, person: Person): Long {
        if (person.rawContactId > 0L) return person.rawContactId
        return runCatching {
            context.contentResolver.query(
                ContactsContract.RawContacts.CONTENT_URI,
                arrayOf(ContactsContract.RawContacts._ID),
                "${ContactsContract.RawContacts.CONTACT_ID} = ?",
                arrayOf(person.id.toString()),
                null,
            )?.use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else -1L } ?: -1L
        }.getOrDefault(-1L)
    }

    private fun nameInsert(name: String) =
        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
            .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
            .withValue(
                ContactsContract.Data.MIMETYPE,
                ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE,
            )
            .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, name)
            .build()

    private fun phoneInsert(number: String) =
        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
            .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
            .withValue(
                ContactsContract.Data.MIMETYPE,
                ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE,
            )
            .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, number)
            .withValue(
                ContactsContract.CommonDataKinds.Phone.TYPE,
                ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE,
            )
            .build()

    private fun emailInsert(email: String) =
        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
            .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
            .withValue(
                ContactsContract.Data.MIMETYPE,
                ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE,
            )
            .withValue(ContactsContract.CommonDataKinds.Email.ADDRESS, email)
            .withValue(
                ContactsContract.CommonDataKinds.Email.TYPE,
                ContactsContract.CommonDataKinds.Email.TYPE_HOME,
            )
            .build()
}
