package com.example.verses

import android.app.Activity
import android.app.AlertDialog
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
    private val preferences by lazy { getSharedPreferences("wallpaper_settings", MODE_PRIVATE) }
    private val themes = listOf(
        Theme("Black", "black", Color.BLACK, Color.BLACK),
        Theme("White", "white", Color.WHITE, Color.WHITE)
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val density = resources.displayMetrics.density
        val padding = (24 * density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(padding, padding, padding, padding)
        }

        root.addView(TextView(this).apply {
            text = "Verse on Unlock"
            textSize = 28f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(20, 58, 47))
        })
        root.addView(TextView(this).apply {
            text = "A fresh Quran verse whenever your phone wakes, with English word-by-word meanings to help you learn Arabic naturally."
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, (12 * density).toInt(), 0, padding)
        })

        root.addView(TextView(this).apply {
            text = "Wallpaper background"
            textSize = 16f
            setTextColor(Color.rgb(20, 58, 47))
            setPadding(0, 0, 0, (8 * density).toInt())
        })

        val selectedLabel = TextView(this).apply {
            textSize = 13f
            setPadding(0, (8 * density).toInt(), 0, (16 * density).toInt())
            gravity = Gravity.CENTER
        }
        root.addView(selectedLabel)

        themes.forEach { theme ->
            val button = Button(this)
            button.apply {
                text = theme.label
                isAllCaps = false
                setTextColor(if (theme.key == "white") Color.BLACK else Color.WHITE)
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(theme.startColor, theme.endColor)
                ).apply { cornerRadius = 18f * density }
                setPadding((16 * density).toInt(), 0, (16 * density).toInt(), 0)
                setOnClickListener {
                    preferences.edit().putString("theme", theme.key).apply()
                    selectedLabel.text = "Selected: ${theme.label}"
                    renderSelection(button, theme)
                }
            }
            root.addView(button, LinearLayout.LayoutParams(-1, (52 * density).toInt()).apply {
                bottomMargin = (8 * density).toInt()
            })
            if (preferences.getString("theme", "black") == theme.key) {
                selectedLabel.text = "Selected: ${theme.label}"
                renderSelection(button, theme)
            }
        }

        root.addView(TextView(this).apply {
            text = "Choose what appears"
            textSize = 16f
            setTextColor(Color.rgb(20, 58, 47))
            setPadding(0, (16 * density).toInt(), 0, (4 * density).toInt())
        })
        addVisibilityToggle(root, "Arabic verse", "show_arabic", true)
        addVisibilityToggle(root, "Ayah translation", "show_translation", true)
        addTranslationLanguageChoice(root, density)
        addVerseSelectionControls(root, density)
        addVisibilityToggle(root, "Surah and ayah reference", "show_reference", true)
        addVisibilityToggle(root, "Word-by-word cards", "show_words", true)
        addVisibilityToggle(root, "Surah-wide theme (context)", "show_context", true)

        root.addView(TextView(this).apply {
            text = "Choose where the wallpaper appears"
            textSize = 16f
            setTextColor(Color.rgb(20, 58, 47))
            setPadding(0, (16 * density).toInt(), 0, (4 * density).toInt())
        })
        root.addView(TextView(this).apply {
            text = "Android controls the final target. In its wallpaper preview, choose “Lock screen” if that option is available. Some devices do not support an independent lock-screen live wallpaper and may apply it to both the home and lock screens."
            textSize = 12f
            setTextColor(Color.DKGRAY)
            setPadding(0, 0, 0, (8 * density).toInt())
        })
        root.addView(Button(this).apply {
            text = "Open wallpaper preview"
            isAllCaps = false
            setOnClickListener { openWallpaperPreview() }
        }, LinearLayout.LayoutParams(-1, (54 * density).toInt()).apply {
            bottomMargin = (8 * density).toInt()
        })

        root.addView(TextView(this).apply {
            text = "Built by Mohamed Afnnan"
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding(0, padding, 0, (4 * density).toInt())
        })
        root.addView(Button(this).apply {
            text = "⌘  View the source on GitHub"
            isAllCaps = false
            setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_github, 0, 0, 0)
            setOnClickListener {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/mohamedafnnan/verse-on-unlock")))
            }
        })
        root.addView(TextView(this).apply {
            text = "You can change the color or remove the wallpaper anytime from Android's wallpaper settings."
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(0, (4 * density).toInt(), 0, 0)
        })
        root.addView(TextView(this).apply {
            text = "Quran data sources:\nArabic text and Saheeh International translation: quran-json / Tanzil.\nMalayalam ayah translation: QuranEnc.\nWord-by-word meanings and transliteration: @kmaslesa/holy-quran-word-by-word-full-data.\nAyah topic tags: QSAC by Ahmad Bilal, CC BY 4.0; AI-assisted and human-reviewed."
            textSize = 10f
            gravity = Gravity.CENTER
            setTextColor(Color.DKGRAY)
            setPadding(0, (18 * density).toInt(), 0, 0)
        })

        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)
    }

    private fun addVisibilityToggle(root: LinearLayout, label: String, key: String, defaultValue: Boolean) {
        val toggle = CheckBox(this).apply {
            text = label
            isChecked = preferences.getBoolean(key, defaultValue)
            setOnCheckedChangeListener { _, checked ->
                preferences.edit().putBoolean(key, checked).apply()
            }
        }
        root.addView(toggle)
    }

    private fun addTranslationLanguageChoice(root: LinearLayout, density: Float) {
        root.addView(TextView(this).apply {
            text = "Translation language"
            textSize = 14f
            setTextColor(Color.rgb(20, 58, 47))
            setPadding((16 * density).toInt(), (4 * density).toInt(), 0, 0)
        })
        val english = RadioButton(this).apply {
            id = View.generateViewId()
            tag = "english"
            text = "English — Saheeh International"
        }
        val malayalam = RadioButton(this).apply {
            id = View.generateViewId()
            tag = "malayalam"
            text = "Malayalam — Abdul Hamid Haidar & Kunhi Muhammad"
        }
        val group = RadioGroup(this).apply {
            orientation = RadioGroup.VERTICAL
            addView(english)
            addView(malayalam)
            val selected = preferences.getString("translation_language", "english")
            check(if (selected == "malayalam") malayalam.id else english.id)
            setOnCheckedChangeListener { radioGroup, checkedId ->
                val language = radioGroup.findViewById<RadioButton>(checkedId)?.tag as? String
                if (language != null) {
                    preferences.edit().putString("translation_language", language).apply()
                }
            }
        }
        root.addView(group)
    }

    private fun addVerseSelectionControls(root: LinearLayout, density: Float) {
        root.addView(TextView(this).apply {
            text = "Choose ayah topics and Surahs"
            textSize = 16f
            setTextColor(Color.rgb(20, 58, 47))
            setPadding(0, (16 * density).toInt(), 0, (4 * density).toInt())
        })
        root.addView(TextView(this).apply {
            text = "Choose one topic or all ayahs. Topic labels group third-party tags and may be imperfect; they are suggestions, not tafsir."
            textSize = 12f
            setTextColor(Color.DKGRAY)
            setPadding(0, 0, 0, (4 * density).toInt())
        })

        val topicGroup = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        val topicChoices = listOf("all" to "All topics (all ayahs)") +
            VerseTopicFilters.categories.map { it.id to it.label }
        val topicIds = mutableMapOf<Int, String>()
        topicChoices.forEach { (id, label) ->
            val radio = RadioButton(this).apply {
                this.id = View.generateViewId()
                tag = id
                text = label
                topicIds[this.id] = id
            }
            topicGroup.addView(radio)
        }
        val initialTopic = preferences.getString("topic_filter", "all") ?: "all"
        val initialId = topicIds.entries.firstOrNull { it.value == initialTopic }?.key ?: topicIds.entries.first().key
        topicGroup.check(initialId)
        topicGroup.setOnCheckedChangeListener { group, checkedId ->
            val topicId = topicIds[checkedId] ?: "all"
            val surahs = selectedSurahsOrAll()
            if (!hasMatchingAyah(topicId, surahs)) {
                Toast.makeText(this, "No ayahs with that topic match the selected Surahs.", Toast.LENGTH_LONG).show()
                val previous = preferences.getString("topic_filter", "all") ?: "all"
                topicGroup.check(topicIds.entries.firstOrNull { it.value == previous }?.key ?: initialId)
            } else {
                preferences.edit().putString("topic_filter", topicId).apply()
            }
        }
        root.addView(topicGroup)

        root.addView(TextView(this).apply {
            text = "QSAC topic labels are AI-assisted and human-reviewed. See the source and license in Quran data sources."
            textSize = 11f
            setTextColor(Color.DKGRAY)
            setPadding((16 * density).toInt(), 0, 0, (8 * density).toInt())
        })
        val surahButton = Button(this).apply {
            isAllCaps = false
            setOnClickListener { showSurahPicker { text = it } }
        }
        fun updateSurahLabel() {
            val selected = selectedSurahsOrAll()
            surahButton.text = if (selected == null) {
                "Surahs: All (114)"
            } else {
                val names = readSurahList().filter { it.first in selected }.map { it.second }
                val preview = names.take(2).joinToString(", ")
                "Surahs: ${selected.size} selected" + if (preview.isNotBlank()) " — $preview${if (names.size > 2) "…" else ""}" else ""
            }
        }
        updateSurahLabel()
        root.addView(surahButton, LinearLayout.LayoutParams(-1, (52 * density).toInt()))
    }

    private fun showSurahPicker(onUpdated: (String) -> Unit) {
        val surahs = readSurahList()
        if (surahs.isEmpty()) return
        val saved = selectedSurahsOrAll()
        val checked = BooleanArray(surahs.size) { saved != null && surahs[it].first in saved }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Choose one or more Surahs")
            .setMultiChoiceItems(surahs.map { "${it.first}. ${it.second}" }.toTypedArray(), checked) { _, index, isChecked ->
                checked[index] = isChecked
            }
            .setNegativeButton("Cancel", null)
            .setNeutralButton("All Surahs") { _, _ ->
                preferences.edit().putString("selected_surahs", "all").apply()
                onUpdated("Surahs: All (114)")
            }
            .setPositiveButton("Apply", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val selected = surahs.filterIndexed { index, _ -> checked[index] }.map { it.first }.toSet()
                if (selected.isEmpty()) {
                    Toast.makeText(this, "Select at least one Surah, or use All Surahs.", Toast.LENGTH_LONG).show()
                } else {
                    val topic = preferences.getString("topic_filter", "all") ?: "all"
                    if (!hasMatchingAyah(topic, selected)) {
                        Toast.makeText(this, "Those Surahs have no ayahs tagged with the selected topic. Choose more Surahs or change the topic.", Toast.LENGTH_LONG).show()
                    } else {
                        preferences.edit().putString("selected_surahs", selected.sorted().joinToString(",")).apply()
                        val names = surahs.filter { it.first in selected }.map { it.second }
                        val preview = names.take(2).joinToString(", ")
                        onUpdated("Surahs: ${selected.size} selected" + if (preview.isNotBlank()) " — $preview${if (names.size > 2) "…" else ""}" else "")
                        dialog.dismiss()
                    }
                }
            }
        }
        dialog.show()
    }

    private fun selectedSurahsOrAll(): Set<Int>? {
        val saved = preferences.getString("selected_surahs", "all") ?: "all"
        if (saved == "all" || saved.isBlank()) return null
        val parsed = saved.split(',').mapNotNull { it.toIntOrNull() }.toSet()
        return parsed.takeIf { it.isNotEmpty() }
    }

    private fun readSurahList(): List<Pair<Int, String>> = runCatching {
        val verses = JSONArray(assets.open("verses.json").bufferedReader().use { it.readText() })
        (0 until verses.length()).map { verses.getJSONObject(it) }.map { item ->
            val location = item.optString("ref").substringAfterLast(' ').split(':')
            location[0].toInt() to item.optString("surah")
        }.distinctBy { it.first }.sortedBy { it.first }
    }.getOrDefault(emptyList())

    private fun hasMatchingAyah(topicId: String, selectedSurahs: Set<Int>?): Boolean = runCatching {
        val verses = JSONArray(assets.open("verses.json").bufferedReader().use { it.readText() })
        if (topicId == "all") {
            return@runCatching (0 until verses.length()).any { index ->
                val item = verses.getJSONObject(index)
                val chapter = item.optString("ref").substringAfterLast(' ').substringBefore(':').toIntOrNull()
                selectedSurahs == null || (chapter != null && chapter in selectedSurahs)
            }
        }
        val category = VerseTopicFilters.category(topicId) ?: return@runCatching false
        val topicIndex = JSONObject(assets.open("ayah_topics.json").bufferedReader().use { it.readText() })
        val keys = topicIndex.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val chapter = key.substringBefore(':').toIntOrNull() ?: continue
            if (selectedSurahs != null && chapter !in selectedSurahs) continue
            val tags = topicIndex.optJSONArray(key) ?: JSONArray()
            if ((0 until tags.length()).any { tags.optString(it) in category.tags }) return@runCatching true
        }
        false
    }.getOrDefault(false)

    private fun renderSelection(button: Button, theme: Theme) {
        button.alpha = 1f
        button.contentDescription = "Selected ${theme.label} wallpaper background"
    }

    private fun openWallpaperPreview() {
        val component = ComponentName(this, VerseWallpaperService::class.java)
        val previewIntent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component)
        }
        try {
            startActivity(previewIntent)
        } catch (_: Exception) {
            try {
                startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
            } catch (_: Exception) {
                Toast.makeText(this, "Unable to open Android's wallpaper preview.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private data class Theme(val label: String, val key: String, val startColor: Int, val endColor: Int)
}
