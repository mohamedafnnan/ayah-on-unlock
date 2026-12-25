package com.example.verses

import android.app.AlertDialog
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
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import java.text.DateFormat
import java.util.Date

/**
 * Modular UI helpers for Phase 7 & 8 Library, Backup v2 Preview, Dictionary /
 * Arabic Vocabulary Flashcards, Dua Authenticity Badges, Topics Disclaimers,
 * and Journey summaries.
 */
internal object LibraryAndLearningHelper {
    const val PREF_HIDE_GAMIFICATION = "hide_gamification"
    const val PREF_EXCLUDE_PUNISHMENT_ONLY = "exclude_punishment_only_wallpaper"

    fun isQuranicDua(dua: DuaEntry): Boolean {
        val ref = dua.sourceReference.lowercase()
        val status = dua.status.lowercase()
        return ref.startsWith("qur’an") || ref.startsWith("qur'an") || ref.startsWith("quran") ||
            status.contains("qur’an text") || status.contains("qur'an text")
    }

    fun buildDuaBadge(
        context: Context,
        dua: DuaEntry,
        colors: DesignTokens.ThemeColors
    ): TextView {
        val quranic = isQuranicDua(dua)
        return TextView(context).apply {
            text = if (quranic) "Qur’anic Supplication" else "Prophetic Supplication (Hadith)"
            textSize = 11f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(if (quranic) colors.accent else colors.accentWarm)
            background = rounded(
                context = context,
                fill = if (quranic) colors.surfaceSelected else colors.surfaceElevated,
                radiusDp = DesignRadius.FULL,
                stroke = null
            )
            setPadding(dp(context, 10), dp(context, 4), dp(context, 10), dp(context, 4))
        }
    }

    fun buildDuaOccasionChip(
        context: Context,
        category: String,
        count: Int,
        selected: Boolean,
        colors: DesignTokens.ThemeColors,
        onClick: () -> Unit
    ): Button = Button(context).apply {
        text = "$category · $count"
        isAllCaps = false
        textSize = 13f
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        elevation = 0f
        stateListAnimator = null
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(if (selected) colors.onPrimary else colors.textPrimary)
        background = rippleRounded(
            context = context,
            fill = if (selected) colors.primary else colors.surfaceElevated,
            radiusDp = DesignRadius.FULL,
            stroke = null
        )
        minHeight = dp(context, 48)
        minimumHeight = dp(context, 48)
        setPadding(dp(context, 14), 0, dp(context, 14), 0)
        contentDescription = "${if (selected) "Selected " else "Filter by "}$category, $count ${if (count == 1) "dua" else "duas"}"
        setOnClickListener { onClick() }
    }

