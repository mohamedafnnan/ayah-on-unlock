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
import android.graphics.drawable.ColorDrawable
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
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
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
    private val userDataStore: UserDataStore by lazy { UserDataStore.getInstance(this) }
    private var dataset: QuranDataset? = QuranDataRepository.getLoadedOrNull()
    private val catalog: List<CatalogAyah> get() = dataset?.verses.orEmpty()
    private val duas: List<DuaEntry> get() = dataset?.duas.orEmpty()
    private val malayalamTranslations: Map<String, String>
        get() = dataset?.let { QuranDataRepository.malayalamTranslationsMap(it) }.orEmpty()
    private val backStack = NavigationBackStack(TAB_HOME)
    private var isNavigatingBack = false
    private var activeAudioListener: AudioPlaybackService.StateListener? = null
    private val shareExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread(r, "verse-card-share").apply { isDaemon = true }
    }
    private val topicsSearchHandler = Handler(Looper.getMainLooper())
    private var pendingTopicsSearch: Runnable? = null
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
    private lateinit var rootView: FrameLayout
    private var currentScrollView: ScrollView? = null
    private var undoBanner: View? = null
    private val undoHandler = Handler(Looper.getMainLooper())
    private lateinit var navigationItems: LinearLayout
    private var activeTab = TAB_HOME
    private var readingSessionStartedAt = 0L
    private val resolvedTheme: DesignTokens.ResolvedTheme
        get() {
            val systemNight = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
            val legacyDark = if (preferences.contains(PREF_DARK_THEME)) preferences.getBoolean(PREF_DARK_THEME, true) else null
            return DesignTokens.resolve(
                paletteKey = preferences.getString(DesignTokens.PREF_THEME_PALETTE, null),
                modeKey = preferences.getString(DesignTokens.PREF_THEME_MODE, null),
                systemNight = systemNight,
                legacyDarkPref = legacyDark
            )
        }
    private val themeColors: DesignTokens.ThemeColors get() = resolvedTheme.colors
    private val isDarkTheme: Boolean get() = resolvedTheme.isDark
    private val COLOR_BACKGROUND: Int get() = themeColors.bgCanvas
    private val COLOR_SURFACE: Int get() = themeColors.surfaceCard
    private val COLOR_SURFACE_ALT: Int get() = themeColors.surfaceElevated
    private val COLOR_PRIMARY: Int get() = themeColors.primary
    private val COLOR_ON_PRIMARY: Int get() = themeColors.onPrimary
    private val COLOR_GREEN: Int get() = themeColors.accent
    private val COLOR_ACCENT: Int get() = themeColors.accent
    private val COLOR_TEXT: Int get() = themeColors.textPrimary
    private val COLOR_SECONDARY: Int get() = themeColors.textSecondary
    private val COLOR_BORDER: Int get() = themeColors.borderSubtle
    private val COLOR_SELECTED: Int get() = themeColors.surfaceSelected
    private val COLOR_DISABLED: Int get() = themeColors.textMuted
    private val COLOR_GAME_PURPLE: Int get() = themeColors.accent
    private val COLOR_GAME_GOLD: Int get() = themeColors.accentWarm
    private val malayalamTypeface: Typeface? by lazy {
        runCatching { resources.getFont(R.font.noto_sans_malayalam) }.getOrNull()
    }
    private val locationHandler = Handler(Looper.getMainLooper())
    private var pendingLocationListener: LocationListener? = null
    private var locationTimeout: Runnable? = null
    private val sensorManager by lazy { getSystemService(SENSOR_SERVICE) as SensorManager }
    private var qiblaCompassView: QiblaCompassView? = null
    private var qiblaStatusView: TextView? = null
    private var qiblaBearing = 0.0
    private var qiblaDeclination = 0.0
    private var qiblaSensorAccuracy = SensorManager.SENSOR_STATUS_UNRELIABLE
    private var prayerCityLabelView: TextView? = null
    private var prayerCityLookupFor: String? = null
    private var pendingTonePrayer: String? = null
    private var wallpaperPreviewLaunchPending = false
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
        val currentTheme = resolvedTheme
        setTheme(if (currentTheme.isDark) R.style.AppTheme_Dark else R.style.AppTheme)
        super.onCreate(savedInstanceState)
        window.statusBarColor = currentTheme.colors.bgCanvas
        window.navigationBarColor = currentTheme.colors.surfaceCard

        rootView = FrameLayout(this).apply { setBackgroundColor(COLOR_BACKGROUND) }
        val appContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(COLOR_BACKGROUND)
        }
        pageHost = FrameLayout(this)
        appContent.addView(pageHost, LinearLayout.LayoutParams(-1, 0, 1f))

        navigationItems = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(COLOR_SURFACE)
        }
        val bottomNavigation = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(COLOR_SURFACE)
            addView(View(this@MainActivity).apply { setBackgroundColor(COLOR_BORDER) }, LinearLayout.LayoutParams(-1, dp(1)))
            addView(navigationItems, LinearLayout.LayoutParams(-1, navigationHeight()))
        }
        appContent.addView(bottomNavigation, LinearLayout.LayoutParams(-1, navigationHeight() + dp(1)))
        rootView.addView(appContent, FrameLayout.LayoutParams(-1, -1))
        setContentView(rootView)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val appearance = if (!currentTheme.isDark) {
                android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                    android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            } else 0
            window.insetsController?.setSystemBarsAppearance(
                appearance,
                android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                    android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            )
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = if (!currentTheme.isDark) {
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            } else View.SYSTEM_UI_FLAG_VISIBLE
        }
        val launchTab = savedInstanceState?.getString("active_tab")
            ?: if (intent.getBooleanExtra("open_prayer_times", false)) TAB_PRAYER else TAB_HOME
        savedInstanceState?.getStringArrayList("nav_back_stack")?.let { savedStack ->
            backStack.restore(savedStack)
        }
        // Initialize SQLite store once so legacy bookmarks/pins/notes migrate idempotently.
        userDataStore
        val startUi: () -> Unit = {
            if (savedInstanceState == null && !preferences.getBoolean(PREF_INTRO_SEEN, false) &&
                !intent.getBooleanExtra("open_prayer_times", false)
            ) {
                pageHost.removeAllViews()
                showIntro(launchTab)
            } else {
                showTab(launchTab)
            }
            checkPendingBackupImport()
        }
        val alreadyLoaded = dataset ?: QuranDataRepository.getLoadedOrNull()
        if (alreadyLoaded != null) {
            dataset = alreadyLoaded
            startUi()
        } else {
            showLoadingScreen()
            QuranDataRepository.loadAsync(this) { loaded ->
                if (isFinishing || isDestroyed) return@loadAsync
                dataset = loaded
                startUi()
            }
        }
    }

    private fun showLoadingScreen() {
        pageHost.removeAllViews()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(COLOR_BACKGROUND)
            setPadding(dp(24), dp(24), dp(24), dp(24))
            addView(ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.ic_app_icon)
                contentDescription = "Ayah on Unlock logo"
            }, LinearLayout.LayoutParams(dp(84), dp(84)).apply { bottomMargin = dp(16) })
            addView(TextView(this@MainActivity).apply {
                text = "Ayah on Unlock"
                textSize = 20f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(COLOR_TEXT)
                gravity = Gravity.CENTER
            })
            addView(TextView(this@MainActivity).apply {
                text = "Loading Qur’an data…"
                textSize = 14f
                setTextColor(COLOR_SECONDARY)
                gravity = Gravity.CENTER
                setPadding(0, dp(6), 0, dp(16))
            })
            addView(ProgressBar(this@MainActivity), LinearLayout.LayoutParams(dp(36), dp(36)))
        }
        pageHost.addView(container, FrameLayout.LayoutParams(-1, -1))
        applyUiLocalization(pageHost)
        applyGeneralFont(pageHost)
    }

    private fun showIntro(launchTab: String) {
        val overlay = FrameLayout(this).apply { setBackgroundColor(COLOR_BACKGROUND) }
        val scroll = ScrollView(this).apply { clipToPadding = false }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(28), dp(34), dp(28), dp(28))
        }
        content.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_app_icon)
            contentDescription = "Ayah on Unlock logo"
        }, LinearLayout.LayoutParams(dp(132), dp(132)).apply { bottomMargin = dp(22) })
        content.addView(TextView(this).apply {
            text = "AYAH ON UNLOCK"
            textSize = 12f
            letterSpacing = 0.18f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(COLOR_ACCENT)
            gravity = Gravity.CENTER
        }, fullWidthParams())
        content.addView(TextView(this).apply {
            text = "A little light\nfor every unlock."
            textSize = 32f
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            setTextColor(COLOR_TEXT)
            gravity = Gravity.CENTER
            setLineSpacing(0f, 1.05f)
            setPadding(0, dp(12), 0, dp(12))
        }, fullWidthParams())
        content.addView(TextView(this).apply {
            text = "A calm place for an ayah, a prayer, and a moment to return to yourself."
            textSize = 16f
            setTextColor(COLOR_SECONDARY)
            gravity = Gravity.CENTER
            setLineSpacing(0f, 1.2f)
            setPadding(dp(8), 0, dp(8), dp(24))
        }, fullWidthParams())
        content.addView(primaryButton("Begin") {
            preferences.edit().putBoolean(PREF_INTRO_SEEN, true).apply()
            rootView.removeView(overlay)
            showTab(launchTab)
        }, fullWidthParams().apply { topMargin = dp(18) })
        scroll.addView(content, ViewGroup.LayoutParams(-1, -2))
        overlay.addView(scroll, FrameLayout.LayoutParams(-1, -1))
        rootView.addView(overlay, FrameLayout.LayoutParams(-1, -1))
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
        if (wallpaperPreviewLaunchPending) {
            wallpaperPreviewLaunchPending = false
            if (activeTab == TAB_WALLPAPER) showTab(TAB_WALLPAPER)
        }
        if (activeTab == TAB_BROWSE) startReadingSessionIfNeeded()
        if (activeTab == TAB_QIBLA) registerQiblaSensor()
    }

    override fun onPause() {
        saveCurrentScrollPosition()
        stopLocationUpdates()
        recordReadingSession()
        sensorManager.unregisterListener(qiblaSensorListener)
        if (widgetPreferenceListenerRegistered) {
            preferences.unregisterOnSharedPreferenceChangeListener(widgetPreferenceListener)
            widgetPreferenceListenerRegistered = false
        }
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("active_tab", activeTab)
        outState.putInt("active_tab_scroll", currentScrollView?.scrollY ?: 0)
        outState.putStringArrayList("nav_back_stack", ArrayList(backStack.snapshot()))
        super.onSaveInstanceState(outState)
    }

    @Deprecated("Deprecated in Android, retained for compatibility with the app's minSdk")
    override fun onBackPressed() {
        if (isFinishing || isDestroyed) return
        val previous = backStack.pop()
        if (previous != null) {
            isNavigatingBack = true
            showTab(previous)
            isNavigatingBack = false
            return
        }
        super.onBackPressed()
    }

    override fun onDestroy() {
        activeAudioListener?.let { AudioPlaybackService.removeListener(it) }
        activeAudioListener = null
        pendingTopicsSearch?.let { topicsSearchHandler.removeCallbacks(it) }
        pendingTopicsSearch = null
        shareExecutor.shutdown()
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

    private fun showTab(tab: String, restoreSavedScroll: Boolean = true) {
        saveCurrentScrollPosition()
        if (activeTab == TAB_BROWSE && tab != TAB_BROWSE) recordReadingSession()
        if (activeTab != TAB_BROWSE && tab == TAB_BROWSE) startReadingSessionIfNeeded()
        if (activeTab == TAB_QIBLA || activeTab == TAB_PRAYER) sensorManager.unregisterListener(qiblaSensorListener)
        if (activeTab == TAB_AUDIO && tab != TAB_AUDIO) {
            activeAudioListener?.let { AudioPlaybackService.removeListener(it) }
            activeAudioListener = null
        }
        qiblaCompassView = null
        qiblaStatusView = null
        prayerCityLabelView = null
        activeTab = tab
        if (!isNavigatingBack) {
            backStack.push(tab, isPrimary = isPrimaryDestination(tab))
        }
        renderBottomNavigation()
        pageHost.removeAllViews()
        if (dataset == null) {
            showLoadingScreen()
            return
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(2), dp(16), dp(16))
        }
        when (activeTab) {
            TAB_HOME -> buildHomePage(content)
            TAB_WALLPAPER -> buildWallpaperPage(content)
            TAB_BROWSE -> buildQuranPage(content)
            TAB_SAVED -> buildSavedPage(content)
            TAB_TOPICS -> buildTopicsPage(content)
            TAB_DICTIONARY -> buildDictionaryPage(content)
            TAB_STATS -> buildStatsPage(content)
            TAB_BACKUP -> buildBackupPage(content)
            TAB_PRAYER -> buildPrayerPage(content)
            TAB_QIBLA -> buildQiblaPage(content)
            TAB_CALENDAR -> buildCalendarPage(content)
            TAB_WIDGETS -> buildWidgetsPage(content)
            TAB_MORE -> buildMorePage(content)
            TAB_DUAS -> buildDuasPage(content)
            TAB_ABOUT -> buildAboutPage(content)
            TAB_AUDIO -> buildAudioPage(content)
            TAB_MEMORIZE -> buildMemorizePage(content)
        }
        val contentFrame = FrameLayout(this)
        val contentWidth = if (resources.configuration.screenWidthDp >= 800) dp(760) else -1
        contentFrame.addView(content, FrameLayout.LayoutParams(contentWidth, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            addView(contentFrame, ViewGroup.LayoutParams(-1, -2))
        }
        pageHost.addView(scroll, FrameLayout.LayoutParams(-1, -1))
        currentScrollView = scroll
        val restoredScroll = if (restoreSavedScroll) preferences.getInt("tab_scroll_$activeTab", 0) else 0
        scroll.post { scroll.scrollTo(0, restoredScroll.coerceAtLeast(0)) }
        applyUiLocalization(pageHost)
        applyUiLocalization(navigationItems)
        applyGeneralFont(pageHost)
        applyGeneralFont(navigationItems)
    }

    private fun saveCurrentScrollPosition() {
        val scroll = currentScrollView ?: return
        preferences.edit().putInt("tab_scroll_$activeTab", scroll.scrollY.coerceAtLeast(0)).apply()
    }

    private fun navigationHeight(): Int = dp(
        when {
            resources.configuration.fontScale >= 1.3f -> 80
            resources.configuration.fontScale >= 1.15f -> 72
            else -> 64
        }
    )

    private fun showUndoBanner(message: String, undo: () -> Unit) {
        undoBanner?.let { rootView.removeView(it) }
        undoHandler.removeCallbacksAndMessages(null)
        val banner = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(4), dp(8), dp(4))
            background = rounded(0xFF243C35.toInt(), 0, null)
            elevation = dp(8).toFloat()
        }
        banner.addView(TextView(this).apply {
            text = message
            textSize = 14f
            setTextColor(Color.WHITE)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        banner.addView(Button(this).apply {
            text = "UNDO"
            isAllCaps = false
            textSize = 14f
            setTextColor(Color.WHITE)
            background = rippleRounded(0xFF38574D.toInt(), 0, null)
            minHeight = dp(48)
            setOnClickListener {
                undo()
                undoBanner?.let { this@MainActivity.rootView.removeView(it) }
                undoBanner = null
            }
        })
        undoBanner = banner
        rootView.addView(banner, FrameLayout.LayoutParams(-1, dp(60), Gravity.BOTTOM).apply {
            leftMargin = dp(12); rightMargin = dp(12); bottomMargin = dp(72)
        })
        undoHandler.postDelayed({
            undoBanner?.let { rootView.removeView(it) }
            undoBanner = null
        }, 5_000L)
    }

    private fun applyUiLocalization(root: View) {
        if (preferences.getString("interface_language", "en") != "ml") return
        fun translateDescription(description: CharSequence): CharSequence {
            val value = description.toString()
            val localizedDescription = when {
                value.startsWith("Open ") && value.endsWith(" menu") ->
                    "${UiMalayalam.translate(value.removePrefix("Open ").removeSuffix(" menu"))} മെനു തുറക്കുക"
                value.startsWith("Open ") ->
                    "${UiMalayalam.translate(value.removePrefix("Open "))} തുറക്കുക"
                value.endsWith(" selected") ->
                    "${UiMalayalam.translate(value.removeSuffix(" selected"))} തിരഞ്ഞെടുത്തു"
                else -> UiMalayalam.translate(value)
            }
            return if (localizedDescription == value) description else localizedDescription
        }
        fun visit(view: View) {
            if (view is TextView) {
                val originalText = view.text.toString()
                val localizedText = if ('\n' in originalText) {
                    val pieces = originalText.split('\n', limit = 2)
                    pieces[0] + "\n" + UiMalayalam.translate(pieces.getOrElse(1) { "" })
                } else UiMalayalam.translate(originalText)
                if (localizedText != originalText) view.text = localizedText
                if (view is EditText) {
                    val originalHint = view.hint?.toString().orEmpty()
                    val localizedHint = UiMalayalam.translate(originalHint)
                    if (localizedHint != originalHint) view.hint = localizedHint
                }
            }
            view.contentDescription?.let { desc ->
                view.contentDescription = translateDescription(desc)
            }
            if (view is ViewGroup) for (index in 0 until view.childCount) visit(view.getChildAt(index))
        }
        visit(root)
    }

    private fun renderBottomNavigation() {
        val tabs = listOf(
            TAB_HOME to "Home",
            TAB_BROWSE to "Qur’an",
            TAB_SAVED to "Library",
            TAB_MORE to "More"
        )
        val icons = mapOf(
            TAB_HOME to R.drawable.ic_nav_home,
            TAB_BROWSE to R.drawable.ic_nav_quran,
            TAB_SAVED to R.drawable.ic_nav_library,
            TAB_MORE to R.drawable.ic_nav_more
        )
        navigationItems.removeAllViews()
        tabs.forEach { (tab, label) ->
            val selected = primaryDestinationFor(activeTab) == tab
            val activeTint = if (isDarkTheme) COLOR_ACCENT else COLOR_PRIMARY
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = rippleRounded(Color.TRANSPARENT, DesignRadius.MD, null)
                minimumHeight = navigationHeight()
                isFocusable = true
                isClickable = true
                isSelected = selected
                contentDescription = if (selected) "$label selected" else "Open $label"
                setOnClickListener { showTab(tab) }
                val iconPill = FrameLayout(this@MainActivity).apply {
                    background = if (selected) rounded(COLOR_SELECTED, DesignRadius.FULL, null) else null
                    addView(ImageView(this@MainActivity).apply {
                        setImageResource(icons.getValue(tab))
                        imageTintList = android.content.res.ColorStateList.valueOf(if (selected) activeTint else COLOR_SECONDARY)
                        contentDescription = null
                    }, FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER))
                }
                addView(iconPill, LinearLayout.LayoutParams(dp(56), dp(32)).apply { topMargin = dp(6) })
                addView(TextView(this@MainActivity).apply {
                    text = label
                    textSize = 12f
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    gravity = Gravity.CENTER
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(if (selected) activeTint else COLOR_SECONDARY)
                    setPadding(dp(2), dp(2), dp(2), dp(6))
                }, LinearLayout.LayoutParams(-1, -2))
            }
            navigationItems.addView(item, LinearLayout.LayoutParams(0, navigationHeight(), 1f))
        }
    }

    private fun isPrimaryDestination(tab: String): Boolean = when (tab) {
        TAB_HOME, TAB_BROWSE, TAB_SAVED, TAB_MORE -> true
        else -> false
    }

    private fun primaryDestinationFor(tab: String): String = if (isPrimaryDestination(tab)) tab else TAB_MORE
    private fun buildHomePage(page: LinearLayout) {
        val ds = dataset ?: return
        val monthNames = listOf("Muharram", "Safar", "Rabi al-Awwal", "Rabi al-Thani", "Jumada al-Awwal", "Jumada al-Thani", "Rajab", "Sha‘ban", "Ramadan", "Shawwal", "Dhu al-Qi‘dah", "Dhu al-Hijjah")
        val now = Date()
        val hijri = (android.icu.util.Calendar.getInstance(ULocale("en@calendar=islamic-umalqura")) as IslamicCalendar).apply { time = now }
        val gregorianLabel = SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(now)
        val hijriLabel = "${hijri.get(IslamicCalendar.DATE)} ${monthNames[hijri.get(IslamicCalendar.MONTH)]}, ${hijri.get(IslamicCalendar.YEAR)}"

        // Editorial masthead: greeting + single calm date line (no duplicate More button)
        val headerTop = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(10), 0, dp(6))
        }
        headerTop.addView(TextView(this@MainActivity).apply {
            text = "السلام عليكم"
            textSize = 24f
            textDirection = View.TEXT_DIRECTION_RTL
            typeface = Typeface.create("serif", Typeface.NORMAL)
            setTextColor(COLOR_TEXT)
            contentDescription = "Assalamu alaikum"
        }, LinearLayout.LayoutParams(-2, -2))
        headerTop.addView(TextView(this@MainActivity).apply {
            text = "$hijriLabel · $gregorianLabel"
            textSize = 12.5f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            setTextColor(COLOR_SECONDARY)
            setPadding(0, dp(2), 0, 0)
        }, fullWidthParams())
        page.addView(headerTop)

        val searchShell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(COLOR_SURFACE, DesignRadius.MD, COLOR_BORDER)
            setPadding(dp(12), dp(2), dp(8), dp(2))
        }
        val searchInput = EditText(this).apply {
            hint = "Search Qur’an, duas, topics"
            setSingleLine(true)
            textSize = 14.5f
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setTextColor(COLOR_TEXT)
            setHintTextColor(COLOR_SECONDARY)
            setPadding(dp(4), 0, dp(8), 0)
            background = ColorDrawable(Color.TRANSPARENT)
            contentDescription = "Search the whole app"
        }
        val searchResults = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val searchRow = horizontalActions()
        searchRow.addView(searchInput, LinearLayout.LayoutParams(0, dp(48), 1f))
        searchRow.addView(textButton("Search") { renderHomeSearch(searchInput.text.toString(), searchResults) }.apply {
            minHeight = dp(48)
            minimumHeight = dp(48)
        }, LinearLayout.LayoutParams(-2, dp(48)))
        searchShell.addView(searchRow)
        searchShell.addView(searchResults)
        page.addView(searchShell, fullWidthParams().apply { topMargin = dp(8) })
        searchInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                renderHomeSearch(searchInput.text.toString(), searchResults)
                true
            } else false
        }

        // Resolve Daily Ayah and Continue Reading state up front (API 26 compatible epoch day)
        val epochDay = System.currentTimeMillis() / 86_400_000L
        val dailyAyah = QuranDataRepository.dailyAyahForDay(ds.verses, epochDay)
        val continueKey = preferences.getString("continue_reading_key", null) ?: preferences.getString("last_read_ayah_key", null)
        val continueVerse = continueKey?.let { ds.versesByKey[it] }

        fun addContinueReadingCard(topMarginDp: Int) {
            val continueCard = homeSurface()
            if (continueVerse != null) {
                val surahTotal = ds.verses.count { it.chapterNumber == continueVerse.chapterNumber }.coerceAtLeast(1)
                val pct = ((continueVerse.ayahNumber.toFloat() / surahTotal.toFloat()) * 100f).toInt().coerceIn(0, 100)
                val headerRow = horizontalActions()
                headerRow.addView(TextView(this).apply {
                    text = "Continue reading"
                    textSize = 13f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(COLOR_ACCENT)
                }, LinearLayout.LayoutParams(0, -2, 1f))
                headerRow.addView(TextView(this).apply {
                    text = "Juz ${continueVerse.juz} · Page ${continueVerse.page}"
                    textSize = 12f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(COLOR_SECONDARY)
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                })
                continueCard.addView(headerRow)
                continueCard.addView(TextView(this).apply {
                    text = "${continueVerse.surahName} · ${continueVerse.chapterNumber}:${continueVerse.ayahNumber}"
                    textSize = 17f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(COLOR_TEXT)
                    setPadding(0, dp(4), 0, dp(2))
                })
                continueCard.addView(caption("Surah ${continueVerse.chapterNumber} progress · ${continueVerse.ayahNumber}/$surahTotal ($pct%)"))
                continueCard.addView(ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                    max = 100
                    progress = pct
                    progressTintList = android.content.res.ColorStateList.valueOf(COLOR_ACCENT)
                    progressBackgroundTintList = android.content.res.ColorStateList.valueOf(COLOR_BORDER)
                    contentDescription = "Surah ${continueVerse.surahName} reading progress $pct percent"
                }, LinearLayout.LayoutParams(-1, dp(6)).apply { topMargin = dp(6); bottomMargin = dp(6) })
                continueCard.addView(TextView(this).apply {
                    text = displayTranslation(continueVerse).take(140) + if (displayTranslation(continueVerse).length > 140) "…" else ""
                    textSize = 13f
                    maxLines = 2
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    setTextColor(COLOR_SECONDARY)
                    setLineSpacing(0f, 1.2f)
                })
                val resumeBtn = Button(this).apply {
                    text = "Resume ${continueVerse.chapterNumber}:${continueVerse.ayahNumber}"
                    isAllCaps = false
                    textSize = 13f
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    gravity = Gravity.CENTER
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(COLOR_ON_PRIMARY)
                    background = rippleRounded(COLOR_PRIMARY, 10, null, 0x33FFFFFF)
                    minHeight = dp(48)
                    minimumHeight = dp(48)
                    stateListAnimator = null
                    elevation = 0f
                    setPadding(dp(14), 0, dp(14), 0)
                    contentDescription = "Continue reading ${continueVerse.reference}"
                    setOnClickListener { openReaderAt(continueVerse) }
                }
                continueCard.addView(resumeBtn, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(10) })
            } else {
                val starterRow = horizontalActions()
                val copyCol = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(TextView(this@MainActivity).apply {
                        text = "Continue reading"
                        textSize = 15f
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        setTextColor(COLOR_TEXT)
                    })
                    addView(caption("Open the Qur’an when you are ready for one ayah."))
                }
                starterRow.addView(copyCol, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(10) })
                starterRow.addView(Button(this).apply {
                    text = "Open Qur’an"
                    isAllCaps = false
                    textSize = 12f
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    gravity = Gravity.CENTER
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(COLOR_ACCENT)
                    background = rippleRounded(COLOR_SURFACE, 10, COLOR_BORDER, if (isDarkTheme) 0x332A6B5A else 0x222A6B5A)
                    minHeight = dp(48)
                    minimumHeight = dp(48)
                    stateListAnimator = null
                    elevation = 0f
                    setPadding(dp(12), 0, dp(12), 0)
                    contentDescription = "Open Qur’an reader"
                    setOnClickListener { showTab(TAB_BROWSE) }
                }, LinearLayout.LayoutParams(-2, dp(48)))
                continueCard.addView(starterRow)
            }
            page.addView(continueCard, fullWidthParams().apply { topMargin = dp(topMarginDp) })
        }

        // Returning users see Continue Reading prominently near the top
        if (continueVerse != null) {
            addContinueReadingCard(topMarginDp = 10)
        }

        // Daily Ayah editorial hero — generous Arabic breathing room + quiet unboxed action strip
        val dailyCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(14))
            background = rounded(COLOR_SURFACE, DesignRadius.LG, COLOR_BORDER)
        }
        val dailyBody = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            isClickable = true
            isFocusable = true
            background = rippleRounded(Color.TRANSPARENT, 12, null, if (isDarkTheme) 0x332A6B5A else 0x1A123D35)
            setPadding(dp(2), dp(2), dp(2), dp(14))
            contentDescription = "Daily ayah ${dailyAyah.reference}. Tap to open in Reader."
            setOnClickListener { openReaderAt(dailyAyah) }
        }
        val dailyHeaderRow = horizontalActions()
        dailyHeaderRow.addView(TextView(this).apply {
            text = "Daily ayah"
            textSize = 12.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(COLOR_ACCENT)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        dailyHeaderRow.addView(TextView(this).apply {
            text = "${dailyAyah.chapterNumber}:${dailyAyah.ayahNumber} · ${dailyAyah.surahName}"
            textSize = 12f
            setTextColor(COLOR_SECONDARY)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        dailyBody.addView(dailyHeaderRow)
        dailyBody.addView(TextView(this).apply {
            text = dailyAyah.arabic
            textSize = 26f
            textDirection = View.TEXT_DIRECTION_RTL
            gravity = Gravity.CENTER
            setTextColor(COLOR_TEXT)
            setLineSpacing(0f, 1.7f)
            includeFontPadding = true
            setPadding(0, dp(14), 0, dp(14))
        })
        dailyBody.addView(TextView(this).apply {
            text = displayTranslation(dailyAyah)
            textSize = 14.5f
            setTextColor(COLOR_TEXT)
            setLineSpacing(0f, 1.35f)
        })
        dailyCard.addView(dailyBody, fullWidthParams())
        dailyCard.addView(View(this).apply {
            setBackgroundColor(COLOR_BORDER)
        }, LinearLayout.LayoutParams(-1, dp(1)).apply { bottomMargin = dp(6) })

        fun compactActionButton(
            label: String,
            primary: Boolean = false,
            active: Boolean = false,
            contentDesc: String = label,
            onClick: () -> Unit
        ): Button = Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 12.5f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            typeface = Typeface.create(if (primary || active) "sans-serif-medium" else "sans-serif", Typeface.NORMAL)
            val fill = if (primary) COLOR_PRIMARY else Color.TRANSPARENT
            val fg = when {
                primary -> COLOR_ON_PRIMARY
                active -> COLOR_ACCENT
                else -> COLOR_TEXT
            }
            setTextColor(fg)
            background = rippleRounded(fill, 10, null, if (primary) 0x33FFFFFF else 0x222A6B5A)
            minHeight = dp(48)
            minimumHeight = dp(48)
            minWidth = 0
            minimumWidth = 0
            stateListAnimator = null
            elevation = 0f
            setPadding(dp(4), 0, dp(4), 0)
            contentDescription = contentDesc
            setOnClickListener { onClick() }
        }

        val dailyActionStrip = horizontalActions()
        val isSaved = dailyAyah.key in favoriteKeys()
        lateinit var dailyBookmarkBtn: Button
        dailyBookmarkBtn = compactActionButton(
            label = if (isSaved) "Saved" else "Save",
            active = isSaved,
            contentDesc = if (isSaved) "Remove ${dailyAyah.reference} from Library" else "Bookmark ${dailyAyah.reference}"
        ) {
            val save = dailyAyah.key !in favoriteKeys()
            setFavorite(dailyAyah, save)
            dailyBookmarkBtn.text = if (save) "Saved" else "Save"
            dailyBookmarkBtn.setTextColor(if (save) COLOR_ACCENT else COLOR_TEXT)
            dailyBookmarkBtn.typeface = Typeface.create(if (save) "sans-serif-medium" else "sans-serif", Typeface.NORMAL)
            dailyBookmarkBtn.background = rippleRounded(Color.TRANSPARENT, 10, null, 0x222A6B5A)
            dailyBookmarkBtn.contentDescription = if (save) "Remove ${dailyAyah.reference} from Library" else "Bookmark ${dailyAyah.reference}"
            Toast.makeText(this, if (save) "Saved to Library." else "Removed from Library.", Toast.LENGTH_SHORT).show()
        }
        dailyActionStrip.addView(dailyBookmarkBtn, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(4) })
        dailyActionStrip.addView(
            compactActionButton("Listen", contentDesc = "Listen to Surah ${dailyAyah.surahName}") {
                playSurahAndOpenAudio(dailyAyah.chapterNumber)
            },
            LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(4) }
        )
        dailyActionStrip.addView(
            compactActionButton("Share", contentDesc = "Share ${dailyAyah.reference}") {
                shareText(dailyAyah.reference, "${dailyAyah.arabic}\n\n${displayTranslation(dailyAyah)}\n\n${dailyAyah.reference}")
            },
            LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(4) }
        )
        dailyActionStrip.addView(
            compactActionButton("Read", primary = true, contentDesc = "Open ${dailyAyah.reference} in Reader") {
                openReaderAt(dailyAyah)
            },
            LinearLayout.LayoutParams(0, dp(48), 1f)
        )
        dailyCard.addView(dailyActionStrip, fullWidthParams())
        page.addView(dailyCard, fullWidthParams().apply { topMargin = dp(12) })

        // New users see the compact Continue Reading starter card below Daily Ayah
        if (continueVerse == null) {
            addContinueReadingCard(topMarginDp = 10)
        }

        // Daily Reflection directly on canvas (no outer box, no left accent stripe)
        val dailyTafsir = ds.tafsirEn[dailyAyah.key].orEmpty()
        if (dailyTafsir.isNotBlank()) {
            page.addView(View(this).apply {
                setBackgroundColor(COLOR_BORDER)
            }, LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(18) })
            val reflectionSection = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(2), dp(14), dp(2), dp(14))
                addView(TextView(this@MainActivity).apply {
                    text = "Daily reflection"
                    textSize = 14f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(COLOR_TEXT)
                })
                addView(TextView(this@MainActivity).apply {
                    text = "Al-Mukhtasar · ${dailyAyah.reference}"
                    textSize = 11.5f
                    setTextColor(COLOR_SECONDARY)
                    setPadding(0, dp(2), 0, dp(6))
                })
                addView(TextView(this@MainActivity).apply {
                    text = dailyTafsir.take(280) + if (dailyTafsir.length > 280) "…" else ""
                    textSize = 13.5f
                    setTextColor(COLOR_TEXT)
                    setLineSpacing(0f, 1.38f)
                })
            }
            page.addView(reflectionSection, fullWidthParams())
        }

        // Compact clickable Reading Goal row (hidden cleanly when hide_gamification is true)
        if (!preferences.getBoolean(LibraryAndLearningHelper.PREF_HIDE_GAMIFICATION, false)) {
            val goalCard = homeSurface().apply {
                isClickable = true
                isFocusable = true
                minimumHeight = dp(48)
                background = rippleRounded(if (isDarkTheme) 0xFF142521.toInt() else COLOR_SURFACE_ALT, 16, null, if (isDarkTheme) 0x443C8C70 else 0x223C8C70)
                contentDescription = "Open Journey"
                setOnClickListener { showTab(TAB_STATS) }
            }
            val dailyCount = dailyReadKeys().size
            val (streak, _) = readingStreaks()
            val goalTop = horizontalActions()
            goalTop.addView(TextView(this).apply {
                text = "Reading goal"
                textSize = 14f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(COLOR_TEXT)
            }, LinearLayout.LayoutParams(0, -2, 1f))
            goalTop.addView(TextView(this).apply {
                text = "${dailyCount.coerceAtMost(3)} / 3 · ${streak}d  "
                textSize = 12f
                setTextColor(COLOR_SECONDARY)
            })
            goalTop.addView(TextView(this).apply {
                text = "Journey ›"
                textSize = 12.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(COLOR_ACCENT)
            })
            goalCard.addView(goalTop)
            goalCard.addView(ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 3
                progress = dailyCount.coerceAtMost(3)
                progressTintList = android.content.res.ColorStateList.valueOf(COLOR_ACCENT)
                progressBackgroundTintList = android.content.res.ColorStateList.valueOf(COLOR_BORDER)
            }, LinearLayout.LayoutParams(-1, dp(5)).apply { topMargin = dp(8) })
            page.addView(goalCard, fullWidthParams().apply { topMargin = dp(6) })
        }

        // Prayer schedule card with fixed Isha -> tomorrow's Fajr progress bar
        val prayerSurface = homeSurface()
        val events = PrayerSchedule.events(this, now).orEmpty()
        val tomorrow = Calendar.getInstance().apply { time = now; add(Calendar.DAY_OF_YEAR, 1) }.time
        val tomorrowFajr = PrayerSchedule.events(this, tomorrow)?.firstOrNull { it.name == "Fajr" }?.time
        val next = PrayerSchedule.next(this)
        val current = events.filter { !it.time.after(now) }.maxByOrNull { it.time.time }
        val prayerTop = horizontalActions()
        prayerTop.addView(TextView(this).apply {
            text = next?.let { TimeNumerals.format(this@MainActivity, it.time) } ?: "Prayer times"
            textSize = 20f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(COLOR_TEXT)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        prayerTop.addView(TextView(this).apply {
            text = next?.name ?: "Set a location"
            textSize = 14f
            setTextColor(COLOR_SECONDARY)
            gravity = Gravity.END
        })
        prayerSurface.addView(prayerTop)
        val prayerLine = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(4))
            contentDescription = "Prayer time progress infographic"
        }
        listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha").forEach { name ->
            val event = events.firstOrNull { it.name == name }
            val followingTime = events.firstOrNull { it.time.after(event?.time ?: Date(0)) }?.time
                ?: if (name == "Isha") tomorrowFajr else null
            val percent = prayerProgressPercent(event?.time, followingTime, now)
            val segment = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
            segment.addView(ProgressBar(this@MainActivity, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100
                progress = percent
                progressTintList = android.content.res.ColorStateList.valueOf(if (percent > 0) COLOR_ACCENT else COLOR_BORDER)
                progressBackgroundTintList = android.content.res.ColorStateList.valueOf(if (isDarkTheme) 0xFF243C38.toInt() else 0xFFDCE8E1.toInt())
                contentDescription = "$name progress $percent percent"
            }, LinearLayout.LayoutParams(-1, dp(7)).apply { leftMargin = dp(3); rightMargin = dp(3) })
            segment.addView(TextView(this@MainActivity).apply {
                text = name
                textSize = 10f
                gravity = Gravity.CENTER
                setTextColor(if (name == next?.name) COLOR_ACCENT else COLOR_SECONDARY)
            })
            prayerLine.addView(segment, LinearLayout.LayoutParams(0, dp(26), 1f))
        }
        prayerSurface.addView(prayerLine, fullWidthParams())
        prayerSurface.addView(TextView(this).apply {
            if (next != null) {
                text = prayerCountdown(next.time)
                textSize = 20f
                typeface = Typeface.create("monospace", Typeface.BOLD)
                setTextColor(COLOR_TEXT)
            } else {
                text = if (events.isEmpty()) "Set a location to calculate today’s prayers"
                    else "All calculated prayers have passed"
                textSize = 14f
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                setTextColor(COLOR_SECONDARY)
            }
            setPadding(0, dp(6), 0, dp(4))
        })
        prayerSurface.addView(TextView(this).apply {
            text = if (current != null) "Current prayer · ${current.name}" else "Prayer schedule"
            textSize = 13f
            setTextColor(COLOR_SECONDARY)
        })
        prayerSurface.setOnClickListener { showTab(TAB_PRAYER) }
        page.addView(prayerSurface, fullWidthParams().apply { topMargin = dp(8) })

        // Quick Access 8-tile grid (2x4 or 4x2 -> 2x4 clean for 360dp phones)
        page.addView(homeSectionLabel("Quick access"), fullWidthParams())
        val explore = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val tiles = listOf(
            Triple("Duas", R.drawable.ic_home_dua) { showTab(TAB_DUAS) },
            Triple("Topics", R.drawable.ic_home_topics) { showTab(TAB_TOPICS) },
            Triple("Dictionary", R.drawable.ic_home_dictionary) { showTab(TAB_DICTIONARY) },
            Triple("Prayer times", R.drawable.ic_home_prayer) { showTab(TAB_PRAYER) },
            Triple("Qibla", R.drawable.ic_home_prayer) { showTab(TAB_QIBLA) },
            Triple("Hijri calendar", R.drawable.ic_home_calendar) { showTab(TAB_CALENDAR) },
            Triple("Memorize", R.drawable.ic_nav_quran) { showTab(TAB_MEMORIZE) },
            Triple("Audio", R.drawable.ic_speaker_on) { showTab(TAB_AUDIO) }
        )
        tiles.chunked(2).forEach { chunk ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            chunk.forEach { (label, icon, action) ->
                row.addView(homeExploreTile(label, icon, action), LinearLayout.LayoutParams(0, dp(52), 1f).apply {
                    leftMargin = dp(3); rightMargin = dp(3); bottomMargin = dp(6)
                })
            }
            explore.addView(row, LinearLayout.LayoutParams(-1, dp(58)))
        }
        page.addView(explore, fullWidthParams())
    }

    private fun homeSurface(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(14), dp(16), dp(14))
        background = rounded(if (isDarkTheme) 0xFF142521.toInt() else COLOR_SURFACE_ALT, 16, null)
    }

    private fun homeSectionLabel(label: String): TextView = TextView(this).apply {
        text = label
        textSize = 13f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(COLOR_SECONDARY)
        setPadding(dp(2), dp(18), 0, dp(8))
    }

    private fun homeExploreTile(label: String, icon: Int, onClick: () -> Unit): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(48)
        setPadding(dp(12), 0, dp(10), 0)
        background = rippleRounded(COLOR_SURFACE, DesignRadius.SM, COLOR_BORDER, if (isDarkTheme) 0x443C8C70 else 0x223C8C70)
        isClickable = true
        isFocusable = true
        contentDescription = "Open $label"
        setOnClickListener { onClick() }
        addView(ImageView(this@MainActivity).apply {
            setImageResource(icon)
            imageTintList = android.content.res.ColorStateList.valueOf(COLOR_ACCENT)
            contentDescription = null
        }, LinearLayout.LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(10) })
        addView(TextView(this@MainActivity).apply {
            text = label
            textSize = 13.5f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(COLOR_TEXT)
        }, LinearLayout.LayoutParams(0, -2, 1f))
    }

    private fun renderHomeSearch(queryText: String, results: LinearLayout) {
        results.removeAllViews()
        val query = normalizeReaderSearch(queryText)
        if (query.isBlank()) {
            results.addView(caption("Type a word, ayah reference, topic, or occasion to search."))
            return
        }
        val quranMatches = catalog.filter { verse ->
            normalizeReaderSearch(listOf(verse.key, verse.reference, verse.surahName, verse.arabic,
                verse.transliteration, verse.english, malayalamTranslations[verse.key].orEmpty()).joinToString(" ")).contains(query)
        }.take(3)
        val duaMatches = duas.filter { dua ->
            normalizeReaderSearch(listOf(dua.category, dua.occasion, dua.arabic, dua.transliteration,
                dua.meaning, dua.sourceReference, dua.notes).joinToString(" ")).contains(query)
        }.take(3)
        val topicMatches = VerseTopicFilters.categories.filter { category ->
            normalizeReaderSearch("${category.label} ${category.tags.joinToString(" ")}").contains(query)
        }.take(3)
        val dictionaryMatches = catalog.asSequence().flatMap { verse -> verse.words.asSequence().map { word -> verse to word } }
            .filter { (verse, word) -> normalizeReaderSearch("${word.arabic} ${word.transliteration} ${word.gloss} ${verse.reference}").contains(query) }
            .take(3).toList()

        fun addGroup(title: String, matches: List<String>, onClick: (Int) -> Unit) {
            if (matches.isEmpty()) return
            results.addView(fieldLabel(title))
            matches.forEachIndexed { index, label ->
                results.addView(textButton(label) { onClick(index) }, fullWidthParams())
            }
        }
        addGroup("Qur’an", quranMatches.map { "${it.reference} · ${it.surahName}" }) { index -> openReaderAt(quranMatches[index]) }
        addGroup("Duas", duaMatches.map { "${it.category} · ${it.occasion}" }) {
            preferences.edit().putString("dua_search", queryText).apply(); showTab(TAB_DUAS)
        }
        addGroup("Topics", topicMatches.map { it.label }) {
            preferences.edit().putString("topics_query", queryText).apply(); showTab(TAB_TOPICS)
        }
        addGroup("Dictionary", dictionaryMatches.map { (_, word) -> "${word.transliteration} · ${word.gloss}" }) {
            preferences.edit().putString("dictionary_query", queryText).apply(); showTab(TAB_DICTIONARY)
        }
        if (results.childCount == 0) results.addView(caption("No results yet. Try a shorter search or an ayah reference like 2:255."))
    }

    private fun addHomeCascadeRow(
        parent: LinearLayout,
        icon: Int,
        title: String,
        description: String,
        actionLabel: String,
        onClick: () -> Unit
    ) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(72)
            setPadding(dp(4), dp(8), dp(4), dp(8))
            background = rippleRounded(Color.TRANSPARENT, 10, null, if (isDarkTheme) 0x332A6B5A else 0x222A6B5A)
            contentDescription = "$actionLabel. $description"
            setOnClickListener { onClick() }
        }
        row.addView(ImageView(this).apply {
            setImageResource(icon)
            imageTintList = android.content.res.ColorStateList.valueOf(COLOR_GREEN)
            contentDescription = null
        }, LinearLayout.LayoutParams(dp(42), dp(42)).apply { rightMargin = dp(12) })
        val copy = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        copy.addView(TextView(this).apply {
            text = title
            textSize = 16f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(COLOR_TEXT)
        })
        copy.addView(TextView(this).apply {
            text = description
            textSize = 13f
            setTextColor(COLOR_SECONDARY)
            maxLines = 2
        })
        row.addView(copy, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(TextView(this).apply {
            text = "›"
            textSize = 28f
            setTextColor(COLOR_GREEN)
            contentDescription = actionLabel
        }, LinearLayout.LayoutParams(dp(32), dp(48)))
        parent.addView(row, fullWidthParams())
    }

    private fun totalReadAyahs(): Int = preferences.getStringSet("read_ayah_keys", emptySet())?.size ?: 0

    private fun journeyXp(): Int = totalReadAyahs() * 10

    private fun journeyLevel(): Int = journeyXp() / 100 + 1

    private fun gameProgressCard(): LinearLayout {
        val xp = journeyXp()
        val level = journeyLevel()
        val intoLevel = xp % 100
        val (streak, _) = readingStreaks()
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(COLOR_SELECTED, DesignRadius.LG, COLOR_GAME_PURPLE)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            elevation = dp(1).toFloat()
        }
        val header = horizontalActions()
        header.addView(TextView(this).apply {
            text = "Reading level $level"
            textSize = 15f
            typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
            setTextColor(COLOR_GAME_PURPLE)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(TextView(this).apply {
            text = "${streak} day streak"
            textSize = 13f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(COLOR_GAME_GOLD)
            contentDescription = "Current reading streak: $streak days"
        })
        card.addView(header)
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = intoLevel
            progressTintList = android.content.res.ColorStateList.valueOf(COLOR_GAME_PURPLE)
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(COLOR_BORDER)
            contentDescription = "$intoLevel of 100 XP toward level ${level + 1}"
        }
        card.addView(bar, LinearLayout.LayoutParams(-1, dp(10)).apply { topMargin = dp(8); bottomMargin = dp(4) })
        card.addView(TextView(this).apply {
            text = "$intoLevel / 100 XP to Level ${level + 1} · ${totalReadAyahs()} ayahs read"
            textSize = 12f
            setTextColor(COLOR_TEXT)
        })
        return card
    }

    private fun gameQuestRow(title: String, value: String, complete: Boolean, color: Int): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(10), dp(8), dp(10), dp(8))
        background = rounded(if (complete) COLOR_SELECTED else COLOR_SURFACE_ALT, 12, color)
        addView(ImageView(this@MainActivity).apply {
            setImageResource(R.drawable.ic_game_quest)
            imageTintList = android.content.res.ColorStateList.valueOf(color)
            contentDescription = null
        }, LinearLayout.LayoutParams(dp(24), dp(24)).apply { rightMargin = dp(8) })
        addView(TextView(this@MainActivity).apply {
            text = if (complete) "Complete · $title" else title
            textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(if (complete) COLOR_GREEN else COLOR_TEXT)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        addView(TextView(this@MainActivity).apply {
            text = value
            textSize = 13f
            typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
            setTextColor(color)
        })
    }

    private fun gameBadgeRow(expanded: Boolean = false): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val (streak, best) = readingStreaks()
        val badges = listOf(
            R.drawable.ic_game_badge_first to "First light",
            R.drawable.ic_game_badge_streak to "3-day spark",
            R.drawable.ic_game_badge_week to "Week warrior"
        )
        badges.forEach { (icon, label) ->
            val unlocked = when (label) { "First light" -> totalReadAyahs() >= 1; "3-day spark" -> streak >= 3; else -> best >= 7 }
            val badge = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(6), dp(6), dp(6), dp(6))
                contentDescription = if (unlocked) "Unlocked badge: $label" else "Locked badge"
                addView(ImageView(this@MainActivity).apply {
                    setImageResource(icon)
                    imageTintList = android.content.res.ColorStateList.valueOf(if (unlocked) COLOR_GAME_GOLD else COLOR_DISABLED)
                }, LinearLayout.LayoutParams(dp(24), dp(24)))
                addView(TextView(this@MainActivity).apply {
                    text = if (unlocked) label else "Locked"
                    textSize = if (expanded) 12f else 10f
                    gravity = Gravity.CENTER
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(if (unlocked) COLOR_GAME_GOLD else COLOR_DISABLED)
                })
            }
            addView(badge, LinearLayout.LayoutParams(0, if (expanded) dp(68) else dp(58), 1f))
        }
    }

    private fun buildWidgetsPage(page: LinearLayout) {
        addPageTitle(page, "Widgets", "Add a Qur’an ayah or prayer widget.")
        val verseCard = addCard(page, "Qur’an ayah", "Arabic, translation, and a new-ayah action.")
        verseCard.addView(widgetPreview("QURAN AYAH", "وَقُلْ رَبِّ زِدْنِي عِلْمًا", "And say: My Lord, increase me in knowledge.", "20:114", false))
        val verseSettings = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        addPreferenceSpinner(verseSettings, listOf("dark" to "Dark", "light" to "Light"), "verse_widget_style", "dark")
        lateinit var verseSettingsToggle: Button
        verseSettingsToggle = secondaryButton("Widget settings") {
            verseSettings.visibility = if (verseSettings.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            verseSettingsToggle.text = if (verseSettings.visibility == View.VISIBLE) "Hide settings" else "Widget settings"
        }
        verseCard.addView(verseSettingsToggle, fullWidthParams())
        verseCard.addView(verseSettings, fullWidthParams())
        verseCard.addView(primaryButton("Add Qur’an widget") { requestAddWidget() }, fullWidthParams())

        val prayerCard = addCard(page, "Prayer widgets", "Countdown or daily schedule.")
        val next = PrayerSchedule.next(this)
        prayerCard.addView(widgetPreview("NEXT PRAYER", next?.let { "${prayerGlyph(it.name)}  ${it.name}" } ?: "Set a location", next?.let { "${TimeNumerals.format(this, it.time)} · ${prayerCountdown(it.time)}" } ?: "Prayer times need a location", "Approximate countdown", true))
        val prayerSettings = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        addPreferenceSpinner(prayerSettings, listOf("dark" to "Dark", "light" to "Light"), "prayer_widget_style", "dark")
        addPreferenceSpinner(prayerSettings, listOf("compact" to "Compact", "expanded" to "Expanded"), "prayer_widget_size", "compact")
        addPreferenceSpinner(prayerSettings, listOf("countdown" to "Countdown", "time" to "Time only", "schedule" to "Full schedule"), "prayer_widget_variant", "countdown")
        lateinit var prayerSettingsToggle: Button
        prayerSettingsToggle = secondaryButton("Widget settings") {
            prayerSettings.visibility = if (prayerSettings.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            prayerSettingsToggle.text = if (prayerSettings.visibility == View.VISIBLE) "Hide settings" else "Widget settings"
        }
        prayerCard.addView(prayerSettingsToggle, fullWidthParams())
        prayerCard.addView(prayerSettings, fullWidthParams())
        prayerCard.addView(primaryButton("Add prayer widget") { requestAddPrayerWidget() }, fullWidthParams())
        page.addView(caption("Long-press the home screen → Widgets → Ayah on Unlock. Android controls final size; add more than one layout if you like."), fullWidthParams())
    }

    private fun widgetPreview(heading: String, title: String, detail: String, footer: String, prayer: Boolean): LinearLayout {
        val dark = if (prayer) preferences.getString("prayer_widget_style", "dark") != "light" else preferences.getString("verse_widget_style", "dark") != "light"
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = rounded(if (dark) COLOR_PRIMARY else COLOR_SURFACE_ALT, 18, if (dark) null else COLOR_BORDER)
            addView(TextView(this@MainActivity).apply { text = heading; textSize = 12f; letterSpacing = 0.08f; gravity = Gravity.CENTER; setTextColor(if (dark) COLOR_ON_PRIMARY else COLOR_ACCENT) })
            addView(TextView(this@MainActivity).apply { text = title; textSize = if (prayer) 23f else 20f; gravity = Gravity.CENTER; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); setTextColor(if (dark) COLOR_ON_PRIMARY else COLOR_PRIMARY); setPadding(0, dp(6), 0, dp(4)) })
            addView(TextView(this@MainActivity).apply { text = detail; textSize = 13f; gravity = Gravity.CENTER; setTextColor(if (dark) COLOR_ON_PRIMARY else COLOR_TEXT); setLineSpacing(0f, 1.1f) })
            addView(TextView(this@MainActivity).apply { text = footer; textSize = 12f; gravity = Gravity.CENTER; setTextColor(if (dark) COLOR_ON_PRIMARY else COLOR_SECONDARY); setPadding(0, dp(8), 0, 0) })
        }.also { it.layoutParams = LinearLayout.LayoutParams(-1, dp(if (prayer) 150 else 180)).apply { topMargin = dp(8); bottomMargin = dp(8) } }
    }

    private fun buildWallpaperPage(page: LinearLayout) {
        addPageTitle(page, "Wallpaper", "One ayah, quietly on screen")
        val wallpaperComponent = ComponentName(this, VerseWallpaperService::class.java)
        val activeWallpaper = runCatching { WallpaperManager.getInstance(this).wallpaperInfo?.component }.getOrNull()
        val wallpaperActive = activeWallpaper == wallpaperComponent
        val sample = currentMatches().firstOrNull() ?: catalog.firstOrNull()
        val color = AppearanceColors.wallpaperBackground(preferences)
        val contrast = AppearanceColors.primaryText(color)

        val stateRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(6), dp(2), dp(10))
        }
        stateRow.addView(View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (wallpaperActive) COLOR_GREEN else COLOR_SECONDARY)
            }
        }, LinearLayout.LayoutParams(dp(8), dp(8)).apply { marginEnd = dp(8) })
        stateRow.addView(TextView(this).apply {
            text = if (wallpaperActive) "Wallpaper active" else "Ready to preview"
            textSize = 13f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(if (wallpaperActive) COLOR_GREEN else COLOR_SECONDARY)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        page.addView(stateRow, fullWidthParams())

        if (sample != null) page.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(24), dp(20), dp(24))
            background = rounded(color, DesignRadius.LG, COLOR_BORDER)
            contentDescription = "Wallpaper preview"
            addView(TextView(this@MainActivity).apply {
                text = sample.arabic
                textSize = 26f
                gravity = Gravity.CENTER
                textDirection = View.TEXT_DIRECTION_RTL
                setTextColor(contrast)
                setLineSpacing(0f, 1.6f)
                includeFontPadding = true
                setPadding(0, 0, 0, dp(12))
            })
            if (preferences.getBoolean("show_translation", true)) addView(TextView(this@MainActivity).apply {
                text = displayTranslation(sample)
                textSize = 15f
                gravity = Gravity.CENTER
                setTextColor(contrast)
                setLineSpacing(0f, 1.3f)
            })
            if (preferences.getBoolean("show_reference", true)) addView(TextView(this@MainActivity).apply {
                text = sample.reference
                textSize = 12f
                gravity = Gravity.CENTER
                setTextColor(contrast)
                setPadding(0, dp(10), 0, 0)
            })
        }, fullWidthParams().apply { bottomMargin = dp(12) })

        page.addView(primaryButton(if (wallpaperActive) "Preview wallpaper" else "Preview and set wallpaper") { openWallpaperPreview() }, fullWidthParams())
        page.addView(caption(if (wallpaperActive) "Android controls whether it appears on the home screen, lock screen, or both." else "Preview first, then confirm Set wallpaper in Android."), fullWidthParams().apply { topMargin = dp(4); bottomMargin = dp(14) })

        // Grouped controls surface (single card, hairline dividers, zero nested cards)
        val controlsGroup = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(COLOR_SURFACE, DesignRadius.LG, COLOR_BORDER)
            setPadding(dp(10), dp(4), dp(10), dp(4))
        }
        var expandedWallpaperPanel: View? = null
        fun toggleWallpaperPanel(panel: View) {
            val shouldOpen = panel.visibility != View.VISIBLE
            expandedWallpaperPanel?.visibility = View.GONE
            expandedWallpaperPanel = if (shouldOpen) panel else null
            panel.visibility = if (shouldOpen) View.VISIBLE else View.GONE
        }
        fun addControlDivider() {
            controlsGroup.addView(View(this).apply {
                setBackgroundColor(COLOR_BORDER)
            }, LinearLayout.LayoutParams(-1, dp(1)).apply {
                marginStart = dp(10)
                marginEnd = dp(10)
            })
        }

        val rotationOptions = listOf(
            0 to "On each screen wake",
            5 to "Every 5 minutes",
            15 to "Every 15 minutes",
            30 to "Every 30 minutes",
            60 to "Every hour",
            180 to "Every 3 hours",
            360 to "Every 6 hours",
            720 to "Every 12 hours",
            1440 to "Once a day",
            10080 to "Once a week"
        )
        var currentInterval = preferences.getInt("refresh_interval_minutes", 0)
        fun rotationLabel(minutes: Int): String =
            rotationOptions.firstOrNull { it.first == minutes }?.second
                ?: if (minutes == 1) "Every minute" else "Every $minutes minutes"

        val rotationPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(10), dp(6), dp(10), dp(12))
        }
        lateinit var rotationRow: LinearLayout
        lateinit var rotationDetailView: TextView
        val rotationButtons = LinkedHashMap<Int, Button>()
        fun updateRotationChips() {
            rotationButtons.forEach { (minutes, btn) ->
                val selected = currentInterval == minutes
                btn.setTextColor(if (selected) COLOR_ON_PRIMARY else COLOR_TEXT)
                btn.typeface = Typeface.create(if (selected) "sans-serif-medium" else "sans-serif", Typeface.NORMAL)
                btn.background = rippleRounded(
                    if (selected) COLOR_PRIMARY else COLOR_SURFACE_ALT,
                    DesignRadius.SM,
                    null
                )
                btn.contentDescription = "Refresh ayah ${rotationOptions.first { it.first == minutes }.second}${if (selected) ", selected" else ""}"
            }
            rotationDetailView.text = rotationLabel(currentInterval)
            rotationRow.contentDescription = "Rotation. ${rotationLabel(currentInterval)}"
        }
        rotationRow = wallpaperControlRow(R.drawable.ic_home_calendar, "Rotation", rotationLabel(currentInterval)) {
            toggleWallpaperPanel(rotationPanel)
        }
        rotationDetailView = ((rotationRow.getChildAt(1) as LinearLayout).getChildAt(1) as TextView)
        rotationPanel.addView(caption("Choose how often your wallpaper shows a new ayah.").apply {
            setPadding(0, 0, 0, dp(8))
        })
        rotationOptions.chunked(2).forEach { pair ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            pair.forEachIndexed { idx, (minutes, label) ->
                val btn = Button(this).apply {
                    text = label
                    isAllCaps = false
                    textSize = 12.5f
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    elevation = 0f
                    stateListAnimator = null
                    minHeight = dp(48)
                    minimumHeight = dp(48)
                    setPadding(dp(8), 0, dp(8), 0)
                    setOnClickListener {
                        currentInterval = minutes
                        preferences.edit()
                            .putInt("refresh_interval_minutes", minutes)
                            .putBoolean("force_refresh", true)
                            .apply()
                        updateRotationChips()
                        Toast.makeText(this@MainActivity, "Refresh set: $label", Toast.LENGTH_SHORT).show()
                    }
                }
                rotationButtons[minutes] = btn
                row.addView(btn, LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                    if (idx > 0) marginStart = dp(6)
                })
            }
            rotationPanel.addView(row, fullWidthParams().apply { bottomMargin = dp(6) })
        }
        updateRotationChips()
        controlsGroup.addView(rotationRow, fullWidthParams())
        controlsGroup.addView(rotationPanel, fullWidthParams())

        addControlDivider()
        val filterPanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE; setPadding(dp(10), dp(6), dp(10), dp(12)) }
        val topicOptions = listOf("all" to "All ayahs") + VerseTopicFilters.categories.map { it.id to it.label }
        val topicSpinner = spinner(topicOptions.map { it.second }, topicOptions.indexOfFirst { it.first == activeTopic() }.coerceAtLeast(0))
        val summary = caption("").apply { setTextColor(COLOR_GREEN) }
        val examples = caption("")
        val surahButton = secondaryButton(surahButtonLabel()) { }
        surahButton.contentDescription = "Choose Surahs. ${surahButtonLabel()}"
        surahButton.setOnClickListener {
            showSurahPicker {
                surahButton.text = surahButtonLabel()
                updateSelectionSummary(summary, examples)
                topicSpinner.adapter = topicAdapter(topicOptions, selectedSurahsOrAll())
                topicSpinner.setSelection(topicOptions.indexOfFirst { it.first == activeTopic() }.coerceAtLeast(0))
            }
        }
        filterPanel.addView(fieldLabel("Topic")); filterPanel.addView(topicSpinner)
        filterPanel.addView(fieldLabel("Surahs")); filterPanel.addView(surahButton, fullWidthParams())
        filterPanel.addView(summary); filterPanel.addView(examples)
        controlsGroup.addView(wallpaperControlRow(R.drawable.ic_home_topics, "Content filter", "Topics and Surahs") {
            toggleWallpaperPanel(filterPanel)
        }, fullWidthParams())
        controlsGroup.addView(filterPanel, fullWidthParams())
        updateSelectionSummary(summary, examples)
        topicSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            private var first = true
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (first) { first = false; return }
                if (applyFilters(topicOptions[position].first, selectedSurahsOrAll())) updateSelectionSummary(summary, examples)
            }
        }

        addControlDivider()
        controlsGroup.addView(wallpaperControlRow(R.drawable.ic_ayah_save, "Favorites", "${favoriteKeys().size} saved ayahs") { showTab(TAB_SAVED) })

        addControlDivider()
        val contentPanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE; setPadding(dp(10), dp(6), dp(10), dp(12)) }
        contentPanel.addView(settingToggle("Arabic verse", "show_arabic", true))
        contentPanel.addView(settingToggle("Ayah translation", "show_translation", true))
        contentPanel.addView(settingToggle("Word-by-word cards", "show_words", true))
        contentPanel.addView(settingToggle("Ayah tafsir (English Mukhtasar)", "show_context", true))
        contentPanel.addView(settingToggle("Surah and ayah reference", "show_reference", true))
        contentPanel.addView(settingToggle("Minimal layout", "minimal_layout", false))
        contentPanel.addView(settingToggle("Auto-page long translations", "ayah_carousel", true))
        controlsGroup.addView(wallpaperControlRow(R.drawable.ic_nav_quran, "Content", "Arabic, translation, tafsir, and reference") { toggleWallpaperPanel(contentPanel) })
        controlsGroup.addView(contentPanel, fullWidthParams())

        addControlDivider()
        val appearancePanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE; setPadding(dp(10), dp(6), dp(10), dp(12)) }
        addWallpaperColorControls(appearancePanel)
        appearancePanel.addView(fieldLabel("General app and Latin-text font"))
        addPreferenceSpinner(appearancePanel, listOf("sans" to "Sans-serif", "serif" to "Serif", "monospace" to "Monospace"), "general_font_family", "sans")
        controlsGroup.addView(wallpaperControlRow(R.drawable.ic_nav_library, "Appearance", "Color, contrast, and font") { toggleWallpaperPanel(appearancePanel) })
        controlsGroup.addView(appearancePanel, fullWidthParams())

        addControlDivider()
        val advancedPanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE; setPadding(dp(10), dp(6), dp(10), dp(12)) }
        advancedPanel.addView(fieldLabel("Clock"))
        advancedPanel.addView(caption("Optional; Android controls its lock-screen clock."))
        advancedPanel.addView(settingToggle("Show time on wallpaper", "show_wallpaper_clock", false))
        advancedPanel.addView(timeNumeralSpinner())
        advancedPanel.addView(View(this).apply { setBackgroundColor(COLOR_BORDER) },
            LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(10); bottomMargin = dp(6) })
        advancedPanel.addView(fieldLabel("Accessibility"))
        advancedPanel.addView(caption("Text scale and motion."))
        advancedPanel.addView(wallpaperTextScaleSpinner())
        advancedPanel.addView(settingToggle("Stronger text contrast", "wallpaper_high_contrast", false))
        advancedPanel.addView(settingToggle("Reduced motion", "wallpaper_reduced_motion", false))
        advancedPanel.addView(secondaryButton("Preview readability") { openWallpaperPreview() }, fullWidthParams())
        controlsGroup.addView(wallpaperControlRow(R.drawable.ic_nav_more, "Advanced", "Clock and accessibility") { toggleWallpaperPanel(advancedPanel) })
        controlsGroup.addView(advancedPanel, fullWidthParams())

        page.addView(controlsGroup, fullWidthParams())
    }

    private fun wallpaperControlRow(iconRes: Int, title: String, detail: String, onClick: () -> Unit): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(60)
        setPadding(dp(8), dp(8), dp(6), dp(8))
        background = rippleRounded(Color.TRANSPARENT, DesignRadius.SM, null, if (isDarkTheme) 0x332A6B5A else 0x222A6B5A)
        isClickable = true; isFocusable = true
        contentDescription = "$title. $detail"
        setOnClickListener { onClick() }
        addView(ImageView(this@MainActivity).apply {
            setImageResource(iconRes)
            imageTintList = android.content.res.ColorStateList.valueOf(COLOR_ACCENT)
            contentDescription = null
        }, LinearLayout.LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(12) })
        addView(LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL
            addView(TextView(this@MainActivity).apply { text = title; textSize = 15f; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); setTextColor(COLOR_TEXT) })
            addView(TextView(this@MainActivity).apply { text = detail; textSize = 12f; setTextColor(COLOR_SECONDARY) })
        }, LinearLayout.LayoutParams(0, -2, 1f))
        addView(TextView(this@MainActivity).apply { text = "›"; textSize = 22f; gravity = Gravity.CENTER; setTextColor(COLOR_SECONDARY) }, LinearLayout.LayoutParams(dp(24), dp(48)))
    }

    private fun showInlinePanel(title: String, panel: View) {
        AlertDialog.Builder(this).setTitle(title).setView(panel).setNegativeButton("Done", null).show()
    }

    private fun addWallpaperColorControls(parent: LinearLayout) {
        val custom = preferences.getInt(AppearanceColors.PREFERENCE_KEY, AppearanceColors.NO_CUSTOM_COLOR)
        val current = if (preferences.getString(AppearanceColors.PRESET_KEY, null) != null) AppearanceColors.wallpaperBackground(preferences) else custom.takeIf { AppearanceColors.isOpaque(it) } ?: AppearanceColors.wallpaperBackground(preferences)
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        row.addView(TextView(this).apply { text = "Background"; textSize = 14f; setTextColor(COLOR_SECONDARY) }, LinearLayout.LayoutParams(0, dp(48), 1f))
        row.addView(colorChip(current, "Current wallpaper color") { showCustomWallpaperColorDialog() }, LinearLayout.LayoutParams(dp(44), dp(44)).apply { leftMargin = dp(6) })
        row.addView(textButton("Choose") { showCustomWallpaperColorDialog() }, LinearLayout.LayoutParams(dp(82), dp(48)))
        parent.addView(row, fullWidthParams())
        val swatches = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        AppearanceColors.standardColors.take(7).forEach { standard ->
            swatches.addView(colorChip(standard.color, "Use ${standard.label} wallpaper color") { applyStandardWallpaperColor(standard) }, LinearLayout.LayoutParams(dp(42), dp(42)).apply { rightMargin = dp(8) })
        }
        parent.addView(swatches, fullWidthParams())
        parent.addView(caption("Text contrast follows the background automatically."))
    }

    private fun colorChip(color: Int, description: String, onClick: () -> Unit): TextView = TextView(this).apply {
        text = ""
        background = rippleRounded(color, 21, if (color == COLOR_BACKGROUND) COLOR_BORDER else null, 0x33444444)
        isClickable = true
        isFocusable = true
        contentDescription = description
        setOnClickListener { onClick() }
    }

    private fun showCustomWallpaperColorDialog() {
        showHexColorDialog("Wallpaper background", AppearanceColors.toHex(AppearanceColors.wallpaperBackground(preferences))) { color ->
            preferences.edit().remove(AppearanceColors.PRESET_KEY).putInt(AppearanceColors.PREFERENCE_KEY, color).putString("theme", if (AppearanceColors.isLight(color)) "white" else "black").putBoolean("force_refresh", true).apply()
            showTab(TAB_WALLPAPER)
        }
    }

    private fun showHexColorDialog(title: String, initial: String, onApply: (Int) -> Unit) {
        val input = EditText(this).apply {
            hint = "#RRGGBB"
            setText(initial)
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        AlertDialog.Builder(this).setTitle(title).setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Apply") { _, _ ->
                val color = AppearanceColors.parseHex(input.text.toString())
                if (color == null) Toast.makeText(this, "Use a color like #89D5B5", Toast.LENGTH_SHORT).show() else onApply(color)
            }.show()
    }

    private fun applyStandardWallpaperColor(standard: AppearanceColors.StandardColor) {
        preferences.edit().putString(AppearanceColors.PRESET_KEY, standard.key).remove(AppearanceColors.PREFERENCE_KEY)
            .putString("theme", if (AppearanceColors.isLight(standard.color)) "white" else "black").putBoolean("force_refresh", true).apply()
        showTab(TAB_WALLPAPER)
    }
    private fun buildMorePage(page: LinearLayout) {
        addPageTitle(page, "More", "Tools, prayer, and appearance")

        fun groupedCard(title: String, builder: (LinearLayout) -> Unit) {
            page.addView(compactSectionLabel(title), fullWidthParams())
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = rounded(COLOR_SURFACE, DesignRadius.LG, COLOR_BORDER)
                setPadding(dp(8), dp(6), dp(8), dp(6))
            }
            builder(card)
            page.addView(card, fullWidthParams())
        }

        fun addGroupedRoute(card: LinearLayout, title: String, detail: String, route: String, showDivider: Boolean = true) {
            if (showDivider && card.childCount > 0) {
                card.addView(View(this).apply { setBackgroundColor(COLOR_BORDER) },
                    LinearLayout.LayoutParams(-1, dp(1)).apply { marginStart = dp(10); marginEnd = dp(10) })
            }
            card.addView(compactRouteRow(title, detail, route), fullWidthParams())
        }

        groupedCard("Journey") { card ->
            addGroupedRoute(card, "Reading progress", "Goals, streaks, and badges", TAB_STATS, showDivider = false)
        }

        groupedCard("Learn") { card ->
            addGroupedRoute(card, "Memorize", "Local spaced-repetition Hifz practice", TAB_MEMORIZE, showDivider = false)
            addGroupedRoute(card, "Audio", "Surah-level recitation and offline downloads", TAB_AUDIO)
        }

        groupedCard("Read & Reflect") { card ->
            addGroupedRoute(card, "Topics", "Browse related ayahs", TAB_TOPICS)
            addGroupedRoute(card, "Dictionary", "Arabic words and glosses", TAB_DICTIONARY)
            addGroupedRoute(card, "Duas & Zikr", "Curated supplications and sources", TAB_DUAS)
            addGroupedRoute(card, "Calendar", "Hijri dates and observances", TAB_CALENDAR)
        }

        groupedCard("Prayer") { card ->
            addGroupedRoute(card, "Prayer times", "Schedule, reminders, and settings", TAB_PRAYER)
            addGroupedRoute(card, "Qibla compass", "Direction from your saved location", TAB_QIBLA)
        }

        page.addView(compactSectionLabel("Personalize"), fullWidthParams())

        val appearanceCard = addCard(page, "Appearance", "Choose light or dark mode and reading palette.", showSubtitleInline = true)
        appearanceCard.addView(fieldLabel("Theme mode"))
        val activeMode = resolvedTheme.mode
        val modeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(COLOR_SURFACE_ALT, DesignRadius.MD, null)
            setPadding(dp(3), dp(3), dp(3), dp(3))
        }
        DesignTokens.AppThemeMode.values().forEachIndexed { index, mode ->
            val selected = activeMode == mode
            val chip = Button(this).apply {
                text = mode.label
                isAllCaps = false
                textSize = 13f
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                typeface = Typeface.create(if (selected) "sans-serif-medium" else "sans-serif", Typeface.NORMAL)
                setTextColor(if (selected) COLOR_ON_PRIMARY else COLOR_SECONDARY)
                background = rippleRounded(
                    if (selected) COLOR_PRIMARY else Color.TRANSPARENT,
                    DesignRadius.SM,
                    null
                )
                minHeight = dp(48)
                minimumHeight = dp(48)
                stateListAnimator = null
                elevation = 0f
                contentDescription = "Theme mode: ${mode.label}${if (selected) ", selected" else ""}"
                setOnClickListener {
                    if (preferences.getString(DesignTokens.PREF_THEME_MODE, null) != mode.key) {
                        preferences.edit().putString(DesignTokens.PREF_THEME_MODE, mode.key).apply()
                        recreate()
                    }
                }
            }
            modeRow.addView(chip, LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                if (index > 0) marginStart = dp(3)
            })
        }
        appearanceCard.addView(modeRow, fullWidthParams())

        appearanceCard.addView(fieldLabel("Theme palette"))
        val activePalette = resolvedTheme.palette
        val paletteGrid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        DesignTokens.AppThemePalette.values().toList().chunked(2).forEach { pair ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            pair.forEachIndexed { index, palette ->
                val selected = activePalette == palette
                val chip = Button(this).apply {
                    text = palette.label
                    isAllCaps = false
                    textSize = 13f
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    typeface = Typeface.create(if (selected) "sans-serif-medium" else "sans-serif", Typeface.NORMAL)
                    setTextColor(if (selected) COLOR_ON_PRIMARY else COLOR_TEXT)
                    background = rippleRounded(
                        if (selected) COLOR_PRIMARY else COLOR_SURFACE_ALT,
                        DesignRadius.SM,
                        null
                    )
                    minHeight = dp(48)
                    minimumHeight = dp(48)
                    stateListAnimator = null
                    elevation = 0f
                    contentDescription = "Theme palette: ${palette.label}${if (selected) ", selected" else ""}"
                    setOnClickListener {
                        val editor = preferences.edit().putString(DesignTokens.PREF_THEME_PALETTE, palette.key)
                        if (palette.darkOnly && resolvedTheme.mode == DesignTokens.AppThemeMode.LIGHT) {
                            editor.putString(DesignTokens.PREF_THEME_MODE, DesignTokens.AppThemeMode.DARK.key)
                        }
                        editor.apply()
                        recreate()
                    }
                }
                row.addView(chip, LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                    if (index > 0) marginStart = dp(6)
                })
            }
            paletteGrid.addView(row, fullWidthParams().apply { topMargin = dp(4) })
        }
        appearanceCard.addView(paletteGrid, fullWidthParams())
        appearanceCard.addView(caption("Midnight is dark-only; it pairs with Contemporary Light when following system light mode."))

        val languageCard = addCard(page, "Language", "Interface labels and Qur’an translation are configured separately.", showSubtitleInline = true)
        languageCard.addView(fieldLabel("Interface language"))
        languageCard.addView(interfaceLanguageSpinner(), fullWidthParams())
        languageCard.addView(caption("Malayalam interface covers common labels; some screens remain in English."))
        languageCard.addView(fieldLabel("Qur’an translation"))
        languageCard.addView(translationLanguageSpinner { showTab(TAB_MORE) }, fullWidthParams())

        val displayCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(COLOR_SURFACE, DesignRadius.LG, COLOR_BORDER)
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        addGroupedRoute(displayCard, "Wallpaper", "Live ayah display, rotation, and style", TAB_WALLPAPER)
        addGroupedRoute(displayCard, "Widgets", "Home-screen verse and prayer widgets", TAB_WIDGETS)
        page.addView(displayCard, fullWidthParams())

        groupedCard("About & Data") { card ->
            addGroupedRoute(card, "Backup", "Export or import saved data", TAB_BACKUP)
            addGroupedRoute(card, "About Ayah on Unlock", "Sources, licenses, and credits", TAB_ABOUT)
        }
    }

    private fun compactSectionLabel(label: String): TextView = TextView(this).apply {
        text = label.uppercase(Locale.US)
        textSize = 12f
        letterSpacing = 0.08f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(COLOR_SECONDARY)
        setPadding(0, dp(18), 0, dp(5))
    }

    private fun compactRouteRow(title: String, detail: String, route: String, onClick: (() -> Unit)? = null): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(58)
        background = rippleRounded(Color.TRANSPARENT, DesignRadius.SM, null, if (isDarkTheme) 0x332A6B5A else 0x222A6B5A)
        isClickable = true
        isFocusable = true
        setPadding(dp(10), dp(8), dp(8), dp(8))
        setOnClickListener { (onClick ?: { showTab(route) })() }
        val textColumn = LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(this@MainActivity).apply {
                text = title
                textSize = 15f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(COLOR_TEXT)
            })
            addView(TextView(this@MainActivity).apply {
                text = detail
                textSize = 12f
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                setTextColor(COLOR_SECONDARY)
                setPadding(0, dp(2), 0, 0)
            })
        }
        addView(textColumn, LinearLayout.LayoutParams(0, -2, 1f))
        addView(TextView(this@MainActivity).apply {
            text = "›"
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(COLOR_DISABLED)
        }, LinearLayout.LayoutParams(dp(28), dp(48)))
    }

    private fun playSurahAndOpenAudio(surahNumber: Int) {
        val surahName = catalog.firstOrNull { it.chapterNumber == surahNumber }?.surahName.orEmpty()
        val reciterId = preferences.getString("audio_reciter_id", AudioCatalog.DEFAULT_RECITER_ID)
            ?: AudioCatalog.DEFAULT_RECITER_ID
        preferences.edit().putInt("audio_surah_number", surahNumber.coerceIn(1, 114)).apply()
        AudioPlaybackService.playSurah(this, reciterId, surahNumber.coerceIn(1, 114), surahName)
        showTab(TAB_AUDIO, restoreSavedScroll = false)
    }

    private fun buildMemorizePage(page: LinearLayout) {
        val ds = dataset ?: return
        addPageTitle(page, "Memorize", "Track local Hifz practice and spaced-repetition reviews.")
        page.addView(
            MemorizationController.buildMemorizationView(
                context = this,
                dataset = ds,
                userDataStore = userDataStore,
                colors = themeColors,
                malayalamTypeface = malayalamTypeface,
                onPlaySurah = { surah -> playSurahAndOpenAudio(surah) },
                onToast = { message -> Toast.makeText(this, message, Toast.LENGTH_SHORT).show() }
            ),
            fullWidthParams()
        )
    }

    private fun buildAudioPage(page: LinearLayout) {
        addPageTitle(page, "Audio", "Surah-level recitation and selective offline downloads.")
        page.addView(caption(AudioCatalog.SURAH_ONLY_DISCLOSURE), fullWidthParams())

        var selectedReciterId = preferences.getString("audio_reciter_id", AudioCatalog.DEFAULT_RECITER_ID)
            ?: AudioCatalog.DEFAULT_RECITER_ID
        var selectedSurah = preferences.getInt("audio_surah_number", 1).coerceIn(1, 114)
        val surahNamesByNum = catalog.groupBy { it.chapterNumber }.mapValues { it.value.first().surahName }
        val surahList = (1..114).toList()

        val controlsCard = addCard(page, "Recitation player", "Choose a reciter and Surah to stream or play offline.")
        controlsCard.addView(fieldLabel("Reciter"))
        val reciterLabels = AudioCatalog.reciters.map { "${it.name} (${it.style})" }
        val reciterIndex = AudioCatalog.reciters.indexOfFirst { it.id == selectedReciterId }.coerceAtLeast(0)
        val reciterSpinner = spinner(reciterLabels, reciterIndex)
        controlsCard.addView(reciterSpinner, fullWidthParams())
        val reciterMeta = caption(AudioCatalog.reciterById(selectedReciterId).let { "${it.sourceAttribution} · ${it.licenseNote}" })
        controlsCard.addView(reciterMeta, fullWidthParams())

        controlsCard.addView(fieldLabel("Surah"))
        val surahLabels = surahList.map { n -> "$n. ${surahNamesByNum[n] ?: "Surah $n"}" }
        val surahSpinner = spinner(surahLabels, (selectedSurah - 1).coerceIn(0, 113))
        controlsCard.addView(surahSpinner, fullWidthParams())

        val statusView = TextView(this).apply {
            textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(COLOR_ACCENT)
            setPadding(0, dp(8), 0, dp(6))
        }
        controlsCard.addView(statusView)

        val primaryControls = horizontalActions()
        val prevBtn = secondaryButton("Prev Surah") {
            selectedSurah = if (selectedSurah <= 1) 114 else selectedSurah - 1
            preferences.edit().putInt("audio_surah_number", selectedSurah).apply()
            surahSpinner.setSelection(selectedSurah - 1)
            AudioPlaybackService.previousSurah(this)
        }
        lateinit var playPauseBtn: Button
        playPauseBtn = primaryButton("Play") {
            val snap = AudioPlaybackService.currentSnapshot()
            val sameTrack = snap.reciterId == selectedReciterId && snap.surahNumber == selectedSurah
            if (sameTrack && (snap.isPlaying || snap.isBuffering)) {
                AudioPlaybackService.togglePlayPause(this)
            } else {
                AudioPlaybackService.playSurah(
                    this,
                    selectedReciterId,
                    selectedSurah,
                    surahNamesByNum[selectedSurah] ?: "Surah $selectedSurah"
                )
            }
        }
        val nextBtn = secondaryButton("Next Surah") {
            selectedSurah = if (selectedSurah >= 114) 1 else selectedSurah + 1
            preferences.edit().putInt("audio_surah_number", selectedSurah).apply()
            surahSpinner.setSelection(selectedSurah - 1)
            AudioPlaybackService.nextSurah(this)
        }
        primaryControls.addView(prevBtn, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(4) })
        primaryControls.addView(playPauseBtn, LinearLayout.LayoutParams(0, dp(48), 1.1f).apply { marginEnd = dp(4) })
        primaryControls.addView(nextBtn, LinearLayout.LayoutParams(0, dp(48), 1f))
        controlsCard.addView(primaryControls, fullWidthParams())

        val repeatCheck = CheckBox(this).apply {
            text = "Repeat Surah"
            textSize = 14f
            setTextColor(COLOR_TEXT)
            minHeight = dp(48)
            isChecked = AudioPlaybackService.currentSnapshot().repeatSurah
            setOnCheckedChangeListener { _, checked ->
                AudioPlaybackService.setRepeatSurah(this@MainActivity, checked)
            }
        }
        controlsCard.addView(repeatCheck)

        controlsCard.addView(fieldLabel("Playback speed"))
        val speedRow = horizontalActions().apply {
            background = rounded(COLOR_SURFACE_ALT, DesignRadius.MD, null)
            setPadding(dp(3), dp(3), dp(3), dp(3))
        }
        val speedButtons = LinkedHashMap<Float, Button>()
        fun updateSpeedChips(activeSpeed: Float) {
            speedButtons.forEach { (speed, btn) ->
                val selected = kotlin.math.abs(speed - activeSpeed) < 0.01f
                btn.setTextColor(if (selected) COLOR_ON_PRIMARY else COLOR_SECONDARY)
                btn.typeface = Typeface.create(if (selected) "sans-serif-medium" else "sans-serif", Typeface.NORMAL)
                btn.background = rippleRounded(
                    if (selected) COLOR_PRIMARY else Color.TRANSPARENT,
                    DesignRadius.SM,
                    null
                )
            }
        }
        AudioCatalog.playbackSpeeds.forEachIndexed { idx, speed ->
            val btn = Button(this).apply {
                text = "${speed}x"
                isAllCaps = false
                textSize = 12f
                elevation = 0f
                stateListAnimator = null
                minHeight = dp(48)
                minimumHeight = dp(48)
                setOnClickListener {
                    AudioPlaybackService.setPlaybackSpeed(this@MainActivity, speed)
                    updateSpeedChips(speed)
                }
            }
            speedButtons[speed] = btn
            speedRow.addView(btn, LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                if (idx > 0) marginStart = dp(3)
            })
        }
        updateSpeedChips(AudioPlaybackService.currentSnapshot().playbackSpeed)
        controlsCard.addView(speedRow, fullWidthParams())

        // Offline downloads card
        val downloadsCard = addCard(page, "Offline downloads", "Downloads are strictly user-initiated per Surah.")
        val sizeSummary = caption("")
        downloadsCard.addView(sizeSummary)
        val downloadProgressText = caption("")
        downloadsCard.addView(downloadProgressText)
        val selectedDownloadActions = horizontalActions()
        val downloadListHost = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        fun refreshDownloadsUi() {
            val totalBytes = AudioCatalog.downloadedSizeBytes(filesDir, selectedReciterId)
            val downloadedNums = AudioCatalog.downloadedSurahNumbers(filesDir, selectedReciterId)
            sizeSummary.text = "Stored for ${AudioCatalog.reciterById(selectedReciterId).name}: ${AudioCatalog.formatBytes(totalBytes)} (${downloadedNums.size} Surahs)"
            selectedDownloadActions.removeAllViews()
            val isDownloaded = AudioCatalog.isSurahDownloaded(filesDir, selectedReciterId, selectedSurah)
            val isBusy = AudioDownloadManager.isDownloading(selectedReciterId, selectedSurah)
            when {
                isBusy -> {
                    selectedDownloadActions.addView(secondaryButton("Cancel download") {
                        AudioDownloadManager.cancel(selectedReciterId, selectedSurah)
                        downloadProgressText.text = "Download cancelled."
                        refreshDownloadsUi()
                    }, LinearLayout.LayoutParams(-1, dp(48)))
                }
                isDownloaded -> {
                    selectedDownloadActions.addView(secondaryButton("Delete Surah $selectedSurah") {
                        AudioCatalog.deleteDownloadedSurah(filesDir, selectedReciterId, selectedSurah)
                        downloadProgressText.text = "Deleted offline Surah $selectedSurah."
                        refreshDownloadsUi()
                    }, LinearLayout.LayoutParams(-1, dp(48)))
                }
                else -> {
                    selectedDownloadActions.addView(primaryButton("Download Surah $selectedSurah") {
                        val targetReciter = selectedReciterId
                        val targetSurah = selectedSurah
                        downloadProgressText.text = "Starting download for Surah $targetSurah…"
                        AudioDownloadManager.downloadSurah(
                            filesDir = filesDir,
                            reciterId = targetReciter,
                            surahNumber = targetSurah,
                            onProgress = { s, done, total ->
                                val pct = if (total > 0L) " (${(done * 100L / total).toInt()}%)" else ""
                                downloadProgressText.text = "Downloading Surah $s: ${AudioCatalog.formatBytes(done)}$pct"
                            },
                            onComplete = { s, _ ->
                                downloadProgressText.text = "Surah $s downloaded for offline listening."
                                refreshDownloadsUi()
                            },
                            onError = { s, msg ->
                                downloadProgressText.text = "Surah $s download failed: $msg"
                                refreshDownloadsUi()
                            }
                        )
                        refreshDownloadsUi()
                    }, LinearLayout.LayoutParams(-1, dp(48)))
                }
            }

            downloadListHost.removeAllViews()
            if (downloadedNums.isNotEmpty()) {
                downloadedNums.take(20).forEach { sNum ->
                    val row = horizontalActions()
                    row.addView(textButton("$sNum. ${surahNamesByNum[sNum] ?: "Surah $sNum"} (offline)") {
                        selectedSurah = sNum
                        surahSpinner.setSelection(sNum - 1)
                        AudioPlaybackService.playSurah(this, selectedReciterId, sNum, surahNamesByNum[sNum].orEmpty())
                    }, LinearLayout.LayoutParams(0, dp(48), 1f))
                    row.addView(textButton("Delete") {
                        AudioCatalog.deleteDownloadedSurah(filesDir, selectedReciterId, sNum)
                        refreshDownloadsUi()
                    }, LinearLayout.LayoutParams(-2, dp(48)))
                    downloadListHost.addView(row)
                }
                downloadListHost.addView(secondaryButton("Clear reciter downloads") {
                    AlertDialog.Builder(this)
                        .setTitle("Clear downloaded Surahs?")
                        .setMessage("Removes all offline MP3 files for ${AudioCatalog.reciterById(selectedReciterId).name}.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Delete") { _, _ ->
                            AudioCatalog.deleteAllDownloads(filesDir, selectedReciterId)
                            downloadProgressText.text = ""
                            refreshDownloadsUi()
                        }.show()
                }, fullWidthParams().apply { topMargin = dp(6) })
            }
        }

        downloadsCard.addView(selectedDownloadActions, fullWidthParams())
        downloadsCard.addView(downloadListHost, fullWidthParams())

        reciterSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            private var first = true
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (first) { first = false; return }
                selectedReciterId = AudioCatalog.reciters[position].id
                preferences.edit().putString("audio_reciter_id", selectedReciterId).apply()
                reciterMeta.text = AudioCatalog.reciterById(selectedReciterId).let { "${it.sourceAttribution} · ${it.licenseNote}" }
                refreshDownloadsUi()
            }
        }
        surahSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            private var first = true
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (first) { first = false; return }
                selectedSurah = surahList[position]
                preferences.edit().putInt("audio_surah_number", selectedSurah).apply()
                refreshDownloadsUi()
            }
        }

        fun renderSnapshot(snapshot: PlaybackSnapshot) {
            val stateText = when {
                !snapshot.errorMessage.isNullOrBlank() -> "Error: ${snapshot.errorMessage}"
                snapshot.isBuffering -> "Buffering Surah ${snapshot.surahNumber}…"
                snapshot.isPlaying -> "Playing Surah ${snapshot.surahNumber} (${if (snapshot.isOffline) "Offline" else "Streaming"})"
                snapshot.surahNumber > 0 -> "Ready · Surah ${snapshot.surahNumber} (${if (snapshot.isOffline) "Offline" else "Streaming"})"
                else -> "Ready"
            }
            statusView.text = stateText
            val sameTrack = snapshot.reciterId == selectedReciterId && snapshot.surahNumber == selectedSurah
            playPauseBtn.text = if (sameTrack && snapshot.isPlaying) "Pause" else "Play"
            if (repeatCheck.isChecked != snapshot.repeatSurah) repeatCheck.isChecked = snapshot.repeatSurah
            updateSpeedChips(snapshot.playbackSpeed)
        }

        activeAudioListener?.let { AudioPlaybackService.removeListener(it) }
        val listener = AudioPlaybackService.StateListener { snapshot ->
            if (activeTab == TAB_AUDIO && !isFinishing && !isDestroyed) {
                renderSnapshot(snapshot)
            }
        }
        activeAudioListener = listener
        AudioPlaybackService.addListener(listener)
        refreshDownloadsUi()
    }

    private fun buildBackupPage(page: LinearLayout) {
        addPageTitle(page, "Backup and restore", "Keep a portable v2 copy of your saved data.")
        val backup = addCard(page, "Local backup (v2 · SHA-256)", "Exports are not encrypted. Keep the file somewhere you trust.")
        backup.addView(caption("Includes bookmarks, pins, personal notes, tags, collections, memorization cards, vocabulary words, and selected settings. Supports Merge or Replace preview on restore. Saved coordinates stay on this device."))
        backup.addView(primaryButton("Export backup") { exportBackup() }, fullWidthParams())
        backup.addView(secondaryButton("Import backup") { importBackup() }, fullWidthParams())
        val privacy = addCard(page, "What stays private", "Backup files are handled only when you choose an export or import action.")
        privacy.addView(caption("The app does not require an account. Reading history, prayer check-ins, and saved coordinates remain on this device and are not included in the backup file."))
    }
    private fun buildPrayerPage(page: LinearLayout) {
        addPageTitle(page, "Prayer times", "")
        val locationCoordinates = prayerCoordinates()

        val locationDetails = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(0, 0, 0, dp(6))
        }
        val locationLabel = TextView(this).apply {
            text = if (locationCoordinates == null) "Set location" else PrayerLocationProfiles.activeName(this@MainActivity) ?: "Locating city…"
            textSize = 12f
            setTextColor(COLOR_SECONDARY)
            gravity = Gravity.CENTER_VERTICAL
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            contentDescription = "Prayer location"
        }
        prayerCityLabelView = locationLabel
        lateinit var locationToggle: TextView
        locationToggle = TextView(this).apply {
            text = if (locationCoordinates == null) "Set" else "Change"
            textSize = 12f
            setTextColor(COLOR_GREEN)
            gravity = Gravity.CENTER
            minWidth = dp(48)
            minHeight = dp(48)
            minimumHeight = dp(48)
            background = rippleRounded(Color.TRANSPARENT, 8, null)
            isFocusable = true
            contentDescription = if (locationCoordinates == null) "Set prayer location" else "Change prayer location"
            setOnClickListener {
                locationDetails.visibility = if (locationDetails.visibility == View.VISIBLE) View.GONE else View.VISIBLE
                locationToggle.text = if (locationDetails.visibility == View.VISIBLE) "Done" else if (locationCoordinates == null) "Set" else "Change"
                locationToggle.contentDescription = if (locationDetails.visibility == View.VISIBLE) "Finish changing prayer location" else if (locationCoordinates == null) "Set prayer location" else "Change prayer location"
            }
        }
        val locationHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(2), 0, dp(2))
            addView(locationLabel, LinearLayout.LayoutParams(0, dp(48), 1f))
            addView(locationToggle, LinearLayout.LayoutParams(dp(64), dp(48)))
        }
        page.addView(locationHeader, fullWidthParams())

        val locationActions = horizontalActions()
        locationActions.addView(secondaryButton("Current location") { requestCurrentLocation() }, LinearLayout.LayoutParams(0, dp(48), 1f).apply { rightMargin = dp(5) })
        locationActions.addView(secondaryButton("Enter coordinates") { showPrayerCoordinatesDialog() }, LinearLayout.LayoutParams(0, dp(48), 1f).apply { leftMargin = dp(5) })
        locationDetails.addView(locationActions, fullWidthParams())
        val savedProfiles = PrayerLocationProfiles.all(this)
        if (savedProfiles.isNotEmpty()) {
            locationDetails.addView(fieldLabel("Saved locations"))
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
        locationDetails.addView(secondaryButton("Save location") { showSavePrayerLocationDialog() }, fullWidthParams())
        page.addView(locationDetails, fullWidthParams())
        if (locationCoordinates != null) resolvePrayerCityName(locationCoordinates)

        val qiblaCard = homeSurface().apply { setPadding(dp(12), dp(8), dp(12), dp(8)) }
        if (locationCoordinates == null) {
            qiblaCard.addView(prayerSectionHeading(R.drawable.ic_home_prayer, "Qibla", ""), fullWidthParams())
            qiblaCard.addView(caption("Set a location to show the compass."))
        } else {
            qiblaBearing = QiblaDirection.bearingDegrees(locationCoordinates.first, locationCoordinates.second)
            qiblaDeclination = android.hardware.GeomagneticField(locationCoordinates.first.toFloat(), locationCoordinates.second.toFloat(), 0f, System.currentTimeMillis()).declination.toDouble()
            qiblaCard.addView(prayerSectionHeading(R.drawable.ic_home_prayer, "Qibla", String.format(Locale.US, "%.1f°", qiblaBearing)), fullWidthParams())
            qiblaCompassView = QiblaCompassView(this).apply {
                contentDescription = "Compass arrow indicating Qibla direction"
                applyTheme(
                    dialColor = COLOR_SURFACE_ALT,
                    tickColor = COLOR_BORDER,
                    arrowColor = COLOR_ACCENT,
                    textColor = COLOR_TEXT
                )
            }
            qiblaCard.addView(qiblaCompassView, LinearLayout.LayoutParams(-1, dp(190)))
            qiblaStatusView = caption("Checking compass…")
            qiblaCard.addView(qiblaStatusView)
        }
        page.addView(qiblaCard, fullWidthParams())
        if (locationCoordinates != null) registerQiblaSensor()

        val prayerNavigation = horizontalActions()
        prayerNavigation.addView(textButton("Hijri calendar ›") { showTab(TAB_CALENDAR) }, LinearLayout.LayoutParams(0, -2, 1f))
        page.addView(prayerNavigation)

        val advancedSettings = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }

        val settingsCard = addCard(advancedSettings, "Prayer calculation", "Choose your local convention.")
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
        val asrOptions = listOf("shafi" to "Shafi'i, Maliki, Hanbali · earlier Asr", "hanafi" to "Hanafi · later Asr")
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

        val offsetsCard = addCard(advancedSettings, "Time adjustments", "Adjust each prayer by up to ±30 min; sunrise stays fixed.", showSubtitleInline = true)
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

        val reminderCard = homeSurface().apply { setPadding(dp(14), dp(10), dp(14), dp(12)) }
        reminderCard.addView(prayerSectionHeading(R.drawable.ic_notification, "Reminders", "Optional prayer notifications"), fullWidthParams())
        reminderCard.addView(caption("Tap a speaker to toggle; hold a prayer for its sound and lead-time settings."))
        val reminderEnabled = preferences.getBoolean("prayer_reminders_enabled", false)
        val reminderToggle = CheckBox(this).apply {
            text = "Reminders"
            textSize = 15f
            setTextColor(COLOR_TEXT)
            minHeight = dp(48)
            isChecked = reminderEnabled
        }
        val nextReminderStatus = caption(nextPrayerReminderStatus())
        nextReminderStatus.contentDescription = "Next configured prayer reminder status"
        reminderToggle.setOnCheckedChangeListener { _, checked ->
            if (!checked) {
                preferences.edit().putBoolean("prayer_reminders_enabled", false).apply()
                PrayerReminderScheduler.cancel(this)
                nextReminderStatus.text = nextPrayerReminderStatus()
            } else if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                reminderToggle.isChecked = false
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATIONS)
                nextReminderStatus.text = nextPrayerReminderStatus()
            } else {
                preferences.edit().putBoolean("prayer_reminders_enabled", true).apply()
                PrayerReminderScheduler.schedule(this)
                nextReminderStatus.text = nextPrayerReminderStatus()
            }
        }
        reminderCard.addView(reminderToggle)
        reminderCard.addView(caption("Android notification permission and settings apply; reminders are best-effort."))
        reminderCard.addView(nextReminderStatus)
        reminderCard.addView(settingToggle("Play sound for prayer reminders", "prayer_reminder_sound", true))
        val volumeCard = addCard(advancedSettings, "Alarm volume", "Optional temporary device change.", showSubtitleInline = true)
        volumeCard.addView(settingToggle("Temporarily override alarm volume", "prayer_alarm_volume_override", false))
        volumeCard.addView(fieldLabel("Volume target: ${preferences.getInt("prayer_alarm_volume_percent", 50)}%"))
        val volumeLabel = volumeCard.getChildAt(volumeCard.childCount - 1) as TextView
        val volumeSlider = SeekBar(this).apply {
            max = 99
            progress = preferences.getInt("prayer_alarm_volume_percent", 50).coerceIn(1, 100) - 1
            contentDescription = "Alarm volume target percent"
        }
        volumeSlider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) { val value = progress + 1; volumeLabel.text = "Volume target: $value%"; preferences.edit().putInt("prayer_alarm_volume_percent", value).apply() }
            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
        volumeCard.addView(volumeSlider)

        val dndCard = addCard(advancedSettings, "Do Not Disturb", "Optional schedule after prayer.", showSubtitleInline = true)
        listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha").forEach { name ->
            dndCard.addView(settingToggle("Start DND after $name", "prayer_dnd_${name.lowercase()}", false).apply {
                setOnCheckedChangeListener { _, _ -> preferences.edit().putBoolean("prayer_dnd_${name.lowercase()}", isChecked).apply(); PrayerDndScheduler.schedule(this@MainActivity) }
            })
        }
        dndCard.addView(fieldLabel("DND duration after prayer"))
        addPreferenceSpinner(dndCard, listOf(5 to "5 minutes", 10 to "10 minutes", 15 to "15 minutes", 20 to "20 minutes", 30 to "30 minutes", 45 to "45 minutes", 60 to "1 hour", 90 to "1 hour 30 minutes", 120 to "2 hours"), "prayer_dnd_duration_minutes", 20)
        dndCard.addView(secondaryButton("Open Android DND access settings") {
            if (Build.VERSION.SDK_INT >= 23) {
                runCatching { startActivity(Intent(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
                    .onFailure { Toast.makeText(this, "Unable to open Android DND settings.", Toast.LENGTH_SHORT).show() }
            }
        }, fullWidthParams())
        dndCard.addView(caption("If DND is already active, the app will not take it over. It attempts to restore the prior filter; Android settings and manual changes remain in control."))

        val jummahCard = addCard(advancedSettings, "Jummah", "Friday time for optional DND.")
        jummahCard.addView(settingToggle("Schedule DND around Jummah", "jummah_dnd_enabled", false).apply {
            setOnCheckedChangeListener { _, checked -> preferences.edit().putBoolean("jummah_dnd_enabled", checked).apply(); PrayerDndScheduler.schedule(this@MainActivity) }
        })
        val jummahTime = EditText(this).apply {
            hint = "Local Friday time · HH:mm"
            setText(String.format(Locale.US, "%02d:%02d", preferences.getInt("jummah_time_minutes", 13 * 60) / 60, preferences.getInt("jummah_time_minutes", 13 * 60) % 60))
            inputType = InputType.TYPE_CLASS_DATETIME or InputType.TYPE_DATETIME_VARIATION_TIME
            setSingleLine(true); textSize = 15f; setTextColor(COLOR_TEXT); setPadding(dp(14), dp(8), dp(14), dp(8)); background = rounded(COLOR_SURFACE, 0, COLOR_BORDER)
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

        advancedSettings.addView(reminderCard, fullWidthParams())
        collapseSettingsDetails(settingsCard, 2)
        collapseSettingsDetails(offsetsCard, 2)
        collapseSettingsDetails(reminderCard, 5)
        collapseSettingsDetails(volumeCard, 2)
        collapseSettingsDetails(dndCard, 2)
        collapseSettingsDetails(jummahCard, 2)

        val scheduleCard = homeSurface().apply { setPadding(dp(14), dp(10), dp(14), dp(12)) }
        scheduleCard.addView(prayerSectionHeading(R.drawable.ic_home_calendar, "Today", "Your prayer schedule"), fullWidthParams())
        val coordinates = locationCoordinates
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
                val currentName = PrayerSchedule.currentName(this)
                entries.forEach { (name, time) ->
                    val offset = if (name == "Sunrise") 0 else preferences.getInt(PrayerSchedule.offsetKey(name), 0)
                    addPrayerTimeRow(scheduleCard, name, TimeNumerals.format(this, time), offset, name == nextName, name == currentName)
                }
            }.onFailure { error ->
                scheduleCard.addView(caption("Unable to calculate this schedule: ${error.message ?: "check the location and method"}"))
            }
        }
        val scheduleInsert = (page.indexOfChild(qiblaCard) + 1).coerceAtMost(page.childCount)
        page.addView(scheduleCard, scheduleInsert)
        page.addView(caption("Calculated times can vary by method and local practice."))
        lateinit var moreSettingsButton: Button
        moreSettingsButton = secondaryButton("Prayer settings") {
            advancedSettings.visibility = if (advancedSettings.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            moreSettingsButton.text = if (advancedSettings.visibility == View.VISIBLE) "Hide settings" else "Prayer settings"
        }
        page.addView(moreSettingsButton, fullWidthParams())
        page.addView(advancedSettings)
    }

    private fun prayerSectionHeading(iconRes: Int, title: String, detail: String): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(ImageView(this@MainActivity).apply {
            setImageResource(iconRes)
            imageTintList = android.content.res.ColorStateList.valueOf(COLOR_ACCENT)
            contentDescription = null
        }, LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(10) })
        addView(LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(this@MainActivity).apply {
                text = title
                textSize = 18f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(COLOR_TEXT)
            })
            addView(TextView(this@MainActivity).apply {
                text = detail
                textSize = 12f
                setTextColor(COLOR_SECONDARY)
            })
        }, LinearLayout.LayoutParams(0, -2, 1f))
    }

    private fun buildQiblaPage(page: LinearLayout) {
        addPageTitle(page, "Qibla", "Direction from your saved location")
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
        qiblaCompassView = QiblaCompassView(this).apply {
            contentDescription = "Compass arrow indicating Qibla direction"
            applyTheme(
                dialColor = COLOR_SURFACE_ALT,
                tickColor = COLOR_BORDER,
                arrowColor = COLOR_ACCENT,
                textColor = COLOR_TEXT
            )
        }
        card.addView(qiblaCompassView, LinearLayout.LayoutParams(-1, dp(260)))
        qiblaStatusView = caption("Checking compass sensor…")
        card.addView(qiblaStatusView)
        card.addView(caption("Estimate only · keep the phone flat and away from metal."))
        card.addView(textButton("Calibration tip") {
            Toast.makeText(this, "Move the phone slowly in a figure-eight, away from magnets and metal, then check the direction again.", Toast.LENGTH_LONG).show()
        }, fullWidthParams())
        page.addView(textButton("Manage prayer locations") { showTab(TAB_PRAYER) }, fullWidthParams())
        registerQiblaSensor()
    }

    private fun registerQiblaSensor() {
        if (activeTab != TAB_QIBLA && activeTab != TAB_PRAYER) return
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
            SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> "High sensor accuracy."
            SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> "Medium sensor accuracy."
            SensorManager.SENSOR_STATUS_ACCURACY_LOW -> "Low accuracy · recalibration may help."
            else -> "Move the phone in a figure-eight away from metal or magnets."
        }
    }

    private fun buildCalendarPage(page: LinearLayout) {
        addPageTitle(page, "Islamic calendar", "")
        val monthNames = listOf("Muharram", "Safar", "Rabi al-Awwal", "Rabi al-Thani", "Jumada al-Awwal", "Jumada al-Thani", "Rajab", "Sha‘ban", "Ramadan", "Shawwal", "Dhu al-Qi‘dah", "Dhu al-Hijjah")
        val today = (android.icu.util.Calendar.getInstance(ULocale("en@calendar=islamic-umalqura")) as IslamicCalendar).apply { time = Date() }
        val todayMonth = today.get(IslamicCalendar.MONTH)
        val todayDay = today.get(IslamicCalendar.DATE)
        val todayYear = today.get(IslamicCalendar.YEAR)
        val todayDate = DateFormat.getDateFormat(this).format(today.time)

        val todayCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8), 0, dp(4))
        }
        todayCard.addView(TextView(this).apply {
            text = "$todayDay ${monthNames[todayMonth]} $todayYear AH"
            textSize = 21f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(COLOR_TEXT)
            setPadding(0, dp(4), 0, dp(2))
            contentDescription = "Today is $todayDay ${monthNames[todayMonth]} $todayYear AH"
        })
        todayCard.addView(caption("${java.text.SimpleDateFormat("EEEE", Locale.US).format(today.time)} · $todayDate · Offline estimate"))
        page.addView(todayCard, fullWidthParams())

        var monthOffset = preferences.getInt("calendar_month_offset", 0)
        val monthCard = addCard(page, "", "")
        val monthTitle = TextView(this).apply {
            textSize = 20f
            gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(COLOR_TEXT)
            setPadding(0, dp(4), 0, dp(8))
        }
        val monthGrid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val selectedDate = caption("")
        selectedDate.setTextColor(COLOR_GREEN)
        monthCard.addView(selectedDate, fullWidthParams())
        val navigation = horizontalActions()
        lateinit var redrawMonth: () -> Unit
        redrawMonth = {
            renderHijriMonth(monthOffset, monthTitle, monthGrid, monthNames, todayYear, todayMonth, todayDay, selectedDate) { year, month, day ->
                preferences.edit().putString("calendar_selected_hijri_date", "$year-${month + 1}-$day").apply()
                redrawMonth()
            }
        }
        val previous = textButton("‹") { monthOffset -= 1; preferences.edit().putInt("calendar_month_offset", monthOffset).apply(); redrawMonth() }
        val todayButton = secondaryButton("Today") { monthOffset = 0; preferences.edit().putInt("calendar_month_offset", 0).apply(); redrawMonth() }
        val next = textButton("›") { monthOffset += 1; preferences.edit().putInt("calendar_month_offset", monthOffset).apply(); redrawMonth() }
        previous.contentDescription = "Previous Hijri month"
        next.contentDescription = "Next Hijri month"
        navigation.addView(previous, LinearLayout.LayoutParams(dp(52), dp(50)))
        navigation.addView(todayButton, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(4); rightMargin = dp(4) })
        navigation.addView(next, LinearLayout.LayoutParams(dp(52), dp(50)))
        monthCard.addView(navigation)
        monthCard.addView(monthTitle, fullWidthParams())
        monthCard.addView(monthGrid)
        redrawMonth()

        page.addView(caption("Islamic days begin at Maghrib (sunset); dates shown are daytime estimates and local observance may differ."), fullWidthParams())

        val events = listOf(
            Triple(0, 1, "Islamic new year"),
            Triple(2, 12, "Rabi al-Awwal observance"),
            Triple(8, 1, "Ramadan begins"),
            Triple(9, 1, "Eid al-Fitr"),
            Triple(11, 10, "Eid al-Adha")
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
        val eventCard = addCard(page, "Upcoming observances", "Estimated dates shown for planning; local moon-sighting decisions may differ.")
        if (upcoming.isEmpty()) {
            eventCard.addView(caption("No upcoming observance dates found in the next year."))
        } else {
            upcoming.take(5).forEach { (date, title) ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(8), 0, dp(8))
                }
                row.addView(TextView(this).apply {
                    text = title
                    textSize = 15f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(COLOR_TEXT)
                }, LinearLayout.LayoutParams(0, -2, 1f))
                row.addView(TextView(this).apply {
                    text = DateFormat.getDateFormat(this@MainActivity).format(date)
                    textSize = 13f
                    setTextColor(COLOR_SECONDARY)
                    gravity = Gravity.END
                })
                eventCard.addView(row, fullWidthParams())
            }
        }
        eventCard.addView(caption("Informational dates · local practice may differ."))
        page.addView(textButton("Prayer times and locations") { showTab(TAB_PRAYER) }, fullWidthParams())
    }

    private fun renderHijriMonth(
        monthOffset: Int,
        title: TextView,
        grid: LinearLayout,
        monthNames: List<String>,
        todayYear: Int,
        todayMonth: Int,
        todayDay: Int,
        selectedDate: TextView,
        onDaySelected: (Int, Int, Int) -> Unit
    ) {
        val month = (android.icu.util.Calendar.getInstance(ULocale("en@calendar=islamic-umalqura")) as IslamicCalendar).apply { time = Date() }
        month.set(IslamicCalendar.DATE, 1)
        month.add(IslamicCalendar.MONTH, monthOffset)
        val year = month.get(IslamicCalendar.YEAR)
        val monthNumber = month.get(IslamicCalendar.MONTH)
        val monthLength = month.getActualMaximum(IslamicCalendar.DATE)
        title.text = "${monthNames[monthNumber]} $year AH"
        var selectedKey = preferences.getString("calendar_selected_hijri_date", null)
        if (selectedKey == null) {
            selectedKey = "$todayYear-${todayMonth + 1}-$todayDay"
            preferences.edit().putString("calendar_selected_hijri_date", selectedKey).apply()
        }
        val selectedParts = selectedKey.split('-').mapNotNull { it.toIntOrNull() }
        val selectedCalendar = if (selectedParts.size == 3) {
            (month.clone() as IslamicCalendar).apply {
                set(IslamicCalendar.YEAR, selectedParts[0])
                set(IslamicCalendar.MONTH, selectedParts[1] - 1)
                set(IslamicCalendar.DATE, selectedParts[2])
            }
        } else null
        selectedDate.text = if (selectedParts.size == 3 && selectedCalendar != null) {
            "Selected · ${selectedParts[2]} ${monthNames.getOrElse(selectedParts[1] - 1) { "" }} ${selectedParts[0]} AH · ${DateFormat.getDateFormat(this).format(selectedCalendar.time)}"
        } else ""
        grid.removeAllViews()
        val weekdays = listOf("S", "M", "T", "W", "T", "F", "S")
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        weekdays.forEach { dayName ->
            header.addView(TextView(this@MainActivity).apply {
                text = dayName
                textSize = 12f
                gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(COLOR_SECONDARY)
            }, LinearLayout.LayoutParams(0, dp(28), 1f))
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
                val isSelected = valid && selectedKey == "$year-${monthNumber + 1}-$day"
                val observance = when {
                    valid && monthNumber == 0 && day == 1 -> "Islamic new year estimate"
                    valid && monthNumber == 2 && day == 12 -> "Observed by some communities"
                    valid && monthNumber == 8 && day == 1 -> "Ramadan begins estimate"
                    valid && monthNumber == 9 && day == 1 -> "Eid al-Fitr estimate"
                    valid && monthNumber == 11 && day == 10 -> "Eid al-Adha estimate"
                    else -> null
                }
                val cell = TextView(this).apply {
                    text = if (valid) "$day${if (observance != null) " •" else ""}" else ""
                    textSize = 14f
                    gravity = Gravity.CENTER
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(if (isToday) Color.WHITE else if (valid) COLOR_TEXT else COLOR_DISABLED)
                    background = rounded(
                        if (isToday) COLOR_PRIMARY else if (isSelected) COLOR_SELECTED else Color.TRANSPARENT,
                        12, if (isToday || isSelected) COLOR_PRIMARY else null
                    )
                    isClickable = valid
                    isFocusable = valid
                    minHeight = dp(48)
                    contentDescription = if (valid) buildString {
                        append("$day ${monthNames[monthNumber]} $year AH, Gregorian ${DateFormat.getDateFormat(this@MainActivity).format(dayCalendar!!.time)}")
                        if (isToday) append(", today")
                        if (isSelected) append(", selected")
                        if (observance != null) append(", observance: $observance")
                    } else "Outside this Hijri month"
                    if (valid) setOnClickListener { onDaySelected(year, monthNumber, day) }
                }
                row.addView(cell, LinearLayout.LayoutParams(0, dp(50), 1f).apply { leftMargin = dp(2); rightMargin = dp(2); topMargin = dp(2); bottomMargin = dp(2) })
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
        background = rounded(COLOR_SURFACE, 0, COLOR_BORDER)
    }

    private fun showPrayerCoordinatesDialog() {
        val current = prayerCoordinates()
        val fields = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(4), dp(20), 0)
        }
        val latitudeInput = coordinateInput("Latitude", current?.first?.toString().orEmpty())
        val longitudeInput = coordinateInput("Longitude", current?.second?.toString().orEmpty())
        fields.addView(latitudeInput, fullWidthParams())
        fields.addView(longitudeInput, fullWidthParams())
        val dialog = AlertDialog.Builder(this)
            .setTitle("Enter coordinates")
            .setView(fields)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val latitude = latitudeInput.text.toString().trim().toDoubleOrNull()
                val longitude = longitudeInput.text.toString().trim().toDoubleOrNull()
                val latitudeValid = latitude != null && latitude in -90.0..90.0
                val longitudeValid = longitude != null && longitude in -180.0..180.0
                latitudeInput.error = if (latitudeValid) null else "Latitude: -90 to 90"
                longitudeInput.error = if (longitudeValid) null else "Longitude: -180 to 180"
                if (latitudeValid && longitudeValid) {
                    dialog.dismiss()
                    savePrayerLocation(latitude!!, longitude!!, "manual coordinates")
                }
            }
        }
        dialog.show()
    }

    private fun showSavePrayerLocationDialog() {
        if (prayerCoordinates() == null) {
            Toast.makeText(this, "Set a location first.", Toast.LENGTH_SHORT).show()
            return
        }
        val nameInput = EditText(this).apply {
            hint = "Name"
            setSingleLine(true)
            textSize = 15f
            setTextColor(COLOR_TEXT)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = rounded(COLOR_SURFACE, DesignRadius.SM, COLOR_BORDER)
        }
        val container = LinearLayout(this).apply {
            setPadding(dp(20), dp(4), dp(20), 0)
            addView(nameInput, fullWidthParams())
        }
        AlertDialog.Builder(this).setTitle("Save location")
            .setView(container)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                if (PrayerLocationProfiles.saveCurrent(this, nameInput.text.toString())) showTab(TAB_PRAYER)
                else Toast.makeText(this, "Enter a name. Up to 20 locations are supported.", Toast.LENGTH_LONG).show()
            }.show()
    }

    private fun prayerCoordinates(): Pair<Double, Double>? {
        val latitude = preferences.getString(KEY_PRAYER_LATITUDE, null)?.toDoubleOrNull() ?: return null
        val longitude = preferences.getString(KEY_PRAYER_LONGITUDE, null)?.toDoubleOrNull() ?: return null
        return if (latitude in -90.0..90.0 && longitude in -180.0..180.0) latitude to longitude else null
    }

    private fun currentLocationDescription(): String {
        val coordinates = prayerCoordinates() ?: return "Not set"
        val source = preferences.getString(KEY_PRAYER_LOCATION_SOURCE, "saved location") ?: "saved location"
        val coordinateDetail = String.format(Locale.US, "%.4f, %.4f · %s", coordinates.first, coordinates.second, source)
        val profileName = PrayerLocationProfiles.activeName(this)?.takeIf { it.isNotBlank() }
        return if (profileName == null) coordinateDetail else "$profileName · $coordinateDetail"
    }

    private fun prayerCitySignature(coordinates: Pair<Double, Double>): String =
        String.format(Locale.US, "%.3f,%.3f", coordinates.first, coordinates.second)

    @Suppress("DEPRECATION")
    private fun resolvePrayerCityName(coordinates: Pair<Double, Double>) {
        val signature = prayerCitySignature(coordinates)
        val cachedCity = preferences.getString("prayer_city_name", null)
            ?.takeIf { preferences.getString("prayer_city_signature", null) == signature && it.isNotBlank() }
        if (cachedCity != null) {
            prayerCityLabelView?.text = cachedCity
            prayerCityLabelView?.contentDescription = "Prayer location: $cachedCity"
            return
        }
        val profileName = PrayerLocationProfiles.activeName(this)?.takeIf { it.isNotBlank() }
        prayerCityLabelView?.text = profileName ?: "Locating city…"
        if (prayerCityLookupFor == signature) return
        prayerCityLookupFor = signature
        Thread({
            val city = runCatching {
                if (!android.location.Geocoder.isPresent()) null
                else {
                    android.location.Geocoder(this@MainActivity, Locale.getDefault())
                        .getFromLocation(coordinates.first, coordinates.second, 1)
                        ?.firstOrNull()
                        ?.let { address -> address.locality ?: address.subAdminArea ?: address.subLocality ?: address.adminArea }
                }
            }.getOrNull()?.trim()?.takeIf { it.isNotBlank() }
            runOnUiThread {
                if (prayerCityLookupFor == signature) prayerCityLookupFor = null
                val latestCoordinates = prayerCoordinates()
                if (activeTab == TAB_PRAYER && latestCoordinates != null && prayerCitySignature(latestCoordinates) == signature) {
                    if (city != null) {
                        preferences.edit().putString("prayer_city_signature", signature).putString("prayer_city_name", city).apply()
                    }
                    val visibleName = city ?: profileName ?: "Location"
                    prayerCityLabelView?.text = visibleName
                    prayerCityLabelView?.contentDescription = "Prayer location: $visibleName"
                }
            }
        }, "prayer-city-lookup").start()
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
        Toast.makeText(this, "Location saved.", Toast.LENGTH_SHORT).show()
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

    private fun prayerProgressPercent(start: Date?, end: Date?, now: Date): Int {
        if (start == null) return 0
        if (now.time < start.time) return 0
        if (end == null || end.time <= start.time || now.time >= end.time) return 100
        return (((now.time - start.time).toDouble() / (end.time - start.time).toDouble()) * 100.0).toInt().coerceIn(0, 100)
    }

    private fun prayerToneCycleIcon(name: String): android.widget.ImageButton {
        val key = "prayer_tone_${name.lowercase(Locale.ROOT)}"
        val icon = android.widget.ImageButton(this).apply {
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(8), dp(8), dp(8), dp(8))
            minimumWidth = dp(36)
            minimumHeight = dp(36)
            background = rippleRounded(Color.TRANSPARENT, 8, null, if (isDarkTheme) 0x332A6B5A else 0x222A6B5A)
            isFocusable = true
        }
        fun updateIcon() {
            val state = preferences.getString(key, "DEFAULT") ?: "DEFAULT"
            val (drawable, tint, label) = when (state) {
                "SILENT" -> Triple(R.drawable.ic_speaker_off, COLOR_SECONDARY, "silent")
                "VIBRATE" -> Triple(R.drawable.ic_prayer_vibrate, COLOR_ACCENT, "vibrate")
                else -> Triple(R.drawable.ic_speaker_on, COLOR_GREEN, "sound")
            }
            icon.setImageResource(drawable)
            icon.imageTintList = android.content.res.ColorStateList.valueOf(tint)
            icon.contentDescription = "$name reminder: $label. Tap to cycle sound, vibrate, and silent; hold for options."
        }
        icon.setOnClickListener {
            val current = preferences.getString(key, "DEFAULT") ?: "DEFAULT"
            val next = when (current) {
                "DEFAULT", "" -> "VIBRATE"
                "VIBRATE" -> "SILENT"
                else -> "DEFAULT"
            }
            preferences.edit().putString(key, next).apply()
            updateIcon()
            animateToggleFeedback(icon)
            PrayerReminderScheduler.schedule(this)
            Toast.makeText(this, "$name reminder set to ${next.lowercase(Locale.ROOT)}.", Toast.LENGTH_SHORT).show()
        }
        icon.setOnLongClickListener { showPrayerReminderAdvanced(name); true }
        updateIcon()
        return icon
    }

    private fun addPrayerTimeRow(parent: LinearLayout, name: String, formattedTime: String, offsetMinutes: Int = 0, isNext: Boolean = false, isCurrent: Boolean = false) {
        parent.addView(View(this).apply { setBackgroundColor(COLOR_BORDER) },
            LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(2) })
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(46)
            setPadding(dp(8), dp(4), dp(6), dp(4))
            background = rounded(if (isCurrent) COLOR_PRIMARY else if (isNext) COLOR_SELECTED else COLOR_SURFACE, 12,
                if (isCurrent) COLOR_PRIMARY else if (isNext) COLOR_GREEN else null)
            contentDescription = if (name == "Sunrise") "Sunrise at $formattedTime" else when {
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
            textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(if (isCurrent) Color.WHITE else COLOR_GREEN)
            gravity = Gravity.END
        })
        if (name != "Sunrise") {
            row.addView(prayerToneCycleIcon(name), LinearLayout.LayoutParams(dp(36), dp(36)).apply { leftMargin = dp(4) })
        }
        parent.addView(row, LinearLayout.LayoutParams(-1, -2))
    }

    private fun buildQuranPage(page: LinearLayout) {
        addPageTitle(page, "The Qur’an", "Read all 114 Surahs offline.")
        val searchCard = addCard(page, "Search Qur’an", "Reference, Arabic, or translation")
        var rerenderResults: (() -> Unit)? = null
        val queryInput = EditText(this).apply {
            hint = "Search 2:255 or keyword"
            textSize = 15f
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setTextColor(COLOR_TEXT)
            setHintTextColor(COLOR_SECONDARY)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = rounded(COLOR_SURFACE, DesignRadius.SM, COLOR_BORDER)
            contentDescription = "Search Quran references, Arabic, transliteration, English, and Malayalam"
            setText(preferences.getString("reader_query", "").orEmpty())
        }
        val searchRow = horizontalActions()
        searchRow.addView(queryInput, LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(6) })
        searchRow.addView(secondaryButton("Clear") { queryInput.text.clear(); preferences.edit().putString("reader_query", "").apply(); rerenderResults?.invoke() },
            LinearLayout.LayoutParams(dp(88), dp(52)))
        searchCard.addView(searchRow, fullWidthParams())

        val unitOptions = listOf(
            "all" to "All ayahs", "surah" to "Surah", "page" to "Mushaf page",
            "juz" to "Juz", "hizb" to "Hizb", "ruku" to "Ruku"
        )
        var selectedUnitType = preferences.getString("reader_unit_type", "all") ?: "all"
        var selectedUnitNumber: Int? = preferences.getInt("reader_unit_number", -1).takeIf { it > 0 }
        var selectedTopic = preferences.getString("reader_topic", "all") ?: "all"
        var visibleLimit = 20
        var focusIndex = preferences.getInt("reader_focus_index", 0).coerceAtLeast(0)
        var readerMode = ReaderPanelHelper.normalizeMode(
            preferences.getString(ReaderPanelHelper.PREF_READER_MODE, null),
            preferences.getBoolean("reader_focus_mode", false)
        )
        var mushafPage = preferences.getInt("reader_mushaf_page", 1).coerceIn(1, 604)
        val modeHost = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page.addView(modeHost, fullWidthParams())
        var showSurahDirectory: (() -> Unit)? = null
        val browsePanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(12), dp(8), dp(12), dp(10))
            background = rounded(COLOR_SURFACE_ALT, 10, null)
        }
        val unitTypeSpinner = spinner(unitOptions.map { it.second }, unitOptions.indexOfFirst { it.first == selectedUnitType }.coerceAtLeast(0))
        unitTypeSpinner.contentDescription = "Browse by"
        val unitNumberSpinner = spinner(listOf("All"), 0)
        unitNumberSpinner.contentDescription = "Choose a Surah or division"
        val topicOptions = listOf("all" to "All topics") + VerseTopicFilters.categories.map { it.id to it.label }
        val topicSpinner = spinner(topicOptions.map { it.second }, topicOptions.indexOfFirst { it.first == selectedTopic }.coerceAtLeast(0))
        topicSpinner.contentDescription = "Topic filter"

        val matchesCard = addCard(page, "Qur’an reader", "")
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
            val values = listOf<Int?>(null) + availableUnitValues(selectedUnitType)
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
        fun currentBrowseSummary(): String {
            val scope = when {
                selectedUnitType == "all" || selectedUnitType == "surah" && selectedUnitNumber == null -> "All Surahs"
                selectedUnitNumber != null -> unitLabel(selectedUnitType, selectedUnitNumber!!)
                else -> "All ${unitOptions.firstOrNull { it.first == selectedUnitType }?.second ?: "divisions"}"
            }
            val topic = topicOptions.firstOrNull { it.first == selectedTopic }?.second ?: "All topics"
            return "$scope · $topic"
        }
        val browseDisclosure = textButton("Browse filters") { }
        fun refreshBrowseDisclosure() {
            updateDisclosureButton(browseDisclosure, "Browse filters", currentBrowseSummary(), browsePanel.visibility == View.VISIBLE)
        }
        browseDisclosure.setOnClickListener {
            browsePanel.visibility = if (browsePanel.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            refreshBrowseDisclosure()
        }
        searchCard.addView(browseDisclosure, fullWidthParams())
        searchCard.addView(browsePanel, fullWidthParams())
        browsePanel.addView(fieldLabel("Browse by"))
        browsePanel.addView(unitTypeSpinner)
        browsePanel.addView(fieldLabel("Choose a Surah or division"))
        browsePanel.addView(unitNumberSpinner)
        browsePanel.addView(fieldLabel("Topic"))
        browsePanel.addView(topicSpinner)

        fun renderModeSelector() {
            modeHost.removeAllViews()
            modeHost.addView(
                ReaderPanelHelper.buildModeSelector(this, themeColors, readerMode) { nextMode ->
                    readerMode = nextMode
                    preferences.edit()
                        .putString(ReaderPanelHelper.PREF_READER_MODE, nextMode)
                        .putBoolean("reader_focus_mode", nextMode == ReaderPanelHelper.MODE_FOCUS)
                        .putInt("reader_focus_index", 0)
                        .apply()
                    renderModeSelector()
                    rerenderResults?.invoke()
                },
                fullWidthParams()
            )
            applyUiLocalization(modeHost)
        }
        renderModeSelector()

        fun renderResults(resetLimit: Boolean = true) {
            val isMushafMode = readerMode == ReaderPanelHelper.MODE_MUSHAF
            val focusMode = readerMode == ReaderPanelHelper.MODE_FOCUS
            searchCard.visibility = if (selectedUnitType == "surah" && selectedUnitNumber != null && !isMushafMode) View.GONE else View.VISIBLE
            if (resetLimit) visibleLimit = 20
            if (resetLimit) focusIndex = 0
            refreshBrowseDisclosure()
            val rawQuery = queryInput.text.toString().trim()
            val normalizedQuery = normalizeReaderSearch(rawQuery)
            val exactReference = if (rawQuery.isBlank()) null else VerseCatalog.parseReference(rawQuery, catalog)
            preferences.edit().putString("reader_query", rawQuery).putString("reader_topic", selectedTopic)
                .putString("reader_unit_type", selectedUnitType)
                .putInt("reader_unit_number", selectedUnitNumber ?: -1)
                .putInt("reader_mushaf_page", mushafPage)
                .putInt("reader_focus_index", focusIndex).apply()
            val matching = if (isMushafMode && rawQuery.isBlank()) {
                catalog.filter { it.page == mushafPage }
            } else {
                catalog.filter { verse ->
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
            }
            resultPanel.removeAllViews()
            if (isMushafMode && rawQuery.isBlank()) {
                val firstOnPage = matching.firstOrNull()
                resultPanel.addView(
                    ReaderPanelHelper.buildMushafPageHeader(
                        context = this,
                        colors = themeColors,
                        page = mushafPage,
                        juz = firstOnPage?.juz ?: 1,
                        hizb = firstOnPage?.hizb ?: 1,
                        canPrev = mushafPage > 1,
                        canNext = mushafPage < 604,
                        onPrev = {
                            mushafPage = (mushafPage - 1).coerceAtLeast(1)
                            renderResults(resetLimit = true)
                        },
                        onNext = {
                            mushafPage = (mushafPage + 1).coerceAtMost(604)
                            renderResults(resetLimit = true)
                        }
                    ),
                    fullWidthParams()
                )
            }
            if (!isMushafMode && selectedUnitType == "surah" && selectedUnitNumber != null) {
                val surah = catalog.firstOrNull { it.chapterNumber == selectedUnitNumber }
                val surahHeader = horizontalActions().apply { gravity = Gravity.CENTER_VERTICAL }
                surahHeader.addView(TextView(this@MainActivity).apply {
                    text = surah?.let { "${it.chapterNumber}. ${it.surahName}" } ?: "Surah $selectedUnitNumber"
                    textSize = 18f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(COLOR_TEXT)
                    contentDescription = "Reading ${surah?.surahName ?: "Surah $selectedUnitNumber"}"
                }, LinearLayout.LayoutParams(0, dp(48), 1f))
                val listenBtn = textButton("Listen") {
                    playSurahAndOpenAudio(selectedUnitNumber ?: 1)
                }
                surahHeader.addView(listenBtn, LinearLayout.LayoutParams(-2, dp(48)))
                val back = textButton("‹ Back") {
                    selectedUnitType = "all"
                    selectedUnitNumber = null
                    preferences.edit().putString("reader_unit_type", "all").putInt("reader_unit_number", -1).apply()
                    updateUnitChoices()
                    showSurahDirectory?.invoke()
                }
                back.contentDescription = "Back to Surah menu"
                surahHeader.addView(back, LinearLayout.LayoutParams(-2, dp(48)))
                resultPanel.addView(surahHeader, fullWidthParams())
            }
            if (matching.isEmpty()) {
                resultPanel.addView(caption("No ayahs match. Try another search or division."))
                applyUiLocalization(resultPanel)
                applyGeneralFont(resultPanel)
                return
            }
            focusIndex = focusIndex.coerceIn(0, matching.lastIndex)
            val startKey = preferences.getString("reader_start_ayah_key", null)
            val contextIndex = if (rawQuery.isBlank() && !isMushafMode) matching.indexOfFirst { it.key == startKey } else -1
            if (focusMode && contextIndex >= 0) focusIndex = contextIndex
            val passage = if (contextIndex >= 0) matching.drop((contextIndex - 3).coerceAtLeast(0)) else matching
            val shown = when {
                focusMode -> listOf(matching[focusIndex])
                isMushafMode && rawQuery.isBlank() -> matching
                else -> passage.take(visibleLimit)
            }
            resultPanel.addView(caption(when {
                focusMode -> "Focus mode · ayah ${focusIndex + 1} of ${matching.size}"
                isMushafMode && rawQuery.isBlank() -> "Mushaf page $mushafPage · ${shown.size} ayahs (quran-meta v7.0.0)"
                contextIndex >= 0 -> "Passage near ${matching[contextIndex].reference} · showing ${shown.size} ayahs from this point."
                else -> "Showing ${shown.size} of ${matching.size} ayahs."
            }))
            if (focusMode && matching.size > 1) {
                val focusNav = horizontalActions()
                focusNav.addView(secondaryButton("‹ Previous") {
                    focusIndex = (focusIndex - 1).coerceAtLeast(0)
                    renderResults(resetLimit = false)
                }, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(6) })
                focusNav.addView(secondaryButton("Next ›") {
                    focusIndex = (focusIndex + 1).coerceAtMost(matching.lastIndex)
                    renderResults(resetLimit = false)
                }, LinearLayout.LayoutParams(0, -2, 1f))
                resultPanel.addView(focusNav)
            }
            shown.forEach { verse -> addQuranAyahCard(resultPanel, verse, selectedTopic, defaultOpenTafsir = focusMode) }
            if (focusMode && matching.size > 1) {
                val bottomFocus = horizontalActions()
                bottomFocus.addView(secondaryButton("Listen Surah") {
                    playSurahAndOpenAudio(shown.first().chapterNumber)
                }, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(6) })
                bottomFocus.addView(primaryButton("Next ayah") {
                    focusIndex = (focusIndex + 1).coerceAtMost(matching.lastIndex)
                    renderResults(resetLimit = false)
                }, LinearLayout.LayoutParams(0, dp(48), 1f))
                resultPanel.addView(bottomFocus, fullWidthParams())
            } else if (!isMushafMode && matching.size > visibleLimit) resultPanel.addView(textButton("Load the next 20 ayahs") {
                visibleLimit += 20
                renderResults(resetLimit = false)
            }, fullWidthParams())
            applyUiLocalization(resultPanel)
            applyGeneralFont(resultPanel)
        }
        fun renderSurahDirectory() {
            searchCard.visibility = View.VISIBLE
            resultPanel.removeAllViews()
            refreshBrowseDisclosure()
            val surahs = catalog.groupBy { it.chapterNumber }.toSortedMap().values.map { verses -> verses.first() }
            resultPanel.addView(caption("${surahs.size} Surahs · choose a name to open its ayahs."))
            surahs.forEach { surah ->
                val row = textButton("${surah.chapterNumber.toString().padStart(3, '0')}    ${surah.surahName}") {
                    selectedUnitType = "surah"
                    selectedUnitNumber = surah.chapterNumber
                    recordRecentSurah(surah)
                    selectedTopic = "all"
                    topicSpinner.setSelection(0)
                    queryInput.text.clear()
                    preferences.edit().putString("reader_query", "").putString("reader_topic", "all").apply()
                    unitTypeSpinner.setSelection(unitOptions.indexOfFirst { it.first == "surah" })
                    updateUnitChoices()
                    unitNumberSpinner.setSelection(availableUnitValues("surah").indexOf(surah.chapterNumber) + 1)
                    selectedUnitNumber = surah.chapterNumber
                    renderResults()
                }
                row.textSize = 15f
                row.minHeight = dp(52)
                row.minimumHeight = dp(52)
                row.contentDescription = "Surah ${surah.chapterNumber}: ${surah.surahName}"
                resultPanel.addView(row, fullWidthParams())
            }
            applyUiLocalization(resultPanel)
        }
        rerenderResults = { renderResults() }
        showSurahDirectory = { renderSurahDirectory() }
        val savedSelectedUnitNumber = selectedUnitNumber
        updateUnitChoices()
        val restoredNumber = savedSelectedUnitNumber?.takeIf { it in availableUnitValues(selectedUnitType) }
        selectedUnitNumber = restoredNumber
        if (restoredNumber != null) unitNumberSpinner.setSelection(availableUnitValues(selectedUnitType).indexOf(restoredNumber) + 1)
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
        browsePanel.addView(fieldLabel("Translation"))
        browsePanel.addView(translationLanguageSpinner { renderResults(resetLimit = false) })
        browsePanel.addView(textButton("Display settings") { showReaderDisplayDialog { renderResults() } }, fullWidthParams())
        val transliterationToggle = CheckBox(this).apply {
            text = "Show transliteration"
            textSize = 14f
            minHeight = dp(48)
            setTextColor(COLOR_TEXT)
            isChecked = preferences.getBoolean("reader_show_transliteration", true)
        }
        transliterationToggle.setOnCheckedChangeListener { _, checked ->
            preferences.edit().putBoolean("reader_show_transliteration", checked).apply()
            renderResults()
        }
        browsePanel.addView(transliterationToggle)
        val focusToggle = CheckBox(this).apply {
            text = "Focus mode · one ayah at a time"
            textSize = 14f
            minHeight = dp(48)
            setTextColor(COLOR_TEXT)
            isChecked = readerMode == ReaderPanelHelper.MODE_FOCUS
        }
        focusToggle.setOnCheckedChangeListener { _, checked ->
            readerMode = if (checked) ReaderPanelHelper.MODE_FOCUS else ReaderPanelHelper.MODE_COMFORTABLE
            focusIndex = 0
            preferences.edit()
                .putString(ReaderPanelHelper.PREF_READER_MODE, readerMode)
                .putBoolean("reader_focus_mode", checked)
                .putInt("reader_focus_index", 0)
                .apply()
            renderModeSelector()
            renderResults()
        }
        browsePanel.addView(focusToggle)
        browsePanel.addView(textButton("Reading comfort settings") { showReaderComfortDialog() }, fullWidthParams())
        searchCard.addView(primaryButton("Search") { renderResults() }, fullWidthParams())
        queryInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) { renderResults(); true } else false
        }

        browsePanel.addView(fieldLabel("Quick links"))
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
        browsePanel.addView(quickScroll)
        browsePanel.addView(caption("Page, juz, hizb, and ruku follow the bundled Hafs structure index."))
        val reports = reportEntries()
        if (reports.isNotEmpty()) {
            val reportCard = addCard(page, "Topic-tag feedback", "Saved locally; shared only if you choose.", showSubtitleInline = true)
            reportCard.addView(caption("${reports.size} reports saved"))
            reportCard.addView(textButton("Share feedback") { shareTopicReports() }, fullWidthParams())
        }
        refreshBrowseDisclosure()
        if (readerMode == ReaderPanelHelper.MODE_MUSHAF || queryInput.text.isNotBlank() || selectedUnitNumber != null || selectedTopic != "all") renderResults()
        else renderSurahDirectory()
    }

    private fun addQuranAyahCard(
        parent: LinearLayout,
        verse: CatalogAyah,
        selectedTopic: String,
        defaultOpenTafsir: Boolean = false
    ) {
        val card = addCard(parent, verse.reference, "")
        // Legacy reader_display_mode values are ignored: essential Arabic and translation always remain visible.
        card.addView(TextView(this).apply {
            text = verse.arabic
            textSize = preferences.getInt("reader_arabic_size_sp", 26).coerceIn(20, 44).toFloat()
            gravity = Gravity.CENTER
            textDirection = View.TEXT_DIRECTION_RTL
            setTextColor(COLOR_TEXT)
            setLineSpacing(0f, preferences.getInt("reader_line_spacing_percent", 120).coerceIn(100, 180) / 100f)
            setPadding(0, dp(8), 0, dp(10))
            contentDescription = "Arabic text of ${verse.reference}"
        })
        if (preferences.getBoolean("reader_show_transliteration", true) && verse.transliteration.isNotBlank()) {
            card.addView(TextView(this).apply {
                text = highlightSearchMatch(verse.transliteration, preferences.getString("reader_query", "").orEmpty())
                textSize = 14f
                textDirection = View.TEXT_DIRECTION_LTR
                setTextColor(COLOR_SECONDARY)
                setLineSpacing(0f, preferences.getInt("reader_line_spacing_percent", 120).coerceIn(100, 180) / 100f)
                setPadding(0, 0, 0, dp(8))
            })
        }
        card.addView(TextView(this).apply {
            text = highlightSearchMatch(displayTranslation(verse), preferences.getString("reader_query", "").orEmpty())
            textSize = preferences.getInt("reader_translation_size_sp", 16).coerceIn(12, 30).toFloat()
            textDirection = View.TEXT_DIRECTION_LTR
            setTextColor(COLOR_TEXT)
            setLineSpacing(0f, preferences.getInt("reader_line_spacing_percent", 120).coerceIn(100, 180) / 100f)
            setPadding(0, 0, 0, dp(8))
        })
        val actionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(0, dp(2), 0, 0)
        }
        val initiallySaved = verse.key in favoriteKeys()
        lateinit var saveAction: android.widget.ImageButton
        saveAction = ayahIconAction(
            if (initiallySaved) R.drawable.ic_ayah_saved else R.drawable.ic_ayah_save,
            if (initiallySaved) "Remove ${verse.reference} from Library" else "Save ${verse.reference} to Library"
        ) {
            val save = verse.key !in favoriteKeys()
            setFavorite(verse, save)
            saveAction.setImageResource(if (save) R.drawable.ic_ayah_saved else R.drawable.ic_ayah_save)
            saveAction.contentDescription = if (save) "Remove ${verse.reference} from Library" else "Save ${verse.reference} to Library"
            saveAction.imageTintList = android.content.res.ColorStateList.valueOf(if (save) COLOR_GREEN else COLOR_SECONDARY)
            animateToggleFeedback(saveAction)
            if (save) queueVerse(verse)
            else Toast.makeText(this, "Removed from Library.", Toast.LENGTH_SHORT).show()
        }
        saveAction.imageTintList = android.content.res.ColorStateList.valueOf(if (initiallySaved) COLOR_GREEN else COLOR_SECONDARY)
        actionRow.addView(saveAction, compactAyahActionLayout())

        lateinit var readAction: android.widget.ImageButton
        fun refreshReadAction() {
            val marked = verse.key in dailyReadKeys()
            readAction.setImageResource(if (marked) R.drawable.ic_ayah_read_marked else R.drawable.ic_ayah_read)
            readAction.imageTintList = if (marked) null else android.content.res.ColorStateList.valueOf(COLOR_SECONDARY)
            readAction.background = rippleRounded(if (marked) COLOR_SELECTED else Color.TRANSPARENT, 10, null,
                if (isDarkTheme) 0x5546B98D else 0x3346B98D)
            readAction.contentDescription = if (marked) "Unmark ${verse.reference} as read today" else "Mark ${verse.reference} as read today"
        }
        readAction = ayahIconAction(R.drawable.ic_ayah_read, "Mark ${verse.reference} as read today") {
            if (verse.key in dailyReadKeys()) {
                unmarkAyahReadToday(verse)
                Toast.makeText(this, "${verse.reference} unmarked for today.", Toast.LENGTH_SHORT).show()
            } else {
                markAyahRead(verse)
            }
            refreshReadAction()
            animateToggleFeedback(readAction)
        }
        refreshReadAction()
        actionRow.addView(readAction, compactAyahActionLayout())

        val continueAction = ayahIconAction(R.drawable.ic_ayah_continue, "Set ${verse.reference} as Continue Reading position") {
            recordRecentSurah(verse)
            preferences.edit().putString("continue_reading_key", verse.key).apply()
            Toast.makeText(this, "Continue Reading will resume at ${verse.reference}.", Toast.LENGTH_SHORT).show()
        }
        actionRow.addView(continueAction, compactAyahActionLayout())

        val moreAction = ayahIconAction(R.drawable.ic_ayah_more, "More actions for ${verse.reference}") {
            showVerseMoreActions(verse, selectedTopic)
        }
        actionRow.addView(moreAction, compactAyahActionLayout())
        card.addView(actionRow, fullWidthParams())
        dataset?.let { ds ->
            ReaderPanelHelper.attachExpandableStudyPanels(
                context = this,
                card = card,
                verse = verse,
                dataset = ds,
                colors = themeColors,
                isMalayalamActive = preferences.getString("translation_language", "english") == "malayalam",
                malayalamTypeface = malayalamTypeface,
                defaultOpenTafsir = defaultOpenTafsir
            )
        }
    }

    private fun compactAyahActionLayout(): LinearLayout.LayoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply {
        leftMargin = dp(2)
    }

    private fun ayahIconAction(icon: Int, description: String, onClick: () -> Unit): android.widget.ImageButton =
        android.widget.ImageButton(this).apply {
            setImageResource(icon)
            imageTintList = android.content.res.ColorStateList.valueOf(COLOR_SECONDARY)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(13), dp(13), dp(13), dp(13))
            minimumWidth = dp(48)
            minimumHeight = dp(48)
            background = rippleRounded(Color.TRANSPARENT, 10, null, if (isDarkTheme) 0x332A6B5A else 0x222A6B5A)
            isFocusable = true
            contentDescription = description
            setOnClickListener { onClick() }
        }

    private fun showVerseMoreActions(verse: CatalogAyah, selectedTopic: String) {
        val isPinned = verse.key in pinnedKeys()
        val actions = listOf(
            "Copy Arabic",
            "Copy translation",
            "Copy Arabic, translation, and reference",
            "Share reference",
            "Preview share card",
            "Listen Surah",
            if (isPinned) "Unpin ayah" else "Pin ayah",
            "Personal note & tags",
            "Add to collection",
            "Report a possible text or source issue"
        ) + listOfNotNull(VerseTopicFilters.category(selectedTopic)?.let { "Flag topic label: ${it.label}" })
        AlertDialog.Builder(this).setTitle("More actions · ${verse.reference}").setItems(actions.toTypedArray()) { _, which ->
            when (which) {
                0 -> copyText("Arabic · ${verse.reference}", verse.arabic)
                1 -> copyText("Translation · ${verse.reference}", displayTranslation(verse))
                2 -> copyText("Qur’an · ${verse.reference}", "${verse.arabic}\n\n${displayTranslation(verse)}\n\n${verse.reference}")
                3 -> shareText("Qur’an reference", "Qur’an · ${verse.reference}")
                4 -> showVerseCardPreview(verse)
                5 -> playSurahAndOpenAudio(verse.chapterNumber)
                6 -> {
                    togglePin(verse)
                    Toast.makeText(this, if (verse.key in pinnedKeys()) "Pinned." else "Unpinned.", Toast.LENGTH_SHORT).show()
                }
                7 -> editFavoriteNote(verse)
                8 -> showCollectionPicker(verse)
                9 -> reportTextIssue(verse)
                else -> VerseTopicFilters.category(selectedTopic)?.let { recordTopicReport(verse, it.id) }
            }
        }.show()
    }
    private fun copyText(label: String, value: String) {
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText(label, value))
        Toast.makeText(this, "Copied to clipboard.", Toast.LENGTH_SHORT).show()
    }

    private fun shareText(title: String, value: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, value)
        }
        runCatching { startActivity(Intent.createChooser(intent, title)) }
            .onFailure { Toast.makeText(this, "No app is available to share this text.", Toast.LENGTH_LONG).show() }
    }

    private fun showVerseCardPreview(verse: CatalogAyah) {
        val backgroundColor = AppearanceColors.wallpaperBackground(preferences)
        val textColor = AppearanceColors.primaryText(backgroundColor)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(24), dp(24), dp(24))
            background = rounded(backgroundColor, 0, COLOR_BORDER)
            contentDescription = "Share card preview for ${verse.reference}"
        }
        card.addView(TextView(this).apply {
            text = verse.arabic; textSize = 28f; gravity = Gravity.CENTER
            textDirection = View.TEXT_DIRECTION_RTL; setTextColor(textColor); setLineSpacing(0f, 1.25f)
            setPadding(0, 0, 0, dp(14)); contentDescription = "Arabic verse"
        })
        card.addView(TextView(this).apply {
            text = displayTranslation(verse); textSize = 16f; gravity = Gravity.CENTER
            setTextColor(textColor); setLineSpacing(0f, 1.15f); setPadding(0, 0, 0, dp(14))
        })
        card.addView(TextView(this).apply {
            text = verse.reference; textSize = 13f; gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); setTextColor(textColor)
        })
        AlertDialog.Builder(this).setTitle("Verse card preview")
            .setMessage("Preview uses your selected wallpaper color and automatic text contrast. You can share the card as an image.")
            .setView(card)
            .setNegativeButton("Close", null)
            .setPositiveButton("Share image") { _, _ ->
                shareVerseCardImage(verse)
            }.show()
    }

    private fun shareVerseCardImage(verse: CatalogAyah) {
        val background = AppearanceColors.wallpaperBackground(preferences)
        val foreground = AppearanceColors.primaryText(background)
        val translation = displayTranslation(verse)
        val translationIsMl = DesignTokens.containsMalayalam(translation)
        val mlTypeface = if (translationIsMl) malayalamTypeface else null
        val cacheRoot = cacheDir

        shareExecutor.execute {
            val result = runCatching {
                val directory = java.io.File(cacheRoot, "verse_cards").apply { mkdirs() }
                directory.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 24L * 60L * 60L * 1000L }?.forEach { it.delete() }
                val width = 1200
                val side = 88
                val contentWidth = width - side * 2
                val arabicText = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.SUBPIXEL_TEXT_FLAG).apply {
                    color = foreground; textSize = 64f; typeface = Typeface.create("serif", Typeface.NORMAL)
                }
                val translationText = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.SUBPIXEL_TEXT_FLAG).apply {
                    color = foreground
                    textSize = if (translationIsMl) 38f else 42f
                    typeface = mlTypeface ?: Typeface.create("sans-serif", Typeface.NORMAL)
                }
                val arabicLayout = android.text.StaticLayout.Builder.obtain(verse.arabic, 0, verse.arabic.length, arabicText, contentWidth)
                    .setAlignment(android.text.Layout.Alignment.ALIGN_CENTER)
                    .setTextDirection(android.text.TextDirectionHeuristics.RTL)
                    .setLineSpacing(0f, 1.3f)
                    .setIncludePad(false)
                    .build()
                val translationLayout = android.text.StaticLayout.Builder.obtain(translation, 0, translation.length, translationText, contentWidth)
                    .setAlignment(android.text.Layout.Alignment.ALIGN_CENTER)
                    .setTextDirection(android.text.TextDirectionHeuristics.FIRSTSTRONG_LTR)
                    .setLineSpacing(0f, if (translationIsMl) 1.3f else 1.2f)
                    .setIncludePad(false)
                    .build()
                val height = (side + 74 + 70 + arabicLayout.height + 70 + translationLayout.height + 84 + 100 + side).coerceAtLeast(1200)
                val bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
                val file = java.io.File(directory, "verse_${verse.chapterNumber}_${verse.ayahNumber}_${System.currentTimeMillis()}.png")
                try {
                    val canvas = android.graphics.Canvas(bitmap)
                    canvas.drawColor(background)
                    val headerPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = foreground; textSize = 30f; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); textAlign = android.graphics.Paint.Align.CENTER
                    }
                    canvas.drawText("AYAH ON UNLOCK", width / 2f, side + 28f, headerPaint)
                    val arabicTop = side + 100
                    canvas.save(); canvas.translate(side.toFloat(), arabicTop.toFloat()); arabicLayout.draw(canvas); canvas.restore()
                    val translationTop = arabicTop + arabicLayout.height + 64
                    canvas.save(); canvas.translate(side.toFloat(), translationTop.toFloat()); translationLayout.draw(canvas); canvas.restore()
                    val referencePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = foreground; textSize = 34f; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); textAlign = android.graphics.Paint.Align.CENTER
                    }
                    canvas.drawText(verse.reference, width / 2f, (translationTop + translationLayout.height + 72).toFloat(), referencePaint)
                    file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                } finally {
                    bitmap.recycle()
                }
                Uri.Builder().scheme("content").authority("com.example.verses.versecards").appendPath(file.name).build()
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                val uri = result.getOrElse {
                    Toast.makeText(this, "Could not prepare the share card: ${it.message ?: "unknown error"}", Toast.LENGTH_LONG).show()
                    return@runOnUiThread
                }
                val captionText = "${verse.reference}\n$translation"
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TEXT, captionText)
                    clipData = android.content.ClipData.newUri(contentResolver, "Ayah on Unlock verse card", uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                runCatching {
                    startActivity(Intent.createChooser(send, "Share verse card").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                }.onFailure { Toast.makeText(this, "No app is available to share an image.", Toast.LENGTH_LONG).show() }
            }
        }
    }

    private fun highlightSearchMatch(value: String, query: String): CharSequence {
        return highlightText(value, query)
    }

    private fun highlightText(value: String, query: String): CharSequence {
        val needle = query.trim().takeIf { it.length >= 2 } ?: return value
        val start = value.indexOf(needle, ignoreCase = true)
        if (start < 0) return value
        return android.text.SpannableString(value).apply {
            setSpan(android.text.style.BackgroundColorSpan(COLOR_SELECTED), start, start + needle.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(android.text.style.ForegroundColorSpan(COLOR_TEXT), start, start + needle.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun showReaderDisplayDialog(onApply: () -> Unit) {
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(4), dp(20), 0) }
        val translation = translationLanguageSpinner()
        panel.addView(fieldLabel("Translation language")); panel.addView(translation)
        val transliteration = CheckBox(this).apply { text = "Show transliteration"; isChecked = preferences.getBoolean("reader_show_transliteration", true); minHeight = dp(48) }
        panel.addView(transliteration)
        val focus = CheckBox(this).apply { text = "Focus mode · one ayah at a time"; isChecked = preferences.getBoolean("reader_focus_mode", false); minHeight = dp(48) }
        panel.addView(focus)
        panel.addView(caption("Arabic and the selected translation always remain visible."))
        val arabic = SeekBar(this).apply { max = 24; progress = (preferences.getInt("reader_arabic_size_sp", 26) - 20).coerceIn(0, 24) }
        val translated = SeekBar(this).apply { max = 18; progress = (preferences.getInt("reader_translation_size_sp", 16) - 12).coerceIn(0, 18) }
        val spacing = SeekBar(this).apply { max = 80; progress = (preferences.getInt("reader_line_spacing_percent", 120) - 100).coerceIn(0, 80) }
        panel.addView(fieldLabel("Arabic size")); panel.addView(arabic); panel.addView(fieldLabel("Translation size")); panel.addView(translated); panel.addView(fieldLabel("Line spacing")); panel.addView(spacing)
        AlertDialog.Builder(this).setTitle("Display").setView(panel).setNegativeButton("Cancel", null).setPositiveButton("Apply") { _, _ ->
            preferences.edit().putBoolean("reader_show_transliteration", transliteration.isChecked)
                .putBoolean("reader_focus_mode", focus.isChecked).putInt("reader_focus_index", 0)
                .putInt("reader_arabic_size_sp", arabic.progress + 20).putInt("reader_translation_size_sp", translated.progress + 12)
                .putInt("reader_line_spacing_percent", spacing.progress + 100).remove("reader_display_mode").apply()
            onApply()
        }.show()
    }
    private fun showReaderComfortDialog() {
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), dp(4)) }
        fun slider(label: String, key: String, minimum: Int, maximum: Int, fallback: Int, divisor: Int = 1): SeekBar {
            panel.addView(fieldLabel(label))
            val seek = SeekBar(this).apply {
                this.max = maximum - minimum
                progress = (preferences.getInt(key, fallback) - minimum).coerceIn(0, this.max)
                contentDescription = label
                setPadding(dp(4), dp(4), dp(4), dp(4))
            }
            panel.addView(seek)
            panel.addView(caption("${minimum / divisor}–${maximum / divisor}"))
            return seek
        }
        val arabic = slider("Arabic text size (sp)", "reader_arabic_size_sp", 20, 44, 26)
        val translation = slider("Translation text size (sp)", "reader_translation_size_sp", 12, 30, 16)
        val lineSpacing = slider("Line spacing (%)", "reader_line_spacing_percent", 100, 180, 120, 100)
        AlertDialog.Builder(this).setTitle("Reading comfort")
            .setView(panel)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Apply") { _, _ ->
                preferences.edit().putInt("reader_arabic_size_sp", arabic.progress + 20)
                    .putInt("reader_translation_size_sp", translation.progress + 12)
                    .putInt("reader_line_spacing_percent", lineSpacing.progress + 100).apply()
                showTab(TAB_BROWSE)
            }.show()
    }

    private fun normalizeReaderSearch(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFD)
        .lowercase(Locale.ROOT)
        .replace(Regex("\\p{M}+"), "")
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim()

    private fun buildTopicsPage(page: LinearLayout) {
        addPageTitle(page, "Topics", "Explore ayahs through suggested themes.")
        page.addView(
            LibraryAndLearningHelper.buildTopicsDisclaimerCard(
                context = this,
                colors = themeColors,
                excludePunishmentOnly = preferences.getBoolean(LibraryAndLearningHelper.PREF_EXCLUDE_PUNISHMENT_ONLY, false),
                onToggleExclude = { checked ->
                    preferences.edit()
                        .putBoolean(LibraryAndLearningHelper.PREF_EXCLUDE_PUNISHMENT_ONLY, checked)
                        .putBoolean("force_refresh", true)
                        .apply()
                    VerseWidgetProvider.refreshAll(this)
                    Toast.makeText(
                        this,
                        if (checked) "Punishment-only ayahs excluded from wallpaper rotation."
                        else "All matching ayahs included in wallpaper rotation.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            ),
            fullWidthParams().apply { bottomMargin = dp(8) }
        )
        val card = addCard(page, "Search topics", "Suggested themes, not tafsir")
        val search = EditText(this).apply {
            hint = "Search topics, tags, or ayah text"
            setSingleLine(true)
            textSize = 14.5f
            setTextColor(COLOR_TEXT)
            setHintTextColor(COLOR_SECONDARY)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = rounded(COLOR_SURFACE, DesignRadius.SM, COLOR_BORDER)
            inputType = InputType.TYPE_CLASS_TEXT
            setText(preferences.getString("topics_query", "").orEmpty())
        }
        val searchRow = horizontalActions()
        searchRow.addView(search, LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(6) })
        searchRow.addView(secondaryButton("Clear") { search.text.clear(); preferences.edit().putString("topics_query", "").apply() },
            LinearLayout.LayoutParams(dp(88), dp(52)))
        card.addView(searchRow, fullWidthParams())
        val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        card.addView(results)
        fun render(queryText: String = "") {
            preferences.edit().putString("topics_query", queryText).apply()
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
                val topicCard = addCard(results, highlightText(category.label, queryText).toString(), "${tagged.size} ayahs")
                topicCard.addView(caption("Tags: ${category.tags.joinToString(" · ")}"))
                queryMatches.take(3).forEach { verse ->
                    topicCard.addView(TextView(this).apply {
                        text = "${verse.key} · " + highlightText(displayTranslation(verse).take(130), queryText)
                        textSize = 12f; setTextColor(COLOR_SECONDARY); setPadding(0, dp(4), 0, dp(4))
                    })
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
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val text = s?.toString().orEmpty()
                pendingTopicsSearch?.let { topicsSearchHandler.removeCallbacks(it) }
                pendingTopicsSearch = Runnable {
                    if (activeTab == TAB_TOPICS && !isFinishing && !isDestroyed) {
                        render(text)
                    }
                }.also { topicsSearchHandler.postDelayed(it, 200L) }
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })
        render(search.text.toString())
    }

    private fun buildDictionaryPage(page: LinearLayout) {
        addPageTitle(page, "Dictionary", "Arabic words and English glosses")
        dataset?.let { ds ->
            val epochDay = System.currentTimeMillis() / 86_400_000L
            page.addView(
                LibraryAndLearningHelper.buildVocabLearningSection(
                    context = this,
                    dataset = ds,
                    userDataStore = userDataStore,
                    colors = themeColors,
                    epochDay = epochDay,
                    onOpenVerse = { verse -> openReaderAt(verse) },
                    onToast = { message -> Toast.makeText(this, message, Toast.LENGTH_SHORT).show() }
                ),
                fullWidthParams()
            )
        }
        val searchCard = addCard(page, "Find a word", "Search only when you submit")
        val input = EditText(this).apply {
            hint = "Arabic, transliteration, or English"
            setSingleLine(true)
            textSize = 14.5f
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setTextColor(COLOR_TEXT)
            setHintTextColor(COLOR_SECONDARY)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = rounded(COLOR_SURFACE, DesignRadius.SM, COLOR_BORDER)
            setText(preferences.getString("dictionary_query", "").orEmpty())
        }
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val searchRow = horizontalActions()
        searchRow.addView(input, LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(6) })
        searchRow.addView(secondaryButton("Clear") {
            input.text.clear()
            preferences.edit().remove("dictionary_query").apply()
            panel.removeAllViews()
            panel.addView(caption("Enter a word, transliteration, or English gloss."))
        }, LinearLayout.LayoutParams(dp(88), dp(52)))
        searchCard.addView(searchRow, fullWidthParams())
        searchCard.addView(primaryButton("Search") { renderDictionaryResults(input, panel) }, fullWidthParams())
        searchCard.addView(panel, fullWidthParams())
        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) { renderDictionaryResults(input, panel); true } else false
        }
        panel.addView(caption("Enter a word, transliteration, or English gloss."))
        if (input.text.isNotBlank()) renderDictionaryResults(input, panel)
    }

    private fun renderDictionaryResults(input: EditText, panel: LinearLayout, visibleLimit: Int = 30) {
        val queryText = input.text.toString()
        preferences.edit().putString("dictionary_query", queryText).apply()
        panel.removeAllViews()
        val query = normalizeReaderSearch(queryText)
        if (query.isBlank()) {
            panel.addView(caption("Enter a word, transliteration, or English gloss."))
            return
        }
        runCatching {
            val matches = catalog.asSequence()
                .flatMap { verse -> verse.words.asSequence().map { word -> verse to word } }
                .filter { (verse, word) ->
                    normalizeReaderSearch("${word.arabic} ${word.transliteration} ${word.gloss} ${verse.reference}").contains(query)
                }
                .take(visibleLimit + 1)
                .toList()
            if (matches.isEmpty()) {
                panel.addView(caption("No matching word entries. Try a shorter search."))
                return
            }
            val hasMore = matches.size > visibleLimit
            val shown = matches.take(visibleLimit)
            panel.addView(caption("Showing ${shown.size}${if (hasMore) "+" else ""} matches."))
            shown.forEach { (verse, word) ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    minimumHeight = dp(62)
                    setPadding(dp(8), dp(5), dp(4), dp(5))
                    background = rippleRounded(Color.TRANSPARENT, 8, null)
                }
                row.addView(TextView(this).apply {
                    text = word.arabic
                    textSize = 23f
                    textDirection = View.TEXT_DIRECTION_RTL
                    gravity = Gravity.CENTER
                    setTextColor(COLOR_TEXT)
                }, LinearLayout.LayoutParams(dp(74), dp(52)))
                row.addView(LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(TextView(this@MainActivity).apply {
                        text = highlightText(word.gloss.ifBlank { "Word" }, queryText)
                        textSize = 14f
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        setTextColor(COLOR_TEXT)
                    })
                    addView(TextView(this@MainActivity).apply {
                        text = "${word.transliteration.ifBlank { "Arabic word" }} · ${verse.key}"
                        textSize = 12f
                        setTextColor(COLOR_SECONDARY)
                    })
                }, LinearLayout.LayoutParams(0, -2, 1f))
                row.setOnClickListener { openReaderAt(verse) }
                row.contentDescription = "${word.gloss.ifBlank { "Word" }}, ${verse.key}; open ayah"
                panel.addView(row, fullWidthParams())
            }
            if (hasMore) panel.addView(caption("More matches are available; refine the search to keep results fast."))
        }.onFailure {
            panel.removeAllViews()
            panel.addView(caption("Dictionary search could not be completed. Try a shorter search."))
        }
    }

    private fun buildStatsPage(page: LinearLayout) {
        addPageTitle(page, "Reading progress", "")
        val hideGamification = preferences.getBoolean(LibraryAndLearningHelper.PREF_HIDE_GAMIFICATION, false)
        if (!hideGamification) {
            page.addView(gameProgressCard())
        }
        val today = todayKey()
        val dailyCount = dailyReadKeys().size
        val questProgress = dailyCount.coerceAtMost(3)
        page.addView(statLine("Today", "$questProgress / 3 ayahs"), fullWidthParams())
        val activeSeconds = preferences.getLong("reading_seconds_total", 0L) +
            if (readingSessionStartedAt > 0L) ((System.currentTimeMillis() - readingSessionStartedAt).coerceAtLeast(0L) / 1000L) else 0L
        val (currentStreak, bestStreak) = readingStreaks()
        page.addView(statLine("Reading time", formatReadingTime(activeSeconds)), fullWidthParams())
        page.addView(statLine("Current streak", "$currentStreak days"), fullWidthParams())
        page.addView(statLine("Best streak", "$bestStreak days"), fullWidthParams())
        page.addView(LibraryAndLearningHelper.buildWeeklyReadingSummaryCard(this, userDataStore, themeColors),
            fullWidthParams().apply { topMargin = dp(8) })
        page.addView(LibraryAndLearningHelper.buildMemorizationSummaryCard(this, userDataStore, themeColors) {
            showTab(TAB_MEMORIZE)
        }, fullWidthParams().apply { topMargin = dp(8) })

        val hideToggle = CheckBox(this).apply {
            text = "Hide XP & gamification"
            textSize = 14f
            setTextColor(COLOR_TEXT)
            minHeight = dp(48)
            isChecked = hideGamification
            setOnCheckedChangeListener { _, checked ->
                preferences.edit().putBoolean(LibraryAndLearningHelper.PREF_HIDE_GAMIFICATION, checked).apply()
                showTab(TAB_STATS)
            }
        }
        page.addView(hideToggle, fullWidthParams().apply { topMargin = dp(8) })

        val details = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        if (!hideGamification) {
            details.addView(homeSectionLabel("Badges"), fullWidthParams())
            details.addView(gameBadgeRow(expanded = false), fullWidthParams())
        }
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
        details.addView(prayed)
        details.addView(secondaryButton("Clear history") {
            AlertDialog.Builder(this).setTitle("Clear reading history?")
                .setMessage("This removes ayah-read dates and accumulated reader time. Bookmarks, notes, and prayer check-ins stay.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Clear") { _, _ -> clearReadingStats(); showTab(TAB_STATS) }.show()
        }, fullWidthParams())
        lateinit var detailsToggle: Button
        detailsToggle = secondaryButton("Details") {
            details.visibility = if (details.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            detailsToggle.text = if (details.visibility == View.VISIBLE) "Hide details" else "Details"
        }
        page.addView(detailsToggle, fullWidthParams())
        page.addView(details, fullWidthParams())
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
        addPageTitle(page, "Duas & Zikr", "")
        val categoryNames = duas.map { it.category }.distinct().sorted()
        val searchCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(4), 0, dp(8))
        }
        page.addView(searchCard, fullWidthParams())
        val search = EditText(this).apply {
            hint = "Search duas"
            setSingleLine(true)
            textSize = 14.5f
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setTextColor(COLOR_TEXT)
            setHintTextColor(COLOR_SECONDARY)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = rounded(COLOR_SURFACE, DesignRadius.SM, COLOR_BORDER)
            contentDescription = "Search Dua occasions, Arabic, transliteration, meaning, and sources"
            setText(preferences.getString("dua_search", "").orEmpty())
        }
        val searchRow = horizontalActions()
        searchRow.addView(search, LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(6) })
        searchRow.addView(secondaryButton("Clear") {
            search.text.clear()
            preferences.edit().remove("dua_search").apply()
        }, LinearLayout.LayoutParams(dp(88), dp(52)))
        searchCard.addView(searchRow, fullWidthParams())

        var selectedCategory: String? = preferences.getString("dua_selected_category", null)
        var expandedDuaId: String? = preferences.getString("dua_expanded_id", null)
        val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val occasionScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setPadding(0, dp(4), 0, dp(6))
        }
        val occasionButtons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        occasionScroll.addView(occasionButtons, ViewGroup.LayoutParams(-2, -2))
        searchCard.addView(occasionScroll, fullWidthParams())
        searchCard.addView(results)

        fun duaSearchMatches(query: String): List<DuaEntry> {
            val normalized = normalizeReaderSearch(query)
            return duas.filter { dua ->
                (selectedCategory == null || dua.category == selectedCategory) &&
                    (normalized.isBlank() || normalizeReaderSearch(listOf(
                        dua.category, dua.occasion, dua.arabic, dua.transliteration,
                        dua.meaning, dua.sourceReference, dua.status, dua.notes
                    ).joinToString(" ")).contains(normalized))
            }
        }

        fun shareDua(dua: DuaEntry) {
            val text = buildString {
                append(dua.occasion).append("\n\n")
                append(dua.arabic).append("\n\n")
                if (dua.transliteration.isNotBlank()) append(dua.transliteration).append("\n\n")
                append(dua.meaning).append("\n\nSource: ").append(dua.sourceReference)
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            runCatching { startActivity(Intent.createChooser(intent, "Share dua")) }
        }

        fun copyDua(dua: DuaEntry) {
            val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            val text = "${dua.arabic}\n\n${dua.meaning}\n\n${dua.sourceReference}"
            clipboard.setPrimaryClip(android.content.ClipData.newPlainText(dua.occasion, text))
            Toast.makeText(this, "Dua copied", Toast.LENGTH_SHORT).show()
        }

        fun render() {
            results.removeAllViews()
            occasionButtons.removeAllViews()
            val queryText = search.text.toString()
            val matches = duaSearchMatches(queryText)
            preferences.edit().putString("dua_search", queryText)
                .putString("dua_selected_category", selectedCategory)
                .putString("dua_expanded_id", expandedDuaId).apply()

            categoryNames.forEach { category ->
                val categoryDuas = duas.filter { it.category == category }
                occasionButtons.addView(
                    LibraryAndLearningHelper.buildDuaOccasionChip(
                        context = this,
                        category = category,
                        count = categoryDuas.size,
                        selected = selectedCategory == category,
                        colors = themeColors
                    ) {
                        selectedCategory = if (selectedCategory == category) null else category
                        expandedDuaId = null
                        render()
                    },
                    LinearLayout.LayoutParams(-2, dp(48)).apply { rightMargin = dp(8) }
                )
            }

            selectedCategory?.let { category ->
                val count = duas.count { it.category == category }
                results.addView(homeSectionLabel("$category · $count ${if (count == 1) "dua" else "duas"}"), fullWidthParams())
            }
            if (matches.isEmpty()) {
                results.addView(caption("No duas match. Try a shorter occasion or meaning."))
                return
            }
            val grouped = matches.groupBy { it.category }.toSortedMap()
            grouped.forEach { (category, categoryDuas) ->
                results.addView(homeSectionLabel(category), fullWidthParams())
                categoryDuas.forEach { dua ->
                    val expanded = expandedDuaId == dua.id
                    val entry = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        background = rippleRounded(if (expanded) COLOR_SURFACE_ALT else Color.TRANSPARENT, 10, null)
                        setPadding(dp(8), dp(2), dp(4), dp(2))
                    }
                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        minimumHeight = dp(56)
                    }
                    row.addView(TextView(this).apply {
                        text = if (expanded) "▾" else "›"
                        textSize = 22f
                        setTextColor(COLOR_GREEN)
                        gravity = Gravity.CENTER
                    }, LinearLayout.LayoutParams(dp(32), dp(52)))
                    row.addView(LinearLayout(this@MainActivity).apply {
                        orientation = LinearLayout.VERTICAL
                        addView(TextView(this@MainActivity).apply {
                            text = highlightText(dua.occasion, queryText)
                            textSize = 15f
                            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                            setTextColor(COLOR_TEXT)
                        })
                        addView(TextView(this@MainActivity).apply {
                            text = highlightText(dua.meaning, queryText).toString().take(110)
                            textSize = 12f
                            setTextColor(COLOR_SECONDARY)
                            maxLines = 2
                        })
                    }, LinearLayout.LayoutParams(0, -2, 1f))
                    row.setOnClickListener {
                        expandedDuaId = if (expandedDuaId == dua.id) null else dua.id
                        render()
                    }
                    row.contentDescription = "${if (expanded) "Collapse" else "Expand"} ${dua.occasion}"
                    entry.addView(row, fullWidthParams())
                    val badgeRow = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        setPadding(dp(36), dp(2), dp(8), dp(4))
                        addView(LibraryAndLearningHelper.buildDuaBadge(this@MainActivity, dua, themeColors))
                    }
                    entry.addView(badgeRow, fullWidthParams())
                    if (expanded) {
                        entry.addView(TextView(this).apply {
                            text = dua.arabic
                            textSize = 25f
                            textDirection = View.TEXT_DIRECTION_RTL
                            gravity = Gravity.CENTER
                            setTextColor(COLOR_TEXT)
                            setLineSpacing(0f, 1.2f)
                            setPadding(dp(8), dp(10), dp(8), dp(10))
                        }, fullWidthParams())
                        if (dua.transliteration.isNotBlank()) entry.addView(TextView(this).apply {
                            text = dua.transliteration
                            textSize = 13f
                            setTextColor(COLOR_SECONDARY)
                            setPadding(dp(8), dp(2), dp(8), dp(6))
                        }, fullWidthParams())
                        entry.addView(TextView(this).apply {
                            text = dua.meaning
                            textSize = 15f
                            setTextColor(COLOR_TEXT)
                            setLineSpacing(0f, 1.15f)
                            setPadding(dp(8), dp(4), dp(8), dp(4))
                        }, fullWidthParams())
                        entry.addView(
                            LibraryAndLearningHelper.buildDuaSourceDisclosure(this, dua, themeColors) {
                                runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(dua.sourceUrl))) }
                                    .onFailure { Toast.makeText(this@MainActivity, "Unable to open the source link.", Toast.LENGTH_SHORT).show() }
                            },
                            fullWidthParams()
                        )
                        val actions = horizontalActions()
                        actions.addView(textButton("Copy") { copyDua(dua) }, LinearLayout.LayoutParams(0, -2, 1f))
                        actions.addView(textButton("Share") { shareDua(dua) }, LinearLayout.LayoutParams(0, -2, 1f))
                        entry.addView(actions, fullWidthParams())
                    }
                    results.addView(entry, fullWidthParams())
                }
            }
        }

        val searchHandler = Handler(Looper.getMainLooper())
        var pendingSearch: Runnable? = null
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                preferences.edit().putString("dua_search", s?.toString().orEmpty()).apply()
                pendingSearch?.let { searchHandler.removeCallbacks(it) }
                pendingSearch = Runnable { render() }.also { searchHandler.postDelayed(it, 220L) }
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })
        search.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) { pendingSearch?.let { searchHandler.removeCallbacks(it) }; render(); true } else false
        }
        render()
    }

    private fun duaOccasionButton(category: String, count: Int, selected: Boolean, onClick: () -> Unit): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(2), dp(2), dp(2), dp(2))
        background = rippleRounded(
            if (selected) COLOR_SELECTED else if (isDarkTheme) 0xFF142521.toInt() else COLOR_SURFACE_ALT,
            14,
            if (selected) COLOR_GREEN else null,
            if (isDarkTheme) 0x443C8C70 else 0x223C8C70
        )
        isClickable = true
        isFocusable = true
        contentDescription = "${if (selected) "Selected " else "Open "}$category, $count duas"
        setOnClickListener { onClick() }
        addView(TextView(this@MainActivity).apply {
            text = category.firstOrNull()?.uppercaseChar()?.toString() ?: "•"
            textSize = 19f
            typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
            gravity = Gravity.CENTER
            setTextColor(COLOR_GREEN)
            background = rounded(if (selected) COLOR_SELECTED else COLOR_SURFACE, 50, if (selected) COLOR_GREEN else COLOR_BORDER)
            contentDescription = "${if (selected) "Selected" else "Open"} $category; $count ${if (count == 1) "dua" else "duas"}"
        }, LinearLayout.LayoutParams(dp(40), dp(40)))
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
            background = rippleRounded(COLOR_SURFACE, 0, COLOR_BORDER)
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
                .onFailure { Toast.makeText(this, "Unable to open sources document.", Toast.LENGTH_SHORT).show() }
        }, fullWidthParams())
        val sources = addCard(page, "Sources & Licenses", "Offline attribution summary for bundled texts, data, fonts, and libraries.")
        listOf(
            "Arabic Qur’an text" to "Tanzil (tanzil.net) · CC BY 3.0.",
            "English translation" to "Saheeh International (bundled via quran-json; redistribution status noted for review).",
            "Malayalam translation" to "QuranEnc (quranenc.com) · Abdul Hamid Haidar & Kunhi Muhammad, edition 1.0.3.",
            "Ayah tafsir (English)" to "Tafsir Center · Al-Mukhtasar fi Tafsir al-Qur'an al-Karim (tafsir.net) · CC BY 4.0 · adapted and indexed offline.",
            "Topic annotations" to "QSAC · CC BY 4.0 · subset adapted for topic filters.",
            "Qur’an dataset packaging" to "@kmaslesa · quran-json v1.0.6 · ISC license.",
            "Qur’an structure metadata" to "quran-meta v7.0.0 · MIT license.",
            "Malayalam font" to "Noto Sans Malayalam · SIL OFL 1.1.",
            "Prayer time calculation" to "Adhan Java v1.2.1 (com.batoulapps.adhan) · MIT license."
        ).forEach { (title, detail) ->
            sources.addView(TextView(this).apply {
                text = title
                textSize = 14f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(COLOR_TEXT)
                setPadding(0, dp(6), 0, dp(1))
            })
            sources.addView(caption(detail))
        }
        val creator = addCard(page, "Creator", "Built by Mohamed Afnnan.")
        creator.addView(caption("The app works offline for bundled reading content. External links open only when you choose them."))
    }

    private fun openReaderAt(verse: CatalogAyah) {
        recordRecentSurah(verse)
        preferences.edit().putString("reader_query", "").putString("reader_topic", "all")
            .putString("reader_start_ayah_key", verse.key)
            .putString("continue_reading_key", verse.key)
            .putString("reader_unit_type", "surah")
            .putInt("reader_unit_number", verse.chapterNumber)
            .putLong("recent_ayah_${verse.key}", System.currentTimeMillis())
            .apply()
        showTab(TAB_BROWSE, restoreSavedScroll = false)
    }

    private fun recordRecentSurah(verse: CatalogAyah) {
        preferences.edit().putLong("recent_surah_${verse.chapterNumber}", System.currentTimeMillis()).apply()
    }

    private fun recentSurahs(): List<CatalogAyah> = catalog.groupBy { it.chapterNumber }
        .toSortedMap().values.map { it.first() }
        .mapNotNull { first -> preferences.getLong("recent_surah_${first.chapterNumber}", 0L).takeIf { it > 0L }?.let { first to it } }
        .sortedByDescending { it.second }.take(4).map { it.first }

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
            .putStringSet("reading_dates", dates).putString("last_read_ayah_key", verse.key)
            .putString("continue_reading_key", verse.key).putLong("recent_ayah_${verse.key}", System.currentTimeMillis()).apply()
        recordRecentSurah(verse)
        userDataStore.recordReading(today, ayahsDelta = 1, secondsDelta = 0, surahNumber = verse.chapterNumber)
        val (streak, _) = readingStreaks()
        val hideXp = preferences.getBoolean(LibraryAndLearningHelper.PREF_HIDE_GAMIFICATION, false)
        val toastText = if (hideXp) "${verse.key} marked as read · $streak day streak"
        else "${verse.key} marked as read · +10 XP · $streak day streak"
        Toast.makeText(this, toastText, Toast.LENGTH_SHORT).show()
    }

    private fun unmarkAyahReadToday(verse: CatalogAyah) {
        val today = todayKey()
        val daily = dailyReadKeys().toMutableSet().apply { remove(verse.key) }
        val dates = preferences.getStringSet("reading_dates", emptySet())?.toMutableSet() ?: mutableSetOf()
        val editor = preferences.edit()
        if (daily.isEmpty()) {
            editor.remove("read_ayahs_$today")
            dates.remove(today)
        } else editor.putStringSet("read_ayahs_$today", daily)
        editor.putStringSet("reading_dates", dates).apply()
        // Lifetime read history and XP are intentionally retained; only today's check-off is reversible.
    }

    private fun startReadingSessionIfNeeded() {
        if (readingSessionStartedAt == 0L) readingSessionStartedAt = System.currentTimeMillis()
    }

    private fun recordReadingSession() {
        val started = readingSessionStartedAt
        if (started <= 0L) return
        val elapsed = ((System.currentTimeMillis() - started).coerceAtLeast(0L) / 1000L)
        if (elapsed > 0L) {
            preferences.edit().putLong("reading_seconds_total", preferences.getLong("reading_seconds_total", 0L) + elapsed).apply()
            userDataStore.recordReading(todayKey(), ayahsDelta = 0, secondsDelta = elapsed.toInt())
        }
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
        userDataStore.clearReadingLogs()
    }

    private fun pinnedKeys(): Set<String> = preferences.getStringSet("pinned_ayahs", emptySet())?.toSet() ?: emptySet()

    private fun togglePin(verse: CatalogAyah) {
        val pins = pinnedKeys().toMutableSet()
        val pinned = pins.add(verse.key)
        if (!pinned) pins.remove(verse.key)
        preferences.edit().putStringSet("pinned_ayahs", pins).apply()
        userDataStore.setPinned(verse.key, pinned)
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

    private fun showRenameCollectionDialog(oldName: String) {
        val input = EditText(this).apply {
            setText(oldName)
            setSingleLine(true)
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        AlertDialog.Builder(this).setTitle("Rename collection").setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                val newName = input.text.toString().trim().take(40)
                val collections = libraryCollections()
                when {
                    newName.isBlank() -> Toast.makeText(this, "Enter a collection name.", Toast.LENGTH_SHORT).show()
                    !newName.equals(oldName, ignoreCase = true) && collections.keys.any { it.equals(newName, ignoreCase = true) } ->
                        Toast.makeText(this, "That collection already exists.", Toast.LENGTH_SHORT).show()
                    else -> {
                        val updated = collections.toMutableMap().apply { remove(oldName); put(newName, collections[oldName].orEmpty()) }
                        saveLibraryCollections(updated)
                        val editor = preferences.edit()
                        if (preferences.getString("library_open_collection", null) == oldName) editor.putString("library_open_collection", newName)
                        if (preferences.getString("library_filter", null) == "collection:$oldName") editor.putString("library_filter", "collection:$newName")
                        editor.apply()
                        showTab(TAB_SAVED)
                    }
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
        val notesByKey = userDataStore.getAllNotes().associateBy { it.ayahKey }
        val collectionKeys = collections.values.flatten().toSet()
        val libraryKeys = saved + pinned + collectionKeys + notesByKey.keys
        if (preferences.getString("library_filter", "all") in setOf("bookmarks", "pins")) preferences.edit().putString("library_filter", "all").putBoolean("library_saved_migration_v2", true).apply()
        val openCollection = preferences.getString("library_open_collection", null)
        addPageTitle(page, "Library", "")

        val overview = addCard(page, "Your ayahs", "")
        overview.addView(caption("${saved.size} bookmarks · ${pinned.size} pins · ${notesByKey.size} notes · ${collections.size} collections"))
        if (openCollection != null) overview.addView(textButton("All saved ayahs") {
            preferences.edit().remove("library_open_collection").putString("library_filter", "all").apply()
            showTab(TAB_SAVED)
        }, fullWidthParams())
        addFavoritesOnlyControl(overview)

        val collectionPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(0, dp(4), 0, 0)
        }
        val collectionHeader = horizontalActions()
        lateinit var collectionToggle: Button
        collectionToggle = secondaryButton("Collections · ${collections.size}") {
            collectionPanel.visibility = if (collectionPanel.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            collectionToggle.text = if (collectionPanel.visibility == View.VISIBLE) "Hide collections" else "Collections · ${collections.size}"
        }
        collectionHeader.addView(collectionToggle, LinearLayout.LayoutParams(0, dp(48), 1f).apply { rightMargin = dp(6) })
        collectionHeader.addView(ayahIconAction(R.drawable.ic_add, "New collection") { showCreateCollectionDialog() },
            LinearLayout.LayoutParams(dp(48), dp(48)))
        overview.addView(collectionHeader, fullWidthParams())
        overview.addView(collectionPanel, fullWidthParams())
        if (collections.isEmpty()) collectionPanel.addView(caption("No collections yet."))
        collections.keys.sorted().forEach { name ->
            val count = collections[name].orEmpty().size
            val row = horizontalActions()
            row.addView(textButton("$name · $count") {
                preferences.edit().putString("library_open_collection", name).putString("library_filter", "collection:$name").apply()
                showTab(TAB_SAVED)
            }, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(textButton("Edit") { showRenameCollectionDialog(name) }, LinearLayout.LayoutParams(dp(64), -2))
            row.addView(textButton("Delete") {
                AlertDialog.Builder(this).setTitle("Delete $name?")
                    .setMessage("This removes the folder only. Bookmarks and pins stay in your library.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Delete") { _, _ ->
                        val previousCollections = libraryCollections()
                        val previousOpenCollection = preferences.getString("library_open_collection", null)
                        val previousFilter = preferences.getString("library_filter", "all") ?: "all"
                        val updated = previousCollections.toMutableMap().apply { remove(name) }
                        saveLibraryCollections(updated)
                        val editor = preferences.edit()
                        if (previousOpenCollection == name) editor.remove("library_open_collection")
                        if (previousFilter == "collection:$name") editor.putString("library_filter", "all")
                        editor.apply()
                        showTab(TAB_SAVED)
                        showUndoBanner("Collection deleted") {
                            saveLibraryCollections(previousCollections)
                            val restore = preferences.edit().putString("library_filter", previousFilter)
                            if (previousOpenCollection != null) restore.putString("library_open_collection", previousOpenCollection)
                            else restore.remove("library_open_collection")
                            restore.apply()
                            showTab(TAB_SAVED)
                        }
                    }.show()
            }, LinearLayout.LayoutParams(dp(80), -2))
            collectionPanel.addView(row)
        }

        val tagNames = catalog.filter { it.key in libraryKeys }.flatMap { favoriteTags(it) }.distinct().sorted()
        val filterOptions = buildList {
            add("all" to "All saved ayahs")
            add("recent" to "Recently opened")
            add("notes" to "Personal notes")
            add("annotated" to "With notes or tags")
            collections.keys.sorted().forEach { add("collection:$it" to "Collection · $it") }
            tagNames.forEach { add("tag:$it" to "Tag · $it") }
        }
        val sortOptions = listOf("recent" to "Sort: Recent", "surah" to "Sort: Surah order", "bookmarked" to "Sort: Bookmarked first")
        val savedSort = preferences.getString("library_sort", "recent") ?: "recent"
        val sortSpinner = spinner(sortOptions.map { it.second }, sortOptions.indexOfFirst { it.first == savedSort }.coerceAtLeast(0))
        sortSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            private var first = true
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (first) { first = false; return }
                preferences.edit().putString("library_sort", sortOptions[position].first).apply()
                showTab(TAB_SAVED)
            }
        }
        val savedFilter = preferences.getString("library_filter", "all") ?: "all"
        val filterSpinner = spinner(filterOptions.map { it.second }, filterOptions.indexOfFirst { it.first == savedFilter }.coerceAtLeast(0))
        filterSpinner.contentDescription = if (preferences.getString("interface_language", "en") == "ml") "ശേഖരം ഫിൽട്ടർ ചെയ്യുക" else "Filter Library items"
        filterSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            private var first = true
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (first) { first = false; return }
                val key = filterOptions[position].first
                val editor = preferences.edit().putString("library_filter", key)
                if (key.startsWith("collection:")) editor.putString("library_open_collection", key.removePrefix("collection:"))
                else editor.remove("library_open_collection")
                editor.apply()
                showTab(TAB_SAVED)
            }
        }

        if (saved.isNotEmpty()) {
            overview.addView(secondaryButton("Clear Library") {
                AlertDialog.Builder(this)
                    .setTitle("Remove all saved ayahs?")
                    .setMessage("This removes bookmark, pin, and collection membership. Notes and tags remain preserved on this phone.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Remove all") { _, _ ->
                        preferences.edit().putStringSet("favorite_ayahs", emptySet()).putStringSet("pinned_ayahs", emptySet())
                            .putString("library_collections", "{}").putBoolean("favorites_only", false).putBoolean("force_refresh", true).apply()
                        showTab(TAB_SAVED)
                    }.show()
            }, fullWidthParams())
        }

        val currentFilter = preferences.getString("library_filter", "all") ?: "all"
        val allowedKeys = if (openCollection != null) collections[openCollection].orEmpty() else libraryKeys
        val recentCutoff = System.currentTimeMillis() - 30L * 24L * 60L * 60L * 1000L
        val versesUnsorted = catalog.filter { verse ->
            verse.key in allowedKeys && when {
                currentFilter == "bookmarks" -> verse.key in saved
                currentFilter == "pins" -> verse.key in pinned
                currentFilter == "notes" -> notesByKey.containsKey(verse.key) || preferences.getString(favoriteNoteKey(verse), null).orEmpty().isNotBlank()
                currentFilter == "recent" -> preferences.getLong("recent_ayah_${verse.key}", 0L) >= recentCutoff
                currentFilter == "annotated" -> notesByKey.containsKey(verse.key) || preferences.getString(favoriteNoteKey(verse), null).orEmpty().isNotBlank() || favoriteTags(verse).isNotEmpty()
                currentFilter.startsWith("tag:") -> currentFilter.removePrefix("tag:") in favoriteTags(verse)
                currentFilter.startsWith("collection:") -> verse.key in collections[currentFilter.removePrefix("collection:")].orEmpty()
                else -> true
            }
        }
        val verses = when (savedSort) {
            "surah" -> versesUnsorted.sortedWith(compareBy({ it.chapterNumber }, { it.ayahNumber }))
            "bookmarked" -> versesUnsorted.sortedWith(compareByDescending<CatalogAyah> { it.key in saved }.thenByDescending { preferences.getLong("recent_ayah_${it.key}", 0L) })
            else -> versesUnsorted.sortedByDescending { preferences.getLong("recent_ayah_${it.key}", 0L) }
        }
        val listTitle = if (openCollection == null) "Saved ayahs" else openCollection
        val listCard = addCard(page, listTitle, "${verses.size} ayahs")
        val filterSortRow = horizontalActions()
        filterSortRow.addView(filterSpinner, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6) })
        filterSortRow.addView(sortSpinner, LinearLayout.LayoutParams(0, -2, 1f))
        listCard.addView(filterSortRow, fullWidthParams())
        if (verses.isEmpty()) {
            listCard.addView(caption(if (openCollection == null) "No saved ayahs yet. Save an ayah from the Qur’an reader." else "This collection is empty."))
            if (openCollection == null) {
                listCard.addView(secondaryButton("Open Qur’an") { showTab(TAB_BROWSE) }.apply {
                    minHeight = dp(48)
                    minimumHeight = dp(48)
                }, fullWidthParams().apply { topMargin = dp(8) })
            }
        } else {
            val search = EditText(this).apply {
                hint = "Search references, translations, notes, or tags"
                textSize = 14.5f
                setSingleLine(true)
                inputType = InputType.TYPE_CLASS_TEXT
                setTextColor(COLOR_TEXT)
                setHintTextColor(COLOR_SECONDARY)
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = rounded(COLOR_SURFACE, DesignRadius.SM, COLOR_BORDER)
                setText(preferences.getString("library_query", "").orEmpty())
            }
            val searchRow = horizontalActions()
            searchRow.addView(search, LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(6) })
            searchRow.addView(secondaryButton("Clear") { search.text.clear(); preferences.edit().putString("library_query", "").apply() },
                LinearLayout.LayoutParams(dp(88), dp(52)))
            listCard.addView(searchRow, fullWidthParams())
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
                val note = notesByKey[verse.key]?.noteText?.ifBlank { null }
                    ?: preferences.getString(favoriteNoteKey(verse), null).orEmpty()
                val tags = favoriteTags(verse)
                if (note.isNotBlank()) card.addView(caption("Note: $note"))
                if (tags.isNotEmpty()) card.addView(caption("Tags: ${tags.joinToString(", ")}"))
                val actionsPanel = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    visibility = View.GONE
                }
                lateinit var actionsToggle: Button
                actionsToggle = textButton("Actions ▾") {
                    val open = actionsPanel.visibility != View.VISIBLE
                    actionsPanel.visibility = if (open) View.VISIBLE else View.GONE
                    actionsToggle.text = if (open) "Actions ▴" else "Actions ▾"
                }
                card.addView(actionsToggle, LinearLayout.LayoutParams(-2, dp(48)))
                actionsPanel.addView(secondaryButton(if (note.isBlank() && tags.isEmpty()) "Add note or tags" else "Edit note or tags") {
                    editFavoriteNote(verse)
                }, fullWidthParams())
                val actions = horizontalActions()
                actions.addView(textButton("Remove from Library") {
                    val oldFavorites = favoriteKeys(); val oldPins = pinnedKeys(); val oldCollections = libraryCollections()
                    setFavorite(verse, false); if (verse.key in pinnedKeys()) togglePin(verse)
                    val updatedCollections = oldCollections.mapValues { (_, keys) -> keys - verse.key }
                    saveLibraryCollections(updatedCollections); showTab(TAB_SAVED)
                    showUndoBanner("Removed from Library") {
                        preferences.edit().putStringSet("favorite_ayahs", oldFavorites).putStringSet("pinned_ayahs", oldPins).apply()
                        saveLibraryCollections(oldCollections); showTab(TAB_SAVED)
                    }
                }, LinearLayout.LayoutParams(0, -2, 1f))
                actions.addView(textButton("Add to collection") { showCollectionPicker(verse) }, LinearLayout.LayoutParams(0, -2, 1f))
                actionsPanel.addView(actions)
                if (openCollection != null) actionsPanel.addView(textButton("Remove from this collection") {
                    updateCollectionMembership(openCollection, verse.key, false)
                    showTab(TAB_SAVED)
                    showUndoBanner("Removed from $openCollection") {
                        updateCollectionMembership(openCollection, verse.key, true)
                        showTab(TAB_SAVED)
                    }
                }, fullWidthParams())
                card.addView(actionsPanel)
                searchableCards.add(card to normalizeReaderSearch(listOf(
                    verse.reference, displayTranslation(verse), note, tags.joinToString(" ")
                ).joinToString(" ")))
            }
            search.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    preferences.edit().putString("library_query", s?.toString().orEmpty()).apply()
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
        val detail = addCard(parent, verse.reference, "")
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

    private fun nextPrayerReminderStatus(): String {
        if (!preferences.getBoolean("prayer_reminders_enabled", false)) return "Reminders are off; no prayer reminder is scheduled."
        val now = Date()
        val tomorrow = java.util.Calendar.getInstance().apply { time = now; add(java.util.Calendar.DAY_OF_YEAR, 1) }.time
        val next = (PrayerSchedule.events(this, now).orEmpty() + PrayerSchedule.events(this, tomorrow).orEmpty())
            .map { event ->
                val lead = preferences.getInt(PrayerReminderScheduler.leadKey(event.name), 0).coerceIn(0, 60)
                Triple(event, lead, event.time.time - lead * 60_000L)
            }
            .filter { (event, _, trigger) -> trigger > now.time && preferences.getBoolean("prayer_reminder_${event.name.lowercase()}", true) }
            .minByOrNull { it.third }
            ?: return if (prayerCoordinates() == null) "Set a location to calculate the next reminder." else "No enabled future prayer reminder was found today."
        val time = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(Date(next.third))
        val lead = if (next.second == 0) "at prayer time" else "${next.second} min before prayer time"
        return "Next configured reminder: ${next.first.name} at $time · $lead. Android delivery is best-effort."
    }

    private var activeTonePreview: android.media.Ringtone? = null

    @Suppress("DEPRECATION")
    private fun previewPrayerTone(name: String) {
        val saved = preferences.getString("prayer_tone_${name.lowercase()}", "DEFAULT") ?: "DEFAULT"
        if (saved == "SILENT") {
            Toast.makeText(this, "This prayer reminder is set to silent.", Toast.LENGTH_SHORT).show()
            return
        }
        if (saved == "VIBRATE") {
            val vibrator = if (Build.VERSION.SDK_INT >= 31) getSystemService(android.os.VibratorManager::class.java)?.defaultVibrator
                else getSystemService(VIBRATOR_SERVICE) as? android.os.Vibrator
            if (vibrator != null) {
                if (Build.VERSION.SDK_INT >= 26) vibrator.vibrate(android.os.VibrationEffect.createOneShot(320L, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
                else vibrator.vibrate(320L)
                Toast.makeText(this, "Previewing $name reminder vibration.", Toast.LENGTH_SHORT).show()
            } else Toast.makeText(this, "Vibration is unavailable on this device.", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = if (saved == "DEFAULT" || saved.isBlank()) android.provider.Settings.System.DEFAULT_NOTIFICATION_URI
        else runCatching { Uri.parse(saved) }.getOrNull()
        if (uri == null) {
            Toast.makeText(this, "The selected tone is unavailable.", Toast.LENGTH_LONG).show()
            return
        }
        activeTonePreview?.let { runCatching { it.stop() } }
        val ringtone = runCatching { RingtoneManager.getRingtone(this, uri) }.getOrNull()
        if (ringtone == null) {
            Toast.makeText(this, "The selected tone could not be previewed.", Toast.LENGTH_LONG).show()
            return
        }
        activeTonePreview = ringtone
        ringtone.audioAttributes = android.media.AudioAttributes.Builder()
            .setUsage(android.media.AudioAttributes.USAGE_ALARM)
            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        runCatching {
            if (Build.VERSION.SDK_INT < 28) {
                @Suppress("DEPRECATION")
                ringtone.streamType = android.media.AudioManager.STREAM_ALARM
            }
            ringtone.play()
            if (!ringtone.isPlaying) error("The selected tone did not start")
        }.onFailure {
            activeTonePreview = null
            Toast.makeText(this, "The selected tone could not be played.", Toast.LENGTH_LONG).show()
            return
        }
        Toast.makeText(this, "Previewing $name reminder tone for a few seconds.", Toast.LENGTH_SHORT).show()
        Handler(Looper.getMainLooper()).postDelayed({
            if (activeTonePreview === ringtone) {
                runCatching { ringtone.stop() }
                activeTonePreview = null
            }
        }, 4_000L)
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
        body.addView(secondaryButton("Preview current tone") { previewPrayerTone(name) }, fullWidthParams())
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
                showTab(TAB_PRAYER)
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
        if (button != null) {
            val label = surahButtonLabel()
            button.text = label
            button.contentDescription = "Choose Surahs. $label"
        }
        val disclosure = pageHost.findViewWithTag<Button>("wallpaper_filter_disclosure")
        if (disclosure != null) {
            val topic = if (activeTopic() == "all") "All ayahs" else VerseTopicFilters.category(activeTopic())?.label ?: "Selected topic"
            updateDisclosureButton(disclosure, "Filter options", "${surahButtonLabel()} · $topic", disclosure.isSelected)
        }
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
        // Sync bookmark state in SQLite; personal notes in ayah_notes are NEVER removed here.
        userDataStore.setBookmarked(verse.key, favorite)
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
        val existingNote = userDataStore.getNote(verse.key)?.noteText
            ?: preferences.getString(favoriteNoteKey(verse), "").orEmpty()
        val reflection = EditText(this).apply {
            setText(existingNote)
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
            .setMessage("Personal notes are stored separately in your local database and kept even if a bookmark is removed.")
            .setView(container)
            .setNegativeButton("Cancel", null)
            .setNeutralButton("Clear") { _, _ ->
                preferences.edit().remove(favoriteNoteKey(verse)).remove(favoriteTagsKey(verse)).apply()
                userDataStore.deleteNote(verse.key)
                userDataStore.setTags(verse.key, emptyList())
                if (activeTab == TAB_SAVED) showTab(TAB_SAVED)
            }
            .setPositiveButton("Save") { _, _ ->
                val note = reflection.text.toString().trim().take(1000)
                val tagList = tags.text.toString().split(',').map { it.trim().take(32) }.filter { it.isNotBlank() }.distinct().take(12)
                preferences.edit().putString(favoriteNoteKey(verse), note).putString(favoriteTagsKey(verse), tagList.joinToString(", ")).apply()
                userDataStore.upsertNote(verse.key, note)
                userDataStore.setTags(verse.key, tagList)
                Toast.makeText(this, "Reflection saved.", Toast.LENGTH_SHORT).show()
                if (activeTab == TAB_SAVED) showTab(TAB_SAVED)
            }.show()
    }

    private val backupPreferenceKeys = setOf(
        "translation_language", "theme", DesignTokens.PREF_THEME_MODE, DesignTokens.PREF_THEME_PALETTE, AppearanceColors.PRESET_KEY, AppearanceColors.PREFERENCE_KEY, "refresh_interval_minutes", "topic_filter", "selected_surahs", "favorites_only",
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
        key == DesignTokens.PREF_THEME_MODE -> DesignTokens.AppThemeMode.SYSTEM.key
        key == DesignTokens.PREF_THEME_PALETTE -> DesignTokens.AppThemePalette.CONTEMPORARY.key
        key == AppearanceColors.PRESET_KEY -> ""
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

    private fun buildCurrentBackupSnapshot(): BackupSnapshot {
        val prefsMap = buildMap<String, String> {
            backupPreferenceKeys.forEach { key ->
                if (key == AppearanceColors.PRESET_KEY && !preferences.contains(key)) return@forEach
                if (key == AppearanceColors.PREFERENCE_KEY && !preferences.contains(key)) return@forEach
                val value = preferences.all[key] ?: backupDefaultPreference(key)
                put(key, value.toString())
            }
        }
        return BackupSnapshot(
            preferences = prefsMap,
            bookmarks = userDataStore.getAllBookmarks(),
            notes = userDataStore.getAllNotes(),
            memorization = userDataStore.getAllMemorizationCards(),
            vocab = userDataStore.getAllVocabWords()
        )
    }

    private fun checkPendingBackupImport() {
        val pendingRaw = runCatching { BackupManager.readPendingImport(cacheDir) }.getOrNull() ?: return
        val preview = runCatching { BackupManager.preview(pendingRaw) }.getOrNull() ?: run {
            BackupManager.clearPendingImport(cacheDir)
            return
        }
        LibraryAndLearningHelper.showBackupPreviewDialog(this, preview) { mode ->
            applyBackupRestoreV2(pendingRaw, mode)
        }
    }

    private fun exportBackup() {
        val json = BackupManager.encode(buildCurrentBackupSnapshot())
        pendingBackupJson = json
        startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "ayah-on-unlock-backup-v2.json")
        }, REQUEST_EXPORT_BACKUP)
    }

    private fun importBackup() {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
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
                if (picked == null) Toast.makeText(this, "$prayer tone saved as silent.", Toast.LENGTH_SHORT).show()
                else {
                    Toast.makeText(this, "$prayer notification tone saved.", Toast.LENGTH_SHORT).show()
                    previewPrayerTone(prayer)
                }
            }
            return
        }
        if (resultCode != Activity.RESULT_OK || data?.data == null) { pendingBackupJson = null; return }
        val uri = data.data!!
        if (requestCode == REQUEST_EXPORT_BACKUP) {
            val json = pendingBackupJson ?: return
            pendingBackupJson = null
            runCatching { contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use { it.write(json) } ?: error("Unable to open the selected file") }
                .onSuccess { Toast.makeText(this, "Backup v2 exported (SHA-256 verified).", Toast.LENGTH_LONG).show() }
                .onFailure { Toast.makeText(this, "Backup export failed: ${it.message}", Toast.LENGTH_LONG).show() }
        } else if (requestCode == REQUEST_IMPORT_BACKUP) {
            val raw = runCatching {
                contentResolver.openInputStream(uri)?.use { stream ->
                    val buffer = ByteArray(8192); val out = ByteArrayOutputStream(); var total = 0
                    while (true) { val read = stream.read(buffer); if (read < 0) break; total += read; require(total <= 2_000_000) { "Backup exceeds 2 MB" }; out.write(buffer, 0, read) }
                    out.toString(Charsets.UTF_8.name())
                } ?: error("Unable to open selected file")
            }.getOrElse { Toast.makeText(this, "Could not read backup: ${it.message}", Toast.LENGTH_LONG).show(); return }

            // Stage in internal cache so pending import survives process death.
            val v2Preview = runCatching { BackupManager.preview(raw) }.getOrNull()
            if (v2Preview != null) {
                runCatching { BackupManager.stagePendingImport(cacheDir, raw) }
                LibraryAndLearningHelper.showBackupPreviewDialog(this, v2Preview) { mode ->
                    applyBackupRestoreV2(raw, mode)
                }
            } else {
                // Legacy v1 schema fallback
                AlertDialog.Builder(this)
                    .setTitle("Replace saved data from legacy backup?")
                    .setMessage("This file uses the older v1 backup format. Importing replaces current bookmarks, pins, notes, tags, collections, and applies settings. Saved coordinates are not imported.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Import") { _, _ -> restoreBackup(raw) }
                    .show()
            }
        }
    }

    private fun applyBackupRestoreV2(raw: String, mode: RestoreMode) {
        runCatching {
            val envelope = BackupManager.parseEnvelope(raw)
            val requireChecksum = envelope.schemaVersion >= 2
            val merged = BackupManager.applyRestore(
                existing = buildCurrentBackupSnapshot(),
                incoming = envelope,
                mode = mode,
                requireValidChecksum = requireChecksum
            )
            userDataStore.replaceBackupData(
                bookmarks = merged.bookmarks,
                notes = merged.notes,
                memorizationCards = merged.memorization,
                vocabWords = merged.vocab
            )
            val editor = preferences.edit()
            val favs = merged.bookmarks.filter { it.bookmarked }.map { it.ayahKey }.toSet()
            val pins = merged.bookmarks.filter { it.pinned }.map { it.ayahKey }.toSet()
            editor.putStringSet("favorite_ayahs", favs)
            editor.putStringSet("pinned_ayahs", pins)
            merged.notes.forEach { note ->
                editor.putString("favorite_note_${note.ayahKey}", note.noteText)
            }
            merged.preferences.forEach { (key, strVal) ->
                if (key !in backupPreferenceKeys) return@forEach
                when (backupDefaultPreference(key)) {
                    is Boolean -> strVal.toBooleanStrictOrNull()?.let { editor.putBoolean(key, it) }
                    is Int -> strVal.toIntOrNull()?.let { editor.putInt(key, it) }
                    is Float -> strVal.toFloatOrNull()?.let { editor.putFloat(key, it) }
                    is Long -> strVal.toLongOrNull()?.let { editor.putLong(key, it) }
                    else -> editor.putString(key, strVal)
                }
            }
            editor.putBoolean("force_refresh", true).apply()
            BackupManager.clearPendingImport(cacheDir)
            if (preferences.getBoolean("prayer_reminders_enabled", false)) PrayerReminderScheduler.schedule(this)
            else PrayerReminderScheduler.cancel(this)
            PrayerDndScheduler.schedule(this)
            VerseWidgetProvider.refreshAll(this)
            PrayerWidgetProvider.refreshAll(this)
            "Restored (${mode.name.lowercase()}) ${merged.bookmarks.size} bookmarks, ${merged.notes.size} notes, ${merged.memorization.size} memorization cards, and ${merged.vocab.size} vocab words."
        }.onSuccess { msg ->
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
            showTab(TAB_SAVED)
        }.onFailure { err ->
            BackupManager.clearPendingImport(cacheDir)
            Toast.makeText(this, "Backup not restored: ${err.message ?: "invalid data"}", Toast.LENGTH_LONG).show()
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
            val hasPreset = settings.has(AppearanceColors.PRESET_KEY) && !settings.isNull(AppearanceColors.PRESET_KEY)
            val hasCustomColor = settings.has(AppearanceColors.PREFERENCE_KEY) && !settings.isNull(AppearanceColors.PREFERENCE_KEY)
            val editor = preferences.edit()
            preferences.all.keys.filter { it.startsWith("favorite_note_") || it.startsWith("favorite_tags_") }.forEach { editor.remove(it) }
            editor.remove("library_open_collection")
            if (!hasPreset && !hasCustomColor) editor.remove(AppearanceColors.PRESET_KEY).remove(AppearanceColors.PREFERENCE_KEY)
            editor.putStringSet("favorite_ayahs", parsed.map { it.first.key }.toSet())
            editor.putStringSet("pinned_ayahs", parsedPins)
            val restoredCollections = JSONObject()
            parsedCollections.toSortedMap().forEach { (name, keys) -> restoredCollections.put(name, JSONArray(keys.sorted())) }
            editor.putString("library_collections", restoredCollections.toString()).putBoolean("library_saved_migration_v2", true)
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
                    key == "refresh_interval_minutes" -> { val v = settings.getInt(key); require(v in setOf(0, 1, 5, 15, 30, 60, 180, 360, 720, 1440, 10080)); editor.putInt(key, v) }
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
                    key == DesignTokens.PREF_THEME_MODE -> {
                        val value = settings.getString(key)
                        val valid = DesignTokens.AppThemeMode.fromKey(value) ?: DesignTokens.AppThemeMode.SYSTEM
                        editor.putString(key, valid.key)
                    }
                    key == DesignTokens.PREF_THEME_PALETTE -> {
                        val value = settings.getString(key)
                        val valid = DesignTokens.AppThemePalette.fromKey(value)
                        editor.putString(key, valid.key)
                    }
                    key == AppearanceColors.PRESET_KEY -> {
                        val value = settings.getString(key)
                        if (value.isBlank()) editor.remove(key) else require(AppearanceColors.standardColors.any { it.key == value })
                        if (value.isNotBlank()) editor.putString(key, value).remove(AppearanceColors.PREFERENCE_KEY)
                    }
                    key == AppearanceColors.PREFERENCE_KEY -> {
                        val value = settings.getLong(key)
                        val color = value.toInt()
                        require(AppearanceColors.isOpaque(color)) { "Invalid wallpaper color" }
                        editor.putInt(key, color).remove(AppearanceColors.PRESET_KEY)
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
            PrayerDndScheduler.schedule(this)
            VerseWidgetProvider.refreshAll(this)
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
            textSize = 24f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(COLOR_TEXT)
            setPadding(0, dp(12), 0, dp(4))
        })
        if (subtitle.isNotBlank()) {
            page.addView(TextView(this).apply {
                text = subtitle
                textSize = 14f
                setTextColor(COLOR_SECONDARY)
                setPadding(0, 0, 0, dp(10))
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
                LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(10); bottomMargin = dp(6) })
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(4), 0, dp(6))
            background = ColorDrawable(Color.TRANSPARENT)
        }
        parent.addView(card, LinearLayout.LayoutParams(-1, -2))

        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        titleRow.addView(TextView(this).apply {
            text = title
            textSize = 16f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(COLOR_TEXT)
            setLineSpacing(0f, 1.1f)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        card.addView(titleRow)
        if (subtitle.isNotBlank()) {
            card.addView(TextView(this).apply {
                text = subtitle
                textSize = if (showSubtitleInline) 13f else 12f
                setTextColor(COLOR_SECONDARY)
                setLineSpacing(0f, 1.15f)
                setPadding(0, dp(3), 0, dp(6))
            })
        }
        return card
    }

    private fun collapseSettingsDetails(card: LinearLayout, visibleChildCount: Int) {
        if (card.childCount <= visibleChildCount) return
        val details = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        while (card.childCount > visibleChildCount) {
            val child = card.getChildAt(visibleChildCount)
            card.removeViewAt(visibleChildCount)
            details.addView(child)
        }
        lateinit var toggle: Button
        toggle = secondaryButton("Show options") {
            details.visibility = if (details.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            toggle.text = if (details.visibility == View.VISIBLE) "Hide options" else "Show options"
        }
        card.addView(toggle, fullWidthParams())
        card.addView(details, fullWidthParams())
    }

    private fun caption(value: String): TextView = TextView(this).apply {
        text = value
        textSize = 13f
        setTextColor(COLOR_SECONDARY)
        setPadding(0, dp(4), 0, dp(4))
    }

    private fun fieldLabel(value: String): TextView = TextView(this).apply {
        text = value
        textSize = 14f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(COLOR_TEXT)
        setPadding(0, dp(6), 0, dp(2))
    }

    private fun spinner(labels: List<String>, selected: Int): android.widget.Spinner {
        val spinner = android.widget.Spinner(this).apply {
            minimumHeight = dp(48)
            setPadding(dp(12), 0, dp(12), 0)
            background = rounded(COLOR_SURFACE, DesignRadius.SM, COLOR_BORDER)
        }
        val visibleLabels = if (preferences.getString("interface_language", "en") == "ml") {
            labels.map { UiMalayalam.translate(it).toString() }
        } else labels
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, visibleLabels).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spinner.adapter = adapter
        spinner.setSelection(selected.coerceIn(0, visibleLabels.lastIndex))
        spinner.contentDescription = if (preferences.getString("interface_language", "en") == "ml") "ഒരു ഓപ്ഷൻ തിരഞ്ഞെടുക്കുക" else "Select an option"
        return spinner
    }

    private fun interfaceLanguageSpinner(): android.widget.Spinner {
        val choices = listOf("en" to "English", "ml" to "Malayalam")
        val language = preferences.getString("interface_language", "en") ?: "en"
        val selector = spinner(choices.map { it.second }, choices.indexOfFirst { it.first == language }.coerceAtLeast(0))
        selector.contentDescription = if (language == "ml") "ആപ്പ് ഭാഷ" else "App language"
        selector.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            private var first = true
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (first) { first = false; return }
                val nextLanguage = choices[position].first
                if (preferences.getString("interface_language", "en") != nextLanguage) {
                    preferences.edit().putString("interface_language", nextLanguage).apply()
                    showTab(activeTab)
                }
            }
        }
        return selector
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
        val existing = if (saved.isNullOrBlank() || saved == "DEFAULT" || saved == "SILENT" || saved == "VIBRATE") android.provider.Settings.System.DEFAULT_NOTIFICATION_URI else Uri.parse(saved)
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
        val selectedFamily = preferences.getString("general_font_family", "sans")
        val family = when (selectedFamily) {
            "serif" -> "serif"
            "monospace" -> "monospace"
            else -> "sans-serif"
        }
        val interfaceMl = preferences.getString("interface_language", "en") == "ml"
        val translationMl = preferences.getString("translation_language", "english") == "malayalam"
        fun visit(view: View) {
            if (view is TextView) {
                val content = view.text
                if (DesignTokens.containsArabic(content)) return
                val style = view.typeface?.style ?: Typeface.NORMAL
                val isMalayalam = DesignTokens.containsMalayalam(content)
                if (isMalayalam) {
                    malayalamTypeface?.let { base ->
                        view.typeface = if (style == Typeface.NORMAL) base else Typeface.create(base, style)
                    }
                    view.includeFontPadding = true
                    view.letterSpacing = 0f
                } else {
                    if (interfaceMl || translationMl) view.includeFontPadding = true
                    val currentTypeface = view.typeface
                    val isMonospace = currentTypeface != null && (
                        currentTypeface === Typeface.MONOSPACE ||
                            currentTypeface == Typeface.create(Typeface.MONOSPACE, style)
                        )
                    if (!isMonospace && family != "sans-serif") {
                        view.typeface = Typeface.create(family, style)
                    }
                }
            }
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
            if (primary) COLOR_PRIMARY else COLOR_SURFACE_ALT,
            10,
            null,
            if (primary) 0x44FFFFFF else 0x332A6B5A
        )
        minHeight = dp(52)
        minimumHeight = dp(52)
        stateListAnimator = null
        elevation = 0f
        setPadding(dp(14), 0, dp(14), 0)
        contentDescription = label
        setOnClickListener { onClick() }
    }

    private fun primaryButton(label: String, onClick: () -> Unit): Button = settingButton(label, true, onClick)
    private fun secondaryButton(label: String, onClick: () -> Unit): Button = settingButton(label, false, onClick)
    private fun textButton(label: String, onClick: () -> Unit): Button = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 14f
        gravity = Gravity.START or Gravity.CENTER_VERTICAL
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(COLOR_GREEN)
        background = rippleRounded(Color.TRANSPARENT, 8, null, if (isDarkTheme) 0x332A6B5A else 0x222A6B5A)
        minHeight = dp(50)
        minimumHeight = dp(50)
        stateListAnimator = null
        elevation = 0f
        setPadding(dp(8), 0, dp(8), 0)
        contentDescription = label
        setOnClickListener { onClick() }
    }

    private fun updateDisclosureButton(button: Button, title: String, summary: String, expanded: Boolean) {
        button.text = "$title  ${if (expanded) "▴" else "▾"}\n$summary"
        button.textSize = 13f
        button.maxLines = 2
        button.ellipsize = android.text.TextUtils.TruncateAt.END
        button.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        button.minHeight = dp(62)
        button.minimumHeight = dp(62)
        button.setPadding(dp(10), dp(7), dp(10), dp(7))
        button.isSelected = expanded
        button.contentDescription = "$title, ${if (expanded) "expanded" else "collapsed"}. $summary. Double-tap to ${if (expanded) "close" else "open"}."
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
            wallpaperPreviewLaunchPending = true
            startActivity(previewIntent)
        } catch (_: Exception) {
            try {
                wallpaperPreviewLaunchPending = true
                startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
            } catch (_: Exception) {
                wallpaperPreviewLaunchPending = false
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
        private const val TAB_BACKUP = "backup"
        private const val TAB_WIDGETS = "widgets"
        private const val TAB_MORE = "more"
        private const val TAB_PRAYER = "prayer"
        private const val TAB_QIBLA = "qibla"
        private const val TAB_CALENDAR = "calendar"
        private const val TAB_DUAS = "duas"
        private const val TAB_ABOUT = "about"
        private const val TAB_AUDIO = "audio"
        private const val TAB_MEMORIZE = "memorize"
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
        private const val PREF_DARK_THEME = "app_dark_theme"
        private const val PREF_INTRO_SEEN = "intro_seen_v1"
        private const val PREVIEW_LIMIT = 40
    }
}
