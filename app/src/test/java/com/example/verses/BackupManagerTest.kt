package com.example.verses

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class BackupManagerTest {

    private fun sampleSnapshot(baseTime: Long = 1000L): BackupSnapshot = BackupSnapshot(
        preferences = mapOf(
            "wallpaper_theme" to "sage",
            "show_wallpaper_clock" to "true"
        ),
        bookmarks = listOf(
            AyahBookmark("2:255", bookmarked = true, pinned = true, collectionName = "Protection", tagsCsv = "kursi,tawheed", updatedMs = baseTime),
            AyahBookmark("94:5", bookmarked = true, pinned = false, collectionName = "Ease", tagsCsv = "patience", updatedMs = baseTime + 10)
        ),
        notes = listOf(
            AyahNote("2:255", "Reflect on Allah's sovereignty.\nSecond line with \"quotes\" and unicode: ആയത്ത്", updatedMs = baseTime + 20)
        ),
        memorization = listOf(
            MemorizationCard("1:1-7", 1, 1, 7, MemorizationState.REVIEWING, 2.5, 6, 2, baseTime, baseTime + 6 * 86_400_000L, 2)
        ),
        vocab = listOf(
            VocabWord("ar_rahma", "رَحْمَة", "raḥmah", "mercy", saved = true, reviewCount = 3, lastReviewedMs = baseTime + 5, mastered = false)
        )
    )

    @Test
    fun encodePreviewAndParseRoundTripWithValidChecksum() {
        val snapshot = sampleSnapshot()
        val json = BackupManager.encode(snapshot, exportedAtMs = 1_700_000_000_000L)

        val preview = BackupManager.preview(json)
        assertEquals(BackupManager.SCHEMA_VERSION, preview.schemaVersion)
        assertEquals(1_700_000_000_000L, preview.exportedAtMs)
        assertEquals(2, preview.preferenceCount)
        assertEquals(2, preview.bookmarkCount)
        assertEquals(1, preview.noteCount)
        assertEquals(1, preview.memorizationCount)
        assertEquals(1, preview.vocabCount)
        assertTrue(preview.checksumValid)

        val envelope = BackupManager.parseEnvelope(json)
        assertTrue(BackupManager.verifyChecksum(envelope))
        assertEquals(snapshot.bookmarks.sortedBy { it.ayahKey }, envelope.bookmarks)
        assertEquals(snapshot.notes.sortedBy { it.ayahKey }, envelope.notes)
        assertEquals(snapshot.memorization.sortedBy { it.id }, envelope.memorization)
        assertEquals(snapshot.vocab.sortedBy { it.wordKey }, envelope.vocab)
        assertEquals(snapshot.preferences, envelope.preferences)
    }

    @Test
    fun tamperedPayloadFailsChecksumAndBlocksRestore() {
        val json = BackupManager.encode(sampleSnapshot(), exportedAtMs = 5000L)
        val tampered = json.replace("Protection", "Tampered")

        val preview = BackupManager.preview(tampered)
        assertFalse(preview.checksumValid)

        val envelope = BackupManager.parseEnvelope(tampered)
        try {
            BackupManager.applyRestore(BackupSnapshot(), envelope, RestoreMode.REPLACE)
            throw AssertionError("Expected IllegalArgumentException on invalid checksum")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("checksum", ignoreCase = true))
        }
    }

    @Test
    fun mergeRestorePreservesExistingDataAndPicksNewerTimestamps() {
        val existing = BackupSnapshot(
            preferences = mapOf("wallpaper_theme" to "obsidian", "existing_only" to "1"),
            bookmarks = listOf(
                AyahBookmark("2:255", bookmarked = true, pinned = false, collectionName = "ExistingNewer", tagsCsv = "", updatedMs = 5000L),
                AyahBookmark("112:1", bookmarked = true, pinned = true, collectionName = "Ikhlas", tagsCsv = "", updatedMs = 100L)
            ),
            notes = listOf(
                AyahNote("2:255", "Older note", updatedMs = 100L)
            )
        )
        val incomingSnapshot = BackupSnapshot(
            preferences = mapOf("wallpaper_theme" to "sage", "incoming_only" to "2"),
            bookmarks = listOf(
                AyahBookmark("2:255", bookmarked = true, pinned = true, collectionName = "IncomingOlder", tagsCsv = "", updatedMs = 1000L),
                AyahBookmark("94:5", bookmarked = true, pinned = false, collectionName = "Ease", tagsCsv = "", updatedMs = 2000L)
            ),
            notes = listOf(
                AyahNote("2:255", "Newer note", updatedMs = 2000L)
            )
        )
        val incomingEnvelope = BackupManager.parseEnvelope(BackupManager.encode(incomingSnapshot, exportedAtMs = 9999L))

        val merged = BackupManager.applyRestore(existing, incomingEnvelope, RestoreMode.MERGE)
        // Existing preference preserved; incoming new key added
        assertEquals("obsidian", merged.preferences["wallpaper_theme"])
        assertEquals("1", merged.preferences["existing_only"])
        assertEquals("2", merged.preferences["incoming_only"])

        // Bookmarks merged by updatedMs; existing-only kept
        val byKey = merged.bookmarks.associateBy { it.ayahKey }
        assertEquals(3, byKey.size)
        assertEquals("ExistingNewer", byKey["2:255"]?.collectionName)
        assertEquals("Ikhlas", byKey["112:1"]?.collectionName)
        assertEquals("Ease", byKey["94:5"]?.collectionName)

        // Newer incoming note wins over older existing note
        assertEquals("Newer note", merged.notes.single { it.ayahKey == "2:255" }.noteText)
    }

    @Test
    fun replaceRestoreUsesIncomingStateExactly() {
        val existing = BackupSnapshot(
            preferences = mapOf("only_old" to "yes"),
            notes = listOf(AyahNote("1:1", "Old note", updatedMs = 99999L))
        )
        val incomingSnapshot = sampleSnapshot()
        val incomingEnvelope = BackupManager.parseEnvelope(BackupManager.encode(incomingSnapshot, exportedAtMs = 100L))

        val replaced = BackupManager.applyRestore(existing, incomingEnvelope, RestoreMode.REPLACE)
        assertNull(replaced.preferences["only_old"])
        assertEquals(incomingSnapshot.notes, replaced.notes)
        assertEquals(incomingSnapshot.bookmarks.sortedBy { it.ayahKey }, replaced.bookmarks)
    }

    @Test
    fun stageReadAndClearPendingImportPersistsToDisk() {
        val tempDir = Files.createTempDirectory("backup_stage_test").toFile()
        try {
            val payload = BackupManager.encode(sampleSnapshot(), exportedAtMs = 42L)
            assertNull(BackupManager.readPendingImport(tempDir))

            val staged = BackupManager.stagePendingImport(tempDir, payload)
            assertTrue(staged.exists())
            assertEquals(BackupManager.PENDING_IMPORT_FILE_NAME, staged.name)
            assertEquals(payload, BackupManager.readPendingImport(tempDir))

            assertTrue(BackupManager.clearPendingImport(tempDir))
            assertNull(BackupManager.readPendingImport(tempDir))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsFutureSchemaVersion() {
        BackupManager.parseEnvelope("""{"schemaVersion":99,"exportedAtMs":0,"sha256":""}""")
    }
}