    fun buildDuaSourceDisclosure(
        context: Context,
        dua: DuaEntry,
        colors: DesignTokens.ThemeColors,
        onOpenSource: () -> Unit
    ): LinearLayout {
        val wrapper = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(context, 4), 0, dp(context, 4))
        }
        val details = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = rounded(context, colors.surfaceElevated, DesignRadius.SM, null)
            setPadding(dp(context, 10), dp(context, 8), dp(context, 10), dp(context, 8))
        }
        details.addView(TextView(context).apply {
            text = "Reference: ${dua.sourceReference}"
            textSize = 12f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colors.textPrimary)
        })
        if (dua.status.isNotBlank()) {
            details.addView(TextView(context).apply {
                text = "Status note: ${dua.status}"
                textSize = 12f
                setTextColor(colors.textSecondary)
                setPadding(0, dp(context, 3), 0, 0)
            })
        }
        if (dua.notes.isNotBlank()) {
            details.addView(TextView(context).apply {
                text = dua.notes
                textSize = 12f
                setTextColor(colors.textSecondary)
                setPadding(0, dp(context, 3), 0, 0)
            })
        }
        if (dua.sourceUrl.isNotBlank()) {
            details.addView(Button(context).apply {
                text = "Open cited source"
                isAllCaps = false
                textSize = 12f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                elevation = 0f
                stateListAnimator = null
                setTextColor(colors.accent)
                background = rippleRounded(context, Color.TRANSPARENT, DesignRadius.SM, null)
                minHeight = dp(context, 48)
                minimumHeight = dp(context, 48)
                setOnClickListener { onOpenSource() }
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(context, 6) })
        }

        lateinit var toggle: Button
        toggle = Button(context).apply {
            text = "Source & grading note ▾"
            isAllCaps = false
            textSize = 12f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            elevation = 0f
            stateListAnimator = null
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            setTextColor(colors.accent)
            background = rippleRounded(context, Color.TRANSPARENT, DesignRadius.SM, null)
            minHeight = dp(context, 48)
            minimumHeight = dp(context, 48)
            setPadding(dp(context, 8), 0, dp(context, 8), 0)
            setOnClickListener {
                val expand = details.visibility != View.VISIBLE
                details.visibility = if (expand) View.VISIBLE else View.GONE
                toggle.text = if (expand) "Source & grading note ▴" else "Source & grading note ▾"
            }
        }
        wrapper.addView(toggle, LinearLayout.LayoutParams(-1, -2))
        wrapper.addView(details, LinearLayout.LayoutParams(-1, -2))
        return wrapper
    }

    /** Deterministic splitmix64 word picker from bundled word-by-word data (API 26 safe). */
    fun vocabWordAtOffset(verses: List<CatalogAyah>, seed: Long): Pair<CatalogAyah, QuranWord>? {
        val candidates = ArrayList<Pair<CatalogAyah, QuranWord>>(256)
        // Sample clean, meaningful words with non-empty gloss across Surahs
        val step = (verses.size / 180).coerceAtLeast(1)
        for (i in verses.indices step step) {
            val verse = verses[i]
            val good = verse.words.firstOrNull { it.arabic.isNotBlank() && it.gloss.length in 3..42 }
            if (good != null) candidates.add(verse to good)
        }
        if (candidates.isEmpty()) return null
        var h = seed * 0x9E3779B97F4A7C15uL.toLong()
        h = (h xor (h ushr 30)) * 0xBF58476D1CE4E5B9uL.toLong()
        h = (h xor (h ushr 27)) * 0x94D049BB133111EBuL.toLong()
        h = h xor (h ushr 31)
        val idx = Math.floorMod(h, candidates.size.toLong()).toInt()
        return candidates[idx]
    }

    fun vocabKey(verse: CatalogAyah, word: QuranWord): String =
        "${verse.key}:${word.arabic.trim()}"

    fun buildVocabLearningSection(
        context: Context,
        dataset: QuranDataset,
        userDataStore: UserDataStore,
        colors: DesignTokens.ThemeColors,
        epochDay: Long,
        onOpenVerse: (CatalogAyah) -> Unit,
        onToast: (String) -> Unit
    ): LinearLayout {
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }

        // Honest provenance disclaimer
        container.addView(TextView(context).apply {
            text = "Glosses come directly from bundled word-by-word data; root/lemma analysis is not auto-generated."
            textSize = 12f
            setTextColor(colors.textSecondary)
            setPadding(0, dp(context, 4), 0, dp(context, 10))
        })

        val dailyPair = vocabWordAtOffset(dataset.verses, epochDay)
        if (dailyPair != null) {
            val (dailyVerse, dailyWord) = dailyPair
            val dailyKey = vocabKey(dailyVerse, dailyWord)
            val card = cardBox(context, colors)
            card.addView(labelText(context, "Daily vocabulary", colors.accent))
            card.addView(TextView(context).apply {
                text = dailyWord.arabic
                textSize = 30f
                textDirection = View.TEXT_DIRECTION_RTL
                gravity = Gravity.CENTER
                setTextColor(colors.textPrimary)
                setPadding(0, dp(context, 8), 0, dp(context, 4))
            })
            if (dailyWord.transliteration.isNotBlank()) {
                card.addView(TextView(context).apply {
                    text = dailyWord.transliteration
                    textSize = 14f
                    gravity = Gravity.CENTER
                    setTextColor(colors.accent)
                })
            }
            card.addView(TextView(context).apply {
                text = dailyWord.gloss.ifBlank { "—" }
                textSize = 16f
                gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(colors.textPrimary)
                setPadding(0, dp(context, 4), 0, dp(context, 2))
            })
            card.addView(TextView(context).apply {
                text = "From ${dailyVerse.reference}"
                textSize = 12f
                gravity = Gravity.CENTER
                setTextColor(colors.textSecondary)
                setPadding(0, 0, 0, dp(context, 8))
            })

            val actions = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            lateinit var saveBtn: Button
            fun refreshSaveLabel() {
                val saved = userDataStore.getVocabWord(dailyKey)?.saved == true
                saveBtn.text = if (saved) "Saved" else "Save word"
            }
            saveBtn = secondaryBtn(context, colors, "Save word") {
                val existing = userDataStore.getVocabWord(dailyKey)
                val nowSaved = !(existing?.saved ?: false)
                userDataStore.upsertVocabWord(
                    VocabWord(
                        wordKey = dailyKey,
                        arabic = dailyWord.arabic,
                        transliteration = dailyWord.transliteration,
                        gloss = dailyWord.gloss,
                        saved = nowSaved,
                        reviewCount = existing?.reviewCount ?: 0,
                        lastReviewedMs = System.currentTimeMillis(),
                        mastered = existing?.mastered ?: false
                    )
                )
                refreshSaveLabel()
                onToast(if (nowSaved) "Saved to vocabulary." else "Removed from saved words.")
            }
            refreshSaveLabel()
            actions.addView(saveBtn, LinearLayout.LayoutParams(0, dp(context, 48), 1f).apply { marginEnd = dp(context, 6) })
            actions.addView(secondaryBtn(context, colors, "Open ayah") { onOpenVerse(dailyVerse) },
                LinearLayout.LayoutParams(0, dp(context, 48), 1f))
            card.addView(actions, LinearLayout.LayoutParams(-1, -2))
            container.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(context, 10) })
        }

        // Flashcard / Recall exercise
        var cardOffset = 1L
        var meaningVisible = false
        val flashcard = cardBox(context, colors)
        val savedHost = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        fun renderSavedWords() {
            savedHost.removeAllViews()
            val savedWords = userDataStore.getSavedVocabWords()
            savedHost.addView(labelText(context, "Saved words · ${savedWords.size}", colors.textPrimary))
            if (savedWords.isEmpty()) {
                savedHost.addView(TextView(context).apply {
                    text = "Save words from Daily vocabulary or flashcards to review them here."
                    textSize = 12f
                    setTextColor(colors.textSecondary)
                    setPadding(0, dp(context, 4), 0, 0)
                })
                return
            }
            savedWords.take(25).forEach { w ->
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(context, 6), 0, dp(context, 6))
                }
                row.addView(TextView(context).apply {
                    text = w.arabic
                    textSize = 20f
                    textDirection = View.TEXT_DIRECTION_RTL
                    setTextColor(colors.textPrimary)
                    gravity = Gravity.CENTER
                }, LinearLayout.LayoutParams(dp(context, 72), -2))
                row.addView(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(TextView(context).apply {
                        text = w.gloss.ifBlank { "Word" }
                        textSize = 13f
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        setTextColor(colors.textPrimary)
                    })
                    addView(TextView(context).apply {
                        val ref = w.wordKey.substringBeforeLast(':')
                        text = "${w.transliteration} · $ref"
                        textSize = 11f
                        setTextColor(colors.textSecondary)
                    })
                    setOnClickListener {
                        val refKey = w.wordKey.substringBeforeLast(':')
                        dataset.versesByKey[refKey]?.let(onOpenVerse)
                    }
                }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(context, 8) })
                row.addView(Button(context).apply {
                    text = "Remove"
                    isAllCaps = false
                    textSize = 12f
                    setTextColor(colors.statusDanger)
                    background = rippleRounded(context, Color.TRANSPARENT, DesignRadius.SM, null)
                    minHeight = dp(context, 48)
                    minimumHeight = dp(context, 48)
                    setOnClickListener {
                        userDataStore.deleteVocabWord(w.wordKey)
                        renderSavedWords()
                        onToast("Removed saved word.")
                    }
                }, LinearLayout.LayoutParams(-2, dp(context, 48)))
                savedHost.addView(row, LinearLayout.LayoutParams(-1, -2))
            }
        }

        fun renderFlashcard() {
            flashcard.removeAllViews()
            val pair = vocabWordAtOffset(dataset.verses, epochDay + cardOffset * 17L) ?: return
            val (verse, word) = pair
            val wKey = vocabKey(verse, word)
            val savedAlready = userDataStore.getVocabWord(wKey)?.saved == true

            flashcard.addView(labelText(context, "Recall flashcard", colors.accent))
            flashcard.addView(TextView(context).apply {
                text = word.arabic
                textSize = 32f
                textDirection = View.TEXT_DIRECTION_RTL
                gravity = Gravity.CENTER
                setTextColor(colors.textPrimary)
                setPadding(0, dp(context, 10), 0, dp(context, 6))
            })
            if (meaningVisible) {
                if (word.transliteration.isNotBlank()) {
                    flashcard.addView(TextView(context).apply {
                        text = word.transliteration
                        textSize = 14f
                        gravity = Gravity.CENTER
                        setTextColor(colors.accent)
                    })
                }
                flashcard.addView(TextView(context).apply {
                    text = word.gloss.ifBlank { "—" }
                    textSize = 16f
                    gravity = Gravity.CENTER
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(colors.textPrimary)
                    setPadding(0, dp(context, 4), 0, dp(context, 2))
                })
                flashcard.addView(TextView(context).apply {
                    text = "Source: ${verse.reference}"
                    textSize = 12f
                    gravity = Gravity.CENTER
                    setTextColor(colors.textSecondary)
                })
            } else {
                flashcard.addView(TextView(context).apply {
                    text = "Try recalling the meaning, then tap Show meaning."
                    textSize = 13f
                    gravity = Gravity.CENTER
                    setTextColor(colors.textSecondary)
                    setPadding(0, dp(context, 4), 0, dp(context, 4))
                })
            }

            flashcard.addView(primaryBtn(context, colors, if (meaningVisible) "Hide meaning" else "Show meaning") {
                meaningVisible = !meaningVisible
                renderFlashcard()
            }, LinearLayout.LayoutParams(-1, dp(context, 48)).apply { topMargin = dp(context, 10) })

            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(secondaryBtn(context, colors, if (savedAlready) "Saved" else "Mark saved") {
                val existing = userDataStore.getVocabWord(wKey)
                userDataStore.upsertVocabWord(
                    VocabWord(
                        wordKey = wKey,
                        arabic = word.arabic,
                        transliteration = word.transliteration,
                        gloss = word.gloss,
                        saved = true,
                        reviewCount = (existing?.reviewCount ?: 0) + 1,
                        lastReviewedMs = System.currentTimeMillis(),
                        mastered = existing?.mastered ?: false
                    )
                )
                renderFlashcard()
                renderSavedWords()
                onToast("Word saved.")
            }, LinearLayout.LayoutParams(0, dp(context, 48), 1f).apply { marginEnd = dp(context, 6) })
            row.addView(secondaryBtn(context, colors, "Next word") {
                cardOffset += 1L
                meaningVisible = false
                renderFlashcard()
            }, LinearLayout.LayoutParams(0, dp(context, 48), 1f))
            flashcard.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(context, 6) })
        }

        renderFlashcard()
        container.addView(flashcard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(context, 10) })

        val savedCard = cardBox(context, colors)
        savedCard.addView(savedHost)
        renderSavedWords()
        container.addView(savedCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(context, 10) })

        return container
    }

    fun buildTopicsDisclaimerCard(
        context: Context,
        colors: DesignTokens.ThemeColors,
        excludePunishmentOnly: Boolean,
        onToggleExclude: (Boolean) -> Unit
    ): LinearLayout {
        val box = cardBox(context, colors)
        box.addView(TextView(context).apply {
            text = "Topic annotations are adapted from QSAC (CC BY 4.0) as browsing suggestions, not authoritative tafsir or scholarly classification."
            textSize = 12f
            setTextColor(colors.textSecondary)
            setLineSpacing(0f, 1.2f)
        })
        box.addView(CheckBox(context).apply {
            text = "Exclude punishment-only ayahs from wallpaper rotation"
            textSize = 13f
            setTextColor(colors.textPrimary)
            minHeight = dp(context, 48)
            isChecked = excludePunishmentOnly
            setOnCheckedChangeListener { _, checked -> onToggleExclude(checked) }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(context, 4) })
        return box
    }

    fun showBackupPreviewDialog(
        context: Context,
        preview: BackupPreview,
        onConfirm: (RestoreMode) -> Unit
    ) {
        val exportedDate = if (preview.exportedAtMs > 0L) {
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(preview.exportedAtMs))
        } else {
            "Unknown date"
        }
        val checksumLine = if (preview.checksumValid) {
            "Checksum: Verified (SHA-256)"
        } else {
            "Checksum: Mismatch or legacy v1 backup — verify before restoring."
        }
        val message = buildString {
            append("Schema version: v").append(preview.schemaVersion).append('\n')
            append("Exported: ").append(exportedDate).append('\n')
            append(checksumLine).append("\n\n")
            append("• ").append(preview.bookmarkCount).append(" bookmarks/pins\n")
            append("• ").append(preview.noteCount).append(" personal notes\n")
            append("• ").append(preview.memorizationCount).append(" memorization cards\n")
            append("• ").append(preview.vocabCount).append(" vocabulary words\n")
            append("• ").append(preview.preferenceCount).append(" settings\n\n")
            append("Choose Merge to keep newer local items, or Replace to overwrite local saved data with this backup. Coordinates stay on this device.")
        }
        AlertDialog.Builder(context)
            .setTitle("Restore backup preview")
            .setMessage(message)
            .setNeutralButton("Cancel", null)
            .setNegativeButton("Replace all") { _, _ -> onConfirm(RestoreMode.REPLACE) }
            .setPositiveButton("Merge") { _, _ -> onConfirm(RestoreMode.MERGE) }
            .show()
    }

    fun buildMemorizationSummaryCard(
        context: Context,
        userDataStore: UserDataStore,
        colors: DesignTokens.ThemeColors,
        onOpenMemorize: () -> Unit
    ): LinearLayout {
        val cards = userDataStore.getAllMemorizationCards()
        val now = System.currentTimeMillis()
        val dueCount = cards.count { SpacedRepetitionEngine.isDue(it, now) }
        val learning = cards.count { it.state == MemorizationState.LEARNING }
        val reviewing = cards.count { it.state == MemorizationState.REVIEWING }
        val memorized = cards.count { it.state == MemorizationState.MEMORIZED }
        val box = cardBox(context, colors)
        box.addView(labelText(context, "Memorization", colors.accent))
        box.addView(TextView(context).apply {
            text = "$dueCount due · $learning learning · $reviewing reviewing · $memorized memorized"
            textSize = 13f
            setTextColor(colors.textPrimary)
            setPadding(0, dp(context, 4), 0, dp(context, 8))
        })
        box.addView(secondaryBtn(context, colors, "Open Memorize") { onOpenMemorize() },
            LinearLayout.LayoutParams(-1, dp(context, 48)))
        return box
    }

    fun buildWeeklyReadingSummaryCard(
        context: Context,
        userDataStore: UserDataStore,
        colors: DesignTokens.ThemeColors
    ): LinearLayout {
        val recent = userDataStore.getAllReadingLogs().take(7)
        val ayahs = recent.sumOf { it.ayahsRead }
        val minutes = recent.sumOf { it.secondsSpent } / 60
        val surahs = recent.flatMap { it.surahsCsv.split(',') }.filter { it.isNotBlank() }.distinct().size
        val box = cardBox(context, colors)
        box.addView(labelText(context, "Weekly summary (last 7 logs)", colors.accent))
        box.addView(TextView(context).apply {
            text = "$ayahs ayahs · $minutes min · $surahs Surahs"
            textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colors.textPrimary)
            setPadding(0, dp(context, 4), 0, 0)
        })
        return box
    }

    private fun cardBox(context: Context, colors: DesignTokens.ThemeColors): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(context, colors.surfaceCard, DesignRadius.LG, colors.borderSubtle)
            setPadding(dp(context, 14), dp(context, 12), dp(context, 14), dp(context, 12))
        }

    private fun labelText(context: Context, value: String, color: Int): TextView =
        TextView(context).apply {
            text = value
            textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(color)
        }

    private fun primaryBtn(context: Context, colors: DesignTokens.ThemeColors, label: String, onClick: () -> Unit): Button =
        Button(context).apply {
            text = label
            isAllCaps = false
            textSize = 13f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            elevation = 0f
            stateListAnimator = null
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colors.onPrimary)
            background = rippleRounded(context, colors.primary, DesignRadius.SM, null)
            minHeight = dp(context, 48)
            minimumHeight = dp(context, 48)
            setOnClickListener { onClick() }
        }

    private fun secondaryBtn(context: Context, colors: DesignTokens.ThemeColors, label: String, onClick: () -> Unit): Button =
        Button(context).apply {
            text = label
            isAllCaps = false
            textSize = 13f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            elevation = 0f
            stateListAnimator = null
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colors.accent)
            background = rippleRounded(context, colors.surfaceElevated, DesignRadius.SM, null)
            minHeight = dp(context, 48)
            minimumHeight = dp(context, 48)
            setOnClickListener { onClick() }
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
