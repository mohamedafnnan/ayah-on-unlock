package com.example.verses

import java.io.File
import java.security.MessageDigest
import java.util.TreeMap

enum class RestoreMode {
    MERGE,
    REPLACE
}

data class BackupEnvelope(
    val schemaVersion: Int,
    val exportedAtMs: Long,
    val sha256: String,
    val preferences: Map<String, String>,
    val bookmarks: List<AyahBookmark>,
    val notes: List<AyahNote>,
    val memorization: List<MemorizationCard>,
    val vocab: List<VocabWord>
)

data class BackupPreview(
    val schemaVersion: Int,
    val exportedAtMs: Long,
    val preferenceCount: Int,
    val bookmarkCount: Int,
    val noteCount: Int,
    val memorizationCount: Int,
    val vocabCount: Int,
    val checksumValid: Boolean
)

data class BackupSnapshot(
    val preferences: Map<String, String> = emptyMap(),
    val bookmarks: List<AyahBookmark> = emptyList(),
    val notes: List<AyahNote> = emptyList(),
    val memorization: List<MemorizationCard> = emptyList(),
    val vocab: List<VocabWord> = emptyList()
)

object BackupManager {
    const val SCHEMA_VERSION = 2
    const val PENDING_IMPORT_FILE_NAME = "pending_backup_import.json"

    fun encode(
        snapshot: BackupSnapshot,
        exportedAtMs: Long = System.currentTimeMillis()
    ): String {
        val canonicalPayload = buildCanonicalPayload(
            schemaVersion = SCHEMA_VERSION,
            exportedAtMs = exportedAtMs,
            preferences = snapshot.preferences,
            bookmarks = snapshot.bookmarks,
            notes = snapshot.notes,
            memorization = snapshot.memorization,
            vocab = snapshot.vocab
        )
        val sha = sha256Hex(canonicalPayload)
        val envelope = linkedMapOf<String, Any?>(
            "schemaVersion" to SCHEMA_VERSION,
            "exportedAtMs" to exportedAtMs,
            "sha256" to sha,
            "preferences" to TreeMap(snapshot.preferences),
            "bookmarks" to snapshot.bookmarks.sortedBy { it.ayahKey }.map { it.toMap() },
            "notes" to snapshot.notes.sortedBy { it.ayahKey }.map { it.toMap() },
            "memorization" to snapshot.memorization.sortedBy { it.id }.map { it.toMap() },
            "vocab" to snapshot.vocab.sortedBy { it.wordKey }.map { it.toMap() }
        )
        return SimpleJson.stringify(envelope)
    }

    fun parseEnvelope(json: String): BackupEnvelope {
        val root = SimpleJson.parse(json) as? Map<*, *>
            ?: throw IllegalArgumentException("Backup file must be a JSON object.")
        val schemaVersion = root.requireLong("schemaVersion").toInt()
        require(schemaVersion in 1..SCHEMA_VERSION) {
            "Unsupported backup schema version: $schemaVersion"
        }
        val exportedAtMs = root.optionalLong("exportedAtMs", 0L)
        val sha256 = (root["sha256"] as? String).orEmpty().trim().lowercase()

        val preferences = parsePreferences(root["preferences"])
        val bookmarks = parseBookmarks(root["bookmarks"])
        val notes = parseNotes(root["notes"])
        val memorization = parseMemorization(root["memorization"])
        val vocab = parseVocab(root["vocab"])

        return BackupEnvelope(
            schemaVersion = schemaVersion,
            exportedAtMs = exportedAtMs,
            sha256 = sha256,
            preferences = preferences,
            bookmarks = bookmarks,
            notes = notes,
            memorization = memorization,
            vocab = vocab
        )
    }

    fun verifyChecksum(envelope: BackupEnvelope): Boolean {
        if (envelope.sha256.isBlank()) return false
        val canonicalPayload = buildCanonicalPayload(
            schemaVersion = envelope.schemaVersion,
            exportedAtMs = envelope.exportedAtMs,
            preferences = envelope.preferences,
            bookmarks = envelope.bookmarks,
            notes = envelope.notes,
            memorization = envelope.memorization,
            vocab = envelope.vocab
        )
        return sha256Hex(canonicalPayload) == envelope.sha256.lowercase()
    }

