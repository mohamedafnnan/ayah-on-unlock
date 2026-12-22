package com.example.verses

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class AudioCatalogTest {

    @Test
    fun surahUrl_formatsFirstAndLastSurahForAllReciters() {
        assertEquals(3, AudioCatalog.reciters.size)
        for (reciter in AudioCatalog.reciters) {
            assertEquals(
                "https://cdn.islamic.network/quran/audio-surah/128/${reciter.id}/1.mp3",
                AudioCatalog.surahUrl(reciter.id, 1)
            )
            assertEquals(
                "https://cdn.islamic.network/quran/audio-surah/128/${reciter.id}/114.mp3",
                AudioCatalog.surahUrl(reciter.id, 114)
            )
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun surahUrl_throwsForZero() {
        AudioCatalog.surahUrl("ar.alafasy", 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun surahUrl_throwsForNegative() {
        AudioCatalog.surahUrl("ar.alafasy", -5)
    }

    @Test(expected = IllegalArgumentException::class)
    fun surahUrl_throwsFor115() {
        AudioCatalog.surahUrl("ar.alafasy", 115)
    }

    @Test
    fun paddedSurah_andCachePath_areCanonicalAndSafe() {
        assertEquals("001", AudioCatalog.paddedSurah(1))
        assertEquals("018", AudioCatalog.paddedSurah(18))
        assertEquals("114", AudioCatalog.paddedSurah(114))
        assertEquals("audio/ar.husary/001.mp3", AudioCatalog.relativeCachePath("ar.husary", 1))
        assertEquals("audio/ar.minshawi/114.mp3", AudioCatalog.relativeCachePath("ar.minshawi", 114))
        // Unknown/traversal reciter ID safely falls back to default reciter.
        assertEquals("audio/ar.alafasy/036.mp3", AudioCatalog.relativeCachePath("../evil", 36))
    }

    @Test
    fun reciterById_matchesExactOrFallsBackToDefault() {
        assertEquals("ar.husary", AudioCatalog.reciterById("ar.husary").id)
        assertEquals("ar.minshawi", AudioCatalog.reciterById("AR.MINSHAWI").id)
        assertEquals(AudioCatalog.DEFAULT_RECITER_ID, AudioCatalog.reciterById(null).id)
        assertEquals(AudioCatalog.DEFAULT_RECITER_ID, AudioCatalog.reciterById("unknown.reciter").id)
    }

    @Test
    fun formatBytes_handlesBoundariesCleanly() {
        assertEquals("0 B", AudioCatalog.formatBytes(-10L))
        assertEquals("0 B", AudioCatalog.formatBytes(0L))
        assertEquals("512 B", AudioCatalog.formatBytes(512L))
        assertEquals("1.0 KB", AudioCatalog.formatBytes(1024L))
        assertEquals("1.5 MB", AudioCatalog.formatBytes((1.5 * 1024 * 1024).toLong()))
        assertEquals("1.25 GB", AudioCatalog.formatBytes((1.25 * 1024 * 1024 * 1024).toLong()))
    }

    @Test
    fun fileHelpers_trackSizesListSurahsAndDeleteCleanly() {
        val tempDir = Files.createTempDirectory("ayah_audio_test").toFile()
        try {
            assertEquals(0L, AudioCatalog.downloadedSizeBytes(tempDir))
            assertFalse(AudioCatalog.isSurahDownloaded(tempDir, "ar.alafasy", 1))

            val f1 = AudioCatalog.surahFile(tempDir, "ar.alafasy", 1)
            val f18 = AudioCatalog.surahFile(tempDir, "ar.alafasy", 18)
            val fPart = File(f1.parentFile, "002.mp3.part")
            val other = AudioCatalog.surahFile(tempDir, "ar.husary", 114)

            f1.parentFile?.mkdirs()
            other.parentFile?.mkdirs()
            f1.writeBytes(ByteArray(1000))
            f18.writeBytes(ByteArray(2500))
            fPart.writeBytes(ByteArray(9999))
            other.writeBytes(ByteArray(4000))

            assertTrue(AudioCatalog.isSurahDownloaded(tempDir, "ar.alafasy", 1))
            assertFalse(AudioCatalog.isSurahDownloaded(tempDir, "ar.alafasy", 2))
            assertEquals(listOf(1, 18), AudioCatalog.downloadedSurahNumbers(tempDir, "ar.alafasy"))
            assertEquals(listOf(114), AudioCatalog.downloadedSurahNumbers(tempDir, "ar.husary"))

            // Size ignores .part temporary files.
            assertEquals(3500L, AudioCatalog.downloadedSizeBytes(tempDir, "ar.alafasy"))
            assertEquals(4000L, AudioCatalog.downloadedSizeBytes(tempDir, "ar.husary"))
            assertEquals(7500L, AudioCatalog.downloadedSizeBytes(tempDir))

            // Single-Surah delete removes only that file (and any matching .part).
            assertTrue(AudioCatalog.deleteDownloadedSurah(tempDir, "ar.alafasy", 1))
            assertFalse(AudioCatalog.isSurahDownloaded(tempDir, "ar.alafasy", 1))
            assertEquals(2500L, AudioCatalog.downloadedSizeBytes(tempDir, "ar.alafasy"))

            // Delete all for one reciter leaves the other intact.
            assertEquals(1, AudioCatalog.deleteAllDownloads(tempDir, "ar.alafasy"))
            assertEquals(0L, AudioCatalog.downloadedSizeBytes(tempDir, "ar.alafasy"))
            assertFalse(fPart.exists())
            assertEquals(4000L, AudioCatalog.downloadedSizeBytes(tempDir, "ar.husary"))

            // Delete all across all reciters.
            assertEquals(1, AudioCatalog.deleteAllDownloads(tempDir))
            assertEquals(0L, AudioCatalog.downloadedSizeBytes(tempDir))
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
