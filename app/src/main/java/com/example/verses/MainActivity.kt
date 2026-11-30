package com.example.verses

import android.app.Activity
import android.app.AlertDialog
import android.app.WallpaperManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray

class MainActivity : Activity() {
    private val preferences by lazy { getSharedPreferences("wallpaper_settings", MODE_PRIVATE) }
    private val catalog by lazy { VerseCatalog.load(assets) }
    private val malayalamTranslations by lazy { loadMalayalamTranslations() }
    private val widgetUpdateHandler = Handler(Looper.getMainLooper())
    private val widgetUpdateRunnable = Runnable { VerseWidgetProvider.refreshAll(this) }
    private val widgetPreferenceListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "last_ayah_key" || key == "last_ayah_refresh_ms" || key == "force_refresh" ||
            key?.startsWith("widget_verse_current_") == true
        ) return@OnSharedPreferenceChangeListener
        widgetUpdateHandler.removeCallbacks(widgetUpdateRunnable)
        widgetUpdateHandler.postDelayed(widgetUpdateRunnable, 120L)
    }
    private var widgetPreferenceListenerRegistered = false
    private lateinit var pageHost: FrameLayout
    private lateinit var bottomNavigation: LinearLayout
    private var activeTab = TAB_WALLPAPER

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = COLOR_BACKGROUND
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
            View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(COLOR_BACKGROUND)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(18), dp(22), dp(12))
        }
        header.addView(TextView(this).apply {
            text = "Verse on Unlock"
            textSize = 25f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(COLOR_GREEN)
            contentDescription = "Verse on Unlock"
        })
        header.addView(TextView(this).apply {
            text = "A calmer way to meet an ayah each day."
            textSize = 14f
            setTextColor(COLOR_SECONDARY)
            setPadding(0, dp(4), 0, 0)
        })
        root.addView(header)

        pageHost = FrameLayout(this)
        root.addView(pageHost, LinearLayout.LayoutParams(-1, 0, 1f))
        bottomNavigation = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.WHITE)
            setPadding(dp(8), dp(4), dp(8), dp(4))
            elevation = dp(8).toFloat()
        }
        root.addView(bottomNavigation, LinearLayout.LayoutParams(-1, dp(64)))
        setContentView(root)
        showTab(TAB_WALLPAPER)
    }

    override fun onResume() {
        super.onResume()
        if (!widgetPreferenceListenerRegistered) {
            preferences.registerOnSharedPreferenceChangeListener(widgetPreferenceListener)
            widgetPreferenceListenerRegistered = true
        }
    }

    override fun onPause() {
        if (widgetPreferenceListenerRegistered) {
            preferences.unregisterOnSharedPreferenceChangeListener(widgetPreferenceListener)
            widgetPreferenceListenerRegistered = false
        }
        super.onPause()
    }

    private fun showTab(tab: String) {
        activeTab = tab
        renderBottomNavigation()
        pageHost.removeAllViews()
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(4), dp(18), dp(24))
        }
        when (tab) {
            TAB_BROWSE -> buildBrowsePage(content)
            TAB_SAVED -> buildSavedPage(content)
            else -> buildWallpaperPage(content)
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            addView(content, ViewGroup.LayoutParams(-1, -2))
        }
        pageHost.addView(scroll, FrameLayout.LayoutParams(-1, -1))
    }

    private fun renderBottomNavigation() {
        bottomNavigation.removeAllViews()
        listOf(TAB_WALLPAPER to "Wallpaper", TAB_BROWSE to "Browse", TAB_SAVED to "Saved").forEach { (tab, label) ->
            val selected = activeTab == tab
            val item = TextView(this).apply {
                text = label
                textSize = 14f
                gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(if (selected) Color.WHITE else COLOR_GREEN)
                background = rounded(if (selected) COLOR_GREEN else Color.TRANSPARENT, 18, if (selected) null else COLOR_BORDER)
                minHeight = dp(48)
                setPadding(dp(12), 0, dp(12), 0)
                isFocusable = true
                isClickable = true
                contentDescription = if (selected) "$label tab selected" else "Open $label tab"
                setOnClickListener { showTab(tab) }
            }
            bottomNavigation.addView(item, LinearLayout.LayoutParams(0, -1, 1f).apply {
                leftMargin = dp(4)
                rightMargin = dp(4)
            })
        }
    }

    private fun buildWallpaperPage(page: LinearLayout) {
        addPageTitle(page, "Your wallpaper", "Choose the rhythm and content that feel right for you.")

        val refreshCard = addCard(page, "Ayah refresh", "Timers run while the wallpaper is visible; elapsed time is checked again when it becomes visible.")
        val refreshOptions = listOf(
            0 to "On each screen wake",
            1 to "Every 1 minute",
            5 to "Every 5 minutes",
            15 to "Every 15 minutes",
            30 to "Every 30 minutes",
            60 to "Every hour",
            360 to "Every 6 hours",
            720 to "Every 12 hours",
            1440 to "Once a day"
        )
        val refreshSpinner = spinner(refreshOptions.map { it.second }, refreshOptions.indexOfFirst {
            it.first == preferences.getInt("refresh_interval_minutes", 0)
        }.coerceAtLeast(0))
        refreshSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            private var firstCallback = true
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val minutes = refreshOptions[position].first
                if (firstCallback) {
                    firstCallback = false
                    return
                }
                if (preferences.getInt("refresh_interval_minutes", 0) != minutes) {
                    preferences.edit().putInt("refresh_interval_minutes", minutes).apply()
                    Toast.makeText(this@MainActivity, "Refresh timing saved", Toast.LENGTH_SHORT).show()
                }
            }
        }
        refreshCard.addView(refreshSpinner)
        refreshCard.addView(caption("Choose from each unlock to once a day. The timer pauses when the wallpaper is not visible."))

        val selectionCard = addCard(page, "Choose verses", "Topic and Surah filters work together.")
        val topicOptions = listOf("all" to "All ayahs") + VerseTopicFilters.categories.map { it.id to it.label }
        val savedTopic = preferences.getString("topic_filter", "all") ?: "all"
        val topicPosition = topicOptions.indexOfFirst { it.first == savedTopic }.coerceAtLeast(0)
        val topicSpinner = spinner(topicLabels(topicOptions, selectedSurahsOrAll()), topicPosition)
        val summary = caption("")
        summary.setTextColor(COLOR_GREEN)
        summary.setPadding(0, dp(10), 0, dp(2))
        val examples = TextView(this).apply {
            textSize = 12f
            setTextColor(COLOR_SECONDARY)
            setPadding(0, 0, 0, dp(8))
        }
        selectionCard.addView(fieldLabel("Topic"))
        selectionCard.addView(topicSpinner)
        val surahButton = secondaryButton(surahButtonLabel()) { }
        surahButton.tag = "surah_picker_button"
        surahButton.setOnClickListener {
            showSurahPicker {
                surahButton.text = surahButtonLabel()
                updateSelectionSummary(summary, examples)
                topicSpinner.adapter = topicAdapter(topicOptions, selectedSurahsOrAll())
                topicSpinner.setSelection(topicOptions.indexOfFirst { it.first == activeTopic() }.coerceAtLeast(0))
            }
        }
        selectionCard.addView(fieldLabel("Surahs"))
        selectionCard.addView(surahButton, fullWidthParams())
        selectionCard.addView(summary)
        selectionCard.addView(examples)
        updateSelectionSummary(summary, examples)
        topicSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            private var firstCallback = true
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val topicId = topicOptions[position].first
                if (firstCallback) {
                    firstCallback = false
                    return
                }
                val surahs = selectedSurahsOrAll()
                if (applyFilters(topicId, surahs)) updateSelectionSummary(summary, examples)
            }
        }
        selectionCard.addView(secondaryButton("Browse matching ayahs") { showTab(TAB_BROWSE) }, fullWidthParams())
        selectionCard.addView(caption("Topic labels are community suggestions, not tafsir; some tags may be imperfect."))

        val favoritesCard = addCard(page, "Favorites", "Save ayahs from Browse, then optionally use only saved ayahs in rotation.")
        favoritesCard.addView(caption("${favoriteKeys().size} saved ayahs"))
        addFavoritesOnlyControl(favoritesCard)
        favoritesCard.addView(secondaryButton("View saved ayahs") { showTab(TAB_SAVED) }, fullWidthParams())

        val displayCard = addCard(page, "Wallpaper layout", "Keep it simple, or show the learning details you use.")
        displayCard.addView(settingToggle("Arabic verse", "show_arabic", true))
        displayCard.addView(settingToggle("Ayah translation", "show_translation", true))
        displayCard.addView(settingToggle("Word-by-word cards", "show_words", true))
        displayCard.addView(settingToggle("Surah-wide context", "show_context", true))
        displayCard.addView(settingToggle("Surah and ayah reference", "show_reference", true))
        displayCard.addView(settingToggle("Minimal layout (hide word cards and context)", "minimal_layout", false))
        displayCard.addView(settingToggle("Auto-page long translations every 8 seconds", "ayah_carousel", true))
        displayCard.addView(caption("For a long ayah, the full Arabic verse stays visible while its selected translation advances in readable pages. The same carousel setting applies wherever Android shows this wallpaper."))
        displayCard.addView(fieldLabel("Translation language"))
        displayCard.addView(translationLanguageSpinner())
        displayCard.addView(caption("Arabic and the selected translation keep priority when space is tight. Word-by-word glosses remain in English."))

        val appearanceCard = addCard(page, "Background", "Text color adjusts to contrast with the selected background.")
        val backgroundRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("black" to "Black", "white" to "White").forEach { (key, label) ->
            val selected = preferences.getString("theme", "black") == key
            val button = Button(this).apply {
                text = label
                isAllCaps = false
                setTextColor(if (key == "black") Color.WHITE else COLOR_GREEN)
                background = rounded(if (key == "black") COLOR_GREEN else Color.WHITE, 16, COLOR_BORDER)
                minHeight = dp(48)
                setOnClickListener {
                    preferences.edit().putString("theme", key).apply()
                    showTab(TAB_WALLPAPER)
                }
                contentDescription = if (selected) "$label background selected" else "Use $label background"
            }
            backgroundRow.addView(button, LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                rightMargin = dp(8)
            })
        }
        appearanceCard.addView(backgroundRow)
        appearanceCard.addView(primaryButton("Open wallpaper preview") { openWallpaperPreview() }, fullWidthParams())

        page.addView(caption("The Android wallpaper preview decides whether the wallpaper applies to the lock screen, home screen, or both."))
        val widgetCard = addCard(page, "Home-screen verse widget", "A resizable card with Arabic, your selected translation, and a New ayah button.")
        widgetCard.addView(caption("Android controls scheduled widget updates. They are best-effort and are not guaranteed to change on every screen unlock."))
        widgetCard.addView(primaryButton("Add home-screen widget") { requestAddWidget() }, fullWidthParams())
        val aboutCard = addCard(page, "About and sources", "Quran text, translations, word-by-word data, topics, and font credits.")
        aboutCard.addView(secondaryButton("View source on GitHub") {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/mohamedafnnan/verse-on-unlock")))
        }, fullWidthParams())
    }

    private fun buildBrowsePage(page: LinearLayout) {
        addPageTitle(page, "Browse ayahs", "Search a reference, explore your current filters, and save verses to revisit.")
        val searchCard = addCard(page, "Find by reference", "Try 2:255, 2 255, or a Surah name and ayah such as Al-Baqara 255.")
        val referenceInput = EditText(this).apply {
            hint = "Surah:Ayah  ·  e.g. 2:255"
            textSize = 16f
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setTextColor(COLOR_TEXT)
            setHintTextColor(COLOR_SECONDARY)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = rounded(Color.WHITE, 14, COLOR_BORDER)
            contentDescription = "Search by Surah and ayah reference"
        }
        searchCard.addView(referenceInput, fullWidthParams())
        val resultPanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        searchCard.addView(resultPanel)
        val findButton = primaryButton("Find ayah") {
            val verse = VerseCatalog.parseReference(referenceInput.text.toString(), catalog)
            resultPanel.removeAllViews()
            if (verse == null) {
                resultPanel.addView(caption("No matching reference found. Check the Surah and ayah number."))
            } else {
                showAyahDetails(resultPanel, verse)
            }
        }
        searchCard.addView(findButton, fullWidthParams())
        referenceInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                findButton.performClick()
                true
            } else false
        }

        val matchesCard = addCard(page, "Your matching set", "Based on the topic and Surah filters on the Wallpaper tab.")
        val matching = currentMatches()
        matchesCard.addView(TextView(this).apply {
            text = "${matching.size} ayahs match"
            textSize = 18f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(COLOR_GREEN)
            setPadding(0, 0, 0, dp(6))
        })
        matchesCard.addView(caption(if (matching.size > PREVIEW_LIMIT) "Showing the first $PREVIEW_LIMIT in Quran order." else "Select a verse to view its translation, save it, or queue it for the wallpaper."))
        matching.take(PREVIEW_LIMIT).forEach { verse ->
            val row = TextView(this).apply {
                text = "${verse.reference}\n${displayTranslation(verse).take(145)}${if (displayTranslation(verse).length > 145) "…" else ""}"
                textSize = 13f
                setTextColor(COLOR_TEXT)
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = rounded(Color.WHITE, 12, COLOR_BORDER)
                isFocusable = true
                isClickable = true
                setOnClickListener {
                    resultPanel.removeAllViews()
                    showAyahDetails(resultPanel, verse)
                    referenceInput.setText(verse.key)
                    referenceInput.setSelection(referenceInput.text.length)
                    searchCard.requestFocus()
                }
                contentDescription = "Open ${verse.reference}"
            }
            val params = fullWidthParams().apply { topMargin = dp(6) }
            matchesCard.addView(row, params)
        }
        if (matching.isEmpty()) matchesCard.addView(caption("No ayahs match these filters. Choose a broader topic or more Surahs."))
        val reports = reportEntries()
        if (reports.isNotEmpty()) {
            val reportCard = addCard(page, "Topic-tag feedback", "Saved locally on this phone; nothing is sent unless you choose to share it.")
            reportCard.addView(caption("${reports.size} report${if (reports.size == 1) "" else "s"} saved"))
            reportCard.addView(secondaryButton("Share feedback") { shareTopicReports() }, fullWidthParams())
        }
    }

    private fun buildSavedPage(page: LinearLayout) {
        val saved = favoriteKeys()
        addPageTitle(page, "Saved ayahs", "Your favorites stay on this phone and can be used in verse rotation.")
        val controlCard = addCard(page, "Rotation", "Favorites-only rotation still respects your selected topic and Surahs.")
        addFavoritesOnlyControl(controlCard)
        controlCard.addView(caption("${saved.size} saved ayahs"))
        if (saved.isNotEmpty()) {
            controlCard.addView(secondaryButton("Remove all favorites") {
                AlertDialog.Builder(this)
                    .setTitle("Remove all favorites?")
                    .setMessage("This clears the saved ayah list on this phone.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Remove all") { _, _ ->
                        preferences.edit().putStringSet("favorite_ayahs", emptySet()).putBoolean("favorites_only", false).putBoolean("force_refresh", true).apply()
                        showTab(TAB_SAVED)
                    }
                    .show()
            }, fullWidthParams())
        }

        val favoriteVerses = catalog.filter { it.key in saved }
        if (favoriteVerses.isEmpty()) {
            val empty = addCard(page, "No favorites yet", "Find an ayah in Browse and tap Save to keep it here.")
            empty.addView(primaryButton("Browse ayahs") { showTab(TAB_BROWSE) }, fullWidthParams())
        } else {
            favoriteVerses.forEach { verse ->
                val card = addCard(page, verse.reference, "Saved ayah")
                card.addView(TextView(this).apply {
                    text = verse.arabic
                    textSize = 22f
                    gravity = Gravity.CENTER
                    textDirection = View.TEXT_DIRECTION_RTL
                    setTextColor(COLOR_TEXT)
                    setPadding(0, dp(4), 0, dp(8))
                })
                card.addView(caption(displayTranslation(verse)))
                val actions = horizontalActions()
                actions.addView(secondaryButton("Show next") { queueVerse(verse) }, LinearLayout.LayoutParams(0, dp(48), 1f).apply { rightMargin = dp(6) })
                actions.addView(secondaryButton("Remove") {
                    setFavorite(verse, false)
                    showTab(TAB_SAVED)
                }, LinearLayout.LayoutParams(0, dp(48), 1f).apply { leftMargin = dp(6) })
                card.addView(actions)
            }
        }
        if (reportEntries().isNotEmpty()) {
            val feedback = addCard(page, "Topic-tag feedback", "Review your locally saved flags before sharing them.")
            feedback.addView(caption("${reportEntries().size} report${if (reportEntries().size == 1) "" else "s"}"))
            feedback.addView(secondaryButton("Share feedback") { shareTopicReports() }, fullWidthParams())
        }
    }

    private fun showAyahDetails(parent: LinearLayout, verse: CatalogAyah) {
        val category = VerseTopicFilters.category(activeTopic())
        val detail = addCard(parent, verse.reference, if (category == null) "Ayah" else "Current topic: ${category.label}")
        detail.addView(TextView(this).apply {
            text = verse.arabic
            textSize = 26f
            gravity = Gravity.CENTER
            textDirection = View.TEXT_DIRECTION_RTL
            setTextColor(COLOR_TEXT)
            setPadding(0, dp(6), 0, dp(10))
        })
        detail.addView(TextView(this).apply {
            text = displayTranslation(verse)
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(COLOR_TEXT)
            setPadding(dp(4), 0, dp(4), dp(12))
        })
        val actions = horizontalActions()
        val favoriteButton = secondaryButton(if (verse.key in favoriteKeys()) "♥ Saved" else "♡ Save") { }
        favoriteButton.setOnClickListener {
            val save = verse.key !in favoriteKeys()
            setFavorite(verse, save)
            favoriteButton.text = if (save) "♥ Saved" else "♡ Save"
        }
        actions.addView(favoriteButton, LinearLayout.LayoutParams(0, dp(48), 1f).apply { rightMargin = dp(6) })
        actions.addView(primaryButton("Show next") { queueVerse(verse) }, LinearLayout.LayoutParams(0, dp(48), 1f).apply { leftMargin = dp(6) })
        detail.addView(actions)
        if (category != null) {
            detail.addView(secondaryButton("Flag this topic tag") { recordTopicReport(verse, category.id) }, fullWidthParams())
        }
    }

    private fun addFavoritesOnlyControl(parent: LinearLayout) {
        val toggle = CheckBox(this).apply {
            text = "Rotate favorites only"
            textSize = 15f
            setTextColor(COLOR_TEXT)
            minHeight = dp(48)
            isChecked = preferences.getBoolean("favorites_only", false)
        }
        toggle.setOnCheckedChangeListener { _, checked ->
            if (checked) {
                val favoriteSet = favoriteKeys()
                val eligible = currentMatches().any { it.key in favoriteSet }
                if (!eligible) {
                    toggle.isChecked = false
                    Toast.makeText(this, "Save at least one ayah that matches the current filters first.", Toast.LENGTH_LONG).show()
                    return@setOnCheckedChangeListener
                }
            }
            preferences.edit().putBoolean("favorites_only", checked).putBoolean("force_refresh", true).apply()
        }
        parent.addView(toggle)
        parent.addView(caption("Only saved ayahs that match your current filters are eligible."))
    }

    private fun settingToggle(label: String, key: String, defaultValue: Boolean): CheckBox = CheckBox(this).apply {
        text = label
        textSize = 15f
        setTextColor(COLOR_TEXT)
        minHeight = dp(48)
        isChecked = preferences.getBoolean(key, defaultValue)
        setOnCheckedChangeListener { _, checked -> preferences.edit().putBoolean(key, checked).apply() }
    }

    private fun applyFilters(topicId: String, surahs: Set<Int>?): Boolean {
        val matching = VerseCatalog.filter(catalog, topicId, surahs)
        if (matching.isEmpty()) {
            Toast.makeText(this, "No ayahs match that combination. Choose another topic or more Surahs.", Toast.LENGTH_LONG).show()
            return false
        }
        preferences.edit()
            .putString("topic_filter", topicId)
            .putString("selected_surahs", surahs?.sorted()?.joinToString(",") ?: "all")
            .putBoolean("force_refresh", true)
            .apply()
        if (preferences.getBoolean("favorites_only", false) && matching.none { it.key in favoriteKeys() }) {
            preferences.edit().putBoolean("favorites_only", false).apply()
            Toast.makeText(this, "No saved ayahs matched; favorites-only rotation was turned off.", Toast.LENGTH_LONG).show()
        }
        return true
    }

    private fun updateSelectionSummary(summary: TextView, examples: TextView) {
        val matches = currentMatches()
        summary.text = "${matches.size} ayahs match your selection"
        examples.text = matches.take(4).joinToString(" · ") { it.key }
        val button = pageHost.findViewWithTag<Button>("surah_picker_button")
        if (button != null) button.text = surahButtonLabel()
    }

    private fun currentMatches(): List<CatalogAyah> = VerseCatalog.filter(catalog, activeTopic(), selectedSurahsOrAll())

    private fun activeTopic(): String = preferences.getString("topic_filter", "all") ?: "all"

    private fun selectedSurahsOrAll(): Set<Int>? {
        val value = preferences.getString("selected_surahs", "all") ?: "all"
        if (value == "all" || value.isBlank()) return null
        return value.split(',').mapNotNull { it.toIntOrNull() }.toSet().takeIf { it.isNotEmpty() }
    }

    private fun showSurahPicker(onUpdated: () -> Unit) {
        val surahs = catalog.distinctBy { it.chapterNumber }.sortedBy { it.chapterNumber }
        val selected = selectedSurahsOrAll()
        val checked = BooleanArray(surahs.size) { index -> selected != null && surahs[index].chapterNumber in selected }
        val topicCounts = VerseCatalog.filter(catalog, activeTopic(), null).groupingBy { it.chapterNumber }.eachCount()
        val labels = surahs.map { "${it.chapterNumber}. ${it.surahName} · ${topicCounts[it.chapterNumber] ?: 0}" }.toTypedArray()
        val dialog = AlertDialog.Builder(this)
            .setTitle("Choose one or more Surahs")
            .setMultiChoiceItems(labels, checked) { _, index, isChecked ->
                checked[index] = isChecked
            }
            .setNegativeButton("Cancel", null)
            .setNeutralButton("All Surahs") { _, _ ->
                if (applyFilters(activeTopic(), null)) onUpdated()
            }
            .setPositiveButton("Apply", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val chosen = surahs.filterIndexed { index, _ -> checked[index] }.map { it.chapterNumber }.toSet()
                if (chosen.isEmpty()) {
                    Toast.makeText(this, "Select at least one Surah, or choose All Surahs.", Toast.LENGTH_LONG).show()
                } else if (applyFilters(activeTopic(), chosen)) {
                    onUpdated()
                    dialog.dismiss()
                }
            }
        }
        dialog.show()
    }

    private fun surahButtonLabel(): String {
        val selected = selectedSurahsOrAll() ?: return "All Surahs"
        val names = catalog.distinctBy { it.chapterNumber }.filter { it.chapterNumber in selected }.sortedBy { it.chapterNumber }
        val head = names.take(2).joinToString(", ") { it.surahName }
        return "${selected.size} selected" + if (head.isBlank()) "" else " · $head${if (names.size > 2) "…" else ""}"
    }

    private fun topicLabels(options: List<Pair<String, String>>, surahs: Set<Int>?): List<String> =
        options.map { (id, label) -> "$label · ${VerseCatalog.filter(catalog, id, surahs).size}" }

    private fun topicAdapter(options: List<Pair<String, String>>, surahs: Set<Int>?): ArrayAdapter<String> =
        ArrayAdapter(this, android.R.layout.simple_spinner_item, topicLabels(options, surahs)).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }

    private fun queueVerse(verse: CatalogAyah) {
        preferences.edit().putString("next_ayah", verse.key).putBoolean("force_refresh", true).apply()
        Toast.makeText(this, "${verse.key} is queued for the next wallpaper refresh.", Toast.LENGTH_LONG).show()
    }

    private fun favoriteKeys(): Set<String> = preferences.getStringSet("favorite_ayahs", emptySet())?.toSet() ?: emptySet()

    private fun setFavorite(verse: CatalogAyah, favorite: Boolean) {
        val updated = favoriteKeys().toMutableSet()
        if (favorite) updated.add(verse.key) else updated.remove(verse.key)
        preferences.edit().putStringSet("favorite_ayahs", updated).apply()
        if (preferences.getBoolean("favorites_only", false)) {
            if (currentMatches().none { it.key in updated }) {
                preferences.edit().putBoolean("favorites_only", false).putBoolean("force_refresh", true).apply()
                Toast.makeText(this, "Favorites-only rotation turned off because none remain in the current filters.", Toast.LENGTH_LONG).show()
            } else if (!favorite) requestWallpaperRefresh()
        }
    }

    private fun reportEntries(): Set<String> =
        preferences.getStringSet("topic_mismatch_reports", emptySet())?.toSet() ?: emptySet()

    private fun recordTopicReport(verse: CatalogAyah, topicId: String) {
        val category = VerseTopicFilters.category(topicId) ?: return
        val reports = reportEntries().toMutableSet()
        reports.add("${verse.key} | ${category.label}")
        preferences.edit().putStringSet("topic_mismatch_reports", reports).apply()
        Toast.makeText(this, "Flag saved on this phone. Share it from Browse or Saved if you choose.", Toast.LENGTH_LONG).show()
    }

    private fun shareTopicReports() {
        val reports = reportEntries().sorted()
        if (reports.isEmpty()) {
            Toast.makeText(this, "No topic feedback to share yet.", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Verse on Unlock topic-tag feedback")
            putExtra(Intent.EXTRA_TEXT, "Topic-tag feedback for review:\n" + reports.joinToString("\n") { "• $it" } +
                "\n\nShared by the user from Verse on Unlock; reports are suggestions, not authoritative corrections.")
        }
        runCatching { startActivity(Intent.createChooser(intent, "Share topic feedback")) }
            .onFailure { Toast.makeText(this, "Unable to open the share menu.", Toast.LENGTH_LONG).show() }
    }

    private fun displayTranslation(verse: CatalogAyah): String {
        return if (preferences.getString("translation_language", "english") == "malayalam") {
            malayalamTranslations[verse.key] ?: verse.english
        } else verse.english
    }

    private fun loadMalayalamTranslations(): Map<String, String> = runCatching {
        val chapters = JSONArray(assets.open("malayalam_translation.json").bufferedReader().use { it.readText() })
        buildMap {
            for (chapterIndex in 0 until chapters.length()) {
                val chapter = chapters.getJSONObject(chapterIndex)
                val chapterNumber = chapter.getInt("id")
                val ayahs = chapter.getJSONArray("verses")
                for (ayahIndex in 0 until ayahs.length()) {
                    val ayah = ayahs.getJSONObject(ayahIndex)
                    put("$chapterNumber:${ayah.getInt("id")}", ayah.getString("translation"))
                }
            }
        }
    }.getOrDefault(emptyMap())

    private fun addPageTitle(page: LinearLayout, title: String, subtitle: String) {
        page.addView(TextView(this).apply {
            text = title
            textSize = 22f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(COLOR_TEXT)
            setPadding(0, dp(8), 0, dp(4))
        })
        page.addView(TextView(this).apply {
            text = subtitle
            textSize = 14f
            setTextColor(COLOR_SECONDARY)
            setPadding(0, 0, 0, dp(16))
        })
    }

    private fun addCard(parent: LinearLayout, title: String, subtitle: String): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = rounded(Color.WHITE, 20, COLOR_BORDER)
        }
        parent.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
        card.addView(TextView(this).apply {
            text = title
            textSize = 17f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(COLOR_GREEN)
        })
        if (subtitle.isNotBlank()) {
            card.addView(TextView(this).apply {
                text = subtitle
                textSize = 12f
                setTextColor(COLOR_SECONDARY)
                setPadding(0, dp(4), 0, dp(10))
            })
        } else {
            card.addView(View(this), LinearLayout.LayoutParams(1, dp(8)))
        }
        return card
    }

    private fun caption(value: String): TextView = TextView(this).apply {
        text = value
        textSize = 12f
        setTextColor(COLOR_SECONDARY)
        setPadding(0, dp(6), 0, dp(6))
    }

    private fun fieldLabel(value: String): TextView = TextView(this).apply {
        text = value
        textSize = 13f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(COLOR_TEXT)
        setPadding(0, dp(8), 0, dp(4))
    }

    private fun spinner(labels: List<String>, selected: Int): android.widget.Spinner {
        val spinner = android.widget.Spinner(this)
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, labels).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spinner.adapter = adapter
        spinner.setSelection(selected.coerceIn(0, labels.lastIndex))
        spinner.contentDescription = "Select an option"
        return spinner
    }

    private fun translationLanguageSpinner(): android.widget.Spinner {
        val choices = listOf(
            "english" to "English — Saheeh International",
            "malayalam" to "Malayalam — Abdul Hamid Haidar & Kunhi Muhammad"
        )
        val current = preferences.getString("translation_language", "english") ?: "english"
        val spinner = spinner(choices.map { it.second }, choices.indexOfFirst { it.first == current }.coerceAtLeast(0))
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            private var firstCallback = true
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val language = choices[position].first
                if (firstCallback) {
                    firstCallback = false
                    return
                }
                if (preferences.getString("translation_language", "english") != language) {
                    preferences.edit().putString("translation_language", language).apply()
                }
            }
        }
        return spinner
    }

    private fun settingButton(label: String, primary: Boolean, onClick: () -> Unit): Button = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 14f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(if (primary) Color.WHITE else COLOR_GREEN)
        background = rounded(if (primary) COLOR_GREEN else Color.WHITE, 14, if (primary) null else COLOR_BORDER)
        minHeight = dp(48)
        minimumHeight = dp(48)
        setPadding(dp(14), 0, dp(14), 0)
        setOnClickListener { onClick() }
    }

    private fun primaryButton(label: String, onClick: () -> Unit): Button = settingButton(label, true, onClick)
    private fun secondaryButton(label: String, onClick: () -> Unit): Button = settingButton(label, false, onClick)

    private fun horizontalActions(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    private fun fullWidthParams(): LinearLayout.LayoutParams = LinearLayout.LayoutParams(-1, dp(48)).apply {
        topMargin = dp(6)
        bottomMargin = dp(4)
    }

    private fun rounded(fill: Int, radiusDp: Int, stroke: Int?): GradientDrawable = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(radiusDp).toFloat()
        if (stroke != null) setStroke(dp(1), stroke)
    }

    private fun requestWallpaperRefresh() {
        preferences.edit().putBoolean("force_refresh", true).apply()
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

    private fun requestAddWidget() {
        val manager = AppWidgetManager.getInstance(this)
        if (manager.isRequestPinAppWidgetSupported) {
            manager.requestPinAppWidget(ComponentName(this, VerseWidgetProvider::class.java), null, null)
        } else {
            Toast.makeText(this, "Long-press the home screen, open Widgets, then choose Verse on Unlock.", Toast.LENGTH_LONG).show()
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val TAB_WALLPAPER = "wallpaper"
        private const val TAB_BROWSE = "browse"
        private const val TAB_SAVED = "saved"
        private const val PREVIEW_LIMIT = 40
        private const val COLOR_BACKGROUND = 0xFFF4F6F1.toInt()
        private const val COLOR_GREEN = 0xFF1D493D.toInt()
        private const val COLOR_TEXT = 0xFF202923.toInt()
        private const val COLOR_SECONDARY = 0xFF5B685F.toInt()
        private const val COLOR_BORDER = 0xFFDCE4DC.toInt()
    }
}