    fun preview(json: String): BackupPreview {
        val envelope = parseEnvelope(json)
        return BackupPreview(
            schemaVersion = envelope.schemaVersion,
            exportedAtMs = envelope.exportedAtMs,
            preferenceCount = envelope.preferences.size,
            bookmarkCount = envelope.bookmarks.size,
            noteCount = envelope.notes.size,
            memorizationCount = envelope.memorization.size,
            vocabCount = envelope.vocab.size,
            checksumValid = verifyChecksum(envelope)
        )
    }

    fun applyRestore(
        existing: BackupSnapshot,
        incoming: BackupEnvelope,
        mode: RestoreMode,
        requireValidChecksum: Boolean = true
    ): BackupSnapshot {
        if (requireValidChecksum && !verifyChecksum(incoming)) {
            throw IllegalArgumentException("Backup checksum verification failed.")
        }
        return when (mode) {
            RestoreMode.REPLACE -> BackupSnapshot(
                preferences = TreeMap(incoming.preferences),
                bookmarks = incoming.bookmarks.sortedBy { it.ayahKey },
                notes = incoming.notes.sortedBy { it.ayahKey },
                memorization = incoming.memorization.sortedBy { it.id },
                vocab = incoming.vocab.sortedBy { it.wordKey }
            )
            RestoreMode.MERGE -> BackupSnapshot(
                preferences = buildMap {
                    putAll(incoming.preferences)
                    putAll(existing.preferences)
                }.toSortedMap(),
                bookmarks = mergeByKey(existing.bookmarks, incoming.bookmarks, { it.ayahKey }, { it.updatedMs }),
                notes = mergeByKey(existing.notes, incoming.notes, { it.ayahKey }, { it.updatedMs }),
                memorization = mergeByKey(existing.memorization, incoming.memorization, { it.id }, { it.lastReviewMs }),
                vocab = mergeByKey(existing.vocab, incoming.vocab, { it.wordKey }, { it.lastReviewedMs })
            )
        }
    }

    fun pendingImportFile(cacheDir: File): File = File(cacheDir, PENDING_IMPORT_FILE_NAME)

    fun stagePendingImport(cacheDir: File, json: String): File {
        if (!cacheDir.exists()) {
            cacheDir.mkdirs()
        }
        val target = pendingImportFile(cacheDir)
        val tmp = File(cacheDir, "$PENDING_IMPORT_FILE_NAME.tmp")
        tmp.writeText(json, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(json, Charsets.UTF_8)
            tmp.delete()
        }
        return target
    }

    fun readPendingImport(cacheDir: File): String? {
        val file = pendingImportFile(cacheDir)
        if (!file.exists() || !file.isFile) return null
        return file.readText(Charsets.UTF_8)
    }

    fun clearPendingImport(cacheDir: File): Boolean {
        val file = pendingImportFile(cacheDir)
        return if (file.exists()) file.delete() else false
    }

    private fun buildCanonicalPayload(
        schemaVersion: Int,
        exportedAtMs: Long,
        preferences: Map<String, String>,
        bookmarks: List<AyahBookmark>,
        notes: List<AyahNote>,
        memorization: List<MemorizationCard>,
        vocab: List<VocabWord>
    ): String {
        val payload = linkedMapOf<String, Any?>(
            "schemaVersion" to schemaVersion,
            "exportedAtMs" to exportedAtMs,
            "preferences" to TreeMap(preferences),
            "bookmarks" to bookmarks.sortedBy { it.ayahKey }.map { it.toMap() },
            "notes" to notes.sortedBy { it.ayahKey }.map { it.toMap() },
            "memorization" to memorization.sortedBy { it.id }.map { it.toMap() },
            "vocab" to vocab.sortedBy { it.wordKey }.map { it.toMap() }
        )
        return SimpleJson.stringify(payload)
    }

