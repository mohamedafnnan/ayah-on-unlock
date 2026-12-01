package com.example.verses

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException

/** Exposes only generated verse-card PNGs, and only when the share intent grants URI access. */
class VerseCardProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun getType(uri: Uri): String = "image/png"

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw FileNotFoundException("Verse-card files are read-only")
        val name = uri.lastPathSegment?.takeIf { it.matches(Regex("verse_[0-9]+_[0-9]+_[0-9]+\\.png")) }
            ?: throw FileNotFoundException("Invalid verse-card name")
        val directory = File(requireNotNull(context).cacheDir, "verse_cards")
        val file = File(directory, name)
        if (!file.isFile || file.parentFile?.canonicalFile != directory.canonicalFile) {
            throw FileNotFoundException("Verse card is unavailable")
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }
}
