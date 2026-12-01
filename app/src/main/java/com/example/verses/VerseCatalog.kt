package com.example.verses

import android.content.res.AssetManager
import org.json.JSONArray
import org.json.JSONObject

data class QuranWord(
    val arabic: String,
    val transliteration: String,
    val gloss: String
)

data class CatalogAyah(
    val chapterNumber: Int,
    val surahName: String,
    val ayahNumber: Int,
    val arabic: String,
    val transliteration: String,
    val words: List<QuranWord>,
    val english: String,
    val topics: Set<String>,
    val page: Int,
    val juz: Int,
    val hizb: Int,
    val ruku: Int
) {
    val key: String get() = "$chapterNumber:$ayahNumber"
    val reference: String get() = "$chapterNumber:$ayahNumber · $surahName"
}

object VerseCatalog {
    fun load(assets: AssetManager): List<CatalogAyah> {
        val topicIndex = JSONObject(assets.open("ayah_topics.json").bufferedReader().use { it.readText() })
        val structureIndex = JSONObject(assets.open("quran_structure.json").bufferedReader().use { it.readText() })
        val verses = JSONArray(assets.open("verses.json").bufferedReader().use { it.readText() })
        require(verses.length() == 6236 && structureIndex.length() == verses.length()) {
            "The bundled Hafs Qur'an text and structure index must contain the same 6,236 ayahs."
        }
        return (0 until verses.length()).map { index ->
            val item = verses.getJSONObject(index)
            val coordinate = item.optString("ref").substringAfterLast(' ').split(':')
            val chapter = coordinate.getOrNull(0)?.toIntOrNull()
                ?: error("Invalid Surah number in ${item.optString("ref")}")
            val ayah = coordinate.getOrNull(1)?.toIntOrNull()
                ?: error("Invalid ayah number in ${item.optString("ref")}")
            val key = "$chapter:$ayah"
            val tagArray = topicIndex.optJSONArray(key) ?: JSONArray()
            val wordArray = item.optJSONArray("words") ?: JSONArray()
            val wordList = (0 until wordArray.length()).mapNotNull { wordIndex ->
                wordArray.optJSONObject(wordIndex)?.let { word ->
                    QuranWord(
                        arabic = word.optString("ar"),
                        transliteration = word.optString("tr"),
                        gloss = word.optString("en").trim()
                    )
                }
            }
            val structure = structureIndex.optJSONObject(key)
                ?: error("Missing Qur'an structure metadata for $key")
            CatalogAyah(
                chapterNumber = chapter,
                surahName = item.optString("surah"),
                ayahNumber = ayah,
                arabic = item.optString("ar"),
                transliteration = wordList.map { it.transliteration }.filter { it.isNotBlank() }.joinToString(" "),
                words = wordList,
                english = item.optString("en"),
                topics = (0 until tagArray.length()).map { tagArray.optString(it) }.toSet(),
                page = structure.getInt("page"),
                juz = structure.getInt("juz"),
                hizb = structure.getInt("hizb"),
                ruku = structure.getInt("ruku")
            )
        }
    }

    fun filter(verses: List<CatalogAyah>, topicId: String, surahs: Set<Int>?): List<CatalogAyah> =
        verses.filter { verse ->
            (surahs == null || verse.chapterNumber in surahs) &&
                VerseTopicFilters.matches(topicId, verse.topics)
        }

    fun parseReference(query: String, verses: List<CatalogAyah>): CatalogAyah? {
        val value = query.trim()
        val direct = Regex("^(\\d{1,3})\\s*[:/.]\\s*(\\d{1,3})$").matchEntire(value)
        if (direct != null) return find(verses, direct.groupValues[1].toInt(), direct.groupValues[2].toInt())
        val numeric = Regex("^(\\d{1,3})\\s+(\\d{1,3})$").matchEntire(value)
        if (numeric != null) return find(verses, numeric.groupValues[1].toInt(), numeric.groupValues[2].toInt())
        val named = Regex("^(.+?)\\s+(\\d{1,3})$").matchEntire(value) ?: return null
        val surahQuery = normalize(named.groupValues[1])
        val ayah = named.groupValues[2].toIntOrNull() ?: return null
        val chapter = verses.asSequence().map { it.chapterNumber to it.surahName }.distinct().firstOrNull { (_, name) ->
            val normalizedName = normalize(name)
            normalizedName == surahQuery || normalizedName.contains(surahQuery) || surahQuery.contains(normalizedName)
        }?.first ?: return null
        return find(verses, chapter, ayah)
    }

    private fun find(verses: List<CatalogAyah>, chapter: Int, ayah: Int): CatalogAyah? =
        verses.firstOrNull { it.chapterNumber == chapter && it.ayahNumber == ayah }

    private fun normalize(value: String): String = value.lowercase().filter(Char::isLetterOrDigit)
}