    private fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        val out = StringBuilder(digest.size * 2)
        for (byte in digest) {
            val v = byte.toInt() and 0xFF
            out.append(HEX_CHARS[v ushr 4])
            out.append(HEX_CHARS[v and 0x0F])
        }
        return out.toString()
    }

    private fun <T> mergeByKey(
        existing: List<T>,
        incoming: List<T>,
        keySelector: (T) -> String,
        timestampSelector: (T) -> Long
    ): List<T> {
        val merged = TreeMap<String, T>()
        for (item in existing) {
            merged[keySelector(item)] = item
        }
        for (item in incoming) {
            val key = keySelector(item)
            val current = merged[key]
            if (current == null || timestampSelector(item) > timestampSelector(current)) {
                merged[key] = item
            }
        }
        return merged.values.toList()
    }

    private fun AyahBookmark.toMap(): Map<String, Any?> = linkedMapOf(
        "ayahKey" to ayahKey,
        "bookmarked" to bookmarked,
        "pinned" to pinned,
        "collectionName" to collectionName,
        "tagsCsv" to tagsCsv,
        "updatedMs" to updatedMs
    )

    private fun AyahNote.toMap(): Map<String, Any?> = linkedMapOf(
        "ayahKey" to ayahKey,
        "noteText" to noteText,
        "updatedMs" to updatedMs
    )

    private fun MemorizationCard.toMap(): Map<String, Any?> = linkedMapOf(
        "id" to id,
        "surahNumber" to surahNumber,
        "startAyah" to startAyah,
        "endAyah" to endAyah,
        "state" to state.name,
        "easeFactor" to easeFactor,
        "intervalDays" to intervalDays,
        "repetitions" to repetitions,
        "lastReviewMs" to lastReviewMs,
        "nextReviewMs" to nextReviewMs,
        "difficulty" to difficulty
    )

    private fun VocabWord.toMap(): Map<String, Any?> = linkedMapOf(
        "wordKey" to wordKey,
        "arabic" to arabic,
        "transliteration" to transliteration,
        "gloss" to gloss,
        "saved" to saved,
        "reviewCount" to reviewCount,
        "lastReviewedMs" to lastReviewedMs,
        "mastered" to mastered
    )

    private fun parsePreferences(raw: Any?): Map<String, String> {
        val obj = raw as? Map<*, *> ?: return emptyMap()
        val result = TreeMap<String, String>()
        for ((k, v) in obj) {
            val key = k as? String ?: continue
            if (v != null) result[key] = v.toString()
        }
        return result
    }

    private fun parseBookmarks(raw: Any?): List<AyahBookmark> {
        val list = raw as? List<*> ?: return emptyList()
        return list.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: throw IllegalArgumentException("Invalid bookmark entry.")
            val key = obj.requireString("ayahKey")
            AyahBookmark(
                ayahKey = key,
                bookmarked = obj.optionalBoolean("bookmarked", false),
                pinned = obj.optionalBoolean("pinned", false),
                collectionName = obj.optionalString("collectionName"),
                tagsCsv = obj.optionalString("tagsCsv"),
                updatedMs = obj.optionalLong("updatedMs", 0L)
            )
        }
    }

    private fun parseNotes(raw: Any?): List<AyahNote> {
        val list = raw as? List<*> ?: return emptyList()
        return list.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: throw IllegalArgumentException("Invalid note entry.")
            AyahNote(
                ayahKey = obj.requireString("ayahKey"),
                noteText = obj.optionalString("noteText"),
                updatedMs = obj.optionalLong("updatedMs", 0L)
            )
        }
    }

    private fun parseMemorization(raw: Any?): List<MemorizationCard> {
        val list = raw as? List<*> ?: return emptyList()
        return list.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: throw IllegalArgumentException("Invalid memorization entry.")
            val stateName = obj.optionalString("state").ifBlank { MemorizationState.NEW.name }
            val state = runCatching { MemorizationState.valueOf(stateName) }
                .getOrDefault(MemorizationState.NEW)
            MemorizationCard(
                id = obj.requireString("id"),
                surahNumber = obj.optionalLong("surahNumber", 1L).toInt(),
                startAyah = obj.optionalLong("startAyah", 1L).toInt(),
                endAyah = obj.optionalLong("endAyah", 1L).toInt(),
                state = state,
                easeFactor = obj.optionalDouble("easeFactor", 2.5),
                intervalDays = obj.optionalLong("intervalDays", 0L).toInt(),
                repetitions = obj.optionalLong("repetitions", 0L).toInt(),
                lastReviewMs = obj.optionalLong("lastReviewMs", 0L),
                nextReviewMs = obj.optionalLong("nextReviewMs", 0L),
                difficulty = obj.optionalLong("difficulty", 2L).toInt()
            )
        }
    }

    private fun parseVocab(raw: Any?): List<VocabWord> {
        val list = raw as? List<*> ?: return emptyList()
        return list.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: throw IllegalArgumentException("Invalid vocab entry.")
            VocabWord(
                wordKey = obj.requireString("wordKey"),
                arabic = obj.optionalString("arabic"),
                transliteration = obj.optionalString("transliteration"),
                gloss = obj.optionalString("gloss"),
                saved = obj.optionalBoolean("saved", false),
                reviewCount = obj.optionalLong("reviewCount", 0L).toInt(),
                lastReviewedMs = obj.optionalLong("lastReviewedMs", 0L),
                mastered = obj.optionalBoolean("mastered", false)
            )
        }
    }

    private fun Map<*, *>.requireString(key: String): String {
        val value = this[key] as? String
        if (value.isNullOrBlank()) throw IllegalArgumentException("Missing required string field: $key")
        return value
    }

    private fun Map<*, *>.optionalString(key: String): String =
        (this[key] as? String).orEmpty()

    private fun Map<*, *>.optionalBoolean(key: String, default: Boolean): Boolean =
        when (val v = this[key]) {
            is Boolean -> v
            is Number -> v.toInt() != 0
            is String -> v.equals("true", ignoreCase = true) || v == "1"
            else -> default
        }

    private fun Map<*, *>.requireLong(key: String): Long =
        when (val v = this[key]) {
            is Number -> v.toLong()
            is String -> v.toLongOrNull() ?: throw IllegalArgumentException("Invalid numeric field: $key")
            else -> throw IllegalArgumentException("Missing required numeric field: $key")
        }

    private fun Map<*, *>.optionalLong(key: String, default: Long): Long =
        when (val v = this[key]) {
            is Number -> v.toLong()
            is String -> v.toLongOrNull() ?: default
            else -> default
        }

    private fun Map<*, *>.optionalDouble(key: String, default: Double): Double =
        when (val v = this[key]) {
            is Number -> v.toDouble()
            is String -> v.toDoubleOrNull() ?: default
            else -> default
        }

    private const val HEX_CHARS = "0123456789abcdef"
}

