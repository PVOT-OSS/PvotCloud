// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.sources.contacts

import android.content.ContentResolver
import android.database.Cursor
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Event
import android.provider.ContactsContract.CommonDataKinds.Nickname
import android.provider.ContactsContract.CommonDataKinds.Note
import android.provider.ContactsContract.CommonDataKinds.Organization
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.Photo
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import android.provider.ContactsContract.CommonDataKinds.StructuredPostal
import android.provider.ContactsContract.CommonDataKinds.Website
import android.provider.ContactsContract.Data
import org.prauga.cloud.repo.source.SourceDirectory
import org.prauga.cloud.sources.GeneratedDirectory
import org.prauga.cloud.sources.GeneratedFile

/** The phone's contacts as one vCard file, `contacts/contacts.vcf`. */
class ContactsSource(private val resolver: ContentResolver) {

    fun cards(): List<ContactCard> {
        val builders = linkedMapOf<Long, Builder>()
        resolver.query(Data.CONTENT_URI, null, null, null, Data.CONTACT_ID)?.use { cursor ->
            while (cursor.moveToNext()) {
                val contactId = cursor.long(Data.CONTACT_ID) ?: continue
                val builder =
                    builders.getOrPut(contactId) { Builder(cursor.string(Data.DISPLAY_NAME)) }
                builder.add(cursor)
            }
        }
        return builders.values.map { it.build() }.filter { it.displayName.isNotBlank() }
    }

    fun tree(cards: List<ContactCard>): SourceDirectory =
        GeneratedDirectory(
            ROOT_NAME,
            listOf(GeneratedFile(FILE_NAME) { VCardWriter.write(cards).toByteArray() }),
        )

    private class Builder(displayName: String?) {
        private var card = ContactCard(displayName = displayName.orEmpty())

        fun add(cursor: Cursor) {
            card =
                when (cursor.string(Data.MIMETYPE)) {
                    StructuredName.CONTENT_ITEM_TYPE ->
                        card.copy(
                            givenName = cursor.string(StructuredName.GIVEN_NAME),
                            familyName = cursor.string(StructuredName.FAMILY_NAME),
                            middleName = cursor.string(StructuredName.MIDDLE_NAME),
                            prefix = cursor.string(StructuredName.PREFIX),
                            suffix = cursor.string(StructuredName.SUFFIX),
                        )
                    Phone.CONTENT_ITEM_TYPE ->
                        cursor.typed(Phone.NUMBER, phoneType(cursor.int(Phone.TYPE)))?.let {
                            card.copy(phones = card.phones + it)
                        } ?: card
                    Email.CONTENT_ITEM_TYPE ->
                        cursor.typed(Email.ADDRESS, emailType(cursor.int(Email.TYPE)))?.let {
                            card.copy(emails = card.emails + it)
                        } ?: card
                    StructuredPostal.CONTENT_ITEM_TYPE ->
                        cursor
                            .typed(
                                StructuredPostal.FORMATTED_ADDRESS,
                                homeOrWork(cursor.int(StructuredPostal.TYPE)),
                            )
                            ?.let { card.copy(addresses = card.addresses + it) } ?: card
                    else -> addOther(cursor)
                }
        }

        private fun addOther(cursor: Cursor): ContactCard =
            when (cursor.string(Data.MIMETYPE)) {
                Organization.CONTENT_ITEM_TYPE ->
                    card.copy(
                        organization = cursor.string(Organization.COMPANY),
                        title = cursor.string(Organization.TITLE),
                    )
                Note.CONTENT_ITEM_TYPE -> card.copy(note = cursor.string(Note.NOTE))
                Nickname.CONTENT_ITEM_TYPE ->
                    cursor.string(Nickname.NAME)?.let { card.copy(nicknames = card.nicknames + it) }
                        ?: card
                Website.CONTENT_ITEM_TYPE ->
                    cursor.string(Website.URL)?.let { card.copy(websites = card.websites + it) }
                        ?: card
                Event.CONTENT_ITEM_TYPE ->
                    if (cursor.int(Event.TYPE) == Event.TYPE_BIRTHDAY) {
                        card.copy(birthday = cursor.string(Event.START_DATE))
                    } else {
                        card
                    }
                Photo.CONTENT_ITEM_TYPE ->
                    cursor.blob(Photo.PHOTO)?.let { card.copy(photoJpeg = it) } ?: card
                else -> card
            }

        fun build(): ContactCard = card
    }

    private companion object {
        const val ROOT_NAME = "contacts"
        const val FILE_NAME = "contacts.vcf"

        fun phoneType(type: Int?): String? =
            when (type) {
                Phone.TYPE_MOBILE -> "CELL"
                Phone.TYPE_HOME -> "HOME"
                Phone.TYPE_WORK -> "WORK"
                else -> null
            }

        fun emailType(type: Int?): String? =
            when (type) {
                Email.TYPE_HOME -> "HOME"
                Email.TYPE_WORK -> "WORK"
                else -> null
            }

        fun homeOrWork(type: Int?): String? =
            when (type) {
                StructuredPostal.TYPE_HOME -> "HOME"
                StructuredPostal.TYPE_WORK -> "WORK"
                else -> null
            }

        fun Cursor.string(column: String): String? =
            getColumnIndex(column).takeIf { it >= 0 && !isNull(it) }?.let(::getString)

        fun Cursor.long(column: String): Long? =
            getColumnIndex(column).takeIf { it >= 0 && !isNull(it) }?.let(::getLong)

        fun Cursor.int(column: String): Int? =
            getColumnIndex(column).takeIf { it >= 0 && !isNull(it) }?.let(::getInt)

        fun Cursor.blob(column: String): ByteArray? =
            getColumnIndex(column).takeIf { it >= 0 && !isNull(it) }?.let(::getBlob)

        fun Cursor.typed(column: String, type: String?): ContactCard.Typed? =
            string(column)?.takeIf { it.isNotBlank() }?.let { ContactCard.Typed(it, type) }
    }
}
