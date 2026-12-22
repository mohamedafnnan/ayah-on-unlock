package com.example.verses

import java.io.File
import java.util.Locale

/**
 * Pure Kotlin catalog and local cache helper for Surah-level Qur'an audio.
 *
 * Audio is strictly Surah-level (`1..114` MP3 streams on Islamic Network CDN, stored locally
 * as `001.mp3..114.mp3`). No ayah-level timestamps are fabricated.
 */
data class ReciterInfo(
    val id: String,
    val name: String,
    val style: String,
    val baseUrl: String,
    val licenseNote: String,
    val sourceAttribution: String
)

object AudioCatalog {
    const val DEFAULT_RECITER_ID = "ar.alafasy"
    const val MIN_SURAH = 1
    const val MAX_SURAH = 114
    const val AUDIO_DIR_NAME = "audio"
    const val SURAH_ONLY_DISCLOSURE = "Surah-level recitation (no fabricated ayah timestamps)"

    private const val LICENSE_NOTE =
        "Surah-level streaming/download; verify upstream terms before store distribution"

    val playbackSpeeds: List<Float> = listOf(0.75f, 1.0f, 1.25f, 1.5f)

    /**
     * Verified open-access Surah-level reciters served via Islamic Network CDN.
     *
     * URL pattern: `https://cdn.islamic.network/quran/audio-surah/128/{reciterId}/{surah}.mp3`
     * where `{surah}` is the unpadded integer Surah number `1..114`.
     */
    val reciters: List<ReciterInfo> = listOf(
        ReciterInfo(
            id = "ar.alafasy",
            name = "Mishary Rashid Alafasy",
            style = "Murattal",
            baseUrl = "https://cdn.islamic.network/quran/audio-surah/128/ar.alafasy",
            licenseNote = LICENSE_NOTE,
            sourceAttribution = "Islamic Network CDN (cdn.islamic.network/quran/audio-surah/128/ar.alafasy/{surah}.mp3)"
        ),
        ReciterInfo(
            id = "ar.husary",
            name = "Mahmoud Khalil Al-Husary",
            style = "Murattal",
            baseUrl = "https://cdn.islamic.network/quran/audio-surah/128/ar.husary",
            licenseNote = LICENSE_NOTE,
            sourceAttribution = "Islamic Network CDN (cdn.islamic.network/quran/audio-surah/128/ar.husary/{surah}.mp3)"
        ),
        ReciterInfo(
            id = "ar.minshawi",
            name = "Mohamed Siddiq El-Minshawi",
            style = "Murattal",
            baseUrl = "https://cdn.islamic.network/quran/audio-surah/128/ar.minshawi",
            licenseNote = LICENSE_NOTE,
            sourceAttribution = "Islamic Network CDN (cdn.islamic.network/quran/audio-surah/128/ar.minshawi/{surah}.mp3)"
        )
    )

    fun reciterById(id: String?): ReciterInfo {
        val cleaned = id?.trim().orEmpty()
        return reciters.firstOrNull { it.id.equals(cleaned, ignoreCase = true) }
            ?: reciters.first()
    }

    fun requireValidSurah(surahNumber: Int): Int {
        require(surahNumber in MIN_SURAH..MAX_SURAH) {
            "Surah number must be between $MIN_SURAH and $MAX_SURAH, got $surahNumber"
        }
        return surahNumber
    }

    fun paddedSurah(surahNumber: Int): String =
        requireValidSurah(surahNumber).toString().padStart(3, '0')

    /**
     * Returns the streaming/download URL for the given reciter and Surah number (`1..114`).
     * `cdn.islamic.network` serves unpadded integer filenames (`1.mp3` .. `114.mp3`).
     */
    fun surahUrl(reciterId: String, surahNumber: Int): String {
        val validSurah = requireValidSurah(surahNumber)
        val reciter = reciterById(reciterId)
        return "${reciter.baseUrl}/$validSurah.mp3"
    }

    /**
     * Safe relative cache path using canonical reciter ID and zero-padded Surah filename.
     * Unknown or malformed `reciterId` values fall back to [DEFAULT_RECITER_ID].
     */
    fun relativeCachePath(reciterId: String, surahNumber: Int): String {
        val reciter = reciterById(reciterId)
        return "$AUDIO_DIR_NAME/${reciter.id}/${paddedSurah(surahNumber)}.mp3"
    }

    fun surahFile(filesDir: File, reciterId: String, surahNumber: Int): File =
        File(filesDir, relativeCachePath(reciterId, surahNumber))

    fun isSurahDownloaded(filesDir: File, reciterId: String, surahNumber: Int): Boolean {
        val file = surahFile(filesDir, reciterId, surahNumber)
        return file.isFile && file.length() > 0L
    }

    fun downloadedSurahNumbers(filesDir: File, reciterId: String): List<Int> {
        val reciter = reciterById(reciterId)
        val dir = File(filesDir, "$AUDIO_DIR_NAME/${reciter.id}")
        if (!dir.isDirectory) return emptyList()
        return dir.listFiles()
            .orEmpty()
            .asSequence()
            .filter { it.isFile && it.name.endsWith(".mp3") && it.length() > 0L }
            .mapNotNull { it.name.removeSuffix(".mp3").toIntOrNull() }
            .filter { it in MIN_SURAH..MAX_SURAH }
            .sorted()
            .toList()
    }

    fun downloadedSizeBytes(filesDir: File, reciterId: String? = null): Long {
        val targetDir = if (reciterId.isNullOrBlank()) {
            File(filesDir, AUDIO_DIR_NAME)
        } else {
            val reciter = reciterById(reciterId)
            File(filesDir, "$AUDIO_DIR_NAME/${reciter.id}")
        }
        if (!targetDir.exists()) return 0L
        return targetDir.walkTopDown()
            .filter { it.isFile && it.name.endsWith(".mp3") }
            .sumOf { it.length().coerceAtLeast(0L) }
    }

    fun deleteDownloadedSurah(filesDir: File, reciterId: String, surahNumber: Int): Boolean {
        val mp3File = surahFile(filesDir, reciterId, surahNumber)
        val partFile = File(mp3File.parentFile, "${mp3File.name}.part")
        val deletedMp3 = if (mp3File.exists()) mp3File.delete() else false
        if (partFile.exists()) partFile.delete()
        return deletedMp3
    }

    fun deleteAllDownloads(filesDir: File, reciterId: String? = null): Int {
        val targetDir = if (reciterId.isNullOrBlank()) {
            File(filesDir, AUDIO_DIR_NAME)
        } else {
            val reciter = reciterById(reciterId)
            File(filesDir, "$AUDIO_DIR_NAME/${reciter.id}")
        }
        if (!targetDir.exists()) return 0
        var deletedCount = 0
        val files = targetDir.walkBottomUp().toList()
        for (entry in files) {
            if (entry == targetDir) continue
            if (entry.isFile) {
                val isMp3 = entry.name.endsWith(".mp3")
                if (entry.delete() && isMp3) {
                    deletedCount++
                }
            } else if (entry.isDirectory && entry.list().isNullOrEmpty()) {
                entry.delete()
            }
        }
        return deletedCount
    }

    fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "$safe B"
            safe < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", safe / 1024.0)
            safe < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", safe / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", safe / (1024.0 * 1024.0 * 1024.0))
        }
    }
}