/**
 * Minimal RFC 8259 JSON codec so backup serialization, parsing, and SHA-256 verification
 * stay pure Kotlin and run in standard JVM unit tests without `org.json` or Robolectric.
 */
private object SimpleJson {
    fun stringify(value: Any?): String = buildString {
        appendJson(value, this)
    }

    private fun appendJson(value: Any?, out: StringBuilder) {
        when (value) {
            null -> out.append("null")
            is Boolean -> out.append(if (value) "true" else "false")
            is Int, is Long -> out.append(value.toString())
            is Double -> {
                require(value.isFinite()) { "Non-finite double cannot be serialized to JSON: $value" }
                out.append(value.toString())
            }
            is Float -> {
                require(value.isFinite()) { "Non-finite float cannot be serialized to JSON: $value" }
                out.append(value.toString())
            }
            is String -> appendEscapedString(value, out)
            is Map<*, *> -> {
                out.append('{')
                var first = true
                for ((k, v) in value) {
                    if (!first) out.append(',')
                    first = false
                    appendEscapedString(k.toString(), out)
                    out.append(':')
                    appendJson(v, out)
                }
                out.append('}')
            }
            is List<*> -> {
                out.append('[')
                for (i in value.indices) {
                    if (i > 0) out.append(',')
                    appendJson(value[i], out)
                }
                out.append(']')
            }
            else -> appendEscapedString(value.toString(), out)
        }
    }

