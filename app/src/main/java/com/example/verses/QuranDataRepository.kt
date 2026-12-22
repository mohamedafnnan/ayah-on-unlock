package com.example.verses

import android.content.Context
import android.content.res.AssetManager
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

data class MalayalamAyahData(
    val translation: String,
    val footnotes: List<String>
)

data class QuranDataset(
    val verses: List<CatalogAyah>,
    val versesByKey: Map<String, CatalogAyah>,
    val malayalam: Map<String, MalayalamAyahData>,
    val tafsirEn: Map<String, String>,
    val surahContexts: Map<Int, String>,
    val duas: List<DuaEntry>
)

object QuranDataRepository {
    @Volatile
    private var cached: QuranDataset? = null
    private val loadLock = Any()
    private val executor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "quran-data-loader").apply { isDaemon = true }
    }
    private val mainHandler = Handler(Looper.getMainLooper())

    fun getLoadedOrNull(): QuranDataset? = cached

    fun loadBlocking(context: Context): QuranDataset {
        cached?.let { return it }
        synchronized(loadLock) {
            cached?.let { return it }
            val loaded = loadFromAssets(context.applicationContext.assets)
            cached = loaded
            return loaded
        }
    }

    fun loadAsync(context: Context, onLoaded: (QuranDataset) -> Unit) {
        cached?.let { dataset ->
            if (Looper.myLooper() == Looper.getMainLooper()) {
                onLoaded(dataset)
            } else {
                mainHandler.post { onLoaded(dataset) }
            }
            return
        }
        val appContext = context.applicationContext
        executor.execute {
            val dataset = loadBlocking(appContext)
            mainHandler.post { onLoaded(dataset) }
        }
    }

    fun dailyAyahForDay(verses: List<CatalogAyah>, epochDay: Long): CatalogAyah {
        require(verses.isNotEmpty()) { "Cannot select daily ayah from an empty list." }
        // Deterministic splitmix64 mixing so consecutive days jump cleanly across the Qur'an
        var h = epochDay * 0x9E3779B97F4A7C15uL.toLong()
        h = (h xor (h ushr 30)) * 0xBF58476D1CE4E5B9uL.toLong()
        h = (h xor (h ushr 27)) * 0x94D049BB133111EBuL.toLong()
        h = h xor (h ushr 31)
        val index = Math.floorMod(h, verses.size.toLong()).toInt()
        return verses[index]
    }

    fun malayalamTranslationsMap(dataset: QuranDataset): Map<String, String> =
        dataset.malayalam.mapValues { it.value.translation }

    private fun loadFromAssets(assets: AssetManager): QuranDataset {
        val topicIndex = JSONObject(assets.readAssetText("ayah_topics.json"))
        val structureIndex = JSONObject(assets.readAssetText("quran_structure.json"))
        val rawVerses = JSONArray(assets.readAssetText("verses.json"))
        require(rawVerses.length() == 6236 && structureIndex.length() == rawVerses.length()) {
            "The bundled Hafs Qur'an text and structure index must contain the same 6,236 ayahs."
        }

        val verses = ArrayList<CatalogAyah>(rawVerses.length())
        val versesByKey = LinkedHashMap<String, CatalogAyah>(rawVerses.length())
        val surahContexts = LinkedHashMap<Int, String>(114)

        for (index in 0 until rawVerses.length()) {
            val item = rawVerses.getJSONObject(index)
            val coordinate = item.optString("ref").substringAfterLast(' ').split(':')
            val chapter = coordinate.getOrNull(0)?.toIntOrNull()
                ?: error("Invalid Surah number in ${item.optString("ref")}")
            val ayah = coordinate.getOrNull(1)?.toIntOrNull()
                ?: error("Invalid ayah number in ${item.optString("ref")}")
            val key = "$chapter:$ayah"

            val contextText = item.optString("context").trim()
            if (contextText.isNotEmpty() && !surahContexts.containsKey(chapter)) {
                surahContexts[chapter] = contextText
            }

            val tagArray = topicIndex.optJSONArray(key) ?: JSONArray()
            val tags = LinkedHashSet<String>(tagArray.length())
            for (tagIndex in 0 until tagArray.length()) {
                val tag = tagArray.optString(tagIndex)
                if (tag.isNotEmpty()) tags.add(tag)
            }

            val wordArray = item.optJSONArray("words") ?: JSONArray()
            val wordList = ArrayList<QuranWord>(wordArray.length())
            for (wordIndex in 0 until wordArray.length()) {
                val word = wordArray.optJSONObject(wordIndex) ?: continue
                wordList.add(
                    QuranWord(
                        arabic = word.optString("ar"),
                        transliteration = word.optString("tr"),
                        gloss = word.optString("en").trim()
                    )
                )
            }

            val structure = structureIndex.optJSONObject(key)
                ?: error("Missing Qur'an structure metadata for $key")

            val catalogAyah = CatalogAyah(
                chapterNumber = chapter,
                surahName = item.optString("surah"),
                ayahNumber = ayah,
                arabic = item.optString("ar"),
                transliteration = wordList.asSequence()
                    .map { it.transliteration }
                    .filter { it.isNotBlank() }
                    .joinToString(" "),
                words = wordList,
                english = item.optString("en"),
                topics = tags,
                page = structure.getInt("page"),
                juz = structure.getInt("juz"),
                hizb = structure.getInt("hizb"),
                ruku = structure.getInt("ruku")
            )
            verses.add(catalogAyah)
            versesByKey[key] = catalogAyah
        }

        val malayalam = loadMalayalam(assets)
        val tafsirEn = loadTafsirEn(assets)
        val duas = DuaCatalog.load(assets)

        return QuranDataset(
            verses = verses,
            versesByKey = versesByKey,
            malayalam = malayalam,
            tafsirEn = tafsirEn,
            surahContexts = surahContexts,
            duas = duas
        )
    }

    private fun loadMalayalam(assets: AssetManager): Map<String, MalayalamAyahData> {
        val chapters = JSONArray(assets.readAssetText("malayalam_translation.json"))
        val result = LinkedHashMap<String, MalayalamAyahData>(6236)
        for (chapterIndex in 0 until chapters.length()) {
            val chapter = chapters.optJSONObject(chapterIndex) ?: continue
            val chapterId = chapter.optInt("id", -1)
            if (chapterId <= 0) continue
            val verses = chapter.optJSONArray("verses") ?: continue
            for (verseIndex in 0 until verses.length()) {
                val verse = verses.optJSONObject(verseIndex) ?: continue
                val ayahId = verse.optInt("id", -1)
                if (ayahId <= 0) continue
                val translation = verse.optString("translation").trim()
                val footnotes = parseFootnotes(verse.opt("footnotes"))
                result["$chapterId:$ayahId"] = MalayalamAyahData(
                    translation = translation,
                    footnotes = footnotes
                )
            }
        }
        return result
    }

    private fun parseFootnotes(raw: Any?): List<String> = when (raw) {
        is String -> raw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
        is JSONArray -> buildList(raw.length()) {
            for (i in 0 until raw.length()) {
                val entry = raw.optString(i).trim()
                if (entry.isNotEmpty()) add(entry)
            }
        }
        is JSONObject -> buildList(raw.length()) {
            val keys = raw.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val value = raw.optString(k).trim()
                if (value.isNotEmpty()) add(value)
            }
        }
        else -> emptyList()
    }

    private fun loadTafsirEn(assets: AssetManager): Map<String, String> {
        val json = JSONObject(assets.readAssetText("ayah_tafsir_mukhtasar_en.json"))
        val result = LinkedHashMap<String, String>(json.length())
        val keys = json.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val text = json.optString(key).trim()
            if (text.isNotEmpty()) {
                result[key] = text
            }
        }
        return result
    }

    private fun AssetManager.readAssetText(path: String): String =
        open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
}
