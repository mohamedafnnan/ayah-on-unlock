package com.example.verses

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Modular Qur'an Reader UI helper for Phase 4 reading modes and per-ayah
 * expandable study panels (Tafsir, Word-by-Word, Malayalam Footnotes, Source Info).
 *
 * All expandable panels start collapsed by default to keep reading calm.
 */
internal object ReaderPanelHelper {
    const val PREF_READER_MODE = "reader_mode"
    const val MODE_COMFORTABLE = "comfortable"
    const val MODE_MUSHAF = "mushaf"
    const val MODE_FOCUS = "focus"

    fun normalizeMode(raw: String?, legacyFocusFlag: Boolean): String = when (raw) {
        MODE_COMFORTABLE, MODE_MUSHAF, MODE_FOCUS -> raw
        else -> if (legacyFocusFlag) MODE_FOCUS else MODE_COMFORTABLE
    }

    fun buildModeSelector(
        context: Context,
        colors: DesignTokens.ThemeColors,
        activeMode: String,
        onSelectMode: (String) -> Unit
    ): LinearLayout {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(context, 4), 0, dp(context, 6))
        }
        val modes = listOf(
            MODE_COMFORTABLE to "Comfortable",
            MODE_MUSHAF to "Mushaf page",
            MODE_FOCUS to "Focus mode"
        )
        modes.forEachIndexed { index, (key, label) ->
            val selected = activeMode == key
            val chip = Button(context).apply {
                text = label
                isAllCaps = false
                textSize = 12f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(if (selected) colors.onPrimary else colors.textPrimary)
                background = rippleRounded(
                    context = context,
                    fill = if (selected) colors.primary else colors.surfaceElevated,
                    radiusDp = DesignRadius.SM,
                    stroke = if (selected) colors.primary else colors.borderSubtle
                )
                minHeight = dp(context, 48)
                minimumHeight = dp(context, 48)
                setPadding(dp(context, 6), 0, dp(context, 6), 0)
                contentDescription = "Reading mode: $label${if (selected) ", selected" else ""}"
                setOnClickListener {
                    if (key != activeMode) onSelectMode(key)
                }
            }
            row.addView(chip, LinearLayout.LayoutParams(0, dp(context, 48), 1f).apply {
                if (index > 0) marginStart = dp(context, 6)
            })
        }
        return row
    }

    fun buildMushafPageHeader(
        context: Context,
        colors: DesignTokens.ThemeColors,
        page: Int,
        juz: Int,
        hizb: Int,
        canPrev: Boolean,
        canNext: Boolean,
        onPrev: () -> Unit,
        onNext: () -> Unit
    ): LinearLayout {
        val bar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(context, colors.surfaceElevated, DesignRadius.MD, colors.borderSubtle)
            setPadding(dp(context, 10), dp(context, 6), dp(context, 10), dp(context, 6))
        }
        val prevBtn = Button(context).apply {
            text = "‹"
            textSize = 18f
            isEnabled = canPrev
            isAllCaps = false
            setTextColor(if (canPrev) colors.accent else colors.textMuted)
            background = rippleRounded(context, Color.TRANSPARENT, DesignRadius.SM, null)
            minWidth = dp(context, 48)
            minHeight = dp(context, 48)
            minimumHeight = dp(context, 48)
            contentDescription = "Previous Mushaf page"
            setOnClickListener { onPrev() }
        }
        val titleCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            addView(TextView(context).apply {
                text = "Page $page / 604"
                textSize = 14f
                gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(colors.textPrimary)
            })
            addView(TextView(context).apply {
                text = "Juz $juz · Hizb $hizb"
                textSize = 12f
                gravity = Gravity.CENTER
                setTextColor(colors.textSecondary)
            })
        }
        val nextBtn = Button(context).apply {
            text = "›"
            textSize = 18f
            isEnabled = canNext
            isAllCaps = false
            setTextColor(if (canNext) colors.accent else colors.textMuted)
            background = rippleRounded(context, Color.TRANSPARENT, DesignRadius.SM, null)
            minWidth = dp(context, 48)
            minHeight = dp(context, 48)
            minimumHeight = dp(context, 48)
            contentDescription = "Next Mushaf page"
            setOnClickListener { onNext() }
        }
        bar.addView(prevBtn, LinearLayout.LayoutParams(dp(context, 48), dp(context, 48)))
        bar.addView(titleCol, LinearLayout.LayoutParams(0, -2, 1f))
        bar.addView(nextBtn, LinearLayout.LayoutParams(dp(context, 48), dp(context, 48)))
        return bar
    }

    /**
     * Adds collapsed-by-default expandable panel chips + host container beneath an ayah card.
     * Malayalam footnotes appear only when Malayalam translation is active and footnotes exist.
     */
    fun attachExpandableStudyPanels(
        context: Context,
        card: LinearLayout,
        verse: CatalogAyah,
        dataset: QuranDataset,
        colors: DesignTokens.ThemeColors,
        isMalayalamActive: Boolean,
        malayalamTypeface: Typeface?,
        defaultOpenTafsir: Boolean = false
    ) {
        val tafsirText = dataset.tafsirEn[verse.key].orEmpty()
        val footnotes = if (isMalayalamActive) {
            dataset.malayalam[verse.key]?.footnotes.orEmpty().filter { it.isNotBlank() }
        } else {
            emptyList()
        }

        val panels = buildList {
            if (tafsirText.isNotBlank()) add("tafsir" to "Tafsir")
            if (verse.words.isNotEmpty()) add("words" to "Word-by-word")
            if (footnotes.isNotEmpty()) add("footnotes" to "Footnotes")
            add("source" to "Source")
        }

        var openPanelKey: String? = if (defaultOpenTafsir && tafsirText.isNotBlank()) "tafsir" else null
        val chipButtons = LinkedHashMap<String, Button>()
        val panelHost = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(0, dp(context, 6), 0, dp(context, 2))
        }

        fun updateChips() {
            chipButtons.forEach { (key, button) ->
                val selected = openPanelKey == key
                button.setTextColor(if (selected) colors.onPrimary else colors.accent)
                button.background = rippleRounded(
                    context = context,
                    fill = if (selected) colors.primary else colors.surfaceElevated,
                    radiusDp = DesignRadius.SM,
                    stroke = if (selected) colors.primary else colors.borderSubtle
                )
                button.isSelected = selected
            }
        }

        fun renderActivePanel() {
            panelHost.removeAllViews()
            val active = openPanelKey
            if (active == null) {
                panelHost.visibility = View.GONE
                updateChips()
                return
            }
            panelHost.visibility = View.VISIBLE
            val box = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                background = rounded(context, colors.surfaceElevated, DesignRadius.MD, colors.borderSubtle)
                setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 10))
            }
            when (active) {
                "tafsir" -> {
                    box.addView(TextView(context).apply {
                        text = "Ayah Tafsir — Al-Mukhtasar (Tafsir Center, CC BY 4.0)"
                        textSize = 12f
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        setTextColor(colors.accent)
                        setPadding(0, 0, 0, dp(context, 6))
                    })
                    box.addView(TextView(context).apply {
                        text = tafsirText
                        textSize = 14f
                        setTextColor(colors.textPrimary)
                        setLineSpacing(0f, 1.28f)
                    })
                }
                "words" -> {
                    box.addView(TextView(context).apply {
                        text = "Word-by-word"
                        textSize = 12f
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        setTextColor(colors.accent)
                        setPadding(0, 0, 0, dp(context, 6))
                    })
                    val scroll = HorizontalScrollView(context).apply {
                        isHorizontalScrollBarEnabled = false
                    }
                    val strip = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                    }
                    verse.words.forEachIndexed { idx, word ->
                        val chip = LinearLayout(context).apply {
                            orientation = LinearLayout.VERTICAL
                            gravity = Gravity.CENTER_HORIZONTAL
                            background = rounded(context, colors.surfaceCard, DesignRadius.SM, colors.borderSubtle)
                            setPadding(dp(context, 10), dp(context, 8), dp(context, 10), dp(context, 8))
                            minimumWidth = dp(context, 72)
                        }
                        chip.addView(TextView(context).apply {
                            text = word.arabic
                            textSize = 20f
                            textDirection = View.TEXT_DIRECTION_RTL
                            gravity = Gravity.CENTER
                            setTextColor(colors.textPrimary)
                        })
                        if (word.transliteration.isNotBlank()) {
                            chip.addView(TextView(context).apply {
                                text = word.transliteration
                                textSize = 11f
                                gravity = Gravity.CENTER
                                setTextColor(colors.accent)
                                setPadding(0, dp(context, 2), 0, 0)
                            })
                        }
                        if (word.gloss.isNotBlank()) {
                            chip.addView(TextView(context).apply {
                                text = word.gloss
                                textSize = 11f
                                gravity = Gravity.CENTER
                                setTextColor(colors.textSecondary)
                                setPadding(0, dp(context, 2), 0, 0)
                            })
                        }
                        strip.addView(chip, LinearLayout.LayoutParams(-2, -2).apply {
                            if (idx > 0) marginStart = dp(context, 6)
                        })
                    }
                    scroll.addView(strip)
                    box.addView(scroll, LinearLayout.LayoutParams(-1, -2))
                    box.addView(TextView(context).apply {
                        text = "Glosses come directly from bundled word-by-word data; root/lemma analysis is not auto-generated."
                        textSize = 11f
                        setTextColor(colors.textMuted)
                        setPadding(0, dp(context, 6), 0, 0)
                    })
                }
                "footnotes" -> {
                    box.addView(TextView(context).apply {
                        text = "Malayalam Footnotes (QuranEnc v1.0.3)"
                        textSize = 12f
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        setTextColor(colors.accent)
                        setPadding(0, 0, 0, dp(context, 6))
                    })
                    footnotes.forEachIndexed { idx, note ->
                        box.addView(TextView(context).apply {
                            text = note
                            textSize = 13f
                            setTextColor(colors.textPrimary)
                            setLineSpacing(0f, 1.3f)
                            includeFontPadding = true
                            letterSpacing = 0f
                            malayalamTypeface?.let { typeface = it }
                            if (idx > 0) setPadding(0, dp(context, 6), 0, 0)
                        })
                    }
                }
                "source" -> {
                    val translationSource = if (isMalayalamActive) {
                        "Malayalam — QuranEnc (Abdul Hamid Haidar & Kunhi Muhammad, ed. 1.0.3)"
                    } else {
                        "English — Saheeh International (bundled via @kmaslesa quran-json v1.0.6, redistribution status noted for review)"
                    }
                    val lines = listOf(
                        "Arabic text: Tanzil Hafs (tanzil.net) · CC BY 3.0",
                        "Translation: $translationSource",
                        "Tafsir (EN): Al-Mukhtasar · Tafsir Center (tafsir.net) · CC BY 4.0",
                        "Structure: quran-meta v7.0.0 · Page ${verse.page}, Juz ${verse.juz}, Hizb ${verse.hizb}, Ruku ${verse.ruku}",
                        "Integrity note: SHA-256 checks verify bundled file integrity against the project baseline, not independent scholarly certification."
                    )
                    lines.forEachIndexed { idx, line ->
                        box.addView(TextView(context).apply {
                            text = line
                            textSize = 12f
                            setTextColor(if (idx == lines.lastIndex) colors.textMuted else colors.textSecondary)
                            setLineSpacing(0f, 1.2f)
                            if (idx > 0) setPadding(0, dp(context, 4), 0, 0)
                        })
                    }
                }
            }
            panelHost.addView(box, LinearLayout.LayoutParams(-1, -2))
            updateChips()
        }

        val chipScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            setPadding(0, dp(context, 4), 0, 0)
        }
        val chipRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        panels.forEachIndexed { idx, (key, label) ->
            val btn = Button(context).apply {
                text = label
                isAllCaps = false
                textSize = 12f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                minHeight = dp(context, 48)
                minimumHeight = dp(context, 48)
                setPadding(dp(context, 12), 0, dp(context, 12), 0)
                contentDescription = "$label panel for ${verse.reference}"
                setOnClickListener {
                    openPanelKey = if (openPanelKey == key) null else key
                    renderActivePanel()
                }
            }
            chipButtons[key] = btn
            chipRow.addView(btn, LinearLayout.LayoutParams(-2, dp(context, 48)).apply {
                if (idx > 0) marginStart = dp(context, 6)
            })
        }
        chipScroll.addView(chipRow)
        card.addView(chipScroll, LinearLayout.LayoutParams(-1, -2))
        card.addView(panelHost, LinearLayout.LayoutParams(-1, -2))
        renderActivePanel()
    }

    private fun rounded(context: Context, fill: Int, radiusDp: Int, stroke: Int?): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(context, radiusDp).toFloat()
            if (stroke != null) setStroke(dp(context, 1), stroke)
        }

    private fun rippleRounded(context: Context, fill: Int, radiusDp: Int, stroke: Int?): RippleDrawable =
        RippleDrawable(
            ColorStateList.valueOf(0x222A6B5A),
            rounded(context, fill, radiusDp, stroke),
            rounded(context, Color.WHITE, radiusDp, null)
        )

    private fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()
}
