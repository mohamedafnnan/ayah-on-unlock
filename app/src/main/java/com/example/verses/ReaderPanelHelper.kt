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
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Modular Qur'an Reader UI helper for reading modes, Mushaf page margin navigation,
 * ayah presentation polish, and per-ayah expandable study panels
 * (Tafsir, Words, Malayalam Footnotes, Source Info).
 *
 * All expandable panels start collapsed by default (except Focus mode Tafsir)
 * to keep the reading flow calm.
 */
internal object ReaderPanelHelper {
    const val PREF_READER_MODE = "reader_mode"
    const val MODE_COMFORTABLE = "comfortable"
    const val MODE_MUSHAF = "mushaf"
    const val MODE_FOCUS = "focus"

    private const val MUSHAF_TOTAL_PAGES = 604
    private const val ARABIC_LINE_SPACING_MULTIPLIER = 1.75f

    fun normalizeMode(raw: String?, legacyFocusFlag: Boolean): String = when (raw) {
        MODE_COMFORTABLE, MODE_MUSHAF, MODE_FOCUS -> raw
        else -> if (legacyFocusFlag) MODE_FOCUS else MODE_COMFORTABLE
    }

    /**
     * Flat segmented pill mode selector (Comfortable / Mushaf page / Focus mode).
     */
    fun buildModeSelector(
        context: Context,
        colors: DesignTokens.ThemeColors,
        activeMode: String,
        onSelectMode: (String) -> Unit
    ): LinearLayout {
        val wrapper = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            elevation = 0f
            setPadding(0, dp(context, DesignSpace.XS), 0, dp(context, DesignSpace.SM))
        }
        val track = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            elevation = 0f
            background = rounded(
                context = context,
                fill = colors.surfaceElevated,
                radiusDp = DesignRadius.MD,
                stroke = colors.borderSubtle
            )
            setPadding(dp(context, 3), dp(context, 3), dp(context, 3), dp(context, 3))
        }
        val modes = listOf(
            MODE_COMFORTABLE to "Comfortable",
            MODE_MUSHAF to "Mushaf page",
            MODE_FOCUS to "Focus mode"
        )
        modes.forEachIndexed { index, (key, label) ->
            val selected = activeMode == key
            val segment = Button(context).apply {
                text = label
                isAllCaps = false
                textSize = 12f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                elevation = 0f
                stateListAnimator = null
                typeface = Typeface.create(
                    if (selected) "sans-serif-medium" else "sans-serif",
                    Typeface.NORMAL
                )
                setTextColor(if (selected) colors.onPrimary else colors.textSecondary)
                background = rippleRounded(
                    context = context,
                    fill = if (selected) colors.primary else Color.TRANSPARENT,
                    radiusDp = DesignRadius.SM,
                    stroke = null,
                    rippleColor = colors.accent
                )
                minHeight = dp(context, 48)
                minimumHeight = dp(context, 48)
                setPadding(dp(context, 6), 0, dp(context, 6), 0)
                contentDescription = "Reading mode: $label${if (selected) ", selected" else ""}"
                setOnClickListener {
                    if (key != activeMode) onSelectMode(key)
                }
            }
            track.addView(segment, LinearLayout.LayoutParams(0, dp(context, 48), 1f).apply {
                if (index > 0) marginStart = dp(context, 3)
            })
        }
        wrapper.addView(track, LinearLayout.LayoutParams(-1, -2))
        return wrapper
    }

    /**
     * Mushaf-style margin header strip showing `Juz N · Hizb N · Page N / 604`
     * with hairline dividers, thin progress rail, and flat Prev/Next page controls.
     */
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
        val safePage = page.coerceIn(1, MUSHAF_TOTAL_PAGES)
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            elevation = 0f
            background = rounded(context, colors.surfaceCard, DesignRadius.MD, colors.borderSubtle)
        }

        // Top hairline-framed margin metadata strip: Juz | Page X / 604 | Hizb
        val marginStrip = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            elevation = 0f
            setPadding(dp(context, DesignSpace.MD), dp(context, 9), dp(context, DesignSpace.MD), dp(context, 9))
        }
        marginStrip.addView(TextView(context).apply {
            text = "Juz $juz"
            textSize = 12f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colors.accent)
            contentDescription = "Juz $juz"
        }, LinearLayout.LayoutParams(0, -2, 1f))

        marginStrip.addView(verticalHairline(context, colors.borderSubtle, 14))

        marginStrip.addView(TextView(context).apply {
            text = "Page $safePage / $MUSHAF_TOTAL_PAGES"
            textSize = 13f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colors.textPrimary)
            setPadding(dp(context, DesignSpace.SM), 0, dp(context, DesignSpace.SM), 0)
            contentDescription = "Mushaf page $safePage of $MUSHAF_TOTAL_PAGES"
        }, LinearLayout.LayoutParams(-2, -2))

        marginStrip.addView(verticalHairline(context, colors.borderSubtle, 14))

        marginStrip.addView(TextView(context).apply {
            text = "Hizb $hizb"
            textSize = 12f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colors.accent)
            contentDescription = "Hizb $hizb"
        }, LinearLayout.LayoutParams(0, -2, 1f))

        header.addView(marginStrip, LinearLayout.LayoutParams(-1, -2))

        // Subtle Mushaf progress rail
        val progressFraction = (safePage.toFloat() / MUSHAF_TOTAL_PAGES.toFloat()).coerceIn(0.01f, 1f)
        val progressTrack = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(colors.surfaceElevated)
        }
        progressTrack.addView(View(context).apply {
            setBackgroundColor(colors.primary)
        }, LinearLayout.LayoutParams(0, dp(context, 2), progressFraction))
        progressTrack.addView(View(context).apply {
            setBackgroundColor(Color.TRANSPARENT)
        }, LinearLayout.LayoutParams(0, dp(context, 2), (1f - progressFraction).coerceAtLeast(0f)))
        header.addView(progressTrack, LinearLayout.LayoutParams(-1, dp(context, 2)))

        // Bottom hairline-separated navigation row
        val navRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(context, DesignSpace.SM), dp(context, DesignSpace.XS), dp(context, DesignSpace.SM), dp(context, DesignSpace.XS))
        }
        val prevBtn = Button(context).apply {
            text = "‹ Prev"
            textSize = 13f
            maxLines = 1
            isEnabled = canPrev
            isAllCaps = false
            elevation = 0f
            stateListAnimator = null
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(if (canPrev) colors.accent else colors.textMuted)
            background = rippleRounded(
                context = context,
                fill = if (canPrev) colors.surfaceElevated else Color.TRANSPARENT,
                radiusDp = DesignRadius.SM,
                stroke = if (canPrev) colors.borderSubtle else null,
                rippleColor = colors.accent
            )
            minWidth = dp(context, 48)
            minHeight = dp(context, 48)
            minimumHeight = dp(context, 48)
            setPadding(dp(context, DesignSpace.MD), 0, dp(context, DesignSpace.MD), 0)
            contentDescription = "Previous Mushaf page"
            setOnClickListener { onPrev() }
        }
        val centerCaption = TextView(context).apply {
            text = "Juz $juz · Hizb $hizb · p.$safePage"
            textSize = 11f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            setTextColor(colors.textSecondary)
            setPadding(dp(context, DesignSpace.XS), 0, dp(context, DesignSpace.XS), 0)
        }
        val nextBtn = Button(context).apply {
            text = "Next ›"
            textSize = 13f
            maxLines = 1
            isEnabled = canNext
            isAllCaps = false
            elevation = 0f
            stateListAnimator = null
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(if (canNext) colors.accent else colors.textMuted)
            background = rippleRounded(
                context = context,
                fill = if (canNext) colors.surfaceElevated else Color.TRANSPARENT,
                radiusDp = DesignRadius.SM,
                stroke = if (canNext) colors.borderSubtle else null,
                rippleColor = colors.accent
            )
            minWidth = dp(context, 48)
            minHeight = dp(context, 48)
            minimumHeight = dp(context, 48)
            setPadding(dp(context, DesignSpace.MD), 0, dp(context, DesignSpace.MD), 0)
            contentDescription = "Next Mushaf page"
            setOnClickListener { onNext() }
        }
        navRow.addView(prevBtn, LinearLayout.LayoutParams(-2, dp(context, 48)))
        navRow.addView(centerCaption, LinearLayout.LayoutParams(0, -2, 1f))
        navRow.addView(nextBtn, LinearLayout.LayoutParams(-2, dp(context, 48)))
        header.addView(navRow, LinearLayout.LayoutParams(-1, -2))

        return header
    }

    /**
     * Enhances the ayah card hierarchy (crisp coordinate badge, generous Arabic line spacing,
     * flat pill action bar styling) and attaches collapsed-by-default expandable study pill
     * toggles + drawer container (`Tafsir`, `Words`, `Footnotes`, `Source`).
     *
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
        enhanceAyahCardPresentation(context, card, verse, colors)

        val tafsirText = dataset.tafsirEn[verse.key].orEmpty()
        val footnotes = if (isMalayalamActive) {
            dataset.malayalam[verse.key]?.footnotes.orEmpty().filter { it.isNotBlank() }
        } else {
            emptyList()
        }

        val panels = buildList {
            if (tafsirText.isNotBlank()) add("tafsir" to "Tafsir")
            if (verse.words.isNotEmpty()) add("words" to "Words")
            if (footnotes.isNotEmpty()) add("footnotes" to "Footnotes")
            add("source" to "Source")
        }

        var openPanelKey: String? = if (defaultOpenTafsir && tafsirText.isNotBlank()) "tafsir" else null
        val chipButtons = LinkedHashMap<String, Button>()
        val chipLabels = panels.toMap()
        val panelHost = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            elevation = 0f
            visibility = View.GONE
            setPadding(0, dp(context, DesignSpace.SM), 0, dp(context, 2))
        }

        fun updateChips() {
            chipButtons.forEach { (key, button) ->
                val selected = openPanelKey == key
                val baseLabel = chipLabels[key].orEmpty()
                button.text = if (selected) "$baseLabel ▴" else baseLabel
                button.setTextColor(if (selected) colors.onPrimary else colors.accent)
                button.background = rippleRounded(
                    context = context,
                    fill = if (selected) colors.primary else colors.surfaceElevated,
                    radiusDp = DesignRadius.FULL,
                    stroke = if (selected) colors.primary else colors.borderSubtle,
                    rippleColor = colors.accent
                )
                button.typeface = Typeface.create(
                    if (selected) "sans-serif-medium" else "sans-serif",
                    Typeface.NORMAL
                )
                button.isSelected = selected
                button.contentDescription =
                    "$baseLabel panel for ${verse.reference}${if (selected) ", expanded" else ", collapsed"}"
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

            val drawerFrame = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                elevation = 0f
                background = rounded(context, colors.surfaceElevated, DesignRadius.MD, colors.borderSubtle)
            }

            // Subtle left accent rail for primary commentary drawers (Tafsir / Footnotes)
            if (active == "tafsir" || active == "footnotes") {
                drawerFrame.addView(View(context).apply {
                    setBackgroundColor(colors.accent)
                }, LinearLayout.LayoutParams(dp(context, 3), -1).apply {
                    topMargin = dp(context, 10)
                    bottomMargin = dp(context, 10)
                    marginStart = dp(context, 1)
                })
            }

            val box = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                elevation = 0f
                setPadding(
                    dp(context, DesignSpace.MD),
                    dp(context, DesignSpace.SM),
                    dp(context, DesignSpace.MD),
                    dp(context, DesignSpace.MD)
                )
            }

            val headerTitle = when (active) {
                "tafsir" -> "Ayah Tafsir — Al-Mukhtasar (Tafsir Center, CC BY 4.0)"
                "words" -> "Word-by-word · ${verse.words.size} words"
                "footnotes" -> "Malayalam Footnotes (QuranEnc v1.0.3)"
                else -> "Source & verification info"
            }

            val drawerHeader = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 0, 0, dp(context, DesignSpace.XS))
            }
            drawerHeader.addView(TextView(context).apply {
                text = headerTitle
                textSize = 12f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(colors.accent)
                setLineSpacing(0f, 1.2f)
            }, LinearLayout.LayoutParams(0, -2, 1f))
            drawerHeader.addView(Button(context).apply {
                text = "Hide"
                textSize = 11f
                isAllCaps = false
                elevation = 0f
                stateListAnimator = null
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(colors.textSecondary)
                background = rippleRounded(
                    context = context,
                    fill = Color.TRANSPARENT,
                    radiusDp = DesignRadius.FULL,
                    stroke = null,
                    rippleColor = colors.accent
                )
                minWidth = dp(context, 48)
                minHeight = dp(context, 48)
                minimumHeight = dp(context, 48)
                setPadding(dp(context, DesignSpace.SM), 0, dp(context, DesignSpace.SM), 0)
                contentDescription = "Collapse ${chipLabels[active].orEmpty()} panel for ${verse.reference}"
                setOnClickListener {
                    openPanelKey = null
                    renderActivePanel()
                }
            }, LinearLayout.LayoutParams(-2, dp(context, 48)))
            box.addView(drawerHeader, LinearLayout.LayoutParams(-1, -2))

            when (active) {
                "tafsir" -> {
                    box.addView(TextView(context).apply {
                        text = tafsirText
                        textSize = 14f
                        setTextColor(colors.textPrimary)
                        setLineSpacing(0f, 1.42f)
                    })
                }
                "words" -> {
                    val scroll = HorizontalScrollView(context).apply {
                        isHorizontalScrollBarEnabled = false
                        setPadding(0, dp(context, 2), 0, dp(context, 2))
                    }
                    val strip = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                    }
                    verse.words.forEachIndexed { idx, word ->
                        val chip = LinearLayout(context).apply {
                            orientation = LinearLayout.VERTICAL
                            gravity = Gravity.CENTER_HORIZONTAL
                            elevation = 0f
                            background = rounded(context, colors.surfaceCard, DesignRadius.SM, colors.borderSubtle)
                            setPadding(dp(context, 10), dp(context, 8), dp(context, 10), dp(context, 8))
                            minimumWidth = dp(context, 76)
                        }
                        chip.addView(TextView(context).apply {
                            text = word.arabic
                            textSize = 20f
                            textDirection = View.TEXT_DIRECTION_RTL
                            gravity = Gravity.CENTER
                            includeFontPadding = true
                            setLineSpacing(0f, 1.3f)
                            setTextColor(colors.textPrimary)
                        })
                        if (word.transliteration.isNotBlank()) {
                            chip.addView(TextView(context).apply {
                                text = word.transliteration
                                textSize = 11f
                                gravity = Gravity.CENTER
                                setTextColor(colors.accent)
                                setPadding(0, dp(context, 3), 0, 0)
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
                        setLineSpacing(0f, 1.25f)
                        setPadding(0, dp(context, DesignSpace.SM), 0, 0)
                    })
                }
                "footnotes" -> {
                    footnotes.forEachIndexed { idx, note ->
                        if (idx > 0) {
                            box.addView(View(context).apply {
                                setBackgroundColor(colors.borderSubtle)
                            }, LinearLayout.LayoutParams(-1, dp(context, 1)).apply {
                                topMargin = dp(context, DesignSpace.SM)
                                bottomMargin = dp(context, DesignSpace.SM)
                            })
                        }
                        box.addView(TextView(context).apply {
                            text = note
                            textSize = 13f
                            setTextColor(colors.textPrimary)
                            setLineSpacing(0f, 1.35f)
                            includeFontPadding = true
                            letterSpacing = 0f
                            malayalamTypeface?.let { typeface = it }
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
                            setLineSpacing(0f, 1.25f)
                            if (idx > 0) setPadding(0, dp(context, 5), 0, 0)
                        })
                    }
                }
            }

            drawerFrame.addView(box, LinearLayout.LayoutParams(0, -2, 1f))
            panelHost.addView(drawerFrame, LinearLayout.LayoutParams(-1, -2))
            updateChips()
        }

        val chipScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            setPadding(0, dp(context, 6), 0, dp(context, 2))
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
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                elevation = 0f
                stateListAnimator = null
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                minHeight = dp(context, 48)
                minimumHeight = dp(context, 48)
                setPadding(dp(context, 14), 0, dp(context, 14), 0)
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

    /**
     * Non-invasively upgrades the existing ayah card built by `MainActivity.addQuranAyahCard`:
     * - Adds a crisp ayah number badge + subtle `Juz X · p.Y` coordinate pill on the title row.
     * - Ensures generous Arabic line spacing (`1.75x`) and vertical padding for diacritics.
     * - Frames the existing verse action icons in a clean flat pill row without altering
     *   any click listeners or dynamic toggle states.
     */
    private fun enhanceAyahCardPresentation(
        context: Context,
        card: LinearLayout,
        verse: CatalogAyah,
        colors: DesignTokens.ThemeColors
    ) {
        // 1. Coordinate badges on titleRow (child 0)
        val titleRow = card.getChildAt(0) as? LinearLayout
        if (titleRow != null && titleRow.orientation == LinearLayout.HORIZONTAL &&
            titleRow.findViewWithTag<View>("ayah_coord_badge") == null
        ) {
            val numberBadge = TextView(context).apply {
                tag = "ayah_coord_badge"
                text = verse.ayahNumber.toString()
                textSize = 12f
                maxLines = 1
                gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(colors.accent)
                background = rounded(context, colors.surfaceSelected, DesignRadius.FULL, null)
                minWidth = dp(context, 28)
                minHeight = dp(context, 26)
                setPadding(dp(context, 8), dp(context, 2), dp(context, 8), dp(context, 2))
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            titleRow.addView(numberBadge, 0, LinearLayout.LayoutParams(-2, -2).apply {
                marginEnd = dp(context, DesignSpace.SM)
            })

            val metaPill = TextView(context).apply {
                text = "Juz ${verse.juz} · p.${verse.page}"
                textSize = 11f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(colors.textSecondary)
                background = rounded(context, colors.surfaceElevated, DesignRadius.FULL, colors.borderSubtle)
                setPadding(dp(context, 10), dp(context, 3), dp(context, 10), dp(context, 3))
                contentDescription = "Juz ${verse.juz}, Hizb ${verse.hizb}, Page ${verse.page}"
            }
            titleRow.addView(metaPill, LinearLayout.LayoutParams(-2, -2).apply {
                marginStart = dp(context, DesignSpace.SM)
            })
        }

        // 2. Generous Arabic line spacing and vertical breathing room
        for (i in 1 until card.childCount) {
            val child = card.getChildAt(i)
            if (child is TextView &&
                (child.contentDescription?.toString()?.startsWith("Arabic text") == true ||
                    child.textDirection == View.TEXT_DIRECTION_RTL)
            ) {
                child.setLineSpacing(0f, ARABIC_LINE_SPACING_MULTIPLIER)
                child.includeFontPadding = true
                child.setPadding(
                    dp(context, 2),
                    dp(context, DesignSpace.MD),
                    dp(context, 2),
                    dp(context, DesignSpace.MD)
                )
            }
        }

        // 3. Flat pill container framing for the existing verse action row (Save, Read, Continue, More)
        val lastChild = if (card.childCount > 1) card.getChildAt(card.childCount - 1) else null
        if (lastChild is LinearLayout &&
            lastChild.orientation == LinearLayout.HORIZONTAL &&
            lastChild.childCount > 0 &&
            lastChild.getChildAt(0) is ImageButton &&
            lastChild.tag != "styled_action_pill_row"
        ) {
            lastChild.tag = "styled_action_pill_row"
            lastChild.elevation = 0f
            lastChild.gravity = Gravity.CENTER_VERTICAL
            lastChild.background = rounded(context, colors.surfaceElevated, DesignRadius.FULL, colors.borderSubtle)
            lastChild.setPadding(dp(context, DesignSpace.XS), dp(context, 2), dp(context, DesignSpace.XS), dp(context, 2))
            for (j in 0 until lastChild.childCount) {
                val action = lastChild.getChildAt(j) as? ImageButton ?: continue
                action.elevation = 0f
                action.stateListAnimator = null
                action.minimumHeight = dp(context, 48)
                action.minimumWidth = dp(context, 48)
                val lp = (action.layoutParams as? LinearLayout.LayoutParams)
                    ?: LinearLayout.LayoutParams(dp(context, 48), dp(context, 48))
                lp.width = 0
                lp.height = dp(context, 48)
                lp.weight = 1f
                lp.marginStart = 0
                lp.leftMargin = 0
                action.layoutParams = lp
            }
            val rowIndex = card.indexOfChild(lastChild)
            if (rowIndex > 0) {
                card.addView(View(context).apply {
                    setBackgroundColor(colors.borderSubtle)
                }, rowIndex, LinearLayout.LayoutParams(-1, dp(context, 1)).apply {
                    topMargin = dp(context, DesignSpace.SM)
                    bottomMargin = dp(context, DesignSpace.SM)
                })
            }
        }
    }

    private fun verticalHairline(context: Context, color: Int, heightDp: Int): View =
        View(context).apply {
            setBackgroundColor(color)
            layoutParams = LinearLayout.LayoutParams(dp(context, 1), dp(context, heightDp))
        }

    private fun rounded(context: Context, fill: Int, radiusDp: Int, stroke: Int?): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(context, radiusDp).toFloat()
            if (stroke != null) setStroke(dp(context, 1), stroke)
        }

    private fun rippleRounded(
        context: Context,
        fill: Int,
        radiusDp: Int,
        stroke: Int?,
        rippleColor: Int
    ): RippleDrawable {
        val alphaRipple = Color.argb(
            0x22,
            Color.red(rippleColor),
            Color.green(rippleColor),
            Color.blue(rippleColor)
        )
        return RippleDrawable(
            ColorStateList.valueOf(alphaRipple),
            rounded(context, fill, radiusDp, stroke),
            rounded(context, Color.WHITE, radiusDp, null)
        )
    }

    private fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()
}
