package com.example.core

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

data class ContactMatch(
    val displayName: String,
    val phoneNumber: String,
    val isSaved: Boolean,
    val photoUri: String? = null
)

/**
 * Safety-first Android Contacts resolver used by:
 * - Linked MAYA Dialer & Call Screening (distinguishes SAVED CONTACTS vs UNKNOWN NUMBERS)
 * - WhatsApp / SMS Safety Gate (prevents messaging the wrong or unsaved recipient)
 */
object ContactSafetyResolver {

    fun hasContactsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun lookupByNumber(context: Context, rawNumber: String): ContactMatch {
        val number = rawNumber.trim()
        if (number.isBlank()) return ContactMatch("Unknown", "", false)
        if (!hasContactsPermission(context)) {
            return ContactMatch(number, number, false)
        }
        return runCatching {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(number)
            )
            val projection = arrayOf(
                ContactsContract.PhoneLookup.DISPLAY_NAME,
                ContactsContract.PhoneLookup.PHOTO_URI
            )
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(0).orEmpty().ifBlank { number }
                    val photo = cursor.getString(1)
                    ContactMatch(displayName = name, phoneNumber = number, isSaved = true, photoUri = photo)
                } else {
                    ContactMatch(displayName = number, phoneNumber = number, isSaved = false)
                }
            } ?: ContactMatch(displayName = number, phoneNumber = number, isSaved = false)
        }.getOrDefault(ContactMatch(displayName = number, phoneNumber = number, isSaved = false))
    }

    fun loadAllContacts(context: Context, limit: Int = 120): List<ContactMatch> {
        if (!hasContactsPermission(context)) return emptyList()
        val results = mutableListOf<ContactMatch>()
        val seen = mutableSetOf<String>()
        runCatching {
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.PHOTO_URI
            )
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                while (cursor.moveToNext() && results.size < limit) {
                    val name = cursor.getString(0)?.trim().orEmpty()
                    val num = cursor.getString(1)?.replace(Regex("\\s+"), "")?.trim().orEmpty()
                    val photo = cursor.getString(2)
                    if (name.isNotBlank() && num.isNotBlank()) {
                        val key = "${name.lowercase()}_${num.takeLast(8)}"
                        if (seen.add(key)) {
                            results.add(ContactMatch(name, num, isSaved = true, photoUri = photo))
                        }
                    }
                }
            }
        }
        return results
    }

    fun findMatchesByName(context: Context, query: String): List<ContactMatch> {
        val needle = query.trim().lowercase()
        if (needle.isBlank()) return emptyList()
        return loadAllContacts(context, limit = 250).filter {
            it.displayName.lowercase().contains(needle) ||
                it.phoneNumber.replace("+", "").contains(needle.replace("+", ""))
        }
    }
}
