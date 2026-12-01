package com.example.verses

import android.app.Activity
import android.app.AlertDialog
import android.app.WallpaperManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.RingtoneManager
import android.net.Uri
import android.icu.util.IslamicCalendar
import android.icu.util.ULocale
import android.os.Bundle
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.TextWatcher
import android.text.Editable
import android.text.format.DateFormat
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
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Space
import android.widget.TextView
import android.widget.Toast
import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.HighLatitudeRule
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.time.LocalDate
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.io.ByteArrayOutputStream

class MainActivity : Activity() {
    private val preferences by lazy { getSharedPreferences("wallpaper_settings", MODE_PRIVATE) }
    private val catalog by lazy { VerseCatalog.load(assets) }
    private val duas by lazy { DuaCatalog.load(assets) }
    private val malayalamTranslations by lazy { loadMalayalamTranslations() }
    private val widgetUpdateHandler = Handler(Looper.getMainLooper())
    private val widgetUpdateRunnable = Runnable { VerseWidgetProvider.refreshAll(this) }
    private val widgetPreferenceListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key?.startsWith("prayer_") == true) {
            PrayerReminderScheduler.schedule(this)
            PrayerWidgetProvider.refreshAll(this)
            return@OnSharedPreferenceChangeListener
        }
        if (key == "last_ayah_key" || key == "last_ayah_refresh_ms" || key == "force_refresh" ||
            key == TimeNumerals.PREFERENCE_KEY || key == "show_wallpaper_clock" ||
            key?.startsWith("widget_verse_current_") == true
        ) return@OnSharedPreferenceChangeListener
        widgetUpdateHandler.removeCallbacks(widgetUpdateRunnable)
        widgetUpdateHandler.postDelayed(widgetUpdateRunnable, 120L)
    }
    private var widgetPreferenceListenerRegistered = false
    private lateinit var pageHost: FrameLayout
    private lateinit var navigationScroll: HorizontalScrollView
    private lateinit var navigationItems: LinearLayout
    private var activeTab = TAB_HOME
    private var readingSessionStartedAt = 0L
    private val locationHandler = Handler(Looper.getMainLooper())
    private var pendingLocationListener: LocationListener? = null
    private var locationTimeout: Runnable? = null
    private val sensorManager by lazy { getSystemService(SENSOR_SERVICE) as SensorManager }
    private var qiblaCompassView: QiblaCompassView? = null
    private var qiblaStatusView: TextView? = null
    private var qiblaBearing = 0.0
    private var qiblaDeclination = 0.0
    private var qiblaSensorAccuracy = SensorManager.SENSOR_STATUS_UNRELIABLE
    private var pendingTonePrayer: String? = null
    private val qiblaSensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (event.sensor.type != Sensor.TYPE_ROTATION_VECTOR) return
            val matrix = FloatArray(9)
            SensorManager.getRotationMatrixFromVector(matrix, event.values)
            val remapped = FloatArray(9)
            val rotation = if (Build.VERSION.SDK_INT >= 30) display?.rotation ?: 0 else windowManager.defaultDisplay.rotation
            val axes = when (rotation) {
                android.view.Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                android.view.Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                android.view.Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
            }
            val valid = SensorManager.remapCoordinateSystem(matrix, axes.first, axes.second, remapped)
            val orientation = FloatArray(3)
            SensorManager.getOrientation(if (valid) remapped else matrix, orientation)
            val magneticHeading = Math.toDegrees(orientation[0].toDouble())
            val trueHeading = (magneticHeading + qiblaDeclination + 360.0) % 360.0
            qiblaCompassView?.relativeBearing = ((qiblaBearing - trueHeading + 540.0) % 360.0 - 180.0).toFloat()
        }
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) { updateQiblaSensorStatus(accuracy) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = COLOR_GREEN
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        val root = FrameLayout(this).apply { setBackgroundColor(COLOR_BACKGROUND) }
        val appContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(COLOR_BACKGROUND)
        }
        pageHost = FrameLayout(this)
        appContent.addView(pageHost, LinearLayout.LayoutParams(-1, 0, 1f))

        navigationItems = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.WHITE)
        }
        navigationScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            isHorizontalFadingEdgeEnabled = true
            setFadingEdgeLength(dp(16))
            overScrollMode = View.OVER_SCROLL_NEVER
            setBackgroundColor(Color.WHITE)
            addView(navigationItems, ViewGroup.LayoutParams(-2, -1))
        }
        val bottomNavigation = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            addView(View(this@MainActivity).apply { setBackgroundColor(COLOR_BORDER) }, LinearLayout.LayoutParams(-1, dp(1)))
            addView(navigationScroll, LinearLayout.LayoutParams(-1, dp(60)))
        }
        appContent.addView(bottomNavigation, LinearLayout.LayoutParams(-1, dp(61)))
        root.addView(appContent, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        showTab(if (intent.getBooleanExtra("open_prayer_times", false)) TAB_PRAYER else TAB_HOME)
    }

    override fun onResume() {
        super.onResume()
        if (!widgetPreferenceListenerRegistered) {
            preferences.registerOnSharedPreferenceChangeListener(widgetPreferenceListener)
            widgetPreferenceListenerRegistered = true
        }
        PrayerReminderScheduler.restoreVolumeIfNeeded(this)
        PrayerReminderScheduler.schedule(this)
        PrayerWidgetProvider.refreshAll(this)
        PrayerDndScheduler.schedule(this)
        if (activeTab == TAB_PRAYER) showTab(TAB_PRAYER)
        if (activeTab == TAB_BROWSE) startReadingSessionIfNeeded()
        if (activeTab == TAB_QIBLA) registerQiblaSensor()
    }

    override fun onPause() {
        stopLocationUpdates()
        recordReadingSession()
        sensorManager.unregisterListener(qiblaSensorListener)
        if (widgetPreferenceListenerRegistered) {
            preferences.unregisterOnSharedPreferenceChangeListener(widgetPreferenceListener)
            widgetPreferenceListenerRegistered = false
        }
        super.onPause()
    }

    override fun onDestroy() {
        stopLocationUpdates()
        super.onDestroy()
    }

    @Deprecated("Deprecated in Android, retained for compatibility with the app's minSdk")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_NOTIFICATIONS) {
            val granted = grantResults.any { it == PackageManager.PERMISSION_GRANTED }
            preferences.edit().putBoolean("prayer_reminders_enabled", granted).apply()
            if (granted) {
                PrayerReminderScheduler.schedule(this)
                Toast.makeText(this, "Prayer reminders enabled. Android may deliver them late.", Toast.LENGTH_LONG).show()
            } else {
                PrayerReminderScheduler.cancel(this)
                Toast.makeText(this, "Notifications were not allowed, so prayer reminders remain off.", Toast.LENGTH_LONG).show()
            }
            if (activeTab == TAB_PRAYER) showTab(TAB_PRAYER)
            return
        }
        if (requestCode != REQUEST_LOCATION) return
        val granted = grantResults.any { it == PackageManager.PERMISSION_GRANTED }
        if (granted) fetchCurrentLocation()
        else Toast.makeText(this, "Location was not granted. You can enter coordinates manually.", Toast.LENGTH_LONG).show()
    }

    private fun showTab(tab: String) {
        if (activeTab == TAB_BROWSE && tab != TAB_BROWSE) recordReadingSession()
        if (activeTab != TAB_BROWSE && tab == TAB_BROWSE) startReadingSessionIfNeeded()
        activeTab = tab
        renderBottomNavigation()
        pageHost.removeAllViews()
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(2), dp(16), dp(16))
        }
        when (tab) {
            TAB_HOME -> buildHomePage(content)
            TAB_WALLPAPER -> buildWallpaperPage(content)
            TAB_BROWSE -> buildQuranPage(content)
            TAB_SAVED -> buildSavedPage(content)
            TAB_TOPICS -> buildTopicsPage(content)
            TAB_DICTIONARY -> buildDictionaryPage(content)
            TAB_STATS -> buildStatsPage(content)
            TAB_PRAYER_HUB -> buildPrayerHubPage(content)
            TAB_PRAYER -> buildPrayerPage(content)
            TAB_QIBLA -> buildQiblaPage(content)
            TAB_CALENDAR -> buildCalendarPage(content)
            TAB_WIDGETS -> buildWidgetsPage(content)
            TAB_MORE -> buildMorePage(content)
            TAB_DUAS -> buildDuasPage(content)
            TAB_ABOUT -> buildAboutPage(content)
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            addView(content, ViewGroup.LayoutParams(-1, -2))
        }
        pageHost.addView(scroll, FrameLayout.LayoutParams(-1, -1))
        applyGeneralFont(pageHost)
        applyGeneralFont(navigationItems)
    }

    private fun renderBottomNavigation() {
        val tabs = listOf(
            TAB_HOME to "Home",
            TAB_BROWSE to "Qur’an",
            TAB_SAVED to "Library",
            TAB_DUAS to "Duas",
            TAB_PRAYER_HUB to "Prayer & Qibla",
            TAB_MORE to "More",
            TAB_ABOUT to "About"
        )
        val icons = mapOf(
            TAB_HOME to "⌂", TAB_BROWSE to "☷", TAB_SAVED to "▤", TAB_DUAS to "✦", TAB_PRAYER_HUB to "◎",
            TAB_MORE to "⋯", TAB_ABOUT to "ⓘ"
        )
        navigationItems.removeAllViews()
        tabs.forEach { (tab, label) ->
            val selected = activeTab == tab || (tab == TAB_PRAYER_HUB && activeTab in setOf(TAB_PRAYER, TAB_QIBLA))
            val item = TextView(this).apply {
                text = "${icons[tab].orEmpty()}\n$label"
                textSize = 10f
                maxLines = 3
                gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(if (selected) COLOR_GREEN else COLOR_SECONDARY)
                background = rippleRounded(if (selected) COLOR_SURFACE_ALT else Color.WHITE, 0, null)
                minWidth = dp(88)
                minHeight = dp(60)
                isFocusable = true
                isClickable = true
                isSelected = selected
                contentDescription = if (selected) "$label selected" else "Open $label menu"
                setOnClickListener { showTab(tab) }
            }
            navigationItems.addView(item, LinearLayout.LayoutParams(dp(96), dp(60)))
        }
        navigationItems.post {
            val index = tabs.indexOfFirst { it.first == activeTab || (it.first == TAB_PRAYER_HUB && activeTab in setOf(TAB_PRAYER, TAB_QIBLA)) }
            if (index >= 0 && navigationScroll.width > 0) {
                val item = navigationItems.getChildAt(index)
                navigationScroll.scrollTo((item.left - (navigationScroll.width - item.width) / 2).coerceAtLeast(0), 0)
            }
        }
    }

    private fun buildHomePage(page: LinearLayout) {
        addPageTitle(page, "Assalamu alaikum", "A moment for reflection.")

        val prayerCard = addCard(page, "Next prayer", "From your saved location")
        val nextPrayer = PrayerSchedule.next(this)
        if (nextPrayer == null) {
            prayerCard.addView(caption("Set a location to see today’s prayer schedule."))
            prayerCard.addView(primaryButton("Set prayer location") { showTab(TAB_PRAYER) }, fullWidthParams())
        } else {
            prayerCard.addView(TextView(this).apply {
                text = "${prayerGlyph(nextPrayer.name)}  ${nextPrayer.name}  ·  ${TimeNumerals.format(this@MainActivity, nextPrayer.time)}  ·  ${prayerCountdown(nextPrayer.time)}"
                textSize = 24f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(COLOR_GREEN)
                setPadding(0, dp(6), 0, dp(4))
            })
            val reminders = if (preferences.getBoolean("prayer_reminders_enabled", false)) "Reminders on" else "Reminders off"
            prayerCard.addView(caption("$reminders · ${currentLocationDescription()}"))
            prayerCard.addView(textButton("Open prayer times") { showTab(TAB_PRAYER) }, fullWidthParams())
        }

        val matches = currentMatches()
        val current = preferences.getString("last_ayah_key", null)?.let { key -> catalog.firstOrNull { it.key == key } }
            ?: matches.firstOrNull()
        val ayahCard = addCard(page, "Today’s ayah", current?.reference ?: "Ready when you are")
        if (current == null) {
            ayahCard.addView(caption("Your current filters do not have a matching ayah."))
            ayahCard.addView(primaryButton("Choose ayahs") { showTab(TAB_WALLPAPER) }, fullWidthParams())
        } else {
            ayahCard.addView(TextView(this).apply {
                text = current.arabic
                textSize = 22f
                gravity = Gravity.CENTER
                textDirection = View.TEXT_DIRECTION_RTL
                setTextColor(COLOR_TEXT)
                setPadding(0, dp(8), 0, dp(8))
            })
            ayahCard.addView(TextView(this).apply {
                text = displayTranslation(current)
                textSize = 15f
                gravity = Gravity.CENTER
                setTextColor(COLOR_SECONDARY)
                setLineSpacing(0f, 1.15f)
                setPadding(0, 0, 0, dp(8))
            })
            ayahCard.addView(primaryButton("Open wallpaper preview") { openWallpaperPreview() }, fullWidthParams())
            val actions = horizontalActions()
            actions.addView(textButton("Read Qur'an") { showTab(TAB_BROWSE) }, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(6) })
            actions.addView(textButton("Saved ayahs") { showTab(TAB_SAVED) }, LinearLayout.LayoutParams(0, -2, 1f))
            ayahCard.addView(actions)
        }

        val dateCard = addCard(page, "Today", "Offline date information")
        val hijri = IslamicCalendar().apply { timeInMillis = System.currentTimeMillis() }
        dateCard.addView(caption("Hijri ${hijri.get(IslamicCalendar.DATE)} / ${hijri.get(IslamicCalendar.MONTH) + 1} / ${hijri.get(IslamicCalendar.YEAR)}"))
        dateCard.addView(textButton("Open Islamic calendar") { showTab(TAB_CALENDAR) }, fullWidthParams())

        val firstRun = !preferences.getBoolean("home_setup_seen", false)
        if (firstRun) {
            val setupCard = addCard(page, "A few useful first steps", "You can do these one at a time. Nothing is requested automatically.")
            setupCard.addView(caption("Choose your ayah preferences, then optionally set a prayer location and add a widget."))
            val setupActions = horizontalActions()
            setupActions.addView(primaryButton("Start with wallpaper") {
                preferences.edit().putBoolean("home_setup_seen", true).apply()
                showTab(TAB_WALLPAPER)
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(6) })
            setupActions.addView(textButton("Skip") {
                preferences.edit().putBoolean("home_setup_seen", true).apply()
                showTab(TAB_HOME)
            }, LinearLayout.LayoutParams(0, -2, 1f))
            setupCard.addView(setupActions)
        }

        val quickCard = addCard(page, "Quick actions", "Keep the common tasks close.")
        quickCard.addView(primaryButton("Open More tools") { showTab(TAB_MORE) }, fullWidthParams())
        quickCard.addView(textButton("Open Prayer & Qibla") { showTab(TAB_PRAYER_HUB) }, fullWidthParams())
    }

    private fun buildWidgetsPage(page: LinearLayout) {
        addPageTitle(page, "Widgets", "Add a verse or prayer widget.")
        val verseCard = addCard(page, "Verse widget", "Arabic, selected translation, and New ayah.")
        verseCard.addView(widgetPreview("QURAN AYAH", "وَقُلْ رَبِّ زِدْنِي عِلْمًا", "And say: My Lord, increase me in knowledge.", "20:114", false))
        verseCard.addView(fieldLabel("Preview style"))
        addPreferenceSpinner(verseCard, listOf("dark" to "Dark", "light" to "Light"), "verse_widget_style", "dark")
        verseCard.addView(primaryButton("Add verse widget") { requestAddWidget() }, fullWidthParams())

        val prayerCard = addCard(page, "Next-prayer widget", "Next calculated prayer at a glance.")
        val next = PrayerSchedule.next(this)
        prayerCard.addView(widgetPreview("NEXT PRAYER", next?.let { "${prayerGlyph(it.name)}  ${it.name}" } ?: "Set a location", next?.let { "${TimeNumerals.format(this, it.time)} · ${prayerCountdown(it.time)}" } ?: "Prayer times need a location", "Approximate countdown", true))
        prayerCard.addView(fieldLabel("Preview style"))
        addPreferenceSpinner(prayerCard, listOf("dark" to "Dark", "light" to "Light"), "prayer_widget_style", "dark")
        prayerCard.addView(fieldLabel("Preview size"))
        addPreferenceSpinner(prayerCard, listOf("compact" to "Compact", "expanded" to "Expanded"), "prayer_widget_size", "compact")
        prayerCard.addView(primaryButton("Add next-prayer widget") { requestAddPrayerWidget() }, fullWidthParams())

        val helpCard = addCard(page, "Can’t pin a widget?", "Android controls widget placement on each launcher.")
        helpCard.addView(caption("Long-press an empty area on your home screen, choose Widgets, then select Ayah on Unlock or Next prayer."))
        helpCard.addView(textButton("Open wallpaper settings") { showTab(TAB_WALLPAPER) }, fullWidthParams())
    }

    private fun widgetPreview(heading: String, title: String, detail: String, footer: String, prayer: Boolean): LinearLayout {
        val dark = if (prayer) preferences.getString("prayer_widget_style", "dark") != "light" else preferences.getString("verse_widget_style", "dark") != "light"
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = rounded(if (dark) COLOR_GREEN else COLOR_SURFACE_ALT, 18, if (dark) null else COLOR_BORDER)
            addView(TextView(this@MainActivity).apply { text = heading; textSize = 11f; letterSpacing = 0.08f; gravity = Gravity.CENTER; setTextColor(if (dark) 0xFFC8D9D0.toInt() else COLOR_ACCENT) })
            addView(TextView(this@MainActivity).apply { text = title; textSize = if (prayer) 23f else 20f; gravity = Gravity.CENTER; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); setTextColor(if (dark) Color.WHITE else COLOR_GREEN); setPadding(0, dp(6), 0, dp(4)) })
            addView(TextView(this@MainActivity).apply { text = detail; textSize = 13f; gravity = Gravity.CENTER; setTextColor(if (dark) COLOR_BACKGROUND else COLOR_TEXT); setLineSpacing(0f, 1.1f) })
            addView(TextView(this@MainActivity).apply { text = footer; textSize = 11f; gravity = Gravity.CENTER; setTextColor(if (dark) 0xFFC8D9D0.toInt() else COLOR_SECONDARY); setPadding(0, dp(8), 0, 0) })
        }.also { it.layoutParams = LinearLayout.LayoutParams(-1, dp(if (prayer) 150 else 180)).apply { topMargin = dp(8); bottomMargin = dp(8) } }
    }

    private fun buildWallpaperPage(page: LinearLayout) {
        addPageTitle(page, "Wallpaper settings", "Choose what appears and when.")

        val refreshCard = addCard(page, "Ayah refresh", "Timer runs while wallpaper is visible; elapsed time is checked when visible again.")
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
        refreshCard.addView(caption("Timer pauses while the wallpaper is hidden."))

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
        selectionCard.addView(textButton("Browse matching ayahs") { showTab(TAB_BROWSE) }, fullWidthParams())
        selectionCard.addView(caption("Topics are suggestions, not tafsir."))

        val favoritesCard = addCard(page, "Favorites", "Save ayahs or rotate only your favorites.")
        favoritesCard.addView(caption("${favoriteKeys().size} saved ayahs"))
        addFavoritesOnlyControl(favoritesCard)
        favoritesCard.addView(textButton("View saved ayahs") { showTab(TAB_SAVED) }, fullWidthParams())

        val displayCard = addCard(page, "Wallpaper layout", "Choose what appears on the wallpaper.")
        displayCard.addView(settingToggle("Arabic verse", "show_arabic", true))
        displayCard.addView(settingToggle("Ayah translation", "show_translation", true))
        displayCard.addView(settingToggle("Word-by-word cards", "show_words", true))
        displayCard.addView(settingToggle("Surah-wide context", "show_context", true))
        displayCard.addView(settingToggle("Surah and ayah reference", "show_reference", true))
        displayCard.addView(settingToggle("Minimal layout (hide word cards and context)", "minimal_layout", false))
        displayCard.addView(settingToggle("Auto-page long translations · 8 sec", "ayah_carousel", true))
        displayCard.addView(caption("Full Arabic stays visible as long translations page."))
        displayCard.addView(fieldLabel("Translation language"))
        displayCard.addView(translationLanguageSpinner())
        displayCard.addView(caption("Arabic and translation take priority; word glosses stay in English."))

        val appearanceCard = addCard(page, "Wallpaper colors", "Choose a named swatch or apply an opaque custom RGB color.", showSubtitleInline = true)
        addWallpaperColorControls(appearanceCard)
        appearanceCard.addView(fieldLabel("General app and Latin-text font"))
        addPreferenceSpinner(appearanceCard, listOf("sans" to "Sans-serif", "serif" to "Serif", "monospace" to "Monospace"), "general_font_family", "sans")

        val clockCard = addCard(page, "Wallpaper clock", "Optional; Android controls its lock-screen clock.", showSubtitleInline = true)
        clockCard.addView(settingToggle("Show time on wallpaper", "show_wallpaper_clock", false))
        clockCard.addView(fieldLabel("Displayed time numerals"))
        clockCard.addView(timeNumeralSpinner())
        clockCard.addView(caption("Arabic-Indic digits also apply to Prayer Times. The wallpaper clock may appear on the home screen too, wherever Android applies this wallpaper."))

        val accessibilityCard = addCard(page, "Reading accessibility", "These controls affect the app-drawn wallpaper text.")
        accessibilityCard.addView(fieldLabel("Wallpaper text size"))
        accessibilityCard.addView(wallpaperTextScaleSpinner())
        accessibilityCard.addView(settingToggle("Stronger text contrast", "wallpaper_high_contrast", false))
        accessibilityCard.addView(settingToggle("Reduced motion (disable automatic translation paging)", "wallpaper_reduced_motion", false))
        accessibilityCard.addView(caption("App text follows system scaling; preview wallpaper text before applying."))
        accessibilityCard.addView(secondaryButton("Preview wallpaper readability") { openWallpaperPreview() }, fullWidthParams())

        appearanceCard.addView(primaryButton("Open wallpaper preview") { openWallpaperPreview() }, fullWidthParams())

        page.addView(caption("Android’s preview chooses the wallpaper screen."))
        val widgetCard = addCard(page, "Home-screen verse widget", "A resizable card with Arabic, your selected translation, and a New ayah button.")
        widgetCard.addView(caption("Android controls widget timing; changes aren’t guaranteed on every unlock."))
        widgetCard.addView(primaryButton("Add home-screen widget") { requestAddWidget() }, fullWidthParams())
        val prayerWidgetCard = addCard(page, "Next-prayer widget", "A separate home-screen card for the next calculated prayer time.")
        prayerWidgetCard.addView(caption("Uses saved prayer settings. Android controls refresh; countdowns are estimates."))
        prayerWidgetCard.addView(fieldLabel("Widget size"))
        addPreferenceSpinner(prayerWidgetCard, listOf("compact" to "Compact", "expanded" to "Expanded"), "prayer_widget_size", "compact")
        prayerWidgetCard.addView(fieldLabel("Widget appearance"))
        addPreferenceSpinner(prayerWidgetCard, listOf("dark" to "Dark", "light" to "Light"), "prayer_widget_style", "dark")
        prayerWidgetCard.addView(settingToggle("Show an approximate countdown", "prayer_widget_countdown", true))
        prayerWidgetCard.addView(primaryButton("Add next-prayer widget") { requestAddPrayerWidget() }, fullWidthParams())
    }

    private fun addWallpaperColorControls(parent: LinearLayout) {
        val selectedColor = AppearanceColors.wallpaperBackground(preferences)
        parent.addView(fieldLabel("Standard colors"))
        AppearanceColors.standardColors.chunked(3).forEach { rowColors ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            rowColors.forEach { standard ->
                val selected = standard.color == selectedColor
                val label = if (selected) "${standard.label}\nSelected" else standard.label
                val button = Button(this).apply {
                    text = label
                    isAllCaps = false
                    textSize = 11f
                    gravity = Gravity.CENTER
                    setTextColor(AppearanceColors.primaryText(standard.color))
                    background = rounded(standard.color, 0, if (selected) AppearanceColors.accent(standard.color) else COLOR_BORDER).apply {
                        if (selected) setStroke(dp(3), AppearanceColors.accent(standard.color))
                    }
                    minHeight = dp(58)
                    contentDescription = if (selected) "${standard.label} wallpaper color selected" else "Use ${standard.label} wallpaper color"
                    setOnClickListener { applyStandardWallpaperColor(standard) }
                }
                row.addView(button, LinearLayout.LayoutParams(0, dp(62), 1f).apply { rightMargin = dp(6) })
            }
            repeat(3 - rowColors.size) { row.addView(Space(this), LinearLayout.LayoutParams(0, dp(62), 1f).apply { rightMargin = dp(6) }) }
            parent.addView(row)
        }
        parent.addView(caption("Each swatch is labeled and selected state is shown with a border and text."))

        parent.addView(fieldLabel("Custom color"))
        val current = selectedColor
        val preview = TextView(this).apply {
            gravity = Gravity.CENTER
            textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            minHeight = dp(86)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            contentDescription = "Current wallpaper color preview"
        }
        fun updatePreview(color: Int) {
            preview.setBackgroundColor(color)
            preview.setTextColor(AppearanceColors.primaryText(color))
            preview.text = "${AppearanceColors.toHex(color)}  ·  RGB ${Color.red(color)}, ${Color.green(color)}, ${Color.blue(color)}"
        }
        parent.addView(preview, fullWidthParams())

        val redValue = TextView(this).apply { textSize = 12f; setTextColor(COLOR_SECONDARY); gravity = Gravity.CENTER_VERTICAL }
        val greenValue = TextView(this).apply { textSize = 12f; setTextColor(COLOR_SECONDARY); gravity = Gravity.CENTER_VERTICAL }
        val blueValue = TextView(this).apply { textSize = 12f; setTextColor(COLOR_SECONDARY); gravity = Gravity.CENTER_VERTICAL }
        lateinit var hexInput: EditText
        var updatingHex = false
        fun sliderRow(label: String, initial: Int, valueView: TextView, onChanged: (Int) -> Unit): LinearLayout {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            row.addView(TextView(this@MainActivity).apply { text = label; textSize = 13f; setTextColor(COLOR_TEXT) }, LinearLayout.LayoutParams(dp(44), dp(48)))
            val seek = SeekBar(this).apply { max = 255; progress = initial; contentDescription = "$label color value" }
            row.addView(seek, LinearLayout.LayoutParams(0, dp(48), 1f))
            valueView.text = initial.toString()
            row.addView(valueView, LinearLayout.LayoutParams(dp(42), dp(48)))
            seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                    valueView.text = progress.toString()
                    onChanged(progress)
                }
                override fun onStartTrackingTouch(bar: SeekBar?) = Unit
                override fun onStopTrackingTouch(bar: SeekBar?) = Unit
            })
            return row
        }
        var red = Color.red(current)
        var green = Color.green(current)
        var blue = Color.blue(current)
        fun sliderColorChanged() {
            val color = Color.rgb(red, green, blue)
            updatePreview(color)
            updatingHex = true
            hexInput.setText(AppearanceColors.toHex(color))
            hexInput.setSelection(hexInput.length())
            updatingHex = false
        }
        parent.addView(sliderRow("Red", red, redValue) { red = it; sliderColorChanged() })
        parent.addView(sliderRow("Green", green, greenValue) { green = it; sliderColorChanged() })
        parent.addView(sliderRow("Blue", blue, blueValue) { blue = it; sliderColorChanged() })
        hexInput = EditText(this).apply {
            hint = "#RRGGBB"
            setSingleLine(true)
            textSize = 15f
            inputType = InputType.TYPE_CLASS_TEXT
            setText(AppearanceColors.toHex(current))
            setSelectAllOnFocus(true)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = rounded(Color.WHITE, 0, COLOR_BORDER)
            contentDescription = "Six digit hexadecimal wallpaper color"
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(text: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(text: CharSequence?, start: Int, before: Int, count: Int) {
                    if (updatingHex) return
                    val parsed = AppearanceColors.parseHex(text?.toString().orEmpty())
                    error = if (text?.isNotBlank() == true && parsed == null) "Use exactly six hexadecimal digits, with an optional #" else null
                    if (parsed != null) {
                        red = Color.red(parsed); green = Color.green(parsed); blue = Color.blue(parsed)
                        updatePreview(parsed)
                    }
                }
                override fun afterTextChanged(text: Editable?) = Unit
            })
        }
        parent.addView(fieldLabel("HEX value"))
        parent.addView(hexInput, fullWidthParams())
        parent.addView(primaryButton("Apply custom color") {
            val parsed = AppearanceColors.parseHex(hexInput.text.toString())
            if (parsed == null) {
                hexInput.error = "Enter a valid #RRGGBB or RRGGBB value"
                Toast.makeText(this, "Custom color was not applied.", Toast.LENGTH_SHORT).show()
            } else {
                applyWallpaperColor(parsed)
            }
        }, fullWidthParams())
        val resetRow = horizontalActions()
        resetRow.addView(secondaryButton("Reset to Black") { applyWallpaperColor(Color.BLACK, useCustom = false, legacyTheme = "black") }, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(6) })
        resetRow.addView(secondaryButton("Reset to White") { applyWallpaperColor(Color.WHITE, useCustom = false, legacyTheme = "white") }, LinearLayout.LayoutParams(0, -2, 1f))
        parent.addView(resetRow)
        updatePreview(current)
    }

    private fun applyStandardWallpaperColor(standard: AppearanceColors.StandardColor) {
        applyWallpaperColor(standard.color, useCustom = false, legacyTheme = if (AppearanceColors.isLight(standard.color)) "white" else "black")
    }

    private fun applyWallpaperColor(color: Int, useCustom: Boolean = true, legacyTheme: String = if (AppearanceColors.isLight(color)) "white" else "black") {
        val editor = preferences.edit().putString("theme", legacyTheme).putBoolean("force_refresh", true)
        if (useCustom) editor.putInt(AppearanceColors.PREFERENCE_KEY, color) else editor.remove(AppearanceColors.PREFERENCE_KEY)
        editor.apply()
        showTab(TAB_WALLPAPER)
    }

    private fun buildPrayerHubPage(page: LinearLayout) {
        addPageTitle(page, "Prayer & Qibla", "Choose prayer times or find the direction of Qibla.")
        val prayerCard = addCard(page, "Prayer times", "Location, calculation method, reminders, and today’s schedule.")
        prayerCard.addView(primaryButton("Open prayer times") { showTab(TAB_PRAYER) }, fullWidthParams())
        val qiblaCard = addCard(page, "Qibla compass", "Use your saved location and the phone’s rotation sensor.")
        qiblaCard.addView(primaryButton("Open Qibla compass") { showTab(TAB_QIBLA) }, fullWidthParams())
        page.addView(caption("Prayer settings and Qibla are kept together here; each detailed screen remains focused."))
    }

    private fun buildMorePage(page: LinearLayout) {
        addPageTitle(page, "More", "Tools, discovery, appearance, and app information.")
        val discoveryCard = addCard(page, "Explore the Qur’an", "Open focused browsing tools without crowding the primary navigation.")
        discoveryCard.addView(primaryButton("Browse topics") { showTab(TAB_TOPICS) }, fullWidthParams())
        discoveryCard.addView(textButton("Open Qur’an dictionary") { showTab(TAB_DICTIONARY) }, fullWidthParams())
        discoveryCard.addView(textButton("View reading stats") { showTab(TAB_STATS) }, fullWidthParams())
        val widgetsCard = addCard(page, "Widgets", "Add or configure the verse and next-prayer home-screen widgets.")
        widgetsCard.addView(primaryButton("Open widgets") { showTab(TAB_WIDGETS) }, fullWidthParams())
        val wallpaperCard = addCard(page, "Wallpaper", "Choose ayahs, appearance, accessibility, and refresh behavior.")
        wallpaperCard.addView(primaryButton("Open wallpaper settings") { showTab(TAB_WALLPAPER) }, fullWidthParams())
        val calendarCard = addCard(page, "Hijri calendar", "Browse the current Hijri month, all numbered days, and observances.")
        calendarCard.addView(primaryButton("Open Hijri calendar") { showTab(TAB_CALENDAR) }, fullWidthParams())
        val aboutCard = addCard(page, "About", "Credits, sources, privacy, and version information.")
        aboutCard.addView(textButton("Open About") { showTab(TAB_ABOUT) }, fullWidthParams())
    }

    private fun buildPrayerPage(page: LinearLayout) {
        addPageTitle(page, "Prayer times", "Today’s schedule and reminders.")
        var revealLocationEditor: (() -> Unit)? = null
        buildPrayerHero(page) { revealLocationEditor?.invoke() }

        val advancedSettings = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        val locationCard = addCard(page, "Location", "Saved on this device")
        locationCard.addView(caption(currentLocationDescription()))
        locationCard.addView(caption("Requested only on tap; coordinates stay on this device."))
        val locationDetails = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        lateinit var locationToggle: Button
        locationToggle = secondaryButton("Change location") {
            locationDetails.visibility = if (locationDetails.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            locationToggle.text = if (locationDetails.visibility == View.VISIBLE) "Hide location settings" else "Change location"
        }
        locationCard.addView(locationToggle, fullWidthParams())
        locationDetails.addView(primaryButton("Use current location") { requestCurrentLocation() }, fullWidthParams())
        val latitudeInput = coordinateInput("Latitude · e.g. 6.9271", preferences.getString(KEY_PRAYER_LATITUDE, "") ?: "")
        val longitudeInput = coordinateInput("Longitude · e.g. 79.8612", preferences.getString(KEY_PRAYER_LONGITUDE, "") ?: "")
        locationDetails.addView(fieldLabel("Or enter coordinates manually"))
        locationDetails.addView(latitudeInput, fullWidthParams())
        locationDetails.addView(longitudeInput, fullWidthParams())
        locationDetails.addView(secondaryButton("Save coordinates") {
            val latitude = latitudeInput.text.toString().trim().toDoubleOrNull()
            val longitude = longitudeInput.text.toString().trim().toDoubleOrNull()
            val latitudeValid = latitude != null && latitude in -90.0..90.0
            val longitudeValid = longitude != null && longitude in -180.0..180.0
            latitudeInput.error = if (latitudeValid) null else "Use a latitude from -90 to 90"
            longitudeInput.error = if (longitudeValid) null else "Use a longitude from -180 to 180"
            if (!latitudeValid || !longitudeValid) {
                Toast.makeText(this, "Enter a valid latitude (-90 to 90) and longitude (-180 to 180).", Toast.LENGTH_LONG).show()
            } else {
                savePrayerLocation(latitude!!, longitude!!, "manual coordinates")
            }
        }, fullWidthParams())

        locationDetails.addView(fieldLabel("Saved locations"))
        val savedProfiles = PrayerLocationProfiles.all(this)
        if (savedProfiles.isEmpty()) locationDetails.addView(caption("Name and save this location to add additional prayer-time locations."))
        else {
            val selectedProfile = PrayerLocationProfiles.activeName(this)
            val profileSpinner = spinner(savedProfiles.map { it.name }, savedProfiles.indexOfFirst { it.name == selectedProfile }.coerceAtLeast(0))
            profileSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                private var first = true
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    if (first) { first = false; return }
                    PrayerLocationProfiles.switchTo(this@MainActivity, savedProfiles[position])
                    showTab(TAB_PRAYER)
                }
            }
            locationDetails.addView(profileSpinner)
        }
        val profileName = EditText(this).apply {
            hint = "Name this location (e.g. Home or Makkah)"
            setSingleLine(true); textSize = 15f; setTextColor(COLOR_TEXT)
            setPadding(dp(14), dp(8), dp(14), dp(8)); background = rounded(Color.WHITE, 0, COLOR_BORDER)
        }
        locationDetails.addView(profileName, fullWidthParams())
        locationDetails.addView(secondaryButton("Save current location as a profile") {
            if (PrayerLocationProfiles.saveCurrent(this, profileName.text.toString())) showTab(TAB_PRAYER)
            else Toast.makeText(this, "Set valid coordinates and enter a profile name first. Up to 20 locations are supported.", Toast.LENGTH_LONG).show()
        }, fullWidthParams())
        locationCard.addView(locationDetails)
        revealLocationEditor = {
            locationDetails.visibility = View.VISIBLE
            locationToggle.text = "Hide location settings"
            locationCard.post {
                var ancestor: View? = locationCard.parent as? View
                while (ancestor != null && ancestor !is ScrollView) ancestor = ancestor.parent as? View
                (ancestor as? ScrollView)?.smoothScrollTo(0, locationCard.top)
            }
        }
        val prayerNavigation = horizontalActions()
        prayerNavigation.addView(textButton("Qibla compass") { showTab(TAB_QIBLA) }, LinearLayout.LayoutParams(0, -2, 1f))
        prayerNavigation.addView(textButton("Hijri calendar") { showTab(TAB_CALENDAR) }, LinearLayout.LayoutParams(0, -2, 1f))
        page.addView(prayerNavigation)

        val settingsCard = addCard(advancedSettings, "Calculation settings", "Choose the convention used by your local mosque or community.")
        val methodOptions = listOf(
            "MUSLIM_WORLD_LEAGUE" to "Muslim World League",
            "EGYPTIAN" to "Egyptian General Authority of Survey",
            "KARACHI" to "University of Islamic Sciences, Karachi",
            "UMM_AL_QURA" to "Umm al-Qura, Makkah",
            "DUBAI" to "Dubai / UAE",
            "QATAR" to "Qatar",
            "KUWAIT" to "Kuwait",
            "MOON_SIGHTING_COMMITTEE" to "Moonsighting Committee",
            "SINGAPORE" to "Singapore",
            "NORTH_AMERICA" to "North America / ISNA"
        )
        settingsCard.addView(fieldLabel("Calculation method"))
        val selectedMethod = preferences.getString(KEY_PRAYER_METHOD, "MUSLIM_WORLD_LEAGUE") ?: "MUSLIM_WORLD_LEAGUE"
        val methodSpinner = spinner(methodOptions.map { it.second }, methodOptions.indexOfFirst { it.first == selectedMethod }.coerceAtLeast(0))
        methodSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            private var firstCallback = true
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (firstCallback) { firstCallback = false; return }
                preferences.edit().putString(KEY_PRAYER_METHOD, methodOptions[position].first).apply()
                showTab(TAB_PRAYER)
            }
        }
        settingsCard.addView(methodSpinner)

        settingsCard.addView(fieldLabel("Asr calculation"))
        val asrOptions = listOf("shafi" to "Shafi · earlier Asr", "hanafi" to "Hanafi · later Asr")
        val selectedAsr = if (preferences.getBoolean(KEY_PRAYER_HANAFI, false)) "hanafi" else "shafi"
        val asrSpinner = spinner(asrOptions.map { it.second }, asrOptions.indexOfFirst { it.first == selectedAsr })
        asrSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            private var firstCallback = true
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (firstCallback) { firstCallback = false; return }
                preferences.edit().putBoolean(KEY_PRAYER_HANAFI, asrOptions[position].first == "hanafi").apply()
                showTab(TAB_PRAYER)
            }
        }
        settingsCard.addView(asrSpinner)

        settingsCard.addView(fieldLabel("High-latitude rule"))
        val latitudeRules = listOf(
            "MIDDLE_OF_THE_NIGHT" to "Middle of the night",
            "SEVENTH_OF_THE_NIGHT" to "One seventh of the night",
            "TWILIGHT_ANGLE" to "Twilight angle"
        )
        val selectedRule = preferences.getString(KEY_PRAYER_HIGH_LATITUDE_RULE, "MIDDLE_OF_THE_NIGHT") ?: "MIDDLE_OF_THE_NIGHT"
        val latitudeSpinner = spinner(latitudeRules.map { it.second }, latitudeRules.indexOfFirst { it.first == selectedRule }.coerceAtLeast(0))
        latitudeSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            private var firstCallback = true
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (firstCallback) { firstCallback = false; return }
                preferences.edit().putString(KEY_PRAYER_HIGH_LATITUDE_RULE, latitudeRules[position].first).apply()
                showTab(TAB_PRAYER)
            }
        }
        settingsCard.addView(latitudeSpinner)

        val offsetsCard = addCard(advancedSettings, "Manual prayer-time adjustments", "Slide each prayer from −30 to +30 min. Sunrise isn’t adjusted.", showSubtitleInline = true)
        val offsetSliders = linkedMapOf<String, SeekBar>()
        listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha").forEach { name ->
            val savedOffset = preferences.getInt(PrayerSchedule.offsetKey(name), 0).coerceIn(-30, 30)
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(56)
            }
            row.addView(TextView(this).apply {
                text = name
                textSize = 14f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(COLOR_TEXT)
            }, LinearLayout.LayoutParams(dp(58), -2))
            val valueLabel = TextView(this).apply {
                textSize = 13f
                gravity = Gravity.END or Gravity.CENTER_VERTICAL
                setTextColor(COLOR_GREEN)
                text = "${if (savedOffset > 0) "+" else ""}$savedOffset min"
            }
            val slider = SeekBar(this).apply {
                max = 60
                progress = savedOffset + 30
                contentDescription = "$name prayer-time adjustment"
            }
            slider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val minutes = progress - 30
                    val value = "${if (minutes > 0) "+" else ""}$minutes min"
                    valueLabel.text = value
                    seekBar?.contentDescription = "$name prayer-time adjustment: $value"
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
            row.addView(slider, LinearLayout.LayoutParams(0, dp(48), 1f).apply { leftMargin = dp(4); rightMargin = dp(8) })
            row.addView(valueLabel, LinearLayout.LayoutParams(dp(62), -2))
            offsetsCard.addView(row, fullWidthParams())
            offsetSliders[name] = slider
        }
        offsetsCard.addView(secondaryButton("Save adjustments") {
            val editor = preferences.edit()
            offsetSliders.forEach { (name, slider) -> editor.putInt(PrayerSchedule.offsetKey(name), slider.progress - 30) }
            editor.apply()
            showTab(TAB_PRAYER)
            Toast.makeText(this, "Prayer-time adjustments saved.", Toast.LENGTH_SHORT).show()
        }, fullWidthParams())

        val reminderCard = addCard(page, "Prayer reminders", "Tap a speaker to toggle · hold for settings.", showSubtitleInline = true)
        val reminderEnabled = preferences.getBoolean("prayer_reminders_enabled", false)
        val reminderToggle = CheckBox(this).apply {
            text = "Reminders"
            textSize = 15f
            setTextColor(COLOR_TEXT)
            minHeight = dp(48)
            isChecked = reminderEnabled
        }
        reminderToggle.setOnCheckedChangeListener { _, checked ->
            if (!checked) {
                preferences.edit().putBoolean("prayer_reminders_enabled", false).apply()
                PrayerReminderScheduler.cancel(this)
            } else if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                reminderToggle.isChecked = false
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATIONS)
            } else {
                preferences.edit().putBoolean("prayer_reminders_enabled", true).apply()
                PrayerReminderScheduler.schedule(this)
            }
        }
        reminderCard.addView(reminderToggle)
        reminderCard.addView(caption("Android notification permission and settings apply; reminders are best-effort."))
        reminderCard.addView(settingToggle("Play sound for prayer reminders", "prayer_reminder_sound", true))
        listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha").forEach { name ->
            reminderCard.addView(prayerReminderControl(name))
        }
        val volumeCard = addCard(advancedSettings, "Alarm volume", "Optional temporary change to shared device alarm volume.", showSubtitleInline = true)
        volumeCard.addView(settingToggle("Temporarily override alarm volume", "prayer_alarm_volume_override", false))
        volumeCard.addView(fieldLabel("Volume target: ${preferences.getInt("prayer_alarm_volume_percent", 50)}%"))
        val volumeLabel = volumeCard.getChildAt(volumeCard.childCount - 1) as TextView
        val volumeSlider = SeekBar(this).apply { max = 99; progress = preferences.getInt("prayer_alarm_volume_percent", 50).coerceIn(1, 100) - 1 }
        volumeSlider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) { val value = progress + 1; volumeLabel.text = "Volume target: $value%"; preferences.edit().putInt("prayer_alarm_volume_percent", value).apply() }
            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
        volumeCard.addView(volumeSlider)

        val dndCard = addCard(advancedSettings, "Optional DND after prayer", "Android may delay schedules; policy access is required.", showSubtitleInline = true)
        listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha").forEach { name ->
            dndCard.addView(settingToggle("Start DND after $name", "prayer_dnd_${name.lowercase()}", false).apply {
                setOnCheckedChangeListener { _, _ -> preferences.edit().putBoolean("prayer_dnd_${name.lowercase()}", isChecked).apply(); PrayerDndScheduler.schedule(this@MainActivity) }
            })
        }
        dndCard.addView(fieldLabel("DND duration after prayer"))
        addPreferenceSpinner(dndCard, listOf(5 to "5 minutes", 10 to "10 minutes", 15 to "15 minutes", 20 to "20 minutes", 30 to "30 minutes", 45 to "45 minutes", 60 to "1 hour", 90 to "1 hour 30 minutes", 120 to "2 hours"), "prayer_dnd_duration_minutes", 20)
        dndCard.addView(secondaryButton("Open Android DND access settings") {
            if (Build.VERSION.SDK_INT >= 23) startActivity(Intent(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        }, fullWidthParams())
        dndCard.addView(caption("If DND is already active, the app will not take it over. It attempts to restore the prior filter; Android settings and manual changes remain in control."))

        val jummahCard = addCard(advancedSettings, "Jummah timing", "Set a local Friday time for optional DND.")
        jummahCard.addView(settingToggle("Schedule DND around Jummah", "jummah_dnd_enabled", false).apply {
            setOnCheckedChangeListener { _, checked -> preferences.edit().putBoolean("jummah_dnd_enabled", checked).apply(); PrayerDndScheduler.schedule(this@MainActivity) }
        })
        val jummahTime = EditText(this).apply {
            hint = "Local Friday time · HH:mm"
            setText(String.format(Locale.US, "%02d:%02d", preferences.getInt("jummah_time_minutes", 13 * 60) / 60, preferences.getInt("jummah_time_minutes", 13 * 60) % 60))
            inputType = InputType.TYPE_CLASS_DATETIME or InputType.TYPE_DATETIME_VARIATION_TIME
            setSingleLine(true); textSize = 15f; setTextColor(COLOR_TEXT); setPadding(dp(14), dp(8), dp(14), dp(8)); background = rounded(Color.WHITE, 0, COLOR_BORDER)
        }
        jummahCard.addView(jummahTime, fullWidthParams())
        jummahCard.addView(fieldLabel("DND begins before Jummah"))
        addPreferenceSpinner(jummahCard, listOf(0 to "At prayer time", 10 to "10 minutes before", 15 to "15 minutes before", 30 to "30 minutes before", 60 to "1 hour before"), "jummah_dnd_before_minutes", 15)
        jummahCard.addView(fieldLabel("DND continues after Jummah"))
        addPreferenceSpinner(jummahCard, listOf(0 to "No extra time", 15 to "15 minutes after", 30 to "30 minutes after", 45 to "45 minutes after", 60 to "1 hour after", 90 to "1 hour 30 minutes after"), "jummah_dnd_after_minutes", 30)
        jummahCard.addView(secondaryButton("Save Jummah time") {
            val value = jummahTime.text.toString().trim()
            val parsed = runCatching { SimpleDateFormat("HH:mm", Locale.US).apply { isLenient = false }.parse(value) }.getOrNull()
            if (parsed == null || !value.matches(Regex("(?:[01]\\d|2[0-3]):[0-5]\\d"))) Toast.makeText(this, "Use a valid 24-hour time such as 13:15.", Toast.LENGTH_LONG).show()
            else {
                val time = Calendar.getInstance().apply { this.time = parsed }
                preferences.edit().putInt("jummah_time_minutes", time.get(Calendar.HOUR_OF_DAY) * 60 + time.get(Calendar.MINUTE)).apply()
                PrayerDndScheduler.schedule(this)
                Toast.makeText(this, "Jummah time saved on this device.", Toast.LENGTH_SHORT).show()
            }
        }, fullWidthParams())

        val scheduleCard = addCard(page, "Today’s schedule", "Local calculation in your phone’s timezone.")
        val coordinates = prayerCoordinates()
        if (coordinates == null) {
            scheduleCard.addView(caption("Set a location above to calculate prayer times."))
        } else {
            runCatching {
                val method = CalculationMethod.valueOf(
                    preferences.getString(KEY_PRAYER_METHOD, "MUSLIM_WORLD_LEAGUE") ?: "MUSLIM_WORLD_LEAGUE"
                )
                val highLatitudeRule = HighLatitudeRule.valueOf(
                    preferences.getString(KEY_PRAYER_HIGH_LATITUDE_RULE, "MIDDLE_OF_THE_NIGHT") ?: "MIDDLE_OF_THE_NIGHT"
                )
                val times = PrayerTimesCalculator.calculate(
                    coordinates.first,
                    coordinates.second,
                    method = method,
                    hanafiAsr = preferences.getBoolean(KEY_PRAYER_HANAFI, false),
                    highLatitudeRule = highLatitudeRule
                )
                scheduleCard.addView(caption(DateFormat.getDateFormat(this).format(Date())))
                val adjusted = PrayerSchedule.events(this)?.associate { it.name to it.time }.orEmpty()
                val entries = listOf(
                    "Fajr" to (adjusted["Fajr"] ?: times.fajr), "Sunrise" to times.sunrise,
                    "Dhuhr" to (adjusted["Dhuhr"] ?: times.dhuhr), "Asr" to (adjusted["Asr"] ?: times.asr),
                    "Maghrib" to (adjusted["Maghrib"] ?: times.maghrib), "Isha" to (adjusted["Isha"] ?: times.isha)
                )
                PrayerSchedule.next(this)?.let { next ->
                    scheduleCard.addView(TextView(this).apply {
                        text = "${prayerGlyph(next.name)}  ${next.name}  ·  ${TimeNumerals.format(this@MainActivity, next.time)}  ·  ${prayerCountdown(next.time)}"
                        textSize = 23f
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        setTextColor(COLOR_GREEN)
                        setPadding(0, dp(4), 0, dp(8))
                        contentDescription = "Next prayer: ${next.name} at ${TimeNumerals.format(this@MainActivity, next.time)}"
                    })
                }
                val nextName = PrayerSchedule.next(this)?.name
                val currentName = PrayerSchedule.events(this).orEmpty().filter { !it.time.after(Date()) }.maxByOrNull { it.time.time }?.name
                entries.forEach { (name, time) ->
                    val offset = if (name == "Sunrise") 0 else preferences.getInt(PrayerSchedule.offsetKey(name), 0)
                    addPrayerTimeRow(scheduleCard, name, TimeNumerals.format(this, time), offset, name == nextName, name == currentName)
                }
            }.onFailure { error ->
                scheduleCard.addView(caption("Unable to calculate this schedule: ${error.message ?: "check the location and method"}"))
            }
        }
        val scheduleIndex = page.indexOfChild(scheduleCard)
        val scheduleDivider = if (scheduleIndex > 0) page.getChildAt(scheduleIndex - 1) else null
        page.removeView(scheduleCard)
        if (scheduleDivider != null) page.removeView(scheduleDivider)
        val scheduleInsert = (page.indexOfChild(locationCard) + 1).coerceAtMost(page.childCount)
        if (scheduleDivider != null) page.addView(scheduleDivider, scheduleInsert)
        val scheduleCardInsert = scheduleInsert + (if (scheduleDivider != null) 1 else 0)
        page.addView(scheduleCard, scheduleCardInsert)
        page.addView(caption("Calculated times can vary by method and local practice."))
        lateinit var moreSettingsButton: Button
        moreSettingsButton = secondaryButton("More settings") {
            advancedSettings.visibility = if (advancedSettings.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            moreSettingsButton.text = if (advancedSettings.visibility == View.VISIBLE) "Hide extra settings" else "More settings"
        }
        page.addView(moreSettingsButton, fullWidthParams())
        page.addView(caption("Calculation · adjustments · DND · Jummah · volume"))
        page.addView(advancedSettings)
    }

    private fun buildPrayerHero(page: LinearLayout, onChangeLocation: () -> Unit) {
        val events = PrayerSchedule.events(this).orEmpty()
        val next = PrayerSchedule.next(this)
        val now = Date()
        val current = events.filter { !it.time.after(now) }.maxByOrNull { it.time.time }
        val monthNames = listOf(
            "Muharram", "Safar", "Rabi al-Awwal", "Rabi al-Thani", "Jumada al-Awwal", "Jumada al-Thani",
            "Rajab", "Sha‘ban", "Ramadan", "Shawwal", "Dhu al-Qi‘dah", "Dhu al-Hijjah"
        )
        val hijri = (android.icu.util.Calendar.getInstance(ULocale("en@calendar=islamic-umalqura")) as IslamicCalendar).apply { time = now }
        val dateLine = "${DateFormat.getDateFormat(this).format(now)}  ·  ${hijri.get(IslamicCalendar.DATE)} ${monthNames[hijri.get(IslamicCalendar.MONTH)]} ${hijri.get(IslamicCalendar.YEAR)} AH"
        val hero = addCard(page, "Prayer today", currentLocationDescription(), showSubtitleInline = true)
        hero.addView(TextView(this).apply {
            text = dateLine
            textSize = 15f
            setTextColor(COLOR_SECONDARY)
            setPadding(0, dp(2), 0, dp(12))
            contentDescription = "Today’s Gregorian and Hijri dates: $dateLine"
        })

        val focus = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val focusCopy = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        focusCopy.addView(TextView(this).apply {
            text = next?.name ?: "Prayer times"
            textSize = 25f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(COLOR_GREEN)
            contentDescription = if (next == null) "Prayer times unavailable until a location is saved" else "Next prayer: ${next.name}"
        })
            focusCopy.addView(TextView(this).apply {
            text = when {
                next != null -> "Next prayer · ${TimeNumerals.format(this@MainActivity, next.time)} · ${prayerCountdown(next.time)}"
                events.isEmpty() -> "Set a location to calculate today’s times"
                else -> "All calculated prayers have passed"
            }
            textSize = 15f
            setTextColor(COLOR_SECONDARY)
            setPadding(0, dp(4), 0, 0)
        })
        focus.addView(focusCopy)
        focus.addView(TextView(this).apply {
            text = prayerGlyph(next?.name ?: current?.name ?: "Prayer")
            textSize = 34f
            gravity = Gravity.CENTER
            setTextColor(COLOR_GREEN)
            contentDescription = "Prayer symbol"
        }, LinearLayout.LayoutParams(dp(54), dp(54)))
        hero.addView(focus, fullWidthParams())

        val dial = PrayerDayDialView(this).apply {
            this.events = events
            this.nextEvent = next
            this.now = now
            contentDescription = if (events.isEmpty()) "Prayer day dial unavailable until a location is saved" else
                "Prayer day dial showing ${next?.name ?: "the remaining prayer schedule"} next"
        }
        hero.addView(dial, LinearLayout.LayoutParams(-1, dp(230)))
        hero.addView(caption(if (current != null) "Current phase: ${current.name}. Times are calculated locally in your phone’s timezone." else "Save a location below to calculate prayer times."))
        hero.addView(textButton("Change location", onChangeLocation), fullWidthParams())
    }

    private fun buildQiblaPage(page: LinearLayout) {
        addPageTitle(page, "Qibla compass", "Direction estimate from your saved location.")
        val coords = prayerCoordinates()
        if (coords == null) {
            addCard(page, "Location needed", "Set or switch to a saved location on the Prayer Times page first.")
            page.addView(primaryButton("Open Prayer Times") { showTab(TAB_PRAYER) }, fullWidthParams())
            return
        }
        qiblaBearing = QiblaDirection.bearingDegrees(coords.first, coords.second)
        qiblaDeclination = android.hardware.GeomagneticField(coords.first.toFloat(), coords.second.toFloat(), 0f, System.currentTimeMillis()).declination.toDouble()
        val card = addCard(page, "Direction", "Hold flat; rotate until the arrow points to the dial top.", showSubtitleInline = true)
        card.addView(caption("Qibla bearing from this saved location: ${String.format(Locale.US, "%.1f° true north", qiblaBearing)}"))
        qiblaCompassView = QiblaCompassView(this).apply { contentDescription = "Compass arrow indicating Qibla direction" }
        card.addView(qiblaCompassView, LinearLayout.LayoutParams(-1, dp(260)))
        qiblaStatusView = caption("Checking compass sensor…")
        card.addView(qiblaStatusView)
        card.addView(caption("Estimate only: sensors, magnets, calibration, and location accuracy can affect direction."))
        card.addView(textButton("Calibration tip") {
            Toast.makeText(this, "Move the phone slowly in a figure-eight, away from magnets and metal, then check the direction again.", Toast.LENGTH_LONG).show()
        }, fullWidthParams())
        card.addView(textButton("Open route map") {
            val url = "https://maps.google.com/maps?saddr=${coords.first},${coords.second}&daddr=21.4225,39.8262"
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                .onFailure { Toast.makeText(this, "No map app is available to open this route.", Toast.LENGTH_LONG).show() }
        }, fullWidthParams())
        page.addView(textButton("Manage prayer locations") { showTab(TAB_PRAYER) }, fullWidthParams())
        registerQiblaSensor()
    }

    private fun registerQiblaSensor() {
        if (activeTab != TAB_QIBLA) return
        val sensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (sensor == null) {
            qiblaStatusView?.text = "This device does not expose a rotation-vector compass sensor."
            return
        }
        sensorManager.unregisterListener(qiblaSensorListener)
        sensorManager.registerListener(qiblaSensorListener, sensor, SensorManager.SENSOR_DELAY_UI)
        updateQiblaSensorStatus()
    }

    private fun updateQiblaSensorStatus(accuracy: Int? = null) {
        val level = accuracy ?: qiblaSensorAccuracy
        if (accuracy != null) qiblaSensorAccuracy = accuracy
        qiblaStatusView?.text = when (level) {
            SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> "Compass sensor reports high accuracy; field conditions can still affect direction."
            SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> "Compass sensor reports medium accuracy."
            SensorManager.SENSOR_STATUS_ACCURACY_LOW -> "Compass sensor reports low accuracy; recalibration may help."
            else -> "Compass accuracy is not yet reliable. Move the phone in a figure-eight away from metal or magnets."
        }
    }

    private fun buildCalendarPage(page: LinearLayout) {
        addPageTitle(page, "Islamic calendar", "Browse every numbered day in the Hijri month and its Gregorian date.")
        val monthNames = listOf("Muharram", "Safar", "Rabi al-Awwal", "Rabi al-Thani", "Jumada al-Awwal", "Jumada al-Thani", "Rajab", "Sha‘ban", "Ramadan", "Shawwal", "Dhu al-Qi‘dah", "Dhu al-Hijjah")
        val today = (android.icu.util.Calendar.getInstance(ULocale("en@calendar=islamic-umalqura")) as IslamicCalendar).apply { time = Date() }
        val todayMonth = today.get(IslamicCalendar.MONTH)
        val todayDay = today.get(IslamicCalendar.DATE)
        val todayYear = today.get(IslamicCalendar.YEAR)
        val todayCard = addCard(page, "Today", "Umm al-Qura-based estimate from Android’s bundled ICU calendar data.")
        todayCard.addView(caption("$todayDay ${monthNames[todayMonth]} $todayYear AH · ${DateFormat.getDateFormat(this).format(Date())}"))
        todayCard.addView(caption("${java.text.SimpleDateFormat("EEEE", Locale.US).format(today.time)} · Day ${today.get(IslamicCalendar.DAY_OF_YEAR)} of the Hijri year"))

        var monthOffset = 0
        val monthCard = addCard(page, "Hijri month", "Use Previous and Next to browse the full month. Each cell shows the Hijri day and Gregorian date.")
        val monthTitle = TextView(this).apply {
            textSize = 17f
            gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(COLOR_TEXT)
        }
        val monthGrid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val navigation = horizontalActions()
        val previous = secondaryButton("‹ Previous") { monthOffset -= 1; renderHijriMonth(monthOffset, monthTitle, monthGrid, monthNames, todayYear, todayMonth, todayDay) }
        val todayButton = secondaryButton("Today") { monthOffset = 0; renderHijriMonth(monthOffset, monthTitle, monthGrid, monthNames, todayYear, todayMonth, todayDay) }
        val next = secondaryButton("Next ›") { monthOffset += 1; renderHijriMonth(monthOffset, monthTitle, monthGrid, monthNames, todayYear, todayMonth, todayDay) }
        navigation.addView(previous, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(4) })
        navigation.addView(todayButton, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(4) })
        navigation.addView(next, LinearLayout.LayoutParams(0, -2, 1f))
        monthCard.addView(navigation)
        monthCard.addView(monthTitle, fullWidthParams())
        monthCard.addView(monthGrid)
        renderHijriMonth(monthOffset, monthTitle, monthGrid, monthNames, todayYear, todayMonth, todayDay)

        val detailsCard = addCard(page, "Hijri calendar details", "The app uses Android’s Islamic Umm al-Qura calendar data offline.")
        detailsCard.addView(statLine("Hijri year", "$todayYear AH"))
        detailsCard.addView(statLine("Current month", monthNames[todayMonth]))
        detailsCard.addView(statLine("Current day", todayDay.toString()))
        detailsCard.addView(statLine("Days in current month", today.getActualMaximum(IslamicCalendar.DATE).toString()))
        detailsCard.addView(statLine("Weekday", java.text.SimpleDateFormat("EEEE", Locale.US).format(today.time)))
        detailsCard.addView(statLine("Gregorian date", DateFormat.getDateFormat(this).format(today.time)))
        detailsCard.addView(fieldLabel("All twelve Hijri months"))
        monthNames.forEachIndexed { index, name -> detailsCard.addView(caption("${index + 1}. $name")) }

        val events = listOf(
            Triple(0, 1, "1 Muharram · Islamic new year"),
            Triple(2, 12, "12 Rabi al-Awwal · observed by some communities"),
            Triple(8, 1, "1 Ramadan · Ramadan begins"),
            Triple(9, 1, "1 Shawwal · Eid al-Fitr"),
            Triple(11, 10, "10 Dhu al-Hijjah · Eid al-Adha")
        )
        val upcoming = mutableListOf<Pair<Date, String>>()
        val scan = (android.icu.util.Calendar.getInstance(ULocale("en@calendar=islamic-umalqura")) as IslamicCalendar).apply { time = Date() }
        val seen = mutableSetOf<String>()
        repeat(380) {
            val m = scan.get(IslamicCalendar.MONTH)
            val d = scan.get(IslamicCalendar.DATE)
            events.filter { it.first == m && it.second == d }.forEach { event ->
                if (seen.add(event.third)) upcoming.add(scan.time to event.third)
            }
            scan.add(IslamicCalendar.DATE, 1)
        }
        val eventCard = addCard(page, "Upcoming observances", "Estimates; local moon-sighting decisions may differ.", showSubtitleInline = true)
        if (upcoming.isEmpty()) eventCard.addView(caption("No upcoming event dates found in this calendar range."))
        else upcoming.take(8).forEach { (date, title) -> eventCard.addView(caption("$title\n${DateFormat.getDateFormat(this).format(date)}")) }
        eventCard.addView(caption("Observances and their significance vary by community. This list is informational, not a religious ruling."))
        page.addView(textButton("Prayer times and locations") { showTab(TAB_PRAYER_HUB) }, fullWidthParams())
    }

    private fun renderHijriMonth(
        monthOffset: Int,
        title: TextView,
        grid: LinearLayout,
        monthNames: List<String>,
        todayYear: Int,
        todayMonth: Int,
        todayDay: Int
    ) {
        val month = (android.icu.util.Calendar.getInstance(ULocale("en@calendar=islamic-umalqura")) as IslamicCalendar).apply { time = Date() }
        month.set(IslamicCalendar.DATE, 1)
        month.add(IslamicCalendar.MONTH, monthOffset)
        val year = month.get(IslamicCalendar.YEAR)
        val monthNumber = month.get(IslamicCalendar.MONTH)
        val monthLength = month.getActualMaximum(IslamicCalendar.DATE)
        title.text = "${monthNames[monthNumber]} $year AH · $monthLength days"
        grid.removeAllViews()
        val weekdays = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        weekdays.forEach { dayName ->
            header.addView(TextView(this@MainActivity).apply {
                text = dayName
                textSize = 11f
                gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(COLOR_SECONDARY)
            }, LinearLayout.LayoutParams(0, dp(32), 1f))
        }
        grid.addView(header)
        val firstWeekday = month.get(IslamicCalendar.DAY_OF_WEEK) - 1
        for (week in 0 until 6) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (column in 0 until 7) {
                val day = week * 7 + column - firstWeekday + 1
                val valid = day in 1..monthLength
                val dayCalendar = if (valid) month.clone() as IslamicCalendar else null
                if (dayCalendar != null) dayCalendar.set(IslamicCalendar.DATE, day)
                val isToday = valid && year == todayYear && monthNumber == todayMonth && day == todayDay
                val cell = TextView(this).apply {
                    text = if (valid) "$day\n${DateFormat.getDateFormat(this@MainActivity).format(dayCalendar!!.time)}" else "$day\n—"
                    textSize = 11f
                    gravity = Gravity.CENTER
                    setTextColor(if (isToday) Color.WHITE else if (valid) COLOR_TEXT else COLOR_BORDER)
                    background = rounded(if (isToday) COLOR_GREEN else if (valid) COLOR_SURFACE_ALT else COLOR_BACKGROUND, 0, if (isToday) COLOR_GREEN else COLOR_BORDER)
                    contentDescription = if (valid) "$day ${monthNames[monthNumber]} $year AH, Gregorian ${DateFormat.getDateFormat(this@MainActivity).format(dayCalendar!!.time)}${if (isToday) ", today" else ""}" else "$day is outside this Hijri month"
                    setPadding(dp(2), dp(4), dp(2), dp(4))
                }
                row.addView(cell, LinearLayout.LayoutParams(0, dp(64), 1f).apply { leftMargin = dp(2); rightMargin = dp(2); topMargin = dp(2); bottomMargin = dp(2) })
            }
            grid.addView(row)
        }
    }

    private fun coordinateInput(hintText: String, value: String): EditText = EditText(this).apply {
        hint = hintText
        setText(value)
        textSize = 15f
        inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
        setSingleLine(true)
        setTextColor(COLOR_TEXT)
        setHintTextColor(COLOR_SECONDARY)
        setPadding(dp(14), dp(10), dp(14), dp(10))
        background = rounded(Color.WHITE, 0, COLOR_BORDER)
    }

    private fun prayerCoordinates(): Pair<Double, Double>? {
        val latitude = preferences.getString(KEY_PRAYER_LATITUDE, null)?.toDoubleOrNull() ?: return null
        val longitude = preferences.getString(KEY_PRAYER_LONGITUDE, null)?.toDoubleOrNull() ?: return null
        return if (latitude in -90.0..90.0 && longitude in -180.0..180.0) latitude to longitude else null
    }

    private fun currentLocationDescription(): String {
        val coordinates = prayerCoordinates() ?: return "No location saved yet. You can enter coordinates without granting location permission."
        val source = preferences.getString(KEY_PRAYER_LOCATION_SOURCE, "saved location") ?: "saved location"
        val coordinateDetail = String.format(Locale.US, "%.4f, %.4f · %s", coordinates.first, coordinates.second, source)
        val profileName = PrayerLocationProfiles.activeName(this)?.takeIf { it.isNotBlank() }
        return if (profileName == null) coordinateDetail else "$profileName · $coordinateDetail"
    }

    private fun requestCurrentLocation() {
        val fineGranted = checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fineGranted && !coarseGranted) {
            requestPermissions(
                arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION),
                REQUEST_LOCATION
            )
            return
        }
        fetchCurrentLocation()
    }

    private fun fetchCurrentLocation() {
        val locationManager = getSystemService(LOCATION_SERVICE) as LocationManager
        val fineGranted = checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val providers = buildList {
            if (fineGranted && locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) add(LocationManager.GPS_PROVIDER)
            if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) add(LocationManager.NETWORK_PROVIDER)
        }
        val recentLocation = providers.mapNotNull { provider ->
            runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }
        if (recentLocation != null && System.currentTimeMillis() - recentLocation.time <= 30 * 60 * 1000L) {
            savePrayerLocation(recentLocation.latitude, recentLocation.longitude, "device location")
            return
        }
        if (providers.isEmpty()) {
            Toast.makeText(this, "Turn on device location, or enter coordinates manually.", Toast.LENGTH_LONG).show()
            return
        }
        stopLocationUpdates()
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                stopLocationUpdates()
                savePrayerLocation(location.latitude, location.longitude, "device location")
            }
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
            @Deprecated("Deprecated in Android")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        }
        pendingLocationListener = listener
        try {
            providers.forEach { provider -> locationManager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper()) }
            locationTimeout = Runnable {
                stopLocationUpdates()
                Toast.makeText(this, "Could not get a location. Try again or enter coordinates manually.", Toast.LENGTH_LONG).show()
            }
            locationHandler.postDelayed(locationTimeout!!, 20_000L)
            Toast.makeText(this, "Getting your current location…", Toast.LENGTH_SHORT).show()
        } catch (_: SecurityException) {
            stopLocationUpdates()
            Toast.makeText(this, "Location permission is unavailable. Enter coordinates manually instead.", Toast.LENGTH_LONG).show()
        }
    }

    private fun stopLocationUpdates() {
        val listener = pendingLocationListener ?: return
        val locationManager = getSystemService(LOCATION_SERVICE) as LocationManager
        runCatching { locationManager.removeUpdates(listener) }
        pendingLocationListener = null
        locationTimeout?.let(locationHandler::removeCallbacks)
        locationTimeout = null
    }

    private fun savePrayerLocation(latitude: Double, longitude: Double, source: String) {
        val editor = preferences.edit()
            .putString(KEY_PRAYER_LATITUDE, latitude.toString())
            .putString(KEY_PRAYER_LONGITUDE, longitude.toString())
            .putString(KEY_PRAYER_LOCATION_SOURCE, source)
        if (source != "saved profile") editor.remove("prayer_active_location_profile")
        editor.apply()
        showTab(TAB_PRAYER)
        Toast.makeText(this, "Prayer-time location saved on this device.", Toast.LENGTH_SHORT).show()
    }

    private fun prayerGlyph(name: String): String = when (name.lowercase(Locale.ROOT).replace("’", "'")) {
        "fajr" -> "☾"
        "sunrise" -> "↗"
        "dhuhr" -> "☀"
        "asr" -> "◷"
        "maghrib" -> "↘"
        "isha" -> "★"
        "jummah", "jumu'ah" -> "▣"
        else -> "○"
    }

    private fun prayerCountdown(target: Date): String {
        val minutes = ((target.time - System.currentTimeMillis()).coerceAtLeast(0L) + 59_999L) / 60_000L
        return if (minutes < 60) "About $minutes min" else "About ${minutes / 60}h ${minutes % 60}m"
    }

    private fun addPrayerTimeRow(parent: LinearLayout, name: String, formattedTime: String, offsetMinutes: Int = 0, isNext: Boolean = false, isCurrent: Boolean = false) {
        parent.addView(View(this).apply { setBackgroundColor(COLOR_BORDER) },
            LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(2) })
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(52)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = rounded(if (isCurrent) COLOR_GREEN else COLOR_SURFACE, 0, if (isNext) COLOR_GREEN else null)
            contentDescription = when {
                isCurrent -> "$name prayer, current, at $formattedTime"
                isNext -> "$name prayer, next, at $formattedTime"
                else -> "$name prayer at $formattedTime"
            }
        }
        row.addView(TextView(this).apply {
            text = "${prayerGlyph(name)}  " + if (offsetMinutes == 0 || name == "Sunrise") name else "$name (${if (offsetMinutes > 0) "+" else ""}${offsetMinutes}m)"
            textSize = 16f
            setTextColor(if (isCurrent) Color.WHITE else COLOR_TEXT)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(TextView(this).apply {
            text = formattedTime
            textSize = 16f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(if (isCurrent) Color.WHITE else COLOR_GREEN)
            gravity = Gravity.END
        })
        parent.addView(row, LinearLayout.LayoutParams(-1, -2))
    }

    private fun buildQuranPage(page: LinearLayout) {
        addPageTitle(page, "The Qur’an", "Read all 114 Surahs offline.")
        val searchCard = addCard(page, "Search and browse", "Search by reference, Surah, Arabic, transliteration, or translation.")
        val queryInput = EditText(this).apply {
            hint = "Search ayahs · e.g. 2:255 or patience"
            textSize = 15f
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setTextColor(COLOR_TEXT)
            setHintTextColor(COLOR_SECONDARY)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = rounded(Color.WHITE, 0, COLOR_BORDER)
            contentDescription = "Search Quran references, Arabic, transliteration, English, and Malayalam"
            setText("")
        }
        searchCard.addView(queryInput, fullWidthParams())

        val unitOptions = listOf(
            "all" to "All ayahs", "surah" to "Surah", "page" to "Mushaf page",
            "juz" to "Juz", "hizb" to "Hizb", "ruku" to "Ruku"
        )
        var selectedUnitType = "all"
        var selectedUnitNumber: Int? = null
        var selectedTopic = preferences.getString("reader_topic", "all") ?: "all"
        var visibleLimit = 20
        var showSurahDirectory: (() -> Unit)? = null
        val unitTypeSpinner = spinner(unitOptions.map { it.second }, 0)
        val unitNumberSpinner = spinner(listOf("All"), 0)
        val topicOptions = listOf("all" to "All topics") + VerseTopicFilters.categories.map { it.id to it.label }
        val topicSpinner = spinner(topicOptions.map { it.second }, topicOptions.indexOfFirst { it.first == selectedTopic }.coerceAtLeast(0))
        searchCard.addView(fieldLabel("Browse by"))
        searchCard.addView(unitTypeSpinner)
        searchCard.addView(fieldLabel("Choose a Surah or division"))
        searchCard.addView(unitNumberSpinner)
        searchCard.addView(fieldLabel("Topic"))
        searchCard.addView(topicSpinner)
        searchCard.addView(fieldLabel("Translation"))

        val matchesCard = addCard(page, "Surahs", "Choose a Surah to open its ayahs; the full reader stays on demand.")
        val resultPanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        matchesCard.addView(resultPanel)

        fun availableUnitValues(type: String): List<Int> = when (type) {
            "surah" -> catalog.map { it.chapterNumber }.distinct().sorted()
            "page" -> catalog.map { it.page }.distinct().sorted()
            "juz" -> catalog.map { it.juz }.distinct().sorted()
            "hizb" -> catalog.map { it.hizb }.distinct().sorted()
            "ruku" -> catalog.map { it.ruku }.distinct().sorted()
            else -> emptyList()
        }
        fun unitLabel(type: String, number: Int): String = when (type) {
            "surah" -> catalog.firstOrNull { it.chapterNumber == number }?.let { "$number. ${it.surahName}" } ?: "Surah $number"
            "page" -> "Page $number"
            "juz" -> "Juz $number"
            "hizb" -> "Hizb $number"
            "ruku" -> "Ruku $number"
            else -> "All"
        }
        fun updateUnitChoices() {
            val values = listOf<Int?>(null) + availableUnitValues(selectedUnitType).map { it as Int? }
            val labels = listOf(if (selectedUnitType == "all") "All ayahs" else "All ${unitOptions.first { it.first == selectedUnitType }.second}") +
                values.drop(1).map { unitLabel(selectedUnitType, it!!) }
            unitNumberSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, labels).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            unitNumberSpinner.setSelection(0)
            selectedUnitNumber = null
        }
        fun matchesUnit(verse: CatalogAyah): Boolean = when (selectedUnitType) {
            "surah" -> selectedUnitNumber == null || verse.chapterNumber == selectedUnitNumber
            "page" -> selectedUnitNumber == null || verse.page == selectedUnitNumber
            "juz" -> selectedUnitNumber == null || verse.juz == selectedUnitNumber
            "hizb" -> selectedUnitNumber == null || verse.hizb == selectedUnitNumber
            "ruku" -> selectedUnitNumber == null || verse.ruku == selectedUnitNumber
            else -> true
        }
        fun renderResults(resetLimit: Boolean = true) {
            if (resetLimit) visibleLimit = 20
            val rawQuery = queryInput.text.toString().trim()
            val normalizedQuery = normalizeReaderSearch(rawQuery)
            val exactReference = if (rawQuery.isBlank()) null else VerseCatalog.parseReference(rawQuery, catalog)
            preferences.edit().putString("reader_query", rawQuery).putString("reader_topic", selectedTopic).apply()
            val matching = catalog.filter { verse ->
                matchesUnit(verse) && VerseTopicFilters.matches(selectedTopic, verse.topics) &&
                    if (exactReference != null) verse.key == exactReference.key
                    else if (normalizedQuery.isBlank()) true
                    else {
                        val themes = VerseTopicFilters.categories.filter { category -> verse.topics.any { it in category.tags } }
                            .joinToString(" ") { it.label }
                        val searchable = normalizeReaderSearch(listOf(
                            verse.key, verse.reference, verse.surahName, verse.arabic,
                            verse.transliteration, verse.english,
                            malayalamTranslations[verse.key].orEmpty(), themes
                        ).joinToString(" "))
                        searchable.contains(normalizedQuery)
                    }
            }
            resultPanel.removeAllViews()
            if (selectedUnitType == "surah" && selectedUnitNumber != null) {
                resultPanel.addView(textButton("‹ All Surahs") { showSurahDirectory?.invoke() }, fullWidthParams())
            }
            if (matching.isEmpty()) {
                resultPanel.addView(caption("No ayahs match. Try another search or division."))
                return
            }
            val shown = matching.take(visibleLimit)
            resultPanel.addView(caption("Showing ${shown.size} of ${matching.size} ayahs."))
            shown.forEach { verse -> addQuranAyahCard(resultPanel, verse, selectedTopic) }
            if (matching.size > visibleLimit) resultPanel.addView(textButton("Load the next 20 ayahs") {
                visibleLimit += 20
                renderResults(resetLimit = false)
            }, fullWidthParams())
        }
        fun renderSurahDirectory() {
            resultPanel.removeAllViews()
            val surahs = catalog.groupBy { it.chapterNumber }.toSortedMap().values.map { verses -> verses.first() }
            resultPanel.addView(caption("${surahs.size} Surahs · choose a name to open its ayahs."))
            surahs.forEach { surah ->
                resultPanel.addView(secondaryButton("${surah.chapterNumber}. ${surah.surahName}") {
                    selectedUnitType = "surah"
                    selectedUnitNumber = surah.chapterNumber
                    selectedTopic = "all"
                    topicSpinner.setSelection(0)
                    queryInput.text.clear()
                    preferences.edit().putString("reader_query", "").putString("reader_topic", "all").apply()
                    unitTypeSpinner.setSelection(unitOptions.indexOfFirst { it.first == "surah" })
                    updateUnitChoices()
                    unitNumberSpinner.setSelection(availableUnitValues("surah").indexOf(surah.chapterNumber) + 1)
                    selectedUnitNumber = surah.chapterNumber
                    renderResults()
                }, fullWidthParams())
            }
        }
        showSurahDirectory = { renderSurahDirectory() }
        updateUnitChoices()
        unitTypeSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            private var first = true
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (first) { first = false; return }
                selectedUnitType = unitOptions[position].first
                updateUnitChoices()
                renderResults()
            }
        }
        unitNumberSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val nextNumber = availableUnitValues(selectedUnitType).getOrNull(position - 1)
                if (selectedUnitNumber != nextNumber) {
                    selectedUnitNumber = nextNumber
                    renderResults()
                }
            }
        }
        topicSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            private var first = true
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (first) { first = false; return }
                selectedTopic = topicOptions[position].first
                renderResults()
            }
        }
        searchCard.addView(translationLanguageSpinner { renderResults(resetLimit = false) })
        searchCard.addView(primaryButton("Search ayahs") { renderResults() }, fullWidthParams())
        queryInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) { renderResults(); true } else false
        }

        val quickCard = addCard(page, "Quick links", "Open a passage in the reader.")
        val quickScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val quickRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(
            Triple("Al-Fatiha", "surah", 1), Triple("Ayat al-Kursi", "ayah", 255),
            Triple("Al-Kahf", "surah", 18), Triple("Ya-Sin", "surah", 36),
            Triple("Ar-Rahman", "surah", 55), Triple("Al-Mulk", "surah", 67)
        ).forEach { (label, kind, number) ->
            quickRow.addView(secondaryButton(label) {
                selectedTopic = "all"
                topicSpinner.setSelection(0)
                if (kind == "surah") {
                    selectedUnitType = "surah"
                    unitTypeSpinner.setSelection(unitOptions.indexOfFirst { it.first == "surah" })
                    updateUnitChoices()
                    selectedUnitNumber = number
                    unitNumberSpinner.setSelection(availableUnitValues("surah").indexOf(number) + 1)
                    queryInput.text.clear()
                } else {
                    selectedUnitType = "all"
                    selectedUnitNumber = null
                    unitTypeSpinner.setSelection(0)
                    updateUnitChoices()
                    queryInput.setText("2:$number")
                }
                renderResults()
            }, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(6) })
        }
        quickScroll.addView(quickRow)
        quickCard.addView(quickScroll)
        quickCard.addView(caption("Page, juz, hizb, and ruku follow the bundled Hafs structure index."))
        searchCard.addView(caption("Word transliteration is assembled from the bundled word-level source."))

        val reports = reportEntries()
        if (reports.isNotEmpty()) {
            val reportCard = addCard(page, "Topic-tag feedback", "Saved locally; shared only if you choose.", showSubtitleInline = true)
            reportCard.addView(caption("${reports.size} reports saved"))
            reportCard.addView(textButton("Share feedback") { shareTopicReports() }, fullWidthParams())
        }
        renderSurahDirectory()
    }

    private fun addQuranAyahCard(parent: LinearLayout, verse: CatalogAyah, selectedTopic: String) {
        val matchedThemes = VerseTopicFilters.categories
            .filter { category -> verse.topics.any { it in category.tags } }
            .joinToString(" · ") { it.label }
        val card = addCard(parent, verse.reference, if (matchedThemes.isBlank()) "Quranic ayah" else "Suggested topics: $matchedThemes")
        card.addView(TextView(this).apply {
            text = verse.arabic
            textSize = 24f
            gravity = Gravity.CENTER
            textDirection = View.TEXT_DIRECTION_RTL
            setTextColor(COLOR_TEXT)
            setLineSpacing(0f, 1.2f)
            setPadding(0, dp(8), 0, dp(10))
        })
        if (verse.transliteration.isNotBlank()) {
            card.addView(fieldLabel("Word transliteration"))
            card.addView(TextView(this).apply {
                text = verse.transliteration
                textSize = 14f
                textDirection = View.TEXT_DIRECTION_LTR
                setTextColor(COLOR_SECONDARY)
                setLineSpacing(0f, 1.15f)
                setPadding(0, 0, 0, dp(8))
            })
        }
        card.addView(TextView(this).apply {
            text = displayTranslation(verse)
            textSize = 15f
            textDirection = View.TEXT_DIRECTION_LTR
            setTextColor(COLOR_TEXT)
            setLineSpacing(0f, 1.15f)
            setPadding(0, 0, 0, dp(8))
        })
        card.addView(caption(translationDisplayLabel()))
        val readButton = secondaryButton(if (verse.key in dailyReadKeys()) "Read today ✓" else "Mark as read") { }
        readButton.setOnClickListener {
            markAyahRead(verse)
            readButton.text = "Read today ✓"
            animateToggleFeedback(readButton)
        }
        card.addView(readButton, fullWidthParams())
        val bookmark = secondaryButton(
            if (verse.key in favoriteKeys()) "Saved · show on wallpaper" else "Bookmark & show on wallpaper"
        ) { }
        bookmark.setOnClickListener {
            if (verse.key !in favoriteKeys()) setFavorite(verse, true)
            queueVerse(verse)
            bookmark.text = "Bookmarked · queued"
            animateToggleFeedback(bookmark)
        }
        card.addView(bookmark, fullWidthParams())
        val pinButton = secondaryButton(if (verse.key in pinnedKeys()) "Pinned in Library" else "Pin to Library") { }
        pinButton.setOnClickListener {
            togglePin(verse)
            pinButton.text = if (verse.key in pinnedKeys()) "Pinned in Library" else "Pin to Library"
            animateToggleFeedback(pinButton)
        }
        card.addView(pinButton, fullWidthParams())
        card.addView(textButton("Add to collection") { showCollectionPicker(verse) }, fullWidthParams())
        card.addView(textButton("Report a possible text or source issue") { reportTextIssue(verse) }, fullWidthParams())
        VerseTopicFilters.category(selectedTopic)?.let { category ->
            card.addView(textButton("Flag this topic label") { recordTopicReport(verse, category.id) }, fullWidthParams())
        }
    }

    private fun normalizeReaderSearch(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFD)
        .lowercase(Locale.ROOT)
        .replace(Regex("\\p{M}+"), "")
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim()

    private fun buildTopicsPage(page: LinearLayout) {
        addPageTitle(page, "Topics", "Explore ayahs through suggested themes.")
        val card = addCard(page, "Explore a topic", "Topic tags are suggestions, not tafsir or authoritative classifications.")
        val search = EditText(this).apply {
            hint = "Search topics, tags, or ayah text"
            setSingleLine(true)
            textSize = 15f
            setTextColor(COLOR_TEXT)
            setHintTextColor(COLOR_SECONDARY)
            inputType = InputType.TYPE_CLASS_TEXT
        }
        card.addView(search, fullWidthParams())
        val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        card.addView(results)
        fun render(queryText: String = "") {
            val query = normalizeReaderSearch(queryText)
            results.removeAllViews()
            VerseTopicFilters.categories.forEach { category ->
                val tagged = VerseCatalog.filter(catalog, category.id, null)
                val queryMatches = if (query.isBlank()) tagged else tagged.filter { verse ->
                    normalizeReaderSearch(listOf(verse.reference, verse.surahName, verse.arabic,
                        verse.transliteration, verse.english, malayalamTranslations[verse.key].orEmpty(),
                        category.label, category.tags.joinToString(" ")).joinToString(" ")).contains(query)
                }
                val categoryMatches = query.isBlank() || normalizeReaderSearch("${category.label} ${category.tags.joinToString(" ")}").contains(query) || queryMatches.isNotEmpty()
                if (!categoryMatches) return@forEach
                val topicCard = addCard(results, category.label, "${tagged.size} ayahs")
                topicCard.addView(caption("Tags: ${category.tags.joinToString(" · ")}"))
                queryMatches.take(3).forEach { verse ->
                    topicCard.addView(caption("${verse.key} · ${displayTranslation(verse).take(130)}"))
                }
                topicCard.addView(primaryButton("Explore in Qur’an") {
                    preferences.edit().putString("reader_topic", category.id).putString("reader_query", "").apply()
                    showTab(TAB_BROWSE)
                }, fullWidthParams())
            }
            if (results.childCount == 0) results.addView(caption("No topics match that search."))
        }
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = render(s?.toString().orEmpty())
            override fun afterTextChanged(s: Editable?) = Unit
        })
        render()
    }

    private fun buildDictionaryPage(page: LinearLayout) {
        addPageTitle(page, "Dictionary", "Search word transliterations and English glosses.")
        val searchCard = addCard(page, "Word dictionary", "Entries link back to the ayah they come from.")
        val input = EditText(this).apply {
            hint = "Arabic, transliteration, or English gloss"
            setSingleLine(true)
            textSize = 15f
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setTextColor(COLOR_TEXT)
            setHintTextColor(COLOR_SECONDARY)
        }
        searchCard.addView(input, fullWidthParams())
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        searchCard.addView(panel)
        val loadButton = primaryButton("Search dictionary") { }
        searchCard.addView(loadButton, fullWidthParams())
        val entries = catalog.flatMap { verse -> verse.words.map { word -> verse to word } }
        var visibleLimit = 40
        fun render(resetLimit: Boolean = true) {
            if (resetLimit) visibleLimit = 40
            val query = normalizeReaderSearch(input.text.toString())
            panel.removeAllViews()
            if (query.isBlank()) {
                panel.addView(caption("Enter a word, transliteration, or English gloss to search."))
                return
            }
            val matches = entries.filter { (verse, word) ->
                normalizeReaderSearch("${word.arabic} ${word.transliteration} ${word.gloss} ${verse.reference}").contains(query)
            }
            if (matches.isEmpty()) {
                panel.addView(caption("No matching word entries. Try a shorter search."))
                return
            }
            val shown = matches.take(visibleLimit)
            panel.addView(caption("Showing ${shown.size} of ${matches.size} matches."))
            shown.forEach { (verse, word) ->
                val entry = addCard(panel, word.gloss.ifBlank { "Word" }, verse.reference)
                entry.addView(TextView(this).apply {
                    text = word.arabic
                    textSize = 25f
                    textDirection = View.TEXT_DIRECTION_RTL
                    gravity = Gravity.CENTER
                    setTextColor(COLOR_TEXT)
                    setPadding(0, dp(4), 0, dp(4))
                })
                if (word.transliteration.isNotBlank()) entry.addView(caption(word.transliteration))
                entry.addView(textButton("Read ${verse.key}") { openReaderAt(verse) }, fullWidthParams())
            }
            if (matches.size > visibleLimit) panel.addView(textButton("Load the next 40 words") {
                visibleLimit += 40
                render(resetLimit = false)
            }, fullWidthParams())
        }
        loadButton.setOnClickListener { render() }
        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) { render(); true } else false
        }
        searchCard.addView(caption("Word transliteration and gloss data are credited in the source notes."))
    }

    private fun buildStatsPage(page: LinearLayout) {
        addPageTitle(page, "Stats", "Private reading activity stored on this phone.")
        val today = todayKey()
        val dailyCount = dailyReadKeys().size
        val overallCount = preferences.getStringSet("read_ayah_keys", emptySet())?.size ?: 0
        val activeSeconds = preferences.getLong("reading_seconds_total", 0L) +
            if (readingSessionStartedAt > 0L) ((System.currentTimeMillis() - readingSessionStartedAt).coerceAtLeast(0L) / 1000L) else 0L
        val (currentStreak, bestStreak) = readingStreaks()
        val card = addCard(page, "Reading", "Counts increase when you mark an ayah as read.")
        card.addView(statLine("Ayahs read today", dailyCount.toString()))
        card.addView(statLine("Distinct ayahs read", overallCount.toString()))
        card.addView(statLine("Reading time", formatReadingTime(activeSeconds)))
        card.addView(statLine("Current streak", "$currentStreak days"))
        card.addView(statLine("Best streak", "$bestStreak days"))
        card.addView(caption("A day counts when you mark at least one ayah as read. Reading time measures time spent on the Qur’an reader."))
        card.addView(textButton("Open the Qur’an") { showTab(TAB_BROWSE) }, fullWidthParams())

        val prayerCard = addCard(page, "Prayer check-in", "Optional self-reported checkmark; not a prayer-time tracker.")
        val prayed = CheckBox(this).apply {
            text = "I prayed today"
            textSize = 15f
            setTextColor(COLOR_TEXT)
            minHeight = dp(48)
            isChecked = preferences.getBoolean("prayed_today_$today", false)
        }
        prayed.setOnCheckedChangeListener { _, checked ->
            preferences.edit().putBoolean("prayed_today_$today", checked).apply()
        }
        prayerCard.addView(prayed)
        prayerCard.addView(caption("Your check-in is optional and stays on this device."))

        val privacy = addCard(page, "Manage stats", "Reading history is separate from ayah bookmarks.")
        privacy.addView(secondaryButton("Clear reading history") {
            AlertDialog.Builder(this).setTitle("Clear reading history?")
                .setMessage("This removes ayah-read dates and accumulated reader time. Bookmarks, notes, and prayer check-ins stay.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Clear") { _, _ -> clearReadingStats(); showTab(TAB_STATS) }.show()
        }, fullWidthParams())
    }

    private fun statLine(label: String, value: String): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(44)
        addView(TextView(this@MainActivity).apply { text = label; textSize = 14f; setTextColor(COLOR_TEXT) },
            LinearLayout.LayoutParams(0, -2, 1f))
        addView(TextView(this@MainActivity).apply {
            text = value
            textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(COLOR_GREEN)
        })
    }

    private fun buildDuasPage(page: LinearLayout) {
        addPageTitle(page, "Duas", "Choose an occasion to browse supplications.")
        val searchCard = addCard(page, "Find a dua", "Search by occasion, wording, or meaning.")
        val search = EditText(this).apply {
            hint = "Search occasions or words"
            setSingleLine(true)
            textSize = 15f
            inputType = InputType.TYPE_CLASS_TEXT
            setTextColor(COLOR_TEXT)
            setHintTextColor(COLOR_SECONDARY)
            contentDescription = "Search Dua occasions and wording"
        }
        searchCard.addView(search, fullWidthParams())
        val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        searchCard.addView(results)
        var selectedCategory: String? = null
        var expandedDuaId: String? = null

        fun render() {
            results.removeAllViews()
            val query = normalizeReaderSearch(search.text.toString())
            val matches = duas.filter { dua ->
                query.isBlank() || normalizeReaderSearch(listOf(
                    dua.category, dua.occasion, dua.arabic, dua.transliteration,
                    dua.meaning, dua.sourceReference, dua.notes
                ).joinToString(" ")).contains(query)
            }
            if (matches.isEmpty()) {
                selectedCategory = null
                expandedDuaId = null
                results.addView(caption("No duas match. Try another occasion or word."))
                return
            }

            val grouped = matches.groupBy { it.category }.toSortedMap()
            if (selectedCategory?.let { it !in grouped.keys } == true) {
                selectedCategory = null
                expandedDuaId = null
            }
            results.addView(caption("${matches.size} duas · ${grouped.size} occasions"))

            val screenWidthDp = (resources.displayMetrics.widthPixels / resources.displayMetrics.density).toInt()
            val columns = when {
                screenWidthDp >= 700 -> 4
                screenWidthDp >= 500 -> 3
                else -> 2
            }
            val gap = dp(6)
            val side = ((screenWidthDp - dp(32) - gap * (columns - 1)) / columns).coerceIn(dp(112), dp(176))
            val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val categories = grouped.entries.toList()
            categories.forEachIndexed { index, (category, categoryDuas) ->
                if (index % columns == 0) {
                    grid.addView(LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.START
                    }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(5) })
                }
                val row = grid.getChildAt(grid.childCount - 1) as LinearLayout
                val selected = category == selectedCategory
                val tile = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(8), dp(8), dp(8), dp(8))
                    background = rippleRounded(duaCategoryColor(category), 0, if (selected) Color.WHITE else null)
                    isClickable = true
                    isFocusable = true
                    isSelected = selected
                    contentDescription = "${if (selected) "Close" else "Open"} $category, ${categoryDuas.size} supplications"
                    setOnClickListener {
                        selectedCategory = if (selectedCategory == category) null else category
                        expandedDuaId = null
                        render()
                    }
                }
                tile.addView(TextView(this).apply {
                    text = duaCategoryIcon(category)
                    textSize = 26f
                    gravity = Gravity.CENTER
                    setTextColor(Color.WHITE)
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }, LinearLayout.LayoutParams(-1, dp(34)))
                tile.addView(TextView(this).apply {
                    text = category
                    textSize = 12f
                    gravity = Gravity.CENTER
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(Color.WHITE)
                    maxLines = 2
                    ellipsize = android.text.TextUtils.TruncateAt.END
                })
                tile.addView(TextView(this).apply {
                    text = if (selected) "SELECTED · ${categoryDuas.size}" else "${categoryDuas.size} duas"
                    textSize = 10f
                    gravity = Gravity.CENTER
                    setTextColor(0xFFE8F0EA.toInt())
                    setPadding(0, dp(2), 0, 0)
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                })
                row.addView(tile, LinearLayout.LayoutParams(side, side).apply {
                    if (index % columns != 0) leftMargin = gap
                })
            }
            val remainder = categories.size % columns
            if (remainder != 0) {
                val row = grid.getChildAt(grid.childCount - 1) as LinearLayout
                repeat(columns - remainder) { row.addView(Space(this), LinearLayout.LayoutParams(side, 1)) }
            }
            results.addView(grid)

            val activeCategory = selectedCategory
            if (activeCategory == null) {
                results.addView(caption("Tap a category square to open its list. Dua text stays hidden until you choose an entry."))
                return
            }

            val categoryDuas = grouped[activeCategory].orEmpty()
            val listHeader = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(4), 0, 0)
            }
            listHeader.addView(TextView(this).apply {
                text = "$activeCategory · ${categoryDuas.size}"
                textSize = 16f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(COLOR_TEXT)
            }, LinearLayout.LayoutParams(0, -2, 1f))
            listHeader.addView(textButton("All occasions") {
                selectedCategory = null
                expandedDuaId = null
                render()
            })
            results.addView(listHeader, fullWidthParams())

            categoryDuas.forEach { dua ->
                val expanded = expandedDuaId == dua.id
                val entry = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                val row = TextView(this).apply {
                    text = "${if (expanded) "▾" else "›"}  ${dua.occasion}"
                    textSize = 14f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(COLOR_TEXT)
                    gravity = Gravity.CENTER_VERTICAL
                    minHeight = dp(48)
                    setPadding(dp(4), dp(4), dp(4), dp(4))
                    isClickable = true
                    isFocusable = true
                    contentDescription = "${if (expanded) "Collapse" else "Expand"} ${dua.occasion}"
                    background = rippleRounded(Color.TRANSPARENT, 0, null)
                    setOnClickListener {
                        expandedDuaId = if (expandedDuaId == dua.id) null else dua.id
                        render()
                    }
                }
                entry.addView(row, fullWidthParams())
                if (expanded) {
                    val detail = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(10), dp(4), dp(10), dp(6))
                    }
                    detail.addView(TextView(this).apply {
                        text = dua.arabic
                        textSize = 23f
                        textDirection = View.TEXT_DIRECTION_RTL
                        gravity = Gravity.CENTER
                        setTextColor(COLOR_TEXT)
                        setLineSpacing(0f, 1.15f)
                        setPadding(0, dp(4), 0, dp(4))
                    })
                    if (dua.transliteration.isNotBlank()) detail.addView(caption(dua.transliteration))
                    detail.addView(TextView(this).apply {
                        text = dua.meaning
                        textSize = 14f
                        setTextColor(COLOR_TEXT)
                        setLineSpacing(0f, 1.1f)
                    })
                    detail.addView(caption("${dua.sourceReference} · ${dua.status}"))
                    if (dua.notes.isNotBlank()) detail.addView(textButton("Context note") {
                        AlertDialog.Builder(this@MainActivity).setTitle(dua.occasion)
                            .setMessage(dua.notes)
                            .setPositiveButton("Done", null)
                            .show()
                    }, fullWidthParams())
                    detail.addView(textButton("Open cited source") {
                        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(dua.sourceUrl))) }
                            .onFailure { Toast.makeText(this@MainActivity, "Unable to open the source link.", Toast.LENGTH_SHORT).show() }
                    }, fullWidthParams())
                    entry.addView(detail)
                }
                results.addView(entry, fullWidthParams())
                if (dua != categoryDuas.last()) {
                    results.addView(View(this).apply { setBackgroundColor(COLOR_BORDER) }, LinearLayout.LayoutParams(-1, dp(1)))
                }
            }
        }

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = render()
            override fun afterTextChanged(s: Editable?) = Unit
        })
        render()
    }

    private fun duaCategoryColor(category: String): Int = when (category.lowercase(Locale.ROOT)) {
        "daily routine" -> Color.rgb(47, 83, 71)
        "home" -> Color.rgb(55, 81, 110)
        "mosque" -> Color.rgb(90, 67, 112)
        "travel" -> Color.rgb(139, 83, 54)
        "wellbeing" -> Color.rgb(126, 67, 75)
        "everyday moments" -> Color.rgb(49, 91, 98)
        "fasting" -> Color.rgb(105, 84, 43)
        else -> Color.rgb(62, 79, 71)
    }

    private fun duaCategoryIcon(category: String): String = when (category.lowercase(Locale.ROOT)) {
        "daily routine" -> "◷"
        "home" -> "⌂"
        "mosque" -> "✦"
        "travel" -> "↗"
        "wellbeing" -> "+"
        "everyday moments" -> "☼"
        "fasting" -> "☾"
        else -> "•"
    }

    private fun buildAboutPage(page: LinearLayout) {
        addPageTitle(page, "About", "Ayah on Unlock")
        val about = addCard(page, "The app", "An offline Qur’an reader, live wallpaper, and prayer companion.")
        about.addView(caption("Qur’anic text, translations, word data, topic annotations, prayer calculations, and calendar features are credited in the source notes."))
        about.addView(caption("Translation sources: English — Saheeh International, distributed with the bundled quran-json data. Malayalam — QuranEnc, Abdul Hamid Haidar and Kunhi Muhammad, edition 1.0.3."))
        val version = runCatching {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0).versionName
        }.getOrNull() ?: "Unknown"
        about.addView(caption("Version $version"))
        val repository = "https://github.com/mohamedafnnan/ayah-on-unlock"
        val row = horizontalActions()
        val icon = android.widget.ImageButton(this).apply {
            setImageResource(R.drawable.ic_github)
            imageTintList = android.content.res.ColorStateList.valueOf(COLOR_GREEN)
            contentDescription = "Open the Ayah on Unlock GitHub repository"
            background = rippleRounded(Color.WHITE, 0, COLOR_BORDER)
            minimumWidth = dp(48)
            minimumHeight = dp(48)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            setOnClickListener {
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(repository))) }
                    .onFailure { Toast.makeText(this@MainActivity, "Unable to open GitHub.", Toast.LENGTH_SHORT).show() }
            }
        }
        row.addView(icon)
        row.addView(textButton("GitHub · mohamedafnnan/ayah-on-unlock") {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(repository))) }
                .onFailure { Toast.makeText(this, "Unable to open GitHub.", Toast.LENGTH_SHORT).show() }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        about.addView(row)
        about.addView(textButton("View Qur’an data sources and credits") {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/mohamedafnnan/ayah-on-unlock/blob/main/QURAN_DATA_SOURCES.md"))) }
        }, fullWidthParams())
        val creator = addCard(page, "Creator", "Built by Mohamed Afnnan.")
        creator.addView(caption("The app works offline for bundled reading content. External links open only when you choose them."))
    }

    private fun openReaderAt(verse: CatalogAyah) {
        preferences.edit().putString("reader_query", verse.key).putString("reader_topic", "all").apply()
        showTab(TAB_BROWSE)
    }

    private fun todayKey(): String = LocalDate.now().toString()

    private fun dailyReadKeys(): Set<String> = preferences.getStringSet("read_ayahs_${todayKey()}", emptySet())?.toSet() ?: emptySet()

    private fun markAyahRead(verse: CatalogAyah) {
        val today = todayKey()
        val daily = dailyReadKeys().toMutableSet().apply { add(verse.key) }
        val all = preferences.getStringSet("read_ayah_keys", emptySet())?.toMutableSet() ?: mutableSetOf()
        all.add(verse.key)
        val dates = preferences.getStringSet("reading_dates", emptySet())?.toMutableSet() ?: mutableSetOf()
        dates.add(today)
        preferences.edit().putStringSet("read_ayahs_$today", daily).putStringSet("read_ayah_keys", all)
            .putStringSet("reading_dates", dates).apply()
        Toast.makeText(this, "${verse.key} marked as read.", Toast.LENGTH_SHORT).show()
    }

    private fun startReadingSessionIfNeeded() {
        if (readingSessionStartedAt == 0L) readingSessionStartedAt = System.currentTimeMillis()
    }

    private fun recordReadingSession() {
        val started = readingSessionStartedAt
        if (started <= 0L) return
        val elapsed = ((System.currentTimeMillis() - started).coerceAtLeast(0L) / 1000L)
        if (elapsed > 0L) preferences.edit().putLong("reading_seconds_total", preferences.getLong("reading_seconds_total", 0L) + elapsed).apply()
        readingSessionStartedAt = 0L
    }

    private fun readingStreaks(): Pair<Int, Int> {
        val days = (preferences.getStringSet("reading_dates", emptySet())?.toSet() ?: emptySet())
            .mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.distinct().sorted()
        if (days.isEmpty()) return 0 to 0
        var best = 1
        var currentRun = 1
        for (index in 1 until days.size) {
            if (days[index - 1].plusDays(1) == days[index]) currentRun++ else currentRun = 1
            best = maxOf(best, currentRun)
        }
        val today = LocalDate.now()
        var current = 0
        if (days.last() == today || days.last() == today.minusDays(1)) {
            current = 1
            var cursor = days.lastIndex
            while (cursor > 0 && days[cursor - 1].plusDays(1) == days[cursor]) { current++; cursor-- }
        }
        return current to best
    }

    private fun formatReadingTime(seconds: Long): String {
        val hours = seconds / 3600
        val minutes = (seconds % 3600) / 60
        val remaining = seconds % 60
        return when {
            hours > 0 -> "${hours}h ${minutes}m"
            minutes > 0 -> "${minutes}m ${remaining}s"
            else -> "${remaining}s"
        }
    }

    private fun clearReadingStats() {
        val editor = preferences.edit().remove("read_ayah_keys").remove("reading_dates").remove("reading_seconds_total")
        preferences.all.keys.filter { it.startsWith("read_ayahs_") }.forEach { editor.remove(it) }
        editor.apply()
    }

    private fun pinnedKeys(): Set<String> = preferences.getStringSet("pinned_ayahs", emptySet())?.toSet() ?: emptySet()

    private fun togglePin(verse: CatalogAyah) {
        val pins = pinnedKeys().toMutableSet()
        if (!pins.add(verse.key)) pins.remove(verse.key)
        preferences.edit().putStringSet("pinned_ayahs", pins).apply()
    }

    private fun libraryCollections(): Map<String, Set<String>> = runCatching {
        val root = JSONObject(preferences.getString("library_collections", "{}") ?: "{}")
        buildMap {
            val keys = root.keys()
            while (keys.hasNext()) {
                val name = keys.next()
                val array = root.optJSONArray(name) ?: JSONArray()
                put(name, (0 until array.length()).map { array.optString(it) }.toSet())
            }
        }
    }.getOrDefault(emptyMap())

    private fun saveLibraryCollections(collections: Map<String, Set<String>>) {
        val root = JSONObject()
        collections.toSortedMap().forEach { (name, keys) -> root.put(name, JSONArray(keys.sorted())) }
        preferences.edit().putString("library_collections", root.toString()).apply()
    }

    private fun updateCollectionMembership(name: String, key: String, included: Boolean) {
        val updated = libraryCollections().toMutableMap()
        val keys = updated[name].orEmpty().toMutableSet()
        if (included) keys.add(key) else keys.remove(key)
        updated[name] = keys
        saveLibraryCollections(updated)
    }

    private fun showCreateCollectionDialog(verse: CatalogAyah? = null) {
        val input = EditText(this).apply { hint = "Collection name"; setSingleLine(true); setPadding(dp(16), dp(8), dp(16), dp(8)) }
        AlertDialog.Builder(this).setTitle("New collection").setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Create") { _, _ ->
                val name = input.text.toString().trim().take(40)
                if (name.isBlank()) Toast.makeText(this, "Enter a collection name.", Toast.LENGTH_SHORT).show()
                else if (libraryCollections().size >= 100) Toast.makeText(this, "Up to 100 collections are supported.", Toast.LENGTH_SHORT).show()
                else if (libraryCollections().keys.any { it.equals(name, ignoreCase = true) }) Toast.makeText(this, "That collection already exists.", Toast.LENGTH_SHORT).show()
                else {
                    saveLibraryCollections(libraryCollections() + (name to (verse?.let { setOf(it.key) } ?: emptySet())))
                    showTab(TAB_SAVED)
                }
            }.show()
    }

    private fun showCollectionPicker(verse: CatalogAyah) {
        val names = libraryCollections().keys.sorted()
        if (names.isEmpty()) {
            showCreateCollectionDialog(verse)
            return
        }
        val checked = BooleanArray(names.size) { index -> verse.key in libraryCollections()[names[index]].orEmpty() }
        AlertDialog.Builder(this).setTitle("Add ${verse.key} to collections")
            .setMultiChoiceItems(names.toTypedArray(), checked) { _, which, isChecked -> checked[which] = isChecked }
            .setNeutralButton("New collection") { _, _ -> showCreateCollectionDialog(verse) }
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                names.forEachIndexed { index, name -> updateCollectionMembership(name, verse.key, checked[index]) }
                showTab(TAB_SAVED)
            }.show()
    }

    private fun buildSavedPage(page: LinearLayout) {
        val saved = favoriteKeys()
        val pinned = pinnedKeys()
        val collections = libraryCollections()
        val openCollection = preferences.getString("library_open_collection", null)
        addPageTitle(page, "Library", "Bookmarks, pins, notes, and collections.")

        val overview = addCard(page, "Your ayahs", "Saved on this phone")
        overview.addView(caption("${saved.size} bookmarks · ${pinned.size} pins · ${collections.size} collections"))
        if (openCollection != null) overview.addView(textButton("All bookmarks and pins") {
            preferences.edit().remove("library_open_collection").apply()
            showTab(TAB_SAVED)
        }, fullWidthParams())
        addFavoritesOnlyControl(overview)

        val collectionCard = addCard(page, "Collections", "Group ayahs into personal folders.")
        collectionCard.addView(primaryButton("New collection") { showCreateCollectionDialog() }, fullWidthParams())
        if (collections.isEmpty()) collectionCard.addView(caption("Create a collection, then add ayahs from this library."))
        collections.keys.sorted().forEach { name ->
            val count = collections[name].orEmpty().size
            val row = horizontalActions()
            row.addView(textButton("$name · $count") {
                preferences.edit().putString("library_open_collection", name).apply()
                showTab(TAB_SAVED)
            }, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(textButton("Delete") {
                AlertDialog.Builder(this).setTitle("Delete $name?")
                    .setMessage("This removes the folder only. Bookmarks and pins stay in your library.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Delete") { _, _ ->
                        val updated = libraryCollections().toMutableMap().apply { remove(name) }
                        saveLibraryCollections(updated)
                        if (openCollection == name) preferences.edit().remove("library_open_collection").apply()
                        showTab(TAB_SAVED)
                    }.show()
            }, LinearLayout.LayoutParams(dp(80), -2))
            collectionCard.addView(row)
        }

        val backupCard = addCard(page, "Backup and portability", "Exports are not encrypted. Keep the file somewhere you trust.")
        backupCard.addView(caption("Includes bookmarks, pins, notes, tags, collections, and selected settings. Saved coordinates stay on this device."))
        backupCard.addView(secondaryButton("Export backup") { exportBackup() }, fullWidthParams())
        backupCard.addView(secondaryButton("Import backup") { importBackup() }, fullWidthParams())

        if (saved.isNotEmpty()) {
            overview.addView(secondaryButton("Remove all bookmarks") {
                AlertDialog.Builder(this)
                    .setTitle("Remove all bookmarks?")
                    .setMessage("This clears bookmarks, reflections, and tags on this phone. Pins remain.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Remove all") { _, _ ->
                        val editor = preferences.edit().putStringSet("favorite_ayahs", emptySet())
                            .putBoolean("favorites_only", false).putBoolean("force_refresh", true)
                        preferences.all.keys.filter { it.startsWith("favorite_note_") || it.startsWith("favorite_tags_") }.forEach { editor.remove(it) }
                        editor.apply()
                        showTab(TAB_SAVED)
                    }.show()
            }, fullWidthParams())
        }

        val allowedKeys = if (openCollection != null) collections[openCollection].orEmpty()
            else saved + pinned
        val verses = catalog.filter { it.key in allowedKeys }
        val listTitle = if (openCollection == null) "Bookmarks and pins" else openCollection
        val listCard = addCard(page, listTitle, "${verses.size} ayahs")
        if (verses.isEmpty()) {
            listCard.addView(caption(if (openCollection == null) "No bookmarks or pins yet. Save an ayah from the Qur’an reader." else "This collection is empty."))
            listCard.addView(textButton("Open the Qur’an") { showTab(TAB_BROWSE) }, fullWidthParams())
        } else {
            val search = EditText(this).apply {
                hint = "Search references, translations, notes, or tags"
                textSize = 15f
                setSingleLine(true)
                inputType = InputType.TYPE_CLASS_TEXT
                setTextColor(COLOR_TEXT)
                setHintTextColor(COLOR_SECONDARY)
            }
            listCard.addView(search, fullWidthParams())
            val searchableCards = mutableListOf<Pair<View, String>>()
            verses.forEach { verse ->
                val card = addCard(listCard, verse.reference, buildList {
                    if (verse.key in saved) add("Bookmark")
                    if (verse.key in pinned) add("Pinned")
                }.joinToString(" · ").ifBlank { "Ayah" })
                card.addView(TextView(this).apply {
                    text = verse.arabic
                    textSize = 22f
                    gravity = Gravity.CENTER
                    textDirection = View.TEXT_DIRECTION_RTL
                    setTextColor(COLOR_TEXT)
                    setPadding(0, dp(4), 0, dp(8))
                })
                card.addView(caption(displayTranslation(verse)))
                val note = preferences.getString(favoriteNoteKey(verse), null).orEmpty()
                val tags = favoriteTags(verse)
                if (note.isNotBlank()) card.addView(caption("Note: $note"))
                if (tags.isNotEmpty()) card.addView(caption("Tags: ${tags.joinToString(", ")}"))
                card.addView(secondaryButton(if (note.isBlank() && tags.isEmpty()) "Add note and tags" else "Edit note and tags") {
                    editFavoriteNote(verse)
                }, fullWidthParams())
                val actions = horizontalActions()
                actions.addView(textButton(if (verse.key in saved) "Remove bookmark" else "Bookmark") {
                    setFavorite(verse, verse.key !in favoriteKeys())
                    showTab(TAB_SAVED)
                }, LinearLayout.LayoutParams(0, -2, 1f))
                actions.addView(textButton(if (verse.key in pinned) "Unpin" else "Pin") {
                    togglePin(verse)
                    showTab(TAB_SAVED)
                }, LinearLayout.LayoutParams(0, -2, 1f))
                card.addView(actions)
                card.addView(textButton("Add to collection") { showCollectionPicker(verse) }, fullWidthParams())
                if (openCollection != null) card.addView(textButton("Remove from this collection") {
                    updateCollectionMembership(openCollection, verse.key, false)
                    showTab(TAB_SAVED)
                }, fullWidthParams())
                searchableCards.add(card to normalizeReaderSearch(listOf(
                    verse.reference, displayTranslation(verse), note, tags.joinToString(" ")
                ).joinToString(" ")))
            }
            search.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    val query = normalizeReaderSearch(s?.toString().orEmpty())
                    searchableCards.forEach { (card, text) -> card.visibility = if (query.isEmpty() || query in text) View.VISIBLE else View.GONE }
                }
                override fun afterTextChanged(s: Editable?) = Unit
            })
        }
        if (reportEntries().isNotEmpty()) {
            val feedback = addCard(page, "Topic-tag feedback", "Saved locally; shared only if you choose.", showSubtitleInline = true)
            feedback.addView(caption("${reportEntries().size} reports saved"))
            feedback.addView(textButton("Share feedback") { shareTopicReports() }, fullWidthParams())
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
        if (verse.transliteration.isNotBlank()) detail.addView(caption(verse.transliteration))
        detail.addView(caption(translationDisplayLabel()))
        detail.addView(secondaryButton("Report a possible text or source issue") { reportTextIssue(verse) }, fullWidthParams())
        val actions = horizontalActions()
        val favoriteButton = secondaryButton(if (verse.key in favoriteKeys()) "♥ Saved" else "♡ Save") { }
        favoriteButton.setOnClickListener {
            val save = verse.key !in favoriteKeys()
            setFavorite(verse, save)
            favoriteButton.text = if (save) "♥ Saved" else "♡ Save"
            animateToggleFeedback(favoriteButton)
        }
        actions.addView(favoriteButton, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(6) })
        actions.addView(primaryButton("Show next") { queueVerse(verse) }, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(6) })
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

    private fun prayerReminderControl(name: String): LinearLayout {
        val key = name.lowercase()
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(56)
            setPadding(0, dp(2), 0, dp(2))
        }
        val label = TextView(this).apply {
            text = "${prayerGlyph(name)}  $name"
            textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(COLOR_TEXT)
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(label, LinearLayout.LayoutParams(0, -1, 1f))
        val icon = android.widget.ImageButton(this).apply {
            setImageResource(R.drawable.ic_speaker_on)
            imageTintList = android.content.res.ColorStateList.valueOf(COLOR_GREEN)
            scaleType = android.widget.ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(12), dp(12), dp(12), dp(12))
            minimumWidth = dp(48)
            minimumHeight = dp(48)
            background = rippleRounded(COLOR_SURFACE_ALT, 0, COLOR_BORDER)
        }
        fun updateIcon() {
            val included = preferences.getBoolean("prayer_reminder_$key", true)
            icon.setImageResource(if (included) R.drawable.ic_speaker_on else R.drawable.ic_speaker_off)
            icon.imageTintList = android.content.res.ColorStateList.valueOf(if (included) COLOR_GREEN else COLOR_SECONDARY)
            icon.contentDescription = if (included) {
                "$name reminder on. Tap to skip this prayer. Hold for settings."
            } else {
                "$name reminder off. Tap to include this prayer. Hold for settings."
            }
        }
        icon.setOnClickListener {
            val included = preferences.getBoolean("prayer_reminder_$key", true)
            preferences.edit().putBoolean("prayer_reminder_$key", !included).apply()
            updateIcon()
            animateToggleFeedback(icon)
            PrayerReminderScheduler.schedule(this)
        }
        icon.setOnLongClickListener { showPrayerReminderAdvanced(name); true }
        updateIcon()
        row.addView(icon)
        return row
    }

    private fun showPrayerReminderAdvanced(name: String) {
        val key = name.lowercase()
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), 0, dp(22), 0)
        }
        val enabled = CheckBox(this).apply {
            text = "Include $name"
            textSize = 15f
            setTextColor(COLOR_TEXT)
            isChecked = preferences.getBoolean("prayer_reminder_$key", true)
        }
        body.addView(enabled)
        body.addView(fieldLabel("Lead time"))
        val leadChoices = listOf(0 to "At prayer time", 5 to "5 minutes before", 10 to "10 minutes before", 15 to "15 minutes before", 30 to "30 minutes before")
        val lead = spinner(leadChoices.map { it.second }, leadChoices.indexOfFirst { it.first == preferences.getInt(PrayerReminderScheduler.leadKey(name), 0) }.coerceAtLeast(0))
        body.addView(lead)
        body.addView(secondaryButton("Choose notification tone") { choosePrayerTone(name) }, fullWidthParams())
        AlertDialog.Builder(this)
            .setTitle("$name reminder")
            .setView(body)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Done") { _, _ ->
                preferences.edit()
                    .putBoolean("prayer_reminder_$key", enabled.isChecked)
                    .putInt(PrayerReminderScheduler.leadKey(name), leadChoices[lead.selectedItemPosition].first)
                    .apply()
                PrayerReminderScheduler.schedule(this)
            }
            .show()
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
        val editor = preferences.edit().putStringSet("favorite_ayahs", updated)
        if (!favorite) editor.remove(favoriteNoteKey(verse)).remove(favoriteTagsKey(verse))
        editor.apply()
        if (preferences.getBoolean("favorites_only", false)) {
            if (currentMatches().none { it.key in updated }) {
                preferences.edit().putBoolean("favorites_only", false).putBoolean("force_refresh", true).apply()
                Toast.makeText(this, "Favorites-only rotation turned off because none remain in the current filters.", Toast.LENGTH_LONG).show()
            } else if (!favorite) requestWallpaperRefresh()
        }
    }

    private fun favoriteNoteKey(verse: CatalogAyah) = "favorite_note_${verse.key}"
    private fun favoriteTagsKey(verse: CatalogAyah) = "favorite_tags_${verse.key}"
    private fun favoriteTags(verse: CatalogAyah): List<String> = preferences.getString(favoriteTagsKey(verse), "").orEmpty()
        .split(',').map { it.trim().take(32) }.filter { it.isNotBlank() }.distinct().take(12)

    private fun editFavoriteNote(verse: CatalogAyah) {
        if (verse.key !in favoriteKeys()) setFavorite(verse, true)
        val reflection = EditText(this).apply {
            setText(preferences.getString(favoriteNoteKey(verse), "").orEmpty())
            hint = "Why does this ayah matter to you? Add a personal reflection."
            minLines = 3; maxLines = 6
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }
        val tags = EditText(this).apply {
            setText(preferences.getString(favoriteTagsKey(verse), "").orEmpty())
            hint = "Tags separated by commas · e.g. hope, patience"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(4), dp(20), 0)
            addView(reflection, LinearLayout.LayoutParams(-1, -2)); addView(tags, LinearLayout.LayoutParams(-1, -2))
        }
        AlertDialog.Builder(this)
            .setTitle("Reflection and tags · ${verse.reference}")
            .setMessage("Stored only on this phone unless you choose to export or share them.")
            .setView(container)
            .setNegativeButton("Cancel", null)
            .setNeutralButton("Clear") { _, _ -> preferences.edit().remove(favoriteNoteKey(verse)).remove(favoriteTagsKey(verse)).apply(); showTab(TAB_SAVED) }
            .setPositiveButton("Save") { _, _ ->
                val note = reflection.text.toString().trim().take(1000)
                val tagText = tags.text.toString().split(',').map { it.trim().take(32) }.filter { it.isNotBlank() }.distinct().take(12).joinToString(", ")
                preferences.edit().putString(favoriteNoteKey(verse), note).putString(favoriteTagsKey(verse), tagText).apply()
                showTab(TAB_SAVED)
            }.show()
    }

    private val backupPreferenceKeys = setOf(
        "translation_language", "theme", AppearanceColors.PREFERENCE_KEY, "refresh_interval_minutes", "topic_filter", "selected_surahs", "favorites_only",
        "show_arabic", "show_translation", "show_words", "show_context", "show_reference", "minimal_layout", "ayah_carousel",
        "show_wallpaper_clock", "wallpaper_text_scale", "wallpaper_high_contrast", "wallpaper_reduced_motion", TimeNumerals.PREFERENCE_KEY,
        "prayer_calculation_method", "prayer_hanafi_asr", "prayer_high_latitude_rule", "prayer_reminders_enabled", "prayer_reminder_sound",
        "prayer_alarm_volume_override", "prayer_alarm_volume_percent", "prayer_widget_size", "prayer_widget_style", "prayer_widget_countdown"
    ) + listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha").flatMap { name ->
        listOf(PrayerSchedule.offsetKey(name), "prayer_reminder_${name.lowercase()}", PrayerReminderScheduler.leadKey(name), "prayer_tone_${name.lowercase()}")
    }

    private fun backupDefaultPreference(key: String): Any = when {
        key == "translation_language" -> "english"
        key == "theme" -> "black"
        key == AppearanceColors.PREFERENCE_KEY -> Color.BLACK
        key == "refresh_interval_minutes" -> 0
        key == "topic_filter" || key == "selected_surahs" -> "all"
        key == "wallpaper_text_scale" -> 1.0f
        key == TimeNumerals.PREFERENCE_KEY -> TimeNumerals.SYSTEM_DEFAULT
        key == "prayer_calculation_method" -> "MUSLIM_WORLD_LEAGUE"
        key == "prayer_high_latitude_rule" -> "MIDDLE_OF_THE_NIGHT"
        key.startsWith("prayer_tone_") -> "DEFAULT"
        key == "prayer_alarm_volume_percent" -> 50
        key == "prayer_widget_size" -> "compact"
        key == "prayer_widget_style" -> "dark"
        key.startsWith("prayer_offset_") || key.startsWith("prayer_reminder_lead_") -> 0
        key == "show_arabic" || key == "show_translation" || key == "show_words" || key == "show_context" || key == "show_reference" || key == "ayah_carousel" || key == "prayer_reminder_sound" || key == "prayer_widget_countdown" || key.startsWith("prayer_reminder_") -> true
        else -> false
    }

    private fun exportBackup() {
        val favorites = JSONArray()
        favoriteKeys().sorted().forEach { key ->
            val verse = catalog.firstOrNull { it.key == key } ?: return@forEach
            favorites.put(JSONObject().put("key", key)
                .put("note", preferences.getString(favoriteNoteKey(verse), "").orEmpty().take(1000))
                .put("tags", JSONArray(favoriteTags(verse))))
        }
        val collections = libraryCollections()
        val libraryKeys = favoriteKeys() + pinnedKeys() + collections.values.flatten()
        val libraryItems = JSONArray()
        libraryKeys.sorted().forEach { key ->
            val verse = catalog.firstOrNull { it.key == key } ?: return@forEach
            libraryItems.put(JSONObject().put("key", key)
                .put("note", preferences.getString(favoriteNoteKey(verse), "").orEmpty().take(1000))
                .put("tags", JSONArray(favoriteTags(verse))))
        }
        val collectionObject = JSONObject()
        collections.toSortedMap().forEach { (name, keys) -> collectionObject.put(name, JSONArray(keys.sorted())) }
        val settingObject = JSONObject()
        backupPreferenceKeys.forEach { key ->
            val value = preferences.all[key] ?: backupDefaultPreference(key)
            when (value) {
                is Boolean, is Int, is Float, is Long, is String -> settingObject.put(key, value)
                is Set<*> -> settingObject.put(key, JSONArray(value.mapNotNull { it as? String }))
            }
        }
        val json = JSONObject().put("app", "Ayah on Unlock").put("schema_version", 1)
            .put("favorites", favorites).put("pinned_ayahs", JSONArray(pinnedKeys().sorted()))
            .put("collections", collectionObject).put("library_items", libraryItems)
            .put("preferences", settingObject).toString(2)
        startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "application/json"; putExtra(Intent.EXTRA_TITLE, "ayah-on-unlock-backup.json")
        }, REQUEST_EXPORT_BACKUP)
        pendingBackupJson = json
    }

    private fun importBackup() {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "application/json"; addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }, REQUEST_IMPORT_BACKUP)
    }

    private var pendingBackupJson: String? = null

    @Deprecated("Deprecated in Android, retained for compatibility with the app's minSdk")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_PRAYER_TONE) {
            val prayer = pendingTonePrayer
            pendingTonePrayer = null
            if (resultCode == Activity.RESULT_OK && prayer != null && data != null) {
                @Suppress("DEPRECATION")
                val picked = data.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
                preferences.edit().putString("prayer_tone_${prayer.lowercase()}", picked?.toString() ?: "SILENT").apply()
                Toast.makeText(this, "$prayer notification tone saved.", Toast.LENGTH_SHORT).show()
            }
            return
        }
        if (resultCode != Activity.RESULT_OK || data?.data == null) { pendingBackupJson = null; return }
        val uri = data.data!!
        if (requestCode == REQUEST_EXPORT_BACKUP) {
            val json = pendingBackupJson ?: return
            pendingBackupJson = null
            runCatching { contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use { it.write(json) } ?: error("Unable to open the selected file") }
                .onSuccess { Toast.makeText(this, "Backup exported to the selected document.", Toast.LENGTH_LONG).show() }
                .onFailure { Toast.makeText(this, "Backup export failed: ${it.message}", Toast.LENGTH_LONG).show() }
        } else if (requestCode == REQUEST_IMPORT_BACKUP) {
            val raw = runCatching {
                contentResolver.openInputStream(uri)?.use { stream ->
                    val buffer = ByteArray(8192); val out = ByteArrayOutputStream(); var total = 0
                    while (true) { val read = stream.read(buffer); if (read < 0) break; total += read; require(total <= 2_000_000) { "Backup exceeds 2 MB" }; out.write(buffer, 0, read) }
                    out.toString(Charsets.UTF_8.name())
                } ?: error("Unable to open selected file")
            }.getOrElse { Toast.makeText(this, "Could not read backup: ${it.message}", Toast.LENGTH_LONG).show(); return }
            AlertDialog.Builder(this)
                .setTitle("Replace saved data from backup?")
                .setMessage("Import replaces the current bookmarks, pins, notes, tags, and collections, and applies settings in this file. Older schema-1 backups without pin or collection fields remain supported. Saved coordinates are not imported.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Import") { _, _ -> restoreBackup(raw) }
                .show()
        }
    }

    private fun restoreBackup(raw: String) {
        runCatching {
            val root = JSONObject(raw)
            require(root.optString("app") in setOf("Ayah on Unlock", "Verse on Unlock") && root.optInt("schema_version", -1) == 1) { "Unsupported backup format" }
            val records = root.getJSONArray("favorites")
            require(records.length() <= 6236) { "Too many saved ayahs" }
            val verseByKey = catalog.associateBy { it.key }
            val parsed = (0 until records.length()).map { index ->
                val record = records.getJSONObject(index); val key = record.getString("key")
                val verse = verseByKey[key] ?: error("Unknown ayah reference: $key")
                val note = record.optString("note", "").take(1000)
                val tagsJson = record.optJSONArray("tags") ?: JSONArray()
                val tags = (0 until tagsJson.length()).map { tagsJson.optString(it).trim().take(32) }.filter { it.isNotBlank() }.distinct().take(12)
                Triple(verse, note, tags)
            }
            val libraryRecords = root.optJSONArray("library_items") ?: records
            require(libraryRecords.length() <= 6236) { "Too many Library entries" }
            val parsedLibraryItems = (0 until libraryRecords.length()).map { index ->
                val record = libraryRecords.getJSONObject(index); val key = record.getString("key")
                val verse = verseByKey[key] ?: error("Unknown Library ayah reference: $key")
                val note = record.optString("note", "").take(1000)
                val tagsJson = record.optJSONArray("tags") ?: JSONArray()
                val tags = (0 until tagsJson.length()).map { tagsJson.optString(it).trim().take(32) }.filter { it.isNotBlank() }.distinct().take(12)
                Triple(verse, note, tags)
            }
            val pinArray = root.optJSONArray("pinned_ayahs") ?: JSONArray()
            require(pinArray.length() <= 6236) { "Too many pinned ayahs" }
            val parsedPins = (0 until pinArray.length()).map { index ->
                val key = pinArray.getString(index)
                require(verseByKey.containsKey(key)) { "Unknown pinned ayah reference: $key" }
                key
            }.toSet()
            val collectionObject = root.optJSONObject("collections") ?: JSONObject()
            require(collectionObject.length() <= 100) { "Too many collections" }
            val parsedCollections = buildMap<String, Set<String>> {
                val names = collectionObject.keys()
                while (names.hasNext()) {
                    val originalName = names.next()
                    val name = originalName.trim().take(40)
                    require(name.isNotBlank() && keys.none { it.equals(name, ignoreCase = true) }) { "Invalid or duplicate collection name" }
                    val members = collectionObject.getJSONArray(originalName)
                    require(members.length() <= 6236) { "Too many ayahs in collection $name" }
                    val keysInCollection = (0 until members.length()).map { index ->
                        val key = members.getString(index)
                        require(verseByKey.containsKey(key)) { "Unknown ayah in collection $name: $key" }
                        key
                    }.toSet()
                    put(name, keysInCollection)
                }
            }
            val settings = root.optJSONObject("preferences") ?: JSONObject()
            val editor = preferences.edit()
            preferences.all.keys.filter { it.startsWith("favorite_note_") || it.startsWith("favorite_tags_") }.forEach { editor.remove(it) }
            editor.remove("library_open_collection")
            editor.putStringSet("favorite_ayahs", parsed.map { it.first.key }.toSet())
            editor.putStringSet("pinned_ayahs", parsedPins)
            val restoredCollections = JSONObject()
            parsedCollections.toSortedMap().forEach { (name, keys) -> restoredCollections.put(name, JSONArray(keys.sorted())) }
            editor.putString("library_collections", restoredCollections.toString())
            parsedLibraryItems.forEach { (verse, note, tags) -> editor.putString(favoriteNoteKey(verse), note).putString(favoriteTagsKey(verse), tags.joinToString(", ")) }
            backupPreferenceKeys.forEach { key ->
                if (!settings.has(key) || settings.isNull(key)) return@forEach
                when {
                    key == "selected_surahs" -> {
                        val value = settings.getString(key)
                        if (value == "all" || value.isBlank()) editor.putString(key, "all") else {
                            val values = value.split(',').map { it.toIntOrNull() ?: error("Invalid Surah filter") }
                            require(values.isNotEmpty() && values.all { it in 1..114 }); editor.putString(key, values.distinct().joinToString(","))
                        }
                    }
                    key == "translation_language" -> { val value = settings.getString(key); require(value in setOf("english", "malayalam")); editor.putString(key, value) }
                    key == "topic_filter" -> { val value = settings.getString(key); require(value == "all" || VerseTopicFilters.category(value) != null); editor.putString(key, value) }
                    key == "refresh_interval_minutes" -> { val v = settings.getInt(key); require(v in setOf(0, 1, 5, 15, 30, 60, 360, 720, 1440)); editor.putInt(key, v) }
                    key == "wallpaper_text_scale" -> { val v = settings.getDouble(key).toFloat(); require(v in 0.7f..1.5f); editor.putFloat(key, v) }
                    key == "prayer_alarm_volume_percent" -> { val v = settings.getInt(key); require(v in 1..100); editor.putInt(key, v) }
                    key == "prayer_widget_size" -> { val v = settings.getString(key); require(v in setOf("compact", "expanded")); editor.putString(key, v) }
                    key == "prayer_widget_style" -> { val v = settings.getString(key); require(v in setOf("dark", "light")); editor.putString(key, v) }
                    key == "prayer_calculation_method" -> { val v = settings.getString(key); require(runCatching { com.batoulapps.adhan.CalculationMethod.valueOf(v) }.isSuccess); editor.putString(key, v) }
                    key == "prayer_high_latitude_rule" -> { val v = settings.getString(key); require(runCatching { com.batoulapps.adhan.HighLatitudeRule.valueOf(v) }.isSuccess); editor.putString(key, v) }
                    key.startsWith("prayer_offset_") -> { val v = settings.getInt(key); require(v in -30..30); editor.putInt(key, v) }
                    key.startsWith("prayer_reminder_lead_") -> { val v = settings.getInt(key); require(v in 0..60); editor.putInt(key, v) }
                    key == "theme" -> {
                        val value = settings.getString(key)
                        editor.putString(key, if (value == "white") "white" else "black")
                    }
                    key == AppearanceColors.PREFERENCE_KEY -> {
                        val value = settings.getLong(key)
                        require(value in Int.MIN_VALUE.toLong()..-1L)
                        val color = value.toInt()
                        require(AppearanceColors.isOpaque(color)) { "Invalid wallpaper color" }
                        editor.putInt(key, color)
                    }
                    key == "prayer_widget_countdown" || key == "prayer_hanafi_asr" || key == "prayer_reminders_enabled" || key == "prayer_reminder_sound" || key == "prayer_alarm_volume_override" || key.startsWith("prayer_reminder_") || key in setOf("show_arabic", "show_translation", "show_words", "show_context", "show_reference", "minimal_layout", "ayah_carousel", "show_wallpaper_clock", "wallpaper_high_contrast", "wallpaper_reduced_motion", "favorites_only") -> editor.putBoolean(key, settings.getBoolean(key))
                    key == TimeNumerals.PREFERENCE_KEY -> { val v = settings.getString(key); require(v in setOf(TimeNumerals.SYSTEM_DEFAULT, TimeNumerals.ARABIC_INDIC)); editor.putString(key, v) }
                }
            }
            if (settings.has(AppearanceColors.PREFERENCE_KEY) && !settings.isNull(AppearanceColors.PREFERENCE_KEY)) {
                val value = settings.getLong(AppearanceColors.PREFERENCE_KEY)
                require(value in Int.MIN_VALUE.toLong()..-1L)
                val color = value.toInt()
                require(AppearanceColors.isOpaque(color)) { "Invalid wallpaper color" }
                editor.putString("theme", if (AppearanceColors.isLight(color)) "white" else "black")
            }
            editor.putBoolean("force_refresh", true).apply()
            if (preferences.getBoolean("favorites_only", false) && currentMatches().none { it.key in favoriteKeys() }) {
                preferences.edit().putBoolean("favorites_only", false).apply()
            }
            if (preferences.getBoolean("prayer_reminders_enabled", false)) PrayerReminderScheduler.schedule(this) else PrayerReminderScheduler.cancel(this)
            PrayerWidgetProvider.refreshAll(this)
            "Restored ${parsed.size} bookmarks, ${parsedPins.size} pins, and ${parsedCollections.size} collections. Coordinates were not imported."
        }.onSuccess { message -> Toast.makeText(this, message, Toast.LENGTH_LONG).show(); showTab(TAB_SAVED) }
            .onFailure { Toast.makeText(this, "Backup not imported: ${it.message ?: "invalid data"}", Toast.LENGTH_LONG).show() }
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
            putExtra(Intent.EXTRA_SUBJECT, "Ayah on Unlock topic-tag feedback")
            putExtra(Intent.EXTRA_TEXT, "Topic-tag feedback for review:\n" + reports.joinToString("\n") { "• $it" } +
                "\n\nShared by the user from Ayah on Unlock; reports are suggestions, not authoritative corrections.")
        }
        runCatching { startActivity(Intent.createChooser(intent, "Share topic feedback")) }
            .onFailure { Toast.makeText(this, "Unable to open the share menu.", Toast.LENGTH_LONG).show() }
    }

    private fun translationDisplayLabel(): String = if (preferences.getString("translation_language", "english") == "malayalam")
        "Translation: Malayalam"
    else "Translation: English"

    private fun reportTextIssue(verse: CatalogAyah? = null) {
        val input = EditText(this).apply { hint = "Describe the possible text, translation, source, or tag issue"; minLines = 3; maxLines = 6; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE }
        AlertDialog.Builder(this).setTitle("Report a possible issue")
            .setMessage("This opens your device’s share menu. Nothing is sent until you choose to share.")
            .setView(input).setNegativeButton("Cancel", null)
            .setPositiveButton("Continue") { _, _ ->
                val ref = verse?.reference?.let { "\nAyah: $it" } ?: ""
                val translation = verse?.let { "\nDisplayed translation: ${translationDisplayLabel()}\nText: ${displayTranslation(it)}" } ?: ""
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"; putExtra(Intent.EXTRA_SUBJECT, "Ayah on Unlock text/source issue")
                    putExtra(Intent.EXTRA_TEXT, "Possible issue in Ayah on Unlock$ref$translation\n\nDetails: ${input.text.toString().trim().take(2000)}\n\nSource details: QURAN_DATA_SOURCES.md in the project repository.")
                }
                runCatching { startActivity(Intent.createChooser(intent, "Share issue report")) }
                    .onFailure { Toast.makeText(this, "Unable to open the share menu.", Toast.LENGTH_LONG).show() }
            }.show()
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
            textSize = 26f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(COLOR_TEXT)
            setPadding(0, dp(8), 0, dp(3))
        })
        if (subtitle.isNotBlank()) {
            page.addView(TextView(this).apply {
                text = subtitle
                textSize = 14f
                setTextColor(COLOR_SECONDARY)
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(0, 0, 0, dp(9))
            })
        }
    }

    private fun addCard(
        parent: LinearLayout,
        title: String,
        subtitle: String,
        showSubtitleInline: Boolean = false
    ): LinearLayout {
        if (parent.childCount > 0) {
            parent.addView(View(this).apply { setBackgroundColor(COLOR_BORDER) },
                LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(2) })
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8), 0, dp(8))
            background = null
            elevation = 0f
        }
        parent.addView(card, LinearLayout.LayoutParams(-1, -2))

        val showDetails = subtitle.isNotBlank() && subtitle.length > 42 && !showSubtitleInline
        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        titleRow.addView(TextView(this).apply {
            text = title
            textSize = 17f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(COLOR_TEXT)
            setLineSpacing(0f, 1.1f)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        if (showDetails) {
            titleRow.addView(TextView(this).apply {
                text = "ⓘ"
                textSize = 20f
                gravity = Gravity.CENTER
                minWidth = dp(48)
                minHeight = dp(48)
                setTextColor(COLOR_GREEN)
                isFocusable = true
                isClickable = true
                contentDescription = "More about $title"
                background = rippleRounded(Color.WHITE, 0, null)
                setOnClickListener {
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle(title)
                        .setMessage(subtitle)
                        .setPositiveButton("Close", null)
                        .show()
                }
            }, LinearLayout.LayoutParams(dp(48), dp(48)))
        }
        card.addView(titleRow)
        if (subtitle.isNotBlank() && !showDetails) {
            card.addView(TextView(this).apply {
                text = subtitle
                textSize = 12f
                setTextColor(COLOR_SECONDARY)
                setLineSpacing(0f, 1.15f)
                setPadding(0, dp(3), 0, dp(6))
            })
        }
        return card
    }

    private fun caption(value: String): TextView = TextView(this).apply {
        text = value
        textSize = 12f
        setTextColor(COLOR_SECONDARY)
        setPadding(0, dp(4), 0, dp(4))
    }

    private fun fieldLabel(value: String): TextView = TextView(this).apply {
        text = value
        textSize = 13f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(COLOR_TEXT)
        setPadding(0, dp(6), 0, dp(2))
    }

    private fun spinner(labels: List<String>, selected: Int): android.widget.Spinner {
        val spinner = android.widget.Spinner(this).apply {
            minimumHeight = dp(48)
            setPadding(dp(12), 0, dp(12), 0)
            background = rounded(COLOR_SURFACE, 0, COLOR_BORDER)
        }
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, labels).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spinner.adapter = adapter
        spinner.setSelection(selected.coerceIn(0, labels.lastIndex))
        spinner.contentDescription = "Select an option"
        return spinner
    }

    private fun translationLanguageSpinner(onChanged: (() -> Unit)? = null): android.widget.Spinner {
        val choices = listOf(
            "english" to "English",
            "malayalam" to "Malayalam"
        )
        val current = preferences.getString("translation_language", "english") ?: "english"
        val spinner = spinner(choices.map { it.second }, choices.indexOfFirst { it.first == current }.coerceAtLeast(0))
        spinner.contentDescription = "Translation language"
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
                    onChanged?.invoke()
                }
            }
        }
        return spinner
    }

    private fun timeNumeralSpinner(): android.widget.Spinner {
        val choices = listOf(
            TimeNumerals.SYSTEM_DEFAULT to "Device default",
            TimeNumerals.ARABIC_INDIC to "Arabic-Indic · ٠١٢٣٤٥٦٧٨٩"
        )
        val selected = preferences.getString(TimeNumerals.PREFERENCE_KEY, TimeNumerals.SYSTEM_DEFAULT)
            ?: TimeNumerals.SYSTEM_DEFAULT
        val selector = spinner(choices.map { it.second }, choices.indexOfFirst { it.first == selected }.coerceAtLeast(0))
        selector.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            private var firstCallback = true
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (firstCallback) {
                    firstCallback = false
                    return
                }
                preferences.edit().putString(TimeNumerals.PREFERENCE_KEY, choices[position].first).apply()
            }
        }
        return selector
    }

    private fun wallpaperTextScaleSpinner(): android.widget.Spinner {
        val options = listOf(0.85f to "Compact", 1.0f to "Standard", 1.15f to "Larger", 1.3f to "Largest")
        val selected = preferences.getFloat("wallpaper_text_scale", 1f)
        val spinner = spinner(options.map { it.second }, options.indexOfFirst { it.first == selected }.coerceAtLeast(0))
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            private var firstCallback = true
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (firstCallback) { firstCallback = false; return }
                preferences.edit().putFloat("wallpaper_text_scale", options[position].first).apply()
            }
        }
        return spinner
    }

    private fun <T> addPreferenceSpinner(parent: LinearLayout, choices: List<Pair<T, String>>, key: String, default: T) {
        val current = preferences.all[key] ?: default
        val selected = choices.indexOfFirst { it.first == current }.coerceAtLeast(0)
        val selector = spinner(choices.map { it.second }, selected)
        selector.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            private var firstCallback = true
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (firstCallback) { firstCallback = false; return }
                val value = choices[position].first
                val editor = preferences.edit()
                when (value) {
                    is Int -> editor.putInt(key, value)
                    is String -> editor.putString(key, value)
                }
                editor.apply()
                if (key.startsWith("prayer_reminder_lead_")) PrayerReminderScheduler.schedule(this@MainActivity)
                if (key.startsWith("prayer_widget_")) PrayerWidgetProvider.refreshAll(this@MainActivity)
                if (key == "prayer_widget_size" || key == "prayer_widget_style") PrayerWidgetProvider.refreshAll(this@MainActivity)
                if (key.startsWith("prayer_dnd_") || key.startsWith("jummah_dnd_")) PrayerDndScheduler.schedule(this@MainActivity)
                if (key == "general_font_family") showTab(activeTab)
            }
        }
        parent.addView(selector)
    }

    private fun choosePrayerTone(name: String) {
        pendingTonePrayer = name
        val saved = preferences.getString("prayer_tone_${name.lowercase()}", "DEFAULT")
        val existing = if (saved.isNullOrBlank() || saved == "DEFAULT" || saved == "SILENT") android.provider.Settings.System.DEFAULT_NOTIFICATION_URI else Uri.parse(saved)
        val picker = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "$name prayer reminder tone")
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existing)
        }
        runCatching { startActivityForResult(picker, REQUEST_PRAYER_TONE) }
            .onFailure { pendingTonePrayer = null; Toast.makeText(this, "No notification-tone picker is available.", Toast.LENGTH_LONG).show() }
    }

    private fun applyGeneralFont(root: View) {
        val family = when (preferences.getString("general_font_family", "sans")) {
            "serif" -> "serif"
            "monospace" -> "monospace"
            else -> "sans-serif"
        }
        fun visit(view: View) {
            if (view is TextView) view.typeface = Typeface.create(family, view.typeface?.style ?: Typeface.NORMAL)
            if (view is ViewGroup) for (index in 0 until view.childCount) visit(view.getChildAt(index))
        }
        visit(root)
    }

    private fun settingButton(label: String, primary: Boolean, onClick: () -> Unit): Button = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 14f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(if (primary) Color.WHITE else COLOR_GREEN)
        background = rippleRounded(
            if (primary) COLOR_GREEN else COLOR_SURFACE,
            0,
            if (primary) null else COLOR_BORDER,
            if (primary) 0x55FFFFFF else 0x22123D35
        )
        minHeight = dp(48)
        minimumHeight = dp(48)
        setPadding(dp(14), 0, dp(14), 0)
        contentDescription = label
        setOnClickListener { onClick() }
    }

    private fun primaryButton(label: String, onClick: () -> Unit): Button = settingButton(label, true, onClick)
    private fun secondaryButton(label: String, onClick: () -> Unit): Button = settingButton(label, false, onClick)
    private fun textButton(label: String, onClick: () -> Unit): Button = Button(this).apply {
        text = "›  $label"
        isAllCaps = false
        textSize = 14f
        gravity = Gravity.START or Gravity.CENTER_VERTICAL
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(COLOR_GREEN)
        background = rippleRounded(Color.TRANSPARENT, 0, null)
        minHeight = dp(48)
        minimumHeight = dp(48)
        setPadding(0, 0, dp(8), 0)
        contentDescription = label
        setOnClickListener { onClick() }
    }

    private fun horizontalActions(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    private fun fullWidthParams(): LinearLayout.LayoutParams = LinearLayout.LayoutParams(-1, -2).apply {
        topMargin = dp(4)
        bottomMargin = dp(2)
    }

    private fun rounded(fill: Int, radiusDp: Int, stroke: Int?): GradientDrawable = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(radiusDp).toFloat()
        if (stroke != null) setStroke(dp(1), stroke)
    }

    private fun rippleRounded(fill: Int, radiusDp: Int, stroke: Int?, rippleColor: Int = 0x22123D35): android.graphics.drawable.RippleDrawable =
        android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(rippleColor),
            rounded(fill, radiusDp, stroke),
            rounded(Color.WHITE, radiusDp, null)
        )

    private fun animateToggleFeedback(view: View) {
        view.animate().cancel()
        view.scaleX = 1f
        view.scaleY = 1f
        view.animate()
            .scaleX(1.1f)
            .scaleY(1.1f)
            .setDuration(90L)
            .withEndAction {
                view.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(130L)
                    .setInterpolator(android.view.animation.DecelerateInterpolator())
                    .start()
            }
            .start()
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
            Toast.makeText(this, "Long-press the home screen, open Widgets, then choose Ayah on Unlock.", Toast.LENGTH_LONG).show()
        }
    }

    private fun requestAddPrayerWidget() {
        val manager = AppWidgetManager.getInstance(this)
        if (manager.isRequestPinAppWidgetSupported) {
            manager.requestPinAppWidget(ComponentName(this, PrayerWidgetProvider::class.java), null, null)
        } else {
            Toast.makeText(this, "Long-press the home screen, open Widgets, then choose Next Prayer.", Toast.LENGTH_LONG).show()
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val TAB_HOME = "home"
        private const val TAB_WALLPAPER = "wallpaper"
        private const val TAB_BROWSE = "quran"
        private const val TAB_SAVED = "library"
        private const val TAB_TOPICS = "topics"
        private const val TAB_DICTIONARY = "dictionary"
        private const val TAB_STATS = "stats"
        private const val TAB_PRAYER_HUB = "prayer_hub"
        private const val TAB_WIDGETS = "widgets"
        private const val TAB_MORE = "more"
        private const val TAB_PRAYER = "prayer"
        private const val TAB_QIBLA = "qibla"
        private const val TAB_CALENDAR = "calendar"
        private const val TAB_DUAS = "duas"
        private const val TAB_ABOUT = "about"
        private const val REQUEST_LOCATION = 2401
        private const val REQUEST_NOTIFICATIONS = 2402
        private const val REQUEST_PRAYER_TONE = 2403
        private const val REQUEST_EXPORT_BACKUP = 2410
        private const val REQUEST_IMPORT_BACKUP = 2411
        private const val KEY_PRAYER_LATITUDE = "prayer_latitude"
        private const val KEY_PRAYER_LONGITUDE = "prayer_longitude"
        private const val KEY_PRAYER_LOCATION_SOURCE = "prayer_location_source"
        private const val KEY_PRAYER_METHOD = "prayer_calculation_method"
        private const val KEY_PRAYER_HANAFI = "prayer_hanafi_asr"
        private const val KEY_PRAYER_HIGH_LATITUDE_RULE = "prayer_high_latitude_rule"
        private const val PREVIEW_LIMIT = 40
        private const val COLOR_BACKGROUND = 0xFFF4F6F1.toInt()
        private const val COLOR_SURFACE = 0xFFFFFFFF.toInt()
        private const val COLOR_SURFACE_ALT = 0xFFF7FAF6.toInt()
        private const val COLOR_GREEN = 0xFF123D35.toInt()
        private const val COLOR_ACCENT = 0xFF8A5A2B.toInt()
        private const val COLOR_TEXT = 0xFF17231F.toInt()
        private const val COLOR_SECONDARY = 0xFF5B685F.toInt()
        private const val COLOR_BORDER = 0xFFDCE4DC.toInt()
    }
}
