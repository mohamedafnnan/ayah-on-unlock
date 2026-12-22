package com.example.verses

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import java.util.Locale

/**
 * Self-contained themed Memorization (Hifz) practice panel backed by [UserDataStore] and
 * [SpacedRepetitionEngine].
 */
object MemorizationController {

    private const val NEUTRAL_FRAMING_NOTE =
        "Track your local memorization practice. Recall ratings are personal study notes, not religious evaluation."

    private data class SurahSummary(
        val number: Int,
        val name: String,
        val ayahCount: Int
    ) {
        override fun toString(): String = "$number · $name ($ayahCount)"
    }

    fun buildMemorizationView(
        context: Context,
        dataset: QuranDataset,
        userDataStore: UserDataStore,
        colors: DesignTokens.ThemeColors,
        malayalamTypeface: Typeface?,
        onPlaySurah: (Int) -> Unit,
        onToast: (String) -> Unit
    ): View {
        val density = context.resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()

        val surahSummaries = buildSurahSummaries(dataset)
        val surahByNumber = surahSummaries.associateBy { it.number }

        val scrollView = ScrollView(context).apply {
            setBackgroundColor(colors.bgCanvas)
            isFillViewport = true
        }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(DesignSpace.LG), dp(DesignSpace.LG), dp(DesignSpace.LG), dp(DesignSpace.XXXL))
        }
        scrollView.addView(
            root,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        var activeCardId: String? = null
        var arabicHidden = true

        // Apply Malayalam typeface only to non-Arabic Malayalam strings if passed.
        fun applyTextStyle(tv: TextView, text: CharSequence) {
            if (malayalamTypeface != null &&
                DesignTokens.containsMalayalam(text) &&
                !DesignTokens.containsArabic(text)
            ) {
                tv.typeface = malayalamTypeface
                tv.includeFontPadding = true
                tv.letterSpacing = 0f
            }
        }

        fun roundedBg(fill: Int, stroke: Int? = null, radiusDp: Int = DesignRadius.LG): GradientDrawable =
            GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(radiusDp).toFloat()
                setColor(fill)
                if (stroke != null) {
                    setStroke(dp(1), stroke)
                }
            }

        fun makeCard(): LinearLayout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg(colors.surfaceCard, colors.borderSubtle, DesignRadius.LG)
            setPadding(dp(DesignSpace.LG), dp(DesignSpace.LG), dp(DesignSpace.LG), dp(DesignSpace.LG))
        }

        fun addCard(card: View, bottomMarginDp: Int = DesignSpace.MD) {
            root.addView(
                card,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(bottomMarginDp)
                }
            )
        }

        fun makeButton(
            label: String,
            bgColor: Int,
            textColor: Int,
            strokeColor: Int? = null,
            onClick: () -> Unit
        ): Button = Button(context).apply {
            text = label
            isAllCaps = false
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            background = roundedBg(bgColor, strokeColor, DesignRadius.SM)
            minimumHeight = dp(48)
            minHeight = dp(48)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            applyTextStyle(this, label)
            setOnClickListener { onClick() }
        }

        fun formatInterval(intervalDays: Int, lastReviewMs: Long, nextReviewMs: Long): String {
            if (lastReviewMs <= 0L) return "New card"
            val deltaMs = nextReviewMs - lastReviewMs
            return when {
                intervalDays <= 0 && deltaMs in 1..(60 * 60_000L) ->
                    "${(deltaMs / 60_000L).coerceAtLeast(1L)} min"
                intervalDays == 1 -> "1 day"
                else -> "$intervalDays days"
            }
        }

        fun formatDueLabel(card: MemorizationCard, nowMs: Long): String {
            if (card.state == MemorizationState.NEW) return "Due now · New"
            if (SpacedRepetitionEngine.isDue(card, nowMs)) return "Due now"
            val remainingMs = (card.nextReviewMs - nowMs).coerceAtLeast(0L)
            return when {
                remainingMs < 60 * 60_000L -> "In ${(remainingMs / 60_000L).coerceAtLeast(1L)} min"
                remainingMs < SpacedRepetitionEngine.MILLIS_PER_DAY -> "In ${(remainingMs / (60 * 60_000L)).coerceAtLeast(1L)} hr"
                else -> "In ${(remainingMs / SpacedRepetitionEngine.MILLIS_PER_DAY).coerceAtLeast(1L)} d"
            }
        }

        fun cardTitle(card: MemorizationCard): String {
            val surahName = surahByNumber[card.surahNumber]?.name ?: "Surah ${card.surahNumber}"
            val range = if (card.startAyah == card.endAyah) {
                "${card.surahNumber}:${card.startAyah}"
            } else {
                "${card.surahNumber}:${card.startAyah}–${card.endAyah}"
            }
            return "$surahName  $range"
        }

        fun passageArabic(card: MemorizationCard): String {
            val sb = StringBuilder()
            for (ayah in card.startAyah..card.endAyah) {
                val verse = dataset.versesByKey["${card.surahNumber}:$ayah"] ?: continue
                if (sb.isNotEmpty()) sb.append("  ")
                sb.append(verse.arabic.trim())
                sb.append(" ($ayah)")
            }
            return sb.toString().ifBlank { "Arabic text unavailable for this range." }
        }

        // Dynamic sections rebuilt cleanly on state changes
        val statsContainer = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val queueContainer = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val practiceContainer = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val allCardsContainer = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        lateinit var renderDynamicSections: () -> Unit

        renderDynamicSections = {
            val nowMs = System.currentTimeMillis()
            val allCards = userDataStore.getAllMemorizationCards()
            val dueCards = allCards.filter { SpacedRepetitionEngine.isDue(it, nowMs) }

            val activeCard = when {
                activeCardId != null -> allCards.firstOrNull { it.id == activeCardId }
                else -> dueCards.firstOrNull() ?: allCards.firstOrNull()
            } ?: dueCards.firstOrNull() ?: allCards.firstOrNull()
            activeCardId = activeCard?.id

            // 1. Progress counts row
            statsContainer.removeAllViews()
            val countsRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                weightSum = 4f
            }
            val stateCounts = listOf(
                "New" to allCards.count { it.state == MemorizationState.NEW },
                "Learning" to allCards.count { it.state == MemorizationState.LEARNING },
                "Reviewing" to allCards.count { it.state == MemorizationState.REVIEWING },
                "Memorized" to allCards.count { it.state == MemorizationState.MEMORIZED }
            )
            stateCounts.forEachIndexed { idx, (label, count) ->
                val pill = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    background = roundedBg(colors.surfaceElevated, colors.borderSubtle, DesignRadius.SM)
                    setPadding(dp(2), dp(10), dp(2), dp(10))
                }
                pill.addView(
                    TextView(context).apply {
                        text = count.toString()
                        setTextColor(colors.textPrimary)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                        gravity = Gravity.CENTER
                    }
                )
                pill.addView(
                    TextView(context).apply {
                        text = label
                        setTextColor(colors.textSecondary)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                        gravity = Gravity.CENTER
                        maxLines = 1
                        ellipsize = android.text.TextUtils.TruncateAt.END
                        applyTextStyle(this, label)
                    }
                )
                countsRow.addView(
                    pill,
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (idx < stateCounts.lastIndex) marginEnd = dp(DesignSpace.XS)
                    }
                )
            }
            statsContainer.addView(countsRow)

            // 2. Revision Queue Card
            queueContainer.removeAllViews()
            val queueCard = makeCard()
            queueCard.addView(
                TextView(context).apply {
                    text = "Revision Queue (${dueCards.size} due)"
                    setTextColor(colors.textPrimary)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                }
            )
            if (dueCards.isEmpty()) {
                queueCard.addView(
                    TextView(context).apply {
                        text = "No cards are due right now. Add a range below or practice any card from your list."
                        setTextColor(colors.textSecondary)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                        setPadding(0, dp(DesignSpace.SM), 0, 0)
                    }
                )
            } else {
                dueCards.take(6).forEach { due ->
                    val row = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(0, dp(DesignSpace.SM), 0, 0)
                    }
                    val meta = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
                    meta.addView(
                        TextView(context).apply {
                            text = cardTitle(due)
                            setTextColor(colors.textPrimary)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        }
                    )
                    meta.addView(
                        TextView(context).apply {
                            text = "${due.state.name.lowercase(Locale.US).replaceFirstChar { it.uppercase() }} · ${formatDueLabel(due, nowMs)}"
                            setTextColor(colors.textMuted)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        }
                    )
                    row.addView(meta, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                    val reviewBtn = makeButton(
                        label = "Review",
                        bgColor = if (due.id == activeCardId) colors.surfaceSelected else colors.primary,
                        textColor = if (due.id == activeCardId) colors.textPrimary else colors.onPrimary,
                        strokeColor = if (due.id == activeCardId) colors.primary else null
                    ) {
                        activeCardId = due.id
                        arabicHidden = true
                        renderDynamicSections()
                    }
                    row.addView(reviewBtn)
                    queueCard.addView(row)
                }
                if (dueCards.size > 6) {
                    queueCard.addView(
                        TextView(context).apply {
                            text = "+${dueCards.size - 6} more due cards"
                            setTextColor(colors.textMuted)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                            setPadding(0, dp(DesignSpace.SM), 0, 0)
                        }
                    )
                }
            }
            queueContainer.addView(queueCard)

            // 3. Active Practice Card
            practiceContainer.removeAllViews()
            if (activeCard != null) {
                val pCard = makeCard()
                val headerRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                val titleCol = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
                titleCol.addView(
                    TextView(context).apply {
                        text = cardTitle(activeCard)
                        setTextColor(colors.textPrimary)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    }
                )
                titleCol.addView(
                    TextView(context).apply {
                        val stateLabel = activeCard.state.name.lowercase(Locale.US)
                            .replaceFirstChar { it.uppercase() }
                        val intervalLabel = formatInterval(
                            activeCard.intervalDays,
                            activeCard.lastReviewMs,
                            activeCard.nextReviewMs
                        )
                        text = "$stateLabel · $intervalLabel · ${activeCard.repetitions} reps · ${formatDueLabel(activeCard, nowMs)}"
                        setTextColor(colors.textSecondary)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    }
                )
                headerRow.addView(titleCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                pCard.addView(headerRow)

                // Listen (Surah) & Hide/Reveal Arabic controls
                val toolsRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    setPadding(0, dp(DesignSpace.MD), 0, dp(DesignSpace.MD))
                }
                toolsRow.addView(
                    makeButton(
                        label = "Listen (Surah)",
                        bgColor = colors.surfaceElevated,
                        textColor = colors.textPrimary,
                        strokeColor = colors.borderSubtle
                    ) {
                        onPlaySurah(activeCard.surahNumber)
                    },
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = dp(DesignSpace.SM)
                    }
                )
                toolsRow.addView(
                    makeButton(
                        label = if (arabicHidden) "Reveal Arabic" else "Hide Arabic",
                        bgColor = if (arabicHidden) colors.primary else colors.surfaceElevated,
                        textColor = if (arabicHidden) colors.onPrimary else colors.textPrimary,
                        strokeColor = if (arabicHidden) null else colors.borderSubtle
                    ) {
                        arabicHidden = !arabicHidden
                        renderDynamicSections()
                    },
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                )
                pCard.addView(toolsRow)

                // Arabic passage or hidden recall prompt
                val arabicBox = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    background = roundedBg(colors.surfaceElevated, colors.borderSubtle, DesignRadius.MD)
                    setPadding(dp(DesignSpace.LG), dp(DesignSpace.LG), dp(DesignSpace.LG), dp(DesignSpace.LG))
                }
                val arabicTextView = TextView(context).apply {
                    if (arabicHidden) {
                        text = "•••  Arabic hidden for recall  •••\nRecite from memory, then tap Reveal Arabic."
                        setTextColor(colors.textSecondary)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                        gravity = Gravity.CENTER
                        setLineSpacing(dp(4).toFloat(), 1.2f)
                    } else {
                        text = passageArabic(activeCard)
                        setTextColor(colors.textPrimary)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 23f)
                        textDirection = View.TEXT_DIRECTION_RTL
                        gravity = Gravity.END
                        setLineSpacing(dp(6).toFloat(), 1.45f)
                    }
                }
                arabicBox.addView(arabicTextView)
                pCard.addView(arabicBox)

                // Recall rating buttons
                pCard.addView(
                    TextView(context).apply {
                        text = "How was your recall?"
                        setTextColor(colors.textSecondary)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        setPadding(0, dp(DesignSpace.MD), 0, dp(DesignSpace.XS))
                    }
                )
                val recallRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    weightSum = 4f
                }
                val ratings = listOf(
                    Triple("Again", RecallQuality.AGAIN, colors.statusDangerBg to colors.statusDanger),
                    Triple("Hard", RecallQuality.HARD, colors.surfaceElevated to colors.accentWarm),
                    Triple("Good", RecallQuality.GOOD, colors.surfaceSelected to colors.statusSuccess),
                    Triple("Easy", RecallQuality.EASY, colors.primary to colors.onPrimary)
                )
                ratings.forEachIndexed { idx, (label, quality, palettePair) ->
                    val (bg, fg) = palettePair
                    recallRow.addView(
                        makeButton(
                            label = label,
                            bgColor = bg,
                            textColor = fg,
                            strokeColor = if (quality == RecallQuality.EASY) null else colors.borderSubtle
                        ) {
                            val updated = SpacedRepetitionEngine.review(
                                activeCard,
                                quality,
                                System.currentTimeMillis()
                            )
                            userDataStore.upsertMemorizationCard(updated)
                            val nextLabel = formatInterval(
                                updated.intervalDays,
                                updated.lastReviewMs,
                                updated.nextReviewMs
                            )
                            onToast("Saved · next review in $nextLabel")
                            arabicHidden = true
                            val nextDue = userDataStore.getDueMemorizationCards(System.currentTimeMillis())
                                .firstOrNull { it.id != updated.id }
                            activeCardId = nextDue?.id ?: updated.id
                            renderDynamicSections()
                        },
                        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                            if (idx < ratings.lastIndex) marginEnd = dp(DesignSpace.XS)
                        }
                    )
                }
                pCard.addView(recallRow)

                // Reset & Delete management row
                val manageRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    setPadding(0, dp(DesignSpace.MD), 0, 0)
                }
                manageRow.addView(
                    makeButton(
                        label = "Reset",
                        bgColor = Color.TRANSPARENT,
                        textColor = colors.textSecondary,
                        strokeColor = colors.borderSubtle
                    ) {
                        val resetCard = activeCard.copy(
                            state = MemorizationState.NEW,
                            easeFactor = 2.5,
                            intervalDays = 0,
                            repetitions = 0,
                            lastReviewMs = 0L,
                            nextReviewMs = 0L,
                            difficulty = 2
                        )
                        userDataStore.upsertMemorizationCard(resetCard)
                        arabicHidden = true
                        onToast("Card reset to New")
                        renderDynamicSections()
                    },
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = dp(DesignSpace.SM)
                    }
                )
                manageRow.addView(
                    makeButton(
                        label = "Delete",
                        bgColor = colors.statusDangerBg,
                        textColor = colors.statusDanger,
                        strokeColor = colors.statusDanger
                    ) {
                        AlertDialog.Builder(context)
                            .setTitle("Delete memorization card?")
                            .setMessage("Remove ${cardTitle(activeCard)} from your local memorization queue?")
                            .setPositiveButton("Delete") { _, _ ->
                                userDataStore.deleteMemorizationCard(activeCard.id)
                                if (activeCardId == activeCard.id) activeCardId = null
                                arabicHidden = true
                                onToast("Memorization card deleted")
                                renderDynamicSections()
                            }
                            .setNegativeButton("Cancel", null)
                            .show()
                    },
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                )
                pCard.addView(manageRow)
                practiceContainer.addView(pCard)
            }

            // 4. All Cards list (only shown when > 1 card exists so users can pick any card)
            allCardsContainer.removeAllViews()
            if (allCards.size > 1) {
                val listCard = makeCard()
                listCard.addView(
                    TextView(context).apply {
                        text = "All Ranges (${allCards.size})"
                        setTextColor(colors.textPrimary)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    }
                )
                allCards.forEach { card ->
                    val row = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(0, dp(DesignSpace.SM), 0, 0)
                    }
                    val info = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
                    info.addView(
                        TextView(context).apply {
                            text = cardTitle(card)
                            setTextColor(colors.textPrimary)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                        }
                    )
                    info.addView(
                        TextView(context).apply {
                            val stateText = card.state.name.lowercase(Locale.US)
                                .replaceFirstChar { it.uppercase() }
                            text = "$stateText · ${formatDueLabel(card, nowMs)}"
                            setTextColor(colors.textMuted)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        }
                    )
                    row.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                    row.addView(
                        makeButton(
                            label = if (card.id == activeCardId) "Active" else "Open",
                            bgColor = if (card.id == activeCardId) colors.surfaceSelected else colors.surfaceElevated,
                            textColor = colors.textPrimary,
                            strokeColor = colors.borderSubtle
                        ) {
                            activeCardId = card.id
                            arabicHidden = true
                            renderDynamicSections()
                        }
                    )
                    listCard.addView(row)
                }
                allCardsContainer.addView(listCard)
            }
        }

        // Static header card
        val headerCard = makeCard()
        headerCard.addView(
            TextView(context).apply {
                text = "Memorization (Hifz)"
                setTextColor(colors.textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            }
        )
        headerCard.addView(
            TextView(context).apply {
                text = NEUTRAL_FRAMING_NOTE
                setTextColor(colors.textSecondary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setLineSpacing(dp(2).toFloat(), 1.2f)
                setPadding(0, dp(DesignSpace.XS), 0, dp(DesignSpace.MD))
            }
        )
        headerCard.addView(statsContainer)
        addCard(headerCard)

        // Dynamic Revision Queue
        addCard(queueContainer)

        // Dynamic Active Practice Card
        addCard(practiceContainer)

        // Static Start / Add Range Card
        val addCardView = makeCard()
        addCardView.addView(
            TextView(context).apply {
                text = "Start / Add Range"
                setTextColor(colors.textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            }
        )
        val rangeHint = TextView(context).apply {
            setTextColor(colors.textMuted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, dp(DesignSpace.XS), 0, dp(DesignSpace.SM))
        }
        addCardView.addView(rangeHint)

        val surahSpinner = Spinner(context).apply {
            background = roundedBg(colors.surfaceElevated, colors.borderSubtle, DesignRadius.SM)
            minimumHeight = dp(48)
            setPadding(dp(DesignSpace.SM), 0, dp(DesignSpace.SM), 0)
            contentDescription = "Select Surah for memorization range"
            adapter = object : ArrayAdapter<SurahSummary>(
                context,
                android.R.layout.simple_spinner_item,
                surahSummaries
            ) {
                override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                    val v = super.getView(position, convertView, parent) as TextView
                    v.setTextColor(colors.textPrimary)
                    v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                    v.setPadding(dp(8), dp(12), dp(8), dp(12))
                    return v
                }

                override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                    val v = super.getDropDownView(position, convertView, parent) as TextView
                    v.setBackgroundColor(colors.surfaceCard)
                    v.setTextColor(colors.textPrimary)
                    v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                    v.minimumHeight = dp(48)
                    v.gravity = Gravity.CENTER_VERTICAL
                    v.setPadding(dp(16), dp(10), dp(16), dp(10))
                    return v
                }
            }
        }
        addCardView.addView(
            surahSpinner,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(DesignSpace.SM)
            }
        )

        val ayahInputsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            weightSum = 2f
        }
        val startInput = EditText(context).apply {
            hint = "Start ayah"
            setHintTextColor(colors.textMuted)
            setTextColor(colors.textPrimary)
            inputType = InputType.TYPE_CLASS_NUMBER
            background = roundedBg(colors.surfaceElevated, colors.borderSubtle, DesignRadius.SM)
            minimumHeight = dp(48)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setText("1")
        }
        val endInput = EditText(context).apply {
            hint = "End ayah"
            setHintTextColor(colors.textMuted)
            setTextColor(colors.textPrimary)
            inputType = InputType.TYPE_CLASS_NUMBER
            background = roundedBg(colors.surfaceElevated, colors.borderSubtle, DesignRadius.SM)
            minimumHeight = dp(48)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setText("7")
        }
        ayahInputsRow.addView(
            startInput,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(DesignSpace.SM)
            }
        )
        ayahInputsRow.addView(
            endInput,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        addCardView.addView(
            ayahInputsRow,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(DesignSpace.SM)
            }
        )

        surahSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val chosen = surahSummaries.getOrNull(position) ?: return
                rangeHint.text = "Surah ${chosen.number} (${chosen.name}) has ${chosen.ayahCount} ayahs"
                startInput.setText("1")
                endInput.setText(chosen.ayahCount.coerceAtMost(7).toString())
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        val addButton = makeButton(
            label = "Add Range to Queue",
            bgColor = colors.primary,
            textColor = colors.onPrimary
        ) {
            val chosen = surahSummaries.getOrNull(surahSpinner.selectedItemPosition) ?: return@makeButton
            val start = startInput.text.toString().trim().toIntOrNull()
            val end = endInput.text.toString().trim().toIntOrNull()
            if (start == null || end == null) {
                onToast("Enter valid start and end ayah numbers.")
                return@makeButton
            }
            if (start < 1 || end < start || end > chosen.ayahCount) {
                onToast("Range must be between 1 and ${chosen.ayahCount} (start <= end).")
                return@makeButton
            }
            val newCard = MemorizationCard(
                id = "mem_${chosen.number}_${start}_${end}_${System.currentTimeMillis()}",
                surahNumber = chosen.number,
                startAyah = start,
                endAyah = end,
                state = MemorizationState.NEW
            )
            userDataStore.upsertMemorizationCard(newCard)
            activeCardId = newCard.id
            arabicHidden = true
            onToast("Added ${chosen.name} ${chosen.number}:$start–$end")
            renderDynamicSections()
        }
        addCardView.addView(
            addButton,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        addCard(addCardView)

        // All saved cards list
        addCard(allCardsContainer, bottomMarginDp = 0)

        renderDynamicSections()
        return scrollView
    }

    private fun buildSurahSummaries(dataset: QuranDataset): List<SurahSummary> {
        val grouped = LinkedHashMap<Int, Pair<String, Int>>(114)
        for (verse in dataset.verses) {
            val current = grouped[verse.chapterNumber]
            val maxAyah = if (current == null) verse.ayahNumber else maxOf(current.second, verse.ayahNumber)
            grouped[verse.chapterNumber] = (current?.first ?: verse.surahName) to maxAyah
        }
        return grouped.entries
            .sortedBy { it.key }
            .map { (num, pair) -> SurahSummary(num, pair.first, pair.second) }
    }
}
