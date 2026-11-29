package com.example.verses

import android.app.Activity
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
            text = "Quran data sources:\nArabic text and Saheeh International translation: quran-json / Tanzil.\nMalayalam ayah translation: QuranEnc.\nWord-by-word meanings and transliteration: @kmaslesa/holy-quran-word-by-word-full-data."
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
