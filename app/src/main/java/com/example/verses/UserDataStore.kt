package com.example.verses

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONObject

data class AyahBookmark(
    val ayahKey: String,
    val bookmarked: Boolean,
    val pinned: Boolean,
    val collectionName: String = "",
    val tagsCsv: String = "",
    val updatedMs: Long = 0L
)

data class AyahNote(
    val ayahKey: String,
    val noteText: String,
    val updatedMs: Long = 0L
)

data class VocabWord(
    val wordKey: String,
    val arabic: String,
    val transliteration: String,
    val gloss: String,
    val saved: Boolean = false,
    val reviewCount: Int = 0,
    val lastReviewedMs: Long = 0L,
    val mastered: Boolean = false
)

data class ReadingLogEntry(
    val dayKey: String,
    val ayahsRead: Int = 0,
    val secondsSpent: Int = 0,
    val surahsCsv: String = ""
)

class UserDataStore private constructor(
    private val appContext: Context
) : SQLiteOpenHelper(appContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS ayah_bookmarks (
                ayah_key TEXT PRIMARY KEY,
                bookmarked INTEGER NOT NULL DEFAULT 0,
                pinned INTEGER NOT NULL DEFAULT 0,
                collection_name TEXT NOT NULL DEFAULT '',
                tags_csv TEXT NOT NULL DEFAULT '',
                updated_ms INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS ayah_notes (
                ayah_key TEXT PRIMARY KEY,
                note_text TEXT NOT NULL DEFAULT '',
                updated_ms INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS memorization_cards (
                id TEXT PRIMARY KEY,
                surah_number INTEGER NOT NULL,
                start_ayah INTEGER NOT NULL,
                end_ayah INTEGER NOT NULL,
                state TEXT NOT NULL,
                ease_factor REAL NOT NULL,
                interval_days INTEGER NOT NULL,
                repetitions INTEGER NOT NULL,
                last_review_ms INTEGER NOT NULL,
                next_review_ms INTEGER NOT NULL,
                difficulty INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS vocab_words (
                word_key TEXT PRIMARY KEY,
                arabic TEXT NOT NULL,
                transliteration TEXT NOT NULL,
                gloss TEXT NOT NULL,
                saved INTEGER NOT NULL DEFAULT 0,
                review_count INTEGER NOT NULL DEFAULT 0,
                last_reviewed_ms INTEGER NOT NULL DEFAULT 0,
                mastered INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS reading_log (
                day_key TEXT PRIMARY KEY,
                ayahs_read INTEGER NOT NULL DEFAULT 0,
                seconds_spent INTEGER NOT NULL DEFAULT 0,
                surahs_csv TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Version 1 is the initial schema; future versions should add ALTER TABLE migrations here.
        onCreate(db)
    }

    @Synchronized
    fun migrateLegacyPreferencesIfNeeded() {
        val prefs = appContext.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_SQLITE_MIGRATED, false)) return

        val favorites = prefs.getStringSet("favorite_ayahs", emptySet()).orEmpty().toSet()
        val pins = prefs.getStringSet("pinned_ayahs", emptySet()).orEmpty().toSet()
        val collectionsJson = prefs.getString("library_collections", "{}").orEmpty()
        val keyToCollection = LinkedHashMap<String, String>()
        runCatching {
            val root = JSONObject(collectionsJson)
            val names = root.keys()
            while (names.hasNext()) {
                val collectionName = names.next().trim()
                if (collectionName.isEmpty()) continue
                val members = root.optJSONArray(collectionName) ?: continue
                for (i in 0 until members.length()) {
                    val ayahKey = members.optString(i).trim()
                    if (ayahKey.isNotEmpty() && !keyToCollection.containsKey(ayahKey)) {
                        keyToCollection[ayahKey] = collectionName
                    }
                }
            }
        }

        val allEntries = prefs.all
        val notesToMigrate = LinkedHashMap<String, String>()
        val tagsToMigrate = LinkedHashMap<String, String>()
        for ((prefKey, rawValue) in allEntries) {
            when {
                prefKey.startsWith("favorite_note_") -> {
                    val ayahKey = prefKey.removePrefix("favorite_note_").trim()
                    val text = (rawValue as? String)?.trim().orEmpty()
                    if (ayahKey.isNotEmpty() && text.isNotEmpty()) {
                        notesToMigrate[ayahKey] = text
                    }
                }
                prefKey.startsWith("note_") -> {
                    val ayahKey = prefKey.removePrefix("note_").trim()
                    val text = (rawValue as? String)?.trim().orEmpty()
                    if (ayahKey.isNotEmpty() && text.isNotEmpty() && !notesToMigrate.containsKey(ayahKey)) {
                        notesToMigrate[ayahKey] = text
                    }
                }
                prefKey == "ayah_notes" && rawValue is String -> {
                    runCatching {
                        val obj = JSONObject(rawValue)
                        val keys = obj.keys()
                        while (keys.hasNext()) {
                            val ayahKey = keys.next().trim()
                            val text = obj.optString(ayahKey).trim()
                            if (ayahKey.isNotEmpty() && text.isNotEmpty() && !notesToMigrate.containsKey(ayahKey)) {
                                notesToMigrate[ayahKey] = text
                            }
                        }
                    }
                }
                prefKey.startsWith("favorite_tags_") -> {
                    val ayahKey = prefKey.removePrefix("favorite_tags_").trim()
                    val tags = normalizeTagsCsv((rawValue as? String).orEmpty())
                    if (ayahKey.isNotEmpty() && tags.isNotEmpty()) {
                        tagsToMigrate[ayahKey] = tags
                    }
                }
            }
        }

        val bookmarkKeys = LinkedHashSet<String>()
        bookmarkKeys.addAll(favorites)
        bookmarkKeys.addAll(pins)
        bookmarkKeys.addAll(keyToCollection.keys)
        bookmarkKeys.addAll(tagsToMigrate.keys)

        val nowMs = System.currentTimeMillis()
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (ayahKey in bookmarkKeys) {
                val values = ContentValues().apply {
                    put("ayah_key", ayahKey)
                    put("bookmarked", if (ayahKey in favorites) 1 else 0)
                    put("pinned", if (ayahKey in pins) 1 else 0)
                    put("collection_name", keyToCollection[ayahKey].orEmpty())
                    put("tags_csv", tagsToMigrate[ayahKey].orEmpty())
                    put("updated_ms", nowMs)
                }
                db.insertWithOnConflict("ayah_bookmarks", null, values, SQLiteDatabase.CONFLICT_IGNORE)
            }
            for ((ayahKey, noteText) in notesToMigrate) {
                val values = ContentValues().apply {
                    put("ayah_key", ayahKey)
                    put("note_text", noteText)
                    put("updated_ms", nowMs)
                }
                db.insertWithOnConflict("ayah_notes", null, values, SQLiteDatabase.CONFLICT_IGNORE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        prefs.edit().putBoolean(KEY_SQLITE_MIGRATED, true).apply()
    }

    // region Bookmarks, pins, collections, and tags

    fun getBookmark(ayahKey: String): AyahBookmark? {
        readableDatabase.rawQuery(
            "SELECT ayah_key, bookmarked, pinned, collection_name, tags_csv, updated_ms FROM ayah_bookmarks WHERE ayah_key = ?",
            arrayOf(ayahKey)
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.toBookmark() else null
        }
    }

    fun getAllBookmarks(): List<AyahBookmark> {
        val result = ArrayList<AyahBookmark>()
        readableDatabase.rawQuery(
            "SELECT ayah_key, bookmarked, pinned, collection_name, tags_csv, updated_ms FROM ayah_bookmarks ORDER BY updated_ms DESC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) result.add(cursor.toBookmark())
        }
        return result
    }

    fun getBookmarkedKeys(): Set<String> {
        val result = LinkedHashSet<String>()
        readableDatabase.rawQuery(
            "SELECT ayah_key FROM ayah_bookmarks WHERE bookmarked = 1",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) result.add(cursor.getString(0))
        }
        return result
    }

    fun getPinnedKeys(): Set<String> {
        val result = LinkedHashSet<String>()
        readableDatabase.rawQuery(
            "SELECT ayah_key FROM ayah_bookmarks WHERE pinned = 1",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) result.add(cursor.getString(0))
        }
        return result
    }

    fun getCollections(): Map<String, Set<String>> {
        val result = LinkedHashMap<String, MutableSet<String>>()
        readableDatabase.rawQuery(
            "SELECT collection_name, ayah_key FROM ayah_bookmarks WHERE collection_name != '' ORDER BY collection_name ASC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val name = cursor.getString(0)
                val key = cursor.getString(1)
                result.getOrPut(name) { LinkedHashSet() }.add(key)
            }
        }
        return result
    }

    fun upsertBookmark(bookmark: AyahBookmark) {
        writableDatabase.insertWithOnConflict(
            "ayah_bookmarks",
            null,
            bookmark.toContentValues(),
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun setBookmarked(ayahKey: String, bookmarked: Boolean, nowMs: Long = System.currentTimeMillis()) {
        val existing = getBookmark(ayahKey)
        upsertBookmark(
            (existing ?: AyahBookmark(ayahKey, bookmarked = false, pinned = false)).copy(
                bookmarked = bookmarked,
                updatedMs = nowMs
            )
        )
    }

    fun setPinned(ayahKey: String, pinned: Boolean, nowMs: Long = System.currentTimeMillis()) {
        val existing = getBookmark(ayahKey)
        upsertBookmark(
            (existing ?: AyahBookmark(ayahKey, bookmarked = false, pinned = false)).copy(
                pinned = pinned,
                updatedMs = nowMs
            )
        )
    }

    fun setCollection(ayahKey: String, collectionName: String, nowMs: Long = System.currentTimeMillis()) {
        val existing = getBookmark(ayahKey)
        upsertBookmark(
            (existing ?: AyahBookmark(ayahKey, bookmarked = false, pinned = false)).copy(
                collectionName = collectionName.trim(),
                updatedMs = nowMs
            )
        )
    }

    fun setTags(ayahKey: String, tags: List<String>, nowMs: Long = System.currentTimeMillis()) {
        val existing = getBookmark(ayahKey)
        val csv = normalizeTagsCsv(tags.joinToString(","))
        upsertBookmark(
            (existing ?: AyahBookmark(ayahKey, bookmarked = false, pinned = false)).copy(
                tagsCsv = csv,
                updatedMs = nowMs
            )
        )
    }

    /** Removes bookmark metadata ONLY. Personal reflections in `ayah_notes` are never deleted here. */
    fun deleteBookmark(ayahKey: String) {
        writableDatabase.delete("ayah_bookmarks", "ayah_key = ?", arrayOf(ayahKey))
    }

    // endregion

    // region Notes (separate table so bookmark deletion never removes notes)

    fun getNote(ayahKey: String): AyahNote? {
        readableDatabase.rawQuery(
            "SELECT ayah_key, note_text, updated_ms FROM ayah_notes WHERE ayah_key = ?",
            arrayOf(ayahKey)
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.toNote() else null
        }
    }

    fun getAllNotes(): List<AyahNote> {
        val result = ArrayList<AyahNote>()
        readableDatabase.rawQuery(
            "SELECT ayah_key, note_text, updated_ms FROM ayah_notes ORDER BY updated_ms DESC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) result.add(cursor.toNote())
        }
        return result
    }

    fun upsertNote(ayahKey: String, noteText: String, nowMs: Long = System.currentTimeMillis()) {
        val cleaned = noteText.trim()
        if (cleaned.isEmpty()) {
            deleteNote(ayahKey)
            return
        }
        val values = ContentValues().apply {
            put("ayah_key", ayahKey)
            put("note_text", cleaned)
            put("updated_ms", nowMs)
        }
        writableDatabase.insertWithOnConflict("ayah_notes", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteNote(ayahKey: String) {
        writableDatabase.delete("ayah_notes", "ayah_key = ?", arrayOf(ayahKey))
    }

    // endregion

    // region Memorization cards

    fun getMemorizationCard(id: String): MemorizationCard? {
        readableDatabase.rawQuery(
            """
            SELECT id, surah_number, start_ayah, end_ayah, state, ease_factor,
                   interval_days, repetitions, last_review_ms, next_review_ms, difficulty
            FROM memorization_cards WHERE id = ?
            """.trimIndent(),
            arrayOf(id)
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.toMemorizationCard() else null
        }
    }

    fun getAllMemorizationCards(): List<MemorizationCard> {
        val result = ArrayList<MemorizationCard>()
        readableDatabase.rawQuery(
            """
            SELECT id, surah_number, start_ayah, end_ayah, state, ease_factor,
                   interval_days, repetitions, last_review_ms, next_review_ms, difficulty
            FROM memorization_cards ORDER BY next_review_ms ASC
            """.trimIndent(),
            null
        ).use { cursor ->
            while (cursor.moveToNext()) result.add(cursor.toMemorizationCard())
        }
        return result
    }

    fun getDueMemorizationCards(nowMs: Long = System.currentTimeMillis()): List<MemorizationCard> =
        getAllMemorizationCards().filter { SpacedRepetitionEngine.isDue(it, nowMs) }

    fun upsertMemorizationCard(card: MemorizationCard) {
        writableDatabase.insertWithOnConflict(
            "memorization_cards",
            null,
            card.toContentValues(),
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun deleteMemorizationCard(id: String) {
        writableDatabase.delete("memorization_cards", "id = ?", arrayOf(id))
    }

    // endregion

    // region Vocabulary words

    fun getVocabWord(wordKey: String): VocabWord? {
        readableDatabase.rawQuery(
            """
            SELECT word_key, arabic, transliteration, gloss, saved, review_count, last_reviewed_ms, mastered
            FROM vocab_words WHERE word_key = ?
            """.trimIndent(),
            arrayOf(wordKey)
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.toVocabWord() else null
        }
    }

    fun getAllVocabWords(): List<VocabWord> {
        val result = ArrayList<VocabWord>()
        readableDatabase.rawQuery(
            """
            SELECT word_key, arabic, transliteration, gloss, saved, review_count, last_reviewed_ms, mastered
            FROM vocab_words ORDER BY last_reviewed_ms DESC
            """.trimIndent(),
            null
        ).use { cursor ->
            while (cursor.moveToNext()) result.add(cursor.toVocabWord())
        }
        return result
    }

    fun getSavedVocabWords(): List<VocabWord> {
        val result = ArrayList<VocabWord>()
        readableDatabase.rawQuery(
            """
            SELECT word_key, arabic, transliteration, gloss, saved, review_count, last_reviewed_ms, mastered
            FROM vocab_words WHERE saved = 1 ORDER BY last_reviewed_ms DESC
            """.trimIndent(),
            null
        ).use { cursor ->
            while (cursor.moveToNext()) result.add(cursor.toVocabWord())
        }
        return result
    }

    fun upsertVocabWord(word: VocabWord) {
        writableDatabase.insertWithOnConflict(
            "vocab_words",
            null,
            word.toContentValues(),
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun deleteVocabWord(wordKey: String) {
        writableDatabase.delete("vocab_words", "word_key = ?", arrayOf(wordKey))
    }

    // endregion

    // region Reading log

    fun getReadingLog(dayKey: String): ReadingLogEntry? {
        readableDatabase.rawQuery(
            "SELECT day_key, ayahs_read, seconds_spent, surahs_csv FROM reading_log WHERE day_key = ?",
            arrayOf(dayKey)
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.toReadingLogEntry() else null
        }
    }

    fun getAllReadingLogs(): List<ReadingLogEntry> {
        val result = ArrayList<ReadingLogEntry>()
        readableDatabase.rawQuery(
            "SELECT day_key, ayahs_read, seconds_spent, surahs_csv FROM reading_log ORDER BY day_key DESC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) result.add(cursor.toReadingLogEntry())
        }
        return result
    }

    fun upsertReadingLog(entry: ReadingLogEntry) {
        val values = ContentValues().apply {
            put("day_key", entry.dayKey)
            put("ayahs_read", entry.ayahsRead.coerceAtLeast(0))
            put("seconds_spent", entry.secondsSpent.coerceAtLeast(0))
            put("surahs_csv", entry.surahsCsv)
        }
        writableDatabase.insertWithOnConflict("reading_log", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun recordReading(dayKey: String, ayahsDelta: Int, secondsDelta: Int, surahNumber: Int? = null) {
        val existing = getReadingLog(dayKey) ?: ReadingLogEntry(dayKey)
        val surahs = existing.surahsCsv.split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toMutableSet()
        if (surahNumber != null && surahNumber > 0) {
            surahs.add(surahNumber.toString())
        }
        val sortedSurahs = surahs.mapNotNull { it.toIntOrNull() }.sorted().joinToString(",")
        upsertReadingLog(
            ReadingLogEntry(
                dayKey = dayKey,
                ayahsRead = (existing.ayahsRead + ayahsDelta).coerceAtLeast(0),
                secondsSpent = (existing.secondsSpent + secondsDelta).coerceAtLeast(0),
                surahsCsv = sortedSurahs
            )
        )
    }

    fun clearReadingLogs() {
        writableDatabase.delete("reading_log", null, null)
    }

    // endregion

    // region Bulk restore helpers

    fun replaceBackupData(
        bookmarks: List<AyahBookmark>,
        notes: List<AyahNote>,
        memorizationCards: List<MemorizationCard>,
        vocabWords: List<VocabWord>
    ) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("ayah_bookmarks", null, null)
            db.delete("ayah_notes", null, null)
            db.delete("memorization_cards", null, null)
            db.delete("vocab_words", null, null)
            bookmarks.forEach { db.insertWithOnConflict("ayah_bookmarks", null, it.toContentValues(), SQLiteDatabase.CONFLICT_REPLACE) }
            notes.forEach {
                val cv = ContentValues().apply {
                    put("ayah_key", it.ayahKey)
                    put("note_text", it.noteText)
                    put("updated_ms", it.updatedMs)
                }
                db.insertWithOnConflict("ayah_notes", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            memorizationCards.forEach { db.insertWithOnConflict("memorization_cards", null, it.toContentValues(), SQLiteDatabase.CONFLICT_REPLACE) }
            vocabWords.forEach { db.insertWithOnConflict("vocab_words", null, it.toContentValues(), SQLiteDatabase.CONFLICT_REPLACE) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // endregion

    private fun AyahBookmark.toContentValues(): ContentValues = ContentValues().apply {
        put("ayah_key", ayahKey)
        put("bookmarked", if (bookmarked) 1 else 0)
        put("pinned", if (pinned) 1 else 0)
        put("collection_name", collectionName)
        put("tags_csv", tagsCsv)
        put("updated_ms", updatedMs)
    }

    private fun MemorizationCard.toContentValues(): ContentValues = ContentValues().apply {
        put("id", id)
        put("surah_number", surahNumber)
        put("start_ayah", startAyah)
        put("end_ayah", endAyah)
        put("state", state.name)
        put("ease_factor", easeFactor)
        put("interval_days", intervalDays)
        put("repetitions", repetitions)
        put("last_review_ms", lastReviewMs)
        put("next_review_ms", nextReviewMs)
        put("difficulty", difficulty)
    }

    private fun VocabWord.toContentValues(): ContentValues = ContentValues().apply {
        put("word_key", wordKey)
        put("arabic", arabic)
        put("transliteration", transliteration)
        put("gloss", gloss)
        put("saved", if (saved) 1 else 0)
        put("review_count", reviewCount)
        put("last_reviewed_ms", lastReviewedMs)
        put("mastered", if (mastered) 1 else 0)
    }

    private fun Cursor.toBookmark(): AyahBookmark = AyahBookmark(
        ayahKey = getString(0),
        bookmarked = getInt(1) != 0,
        pinned = getInt(2) != 0,
        collectionName = getString(3).orEmpty(),
        tagsCsv = getString(4).orEmpty(),
        updatedMs = getLong(5)
    )

    private fun Cursor.toNote(): AyahNote = AyahNote(
        ayahKey = getString(0),
        noteText = getString(1).orEmpty(),
        updatedMs = getLong(2)
    )

    private fun Cursor.toMemorizationCard(): MemorizationCard {
        val rawState = getString(4)
        val parsedState = runCatching { MemorizationState.valueOf(rawState) }
            .getOrDefault(MemorizationState.NEW)
        return MemorizationCard(
            id = getString(0),
            surahNumber = getInt(1),
            startAyah = getInt(2),
            endAyah = getInt(3),
            state = parsedState,
            easeFactor = getDouble(5),
            intervalDays = getInt(6),
            repetitions = getInt(7),
            lastReviewMs = getLong(8),
            nextReviewMs = getLong(9),
            difficulty = getInt(10)
        )
    }

    private fun Cursor.toVocabWord(): VocabWord = VocabWord(
        wordKey = getString(0),
        arabic = getString(1).orEmpty(),
        transliteration = getString(2).orEmpty(),
        gloss = getString(3).orEmpty(),
        saved = getInt(4) != 0,
        reviewCount = getInt(5),
        lastReviewedMs = getLong(6),
        mastered = getInt(7) != 0
    )

    private fun Cursor.toReadingLogEntry(): ReadingLogEntry = ReadingLogEntry(
        dayKey = getString(0),
        ayahsRead = getInt(1),
        secondsSpent = getInt(2),
        surahsCsv = getString(3).orEmpty()
    )

    private fun normalizeTagsCsv(raw: String): String =
        raw.split(',')
            .map { it.trim().take(32) }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(12)
            .joinToString(",")

    companion object {
        const val DB_NAME = "ayah_companion.db"
        const val DB_VERSION = 1
        private const val LEGACY_PREFS_NAME = "wallpaper_settings"
        private const val KEY_SQLITE_MIGRATED = "sqlite_migrated_v1"

        @Volatile
        private var instance: UserDataStore? = null

        fun getInstance(context: Context): UserDataStore {
            instance?.let { return it }
            return synchronized(this) {
                instance ?: UserDataStore(context.applicationContext).also {
                    it.migrateLegacyPreferencesIfNeeded()
                    instance = it
                }
            }
        }
    }
}