    private fun appendEscapedString(value: String, out: StringBuilder) {
        out.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> out.append("\\\"")
                '\\' -> out.append("\\\\")
                '\b' -> out.append("\\b")
                '\u000C' -> out.append("\\f")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        out.append("\\u")
                        out.append(ch.code.toString(16).padStart(4, '0'))
                    } else {
                        out.append(ch)
                    }
                }
            }
        }
        out.append('"')
    }

    fun parse(input: String): Any? {
        val parser = Parser(input)
        val result = parser.parseValue()
        parser.skipWhitespace()
        if (!parser.isAtEnd()) {
            throw IllegalArgumentException("Unexpected trailing JSON content at index ${parser.index}.")
        }
        return result
    }

    private class Parser(private val src: String) {
        var index: Int = 0

        fun isAtEnd(): Boolean = index >= src.length

        fun skipWhitespace() {
            while (index < src.length) {
                val ch = src[index]
                if (ch == ' ' || ch == '\t' || ch == '\n' || ch == '\r') {
                    index++
                } else {
                    break
                }
            }
        }

        fun parseValue(): Any? {
            skipWhitespace()
            if (isAtEnd()) throw IllegalArgumentException("Unexpected end of JSON input.")
            return when (src[index]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> parseLiteral("true", true)
                'f' -> parseLiteral("false", false)
                'n' -> parseLiteral("null", null)
                '-', in '0'..'9' -> parseNumber()
                else -> throw IllegalArgumentException("Unexpected JSON token '${src[index]}' at index $index.")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            expect('{')
            skipWhitespace()
            val result = LinkedHashMap<String, Any?>()
            if (peek() == '}') {
                index++
                return result
            }
            while (true) {
                skipWhitespace()
                if (peek() != '"') throw IllegalArgumentException("Expected object key at index $index.")
                val key = parseString()
                skipWhitespace()
                expect(':')
                val value = parseValue()
                result[key] = value
                skipWhitespace()
                when (peek()) {
                    ',' -> index++
                    '}' -> {
                        index++
                        return result
                    }
                    else -> throw IllegalArgumentException("Expected ',' or '}' in object at index $index.")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            expect('[')
            skipWhitespace()
            val result = ArrayList<Any?>()
            if (peek() == ']') {
                index++
                return result
            }
            while (true) {
                result.add(parseValue())
                skipWhitespace()
                when (peek()) {
                    ',' -> index++
                    ']' -> {
                        index++
                        return result
                    }
                    else -> throw IllegalArgumentException("Expected ',' or ']' in array at index $index.")
                }
            }
        }

        private fun parseString(): String {
            expect('"')
            val out = StringBuilder()
            while (!isAtEnd()) {
                val ch = src[index++]
                if (ch == '"') return out.toString()
                if (ch == '\\') {
                    if (isAtEnd()) throw IllegalArgumentException("Unterminated escape sequence.")
                    when (val esc = src[index++]) {
                        '"' -> out.append('"')
                        '\\' -> out.append('\\')
                        '/' -> out.append('/')
                        'b' -> out.append('\b')
                        'f' -> out.append('\u000C')
                        'n' -> out.append('\n')
                        'r' -> out.append('\r')
                        't' -> out.append('\t')
                        'u' -> {
                            if (index + 4 > src.length) {
                                throw IllegalArgumentException("Incomplete unicode escape at index $index.")
                            }
                            val hex = src.substring(index, index + 4)
                            out.append(hex.toInt(16).toChar())
                            index += 4
                        }
                        else -> throw IllegalArgumentException("Invalid escape sequence '\\$esc' at index $index.")
                    }
                } else {
                    out.append(ch)
                }
            }
            throw IllegalArgumentException("Unterminated JSON string.")
        }

        private fun parseLiteral(literal: String, value: Any?): Any? {
            if (!src.startsWith(literal, index)) {
                throw IllegalArgumentException("Invalid literal at index $index.")
            }
            index += literal.length
            return value
        }

        private fun parseNumber(): Number {
            val start = index
            if (peek() == '-') index++
            while (!isAtEnd() && src[index] in '0'..'9') index++
            var isFloating = false
            if (!isAtEnd() && src[index] == '.') {
                isFloating = true
                index++
                while (!isAtEnd() && src[index] in '0'..'9') index++
            }
            if (!isAtEnd() && (src[index] == 'e' || src[index] == 'E')) {
                isFloating = true
                index++
                if (!isAtEnd() && (src[index] == '+' || src[index] == '-')) index++
                while (!isAtEnd() && src[index] in '0'..'9') index++
            }
            val token = src.substring(start, index)
            return if (isFloating) {
                token.toDoubleOrNull() ?: throw IllegalArgumentException("Invalid number '$token'.")
            } else {
                token.toLongOrNull()
                    ?: token.toDoubleOrNull()
                    ?: throw IllegalArgumentException("Invalid number '$token'.")
            }
        }

        private fun peek(): Char? = if (index < src.length) src[index] else null

        private fun expect(expected: Char) {
            if (isAtEnd() || src[index] != expected) {
                throw IllegalArgumentException("Expected '$expected' at index $index.")
            }
            index++
        }
    }
}
