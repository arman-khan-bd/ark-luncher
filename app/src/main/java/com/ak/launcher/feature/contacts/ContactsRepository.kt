package com.ak.launcher.feature.contacts

import android.Manifest
import android.content.ContentProviderOperation
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Singleton
class ContactsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val avatarCache = LruCache<String, ImageBitmap>(80)

    fun hasReadPermission(): Boolean = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_CONTACTS,
    ) == PackageManager.PERMISSION_GRANTED

    fun hasWritePermission(): Boolean = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.WRITE_CONTACTS,
    ) == PackageManager.PERMISSION_GRANTED

    suspend fun loadContacts(): List<ContactEntry> = withContext(Dispatchers.IO) {
        if (!hasReadPermission()) return@withContext emptyList()

        val phonesByContact = loadPhonesMap()
        val emailsByContact = loadEmailsMap()

        val result = mutableListOf<ContactEntry>()
        val projection = arrayOf(
            ContactsContract.Contacts._ID,
            ContactsContract.Contacts.LOOKUP_KEY,
            ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
            ContactsContract.Contacts.STARRED,
            ContactsContract.Contacts.PHOTO_THUMBNAIL_URI,
        )

        runCatching {
            context.contentResolver.query(
                ContactsContract.Contacts.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.Contacts.DISPLAY_NAME_PRIMARY} COLLATE NOCASE ASC",
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.Contacts._ID)
                val lookupIdx = cursor.getColumnIndexOrThrow(ContactsContract.Contacts.LOOKUP_KEY)
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
                val starIdx = cursor.getColumnIndexOrThrow(ContactsContract.Contacts.STARRED)
                val photoIdx = cursor.getColumnIndexOrThrow(ContactsContract.Contacts.PHOTO_THUMBNAIL_URI)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    val lookup = cursor.getString(lookupIdx).orEmpty()
                    val name = cursor.getString(nameIdx)?.trim().orEmpty()
                    if (name.isEmpty()) continue
                    val starred = cursor.getInt(starIdx) == 1
                    val photoUri = cursor.getString(photoIdx)
                    val avatar = photoUri?.let { loadAvatar(it) }

                    result.add(
                        ContactEntry(
                            id = id,
                            lookupKey = lookup,
                            displayName = name,
                            phoneNumbers = phonesByContact[id].orEmpty().distinct(),
                            emails = emailsByContact[id].orEmpty().distinct(),
                            isFavorite = starred,
                            photoUri = photoUri,
                            avatar = avatar,
                        ),
                    )
                }
            }
        }
        result
    }

    private fun loadPhonesMap(): Map<Long, List<String>> {
        val map = mutableMapOf<Long, MutableList<String>>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
        )
        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                null,
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    val num = cursor.getString(numIdx)?.trim().orEmpty()
                    if (num.isNotEmpty()) {
                        map.getOrPut(id) { mutableListOf() }.add(num)
                    }
                }
            }
        }
        return map
    }

    private fun loadEmailsMap(): Map<Long, List<String>> {
        val map = mutableMapOf<Long, MutableList<String>>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Email.CONTACT_ID,
            ContactsContract.CommonDataKinds.Email.ADDRESS,
        )
        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Email.CONTENT_URI,
                projection,
                null,
                null,
                null,
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Email.CONTACT_ID)
                val addrIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Email.ADDRESS)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    val email = cursor.getString(addrIdx)?.trim().orEmpty()
                    if (email.isNotEmpty()) {
                        map.getOrPut(id) { mutableListOf() }.add(email)
                    }
                }
            }
        }
        return map
    }

    private fun loadAvatar(uriString: String): ImageBitmap? {
        avatarCache.get(uriString)?.let { return it }
        return runCatching {
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            context.contentResolver.openInputStream(Uri.parse(uriString))?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()?.also { bmp ->
                    avatarCache.put(uriString, bmp)
                }
            }
        }.getOrNull()
    }

    suspend fun toggleFavorite(contact: ContactEntry): Boolean = withContext(Dispatchers.IO) {
        if (!hasWritePermission()) return@withContext false
        val values = ContentValues().apply {
            put(ContactsContract.Contacts.STARRED, if (contact.isFavorite) 0 else 1)
        }
        val updated = runCatching {
            context.contentResolver.update(
                ContactsContract.Contacts.CONTENT_URI,
                values,
                "${ContactsContract.Contacts._ID} = ?",
                arrayOf(contact.id.toString()),
            )
        }.getOrDefault(0)
        updated > 0
    }

    suspend fun addContact(name: String, phone: String, email: String): Boolean = withContext(Dispatchers.IO) {
        if (!hasWritePermission()) return@withContext false
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return@withContext false

        val ops = ArrayList<ContentProviderOperation>().apply {
            add(
                ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                    .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null)
                    .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null)
                    .build(),
            )
            add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                    .withValue(
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE,
                    )
                    .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, cleanName)
                    .build(),
            )
            if (phone.isNotBlank()) {
                add(
                    ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(
                            ContactsContract.Data.MIMETYPE,
                            ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE,
                        )
                        .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, phone.trim())
                        .withValue(
                            ContactsContract.CommonDataKinds.Phone.TYPE,
                            ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE,
                        )
                        .build(),
                )
            }
            if (email.isNotBlank()) {
                add(
                    ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(
                            ContactsContract.Data.MIMETYPE,
                            ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE,
                        )
                        .withValue(ContactsContract.CommonDataKinds.Email.ADDRESS, email.trim())
                        .withValue(
                            ContactsContract.CommonDataKinds.Email.TYPE,
                            ContactsContract.CommonDataKinds.Email.TYPE_HOME,
                        )
                        .build(),
                )
            }
        }

        runCatching {
            context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
            true
        }.getOrDefault(false)
    }

    suspend fun updateContact(
        contactId: Long,
        newName: String,
        newPhone: String,
        newEmail: String,
    ): Boolean = withContext(Dispatchers.IO) {
        if (!hasWritePermission()) return@withContext false
        val cleanName = newName.trim()
        if (cleanName.isEmpty()) return@withContext false

        val rawContactId = findRawContactId(contactId) ?: return@withContext false
        val ops = ArrayList<ContentProviderOperation>()

        // Update or insert display name
        val hasNameRow = hasDataRow(rawContactId, ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE)
        if (hasNameRow) {
            ops.add(
                ContentProviderOperation.newUpdate(ContactsContract.Data.CONTENT_URI)
                    .withSelection(
                        "${ContactsContract.Data.RAW_CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
                        arrayOf(rawContactId.toString(), ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE),
                    )
                    .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, cleanName)
                    .build(),
            )
        } else {
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawContactId)
                    .withValue(
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE,
                    )
                    .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, cleanName)
                    .build(),
            )
        }

        // Update or insert primary phone
        val cleanPhone = newPhone.trim()
        val hasPhoneRow = hasDataRow(rawContactId, ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE)
        if (cleanPhone.isNotEmpty()) {
            if (hasPhoneRow) {
                ops.add(
                    ContentProviderOperation.newUpdate(ContactsContract.Data.CONTENT_URI)
                        .withSelection(
                            "${ContactsContract.Data.RAW_CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
                            arrayOf(rawContactId.toString(), ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE),
                        )
                        .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, cleanPhone)
                        .build(),
                )
            } else {
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawContactId)
                        .withValue(
                            ContactsContract.Data.MIMETYPE,
                            ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE,
                        )
                        .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, cleanPhone)
                        .withValue(
                            ContactsContract.CommonDataKinds.Phone.TYPE,
                            ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE,
                        )
                        .build(),
                )
            }
        }

        // Update or insert primary email
        val cleanEmail = newEmail.trim()
        val hasEmailRow = hasDataRow(rawContactId, ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE)
        if (cleanEmail.isNotEmpty()) {
            if (hasEmailRow) {
                ops.add(
                    ContentProviderOperation.newUpdate(ContactsContract.Data.CONTENT_URI)
                        .withSelection(
                            "${ContactsContract.Data.RAW_CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
                            arrayOf(rawContactId.toString(), ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE),
                        )
                        .withValue(ContactsContract.CommonDataKinds.Email.ADDRESS, cleanEmail)
                        .build(),
                )
            } else {
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawContactId)
                        .withValue(
                            ContactsContract.Data.MIMETYPE,
                            ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE,
                        )
                        .withValue(ContactsContract.CommonDataKinds.Email.ADDRESS, cleanEmail)
                        .withValue(
                            ContactsContract.CommonDataKinds.Email.TYPE,
                            ContactsContract.CommonDataKinds.Email.TYPE_HOME,
                        )
                        .build(),
                )
            }
        }

        runCatching {
            context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
            true
        }.getOrDefault(false)
    }

    suspend fun deleteContact(contact: ContactEntry): Boolean = withContext(Dispatchers.IO) {
        if (!hasWritePermission()) return@withContext false
        val lookupUri = ContactsContract.Contacts.getLookupUri(contact.id, contact.lookupKey)
            ?: return@withContext false
        val rows = runCatching {
            context.contentResolver.delete(lookupUri, null, null)
        }.getOrDefault(0)
        rows > 0
    }

    fun openDialer(phoneNumber: String): Boolean {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phoneNumber)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(intent); true }.getOrDefault(false)
    }

    fun openSmsApp(phoneNumber: String): Boolean {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(phoneNumber)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(intent); true }.getOrDefault(false)
    }

    private fun findRawContactId(contactId: Long): Long? {
        val projection = arrayOf(ContactsContract.RawContacts._ID)
        return runCatching {
            context.contentResolver.query(
                ContactsContract.RawContacts.CONTENT_URI,
                projection,
                "${ContactsContract.RawContacts.CONTACT_ID} = ?",
                arrayOf(contactId.toString()),
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else null
            }
        }.getOrNull()
    }

    private fun hasDataRow(rawContactId: Long, mimeType: String): Boolean {
        val projection = arrayOf(ContactsContract.Data._ID)
        return runCatching {
            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                projection,
                "${ContactsContract.Data.RAW_CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
                arrayOf(rawContactId.toString(), mimeType),
                null,
            )?.use { cursor ->
                cursor.count > 0
            } ?: false
        }.getOrDefault(false)
    }
}
