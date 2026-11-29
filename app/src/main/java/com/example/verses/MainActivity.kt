package com.example.verses

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import android.view.Gravity
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private val preferences by lazy { getSharedPreferences("wallpaper_settings", MODE_PRIVATE) }
    private val themes = listOf(
        Theme("Forest green", "forest", Color.rgb(7, 25, 24), Color.rgb(24, 65, 54)),
        Theme("Midnight blue", "midnight", Color.rgb(8, 17, 42), Color.rgb(32, 52, 100)),
        Theme("Warm sand", "sand", Color.rgb(52, 35, 24), Color.rgb(126, 83, 47)),
        Theme("Rose dusk", "rose", Color.rgb(51, 24, 38), Color.rgb(112, 52, 72))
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
            text = "A fresh Quran verse whenever your phone wakes, with word-by-word English meanings to help you learn Arabic naturally."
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
                setTextColor(Color.WHITE)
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
            if (preferences.getString("theme", "forest") == theme.key) {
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
        addVisibilityToggle(root, "English translation", "show_translation", true)
        addVisibilityToggle(root, "Surah and ayah reference", "show_reference", true)
        addVisibilityToggle(root, "Word-by-word cards", "show_words", true)
        addVisibilityToggle(root, "Descriptive context", "show_context", true)

        root.addView(TextView(this).apply {
            text = "Use any background color"
            textSize = 16f
            setTextColor(Color.rgb(20, 58, 47))
            setPadding(0, (16 * density).toInt(), 0, (4 * density).toInt())
        })
        val colorInput = EditText(this).apply {
            hint = "Enter a color, for example #123C35"
            setText(preferences.getString("custom_color", ""))
            inputType = android.text.InputType.TYPE_CLASS_TEXT
            setSingleLine(true)
        }
        root.addView(colorInput, LinearLayout.LayoutParams(-1, (54 * density).toInt()))
        root.addView(Button(this).apply {
            text = "Apply custom color"
            isAllCaps = false
            setOnClickListener {
                val value = colorInput.text.toString().trim()
                try {
                    Color.parseColor(value)
                    preferences.edit().putString("custom_color", value).apply()
                    colorInput.error = null
                } catch (_: IllegalArgumentException) {
                    colorInput.error = "Use a valid color such as #123C35"
                }
            }
        })

        root.addView(TextView(this).apply {
            text = "Choose where the wallpaper appears"
            textSize = 16f
            setTextColor(Color.rgb(20, 58, 47))
            setPadding(0, (16 * density).toInt(), 0, (4 * density).toInt())
        })
        root.addView(TextView(this).apply {
            text = "These buttons target the selected screen directly on supported Android versions."
            textSize = 12f
            setTextColor(Color.DKGRAY)
            setPadding(0, 0, 0, (8 * density).toInt())
        })
        addWallpaperButton(root, "Home screen only", WallpaperManager.FLAG_SYSTEM, density)
        addWallpaperButton(root, "Lock screen only", WallpaperManager.FLAG_LOCK, density)
        addWallpaperButton(root, "Home + lock screen", WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK, density)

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
            text = "Quran data sources:\nArabic text and Saheeh International translation: quran-json / Tanzil.\nWord-by-word meanings and transliteration: @kmaslesa/holy-quran-word-by-word-full-data."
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

    private fun renderSelection(button: Button, theme: Theme) {
        button.alpha = 1f
        button.contentDescription = "Selected ${theme.label} wallpaper background"
    }

    private fun addWallpaperButton(root: LinearLayout, label: String, flags: Int, density: Float) {
        root.addView(Button(this).apply {
            text = label
            isAllCaps = false
            setOnClickListener { applyWallpaper(flags, label) }
        }, LinearLayout.LayoutParams(-1, (54 * density).toInt()).apply {
            bottomMargin = (8 * density).toInt()
        })
    }

    private fun applyWallpaper(flags: Int, label: String) {
        val component = ComponentName(this, VerseWallpaperService::class.java)
        try {
            val method = WallpaperManager::class.java.getMethod(
                "setWallpaperComponentWithFlags",
                ComponentName::class.java,
                Int::class.javaPrimitiveType!!
            )
            method.invoke(WallpaperManager.getInstance(this), component, flags)
            Toast.makeText(this, "$label applied", Toast.LENGTH_SHORT).show()
            return
        } catch (_: Exception) {
            // Older Android versions do not expose the screen-specific API.
        }
        openWallpaperPicker(component, label)
    }

    private fun openWallpaperPicker(component: ComponentName, label: String) {
        val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component)
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
            startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
        }
    }

    private data class Theme(val label: String, val key: String, val startColor: Int, val endColor: Int)
}
