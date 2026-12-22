package com.example.verses

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.text.TextUtils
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

    private enum class RecallDisplayMode(val label: String) {
        HIDDEN("Hidden"),
        FIRST_WORD("First word"),
        REVEALED("Revealed")
    }

    private data class SurahSummary(
        val number: Int,
        val name: String,
        val ayahCount: Int
    ) {
        override fun toString(): String = "$number · $name ($ayahCount)"
    }

    private data class RatingSpec(
        val label: String,
        val quality: RecallQuality,
        val bg: Int,
        val fg: Int,
        val stroke: Int?,
        val bold: Boolean
    )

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
        var recallMode = RecallDisplayMode.HIDDEN
        // null means follow default (expanded when no cards exist, collapsed when cards exist).
        var addRangeExpandedOverride: Boolean? = null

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
            elevation = 0f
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
            textSizeSp: Float = 13f,
            horizontalPadDp: Int = 12,
            onClick: () -> Unit
        ): Button = Button(context).apply {
            text = label
            isAllCaps = false
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            background = roundedBg(bgColor, strokeColor, DesignRadius.SM)
            stateListAnimator = null
            elevation = 0f
            minimumHeight = dp(48)
            minHeight = dp(48)
            minimumWidth = 0
            minWidth = 0
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(horizontalPadDp), dp(8), dp(horizontalPadDp), dp(8))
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

        fun formatCompactInterval(intervalDays: Int, lastReviewMs: Long, nextReviewMs: Long): String {
            val deltaMs = nextReviewMs - lastReviewMs
            return when {
                intervalDays <= 0 && deltaMs in 1..(60 * 60_000L) ->
                    "${(deltaMs / 60_000L).coerceAtLeast(1L)}m"
                intervalDays <= 0 -> "<1d"
                else -> "${intervalDays}d"
            }
        }

        fun formatDueLabel(card: MemorizationCard, nowMs: Long): String {
            if (card.state == MemorizationState.NEW) return "Due now · New"
            if (SpacedRepetitionEngine.isDue(card, nowMs)) return "Due now"
            val remainingMs = (card.nextReviewMs - nowMs).coerceAtLeast(0L)
            return when {
                remainingMs < 60 * 60_000L -> "In ${(remainingMs / 60_000L).coerceAtLeast(1L)} min"
                remainingMs < SpacedRepetitionEngine.MILLIS_PER_DAY ->
                    "In ${(remainingMs / (60 * 60_000L)).coerceAtLeast(1L)} hr"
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

        fun firstWordCue(card: MemorizationCard): String {
            val lines = mutableListOf<String>()
            for (ayah in card.startAyah..card.endAyah) {
                val verse = dataset.versesByKey["${card.surahNumber}:$ayah"] ?: continue
                val token = verse.words.firstOrNull()?.arabic?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?: verse.arabic.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
                if (token.isNotEmpty()) {
                    lines.add("$token … ($ayah)")
                }
            }
            return lines.joinToString("\n").ifBlank { "First-word cue unavailable for this range." }
        }

        // Dynamic sections rebuilt cleanly on state changes
        val statsContainer = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val queueContainer = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val practiceContainer = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val allCardsContainer = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        // Static Start / Add Range shell (keeps form state intact when toggling visibility)
        val addCardView = makeCard()
        val addRangeHeaderRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(48)
            elevation = 0f
            stateListAnimator = null
            isFocusable = true
        }
        val addRangeHeaderTextCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        val addRangeTitle = TextView(context).apply {
            text = "Start / Add Range"
            setTextColor(colors.textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        val addRangeSubtitle = TextView(context).apply {
            setTextColor(colors.textMuted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, dp(2), 0, 0)
        }
        addRangeHeaderTextCol.addView(addRangeTitle)
        addRangeHeaderTextCol.addView(addRangeSubtitle)
        addRangeHeaderRow.addView(
            addRangeHeaderTextCol,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        val addRangeToggleBadge = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colors.accent)
            background = roundedBg(colors.surfaceElevated, colors.borderSubtle, DesignRadius.SM)
            gravity = Gravity.CENTER
            minHeight = dp(32)
            setPadding(dp(12), dp(6), dp(12), dp(6))
            maxLines = 1
        }
        addRangeHeaderRow.addView(
            addRangeToggleBadge,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp(DesignSpace.SM)
            }
        )
        addCardView.addView(addRangeHeaderRow)

        val addRangeBody = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(DesignSpace.SM), 0, 0)
        }

        val rangeHint = TextView(context).apply {
            setTextColor(colors.textMuted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, 0, 0, dp(DesignSpace.SM))
        }
        addRangeBody.addView(rangeHint)

        val surahSpinner = Spinner(context).apply {
            background = roundedBg(colors.surfaceElevated, colors.borderSubtle, DesignRadius.SM)
            stateListAnimator = null
            elevation = 0f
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
        addRangeBody.addView(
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
            stateListAnimator = null
            elevation = 0f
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
            stateListAnimator = null
            elevation = 0f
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
        addRangeBody.addView(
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

        lateinit var renderDynamicSections: () -> Unit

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
            recallMode = RecallDisplayMode.HIDDEN
            addRangeExpandedOverride = false
            onToast("Added ${chosen.name} ${chosen.number}:$start–$end")
            renderDynamicSections()
        }
        addRangeBody.addView(
            addButton,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        addCardView.addView(addRangeBody)

        renderDynamicSections = {
            val nowMs = System.currentTimeMillis()
            val allCards = userDataStore.getAllMemorizationCards()
            val dueCards = allCards.filter { SpacedRepetitionEngine.isDue(it, nowMs) }

            val activeCard = when {
                activeCardId != null -> allCards.firstOrNull { it.id == activeCardId }
                else -> dueCards.firstOrNull() ?: allCards.firstOrNull()
            } ?: dueCards.firstOrNull() ?: allCards.firstOrNull()
            activeCardId = activeCard?.id

            // Sync Start / Add Range collapsible state
            val isAddExpanded = if (allCards.isEmpty()) true else (addRangeExpandedOverride ?: false)
            addRangeBody.visibility = if (isAddExpanded) View.VISIBLE else View.GONE
            if (allCards.isEmpty()) {
                addRangeSubtitle.visibility = View.GONE
                addRangeToggleBadge.visibility = View.GONE
                addRangeHeaderRow.isClickable = false
                addRangeHeaderRow.setOnClickListener(null)
            } else {
                addRangeSubtitle.visibility = View.VISIBLE
                addRangeSubtitle.text = if (isAddExpanded) {
                    "Pick a surah and ayah range to queue."
                } else {
                    "Tap to add another surah or ayah range."
                }
                addRangeToggleBadge.visibility = View.VISIBLE
                addRangeToggleBadge.text = if (isAddExpanded) "Hide" else "Add"
                addRangeHeaderRow.isClickable = true
                addRangeHeaderRow.contentDescription =
                    if (isAddExpanded) "Collapse Start or Add Range" else "Expand Start or Add Range"
                addRangeHeaderRow.setOnClickListener {
                    addRangeExpandedOverride = !isAddExpanded
                    renderDynamicSections()
                }
            }

            // 1. Progress counts row (360dp-safe: dp(2) pad, 10.5sp, single-line ellipsize)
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
                    elevation = 0f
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
                        ellipsize = TextUtils.TruncateAt.END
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
                            val stateText = due.state.name.lowercase(Locale.US)
                                .replaceFirstChar { it.uppercase() }
                            text = "$stateText · ${formatDueLabel(due, nowMs)}"
                            setTextColor(colors.textMuted)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        }
                    )
                    row.addView(meta, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                    val isCurrent = due.id == activeCardId
                    val reviewBtn = makeButton(
                        label = if (isCurrent) "Active" else "Review",
                        bgColor = if (isCurrent) colors.surfaceSelected else colors.primary,
                        textColor = if (isCurrent) colors.accent else colors.onPrimary,
                        strokeColor = if (isCurrent) colors.accent else null
                    ) {
                        activeCardId = due.id
                        recallMode = RecallDisplayMode.HIDDEN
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

            // 3. Active Practice 3-Mode Recall Flashcard
            practiceContainer.removeAllViews()
            if (activeCard != null) {
                val pCard = makeCard()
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
                        setPadding(0, dp(2), 0, 0)
                    }
                )
                pCard.addView(titleCol)

                // 3-mode segmented selector: Hidden | First word | Revealed
                val modeTrack = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    weightSum = 3f
                    background = roundedBg(colors.surfaceElevated, colors.borderSubtle, DesignRadius.SM)
                    elevation = 0f
                    setPadding(dp(DesignSpace.XS), dp(DesignSpace.XS), dp(DesignSpace.XS), dp(DesignSpace.XS))
                }
                RecallDisplayMode.values().forEachIndexed { idx, mode ->
                    val selected = mode == recallMode
                    val segBtn = Button(context).apply {
                        text = mode.label
                        isAllCaps = false
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        typeface = Typeface.create(
                            "sans-serif-medium",
                            if (selected) Typeface.BOLD else Typeface.NORMAL
                        )
                        setTextColor(if (selected) colors.textPrimary else colors.textSecondary)
                        background = if (selected) {
                            roundedBg(colors.surfaceCard, colors.borderSubtle, DesignRadius.XS)
                        } else {
                            roundedBg(Color.TRANSPARENT, null, DesignRadius.XS)
                        }
                        stateListAnimator = null
                        elevation = 0f
                        minimumHeight = dp(48)
                        minHeight = dp(48)
                        minimumWidth = 0
                        minWidth = 0
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        setPadding(dp(6), dp(8), dp(6), dp(8))
                        isSelected = selected
                        contentDescription = "Flashcard display mode: ${mode.label}"
                        setOnClickListener {
                            if (recallMode != mode) {
                                recallMode = mode
                                renderDynamicSections()
                            }
                        }
                    }
                    modeTrack.addView(
                        segBtn,
                        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                            if (idx < RecallDisplayMode.values().lastIndex) {
                                marginEnd = dp(DesignSpace.XS)
                            }
                        }
                    )
                }
                pCard.addView(
                    modeTrack,
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = dp(DesignSpace.MD)
                        bottomMargin = dp(DesignSpace.MD)
                    }
                )

                // Flashcard body surface (Hidden / First word / Revealed)
                val arabicBox = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    background = roundedBg(colors.surfaceElevated, colors.borderSubtle, DesignRadius.MD)
                    elevation = 0f
                    setPadding(dp(DesignSpace.LG), dp(DesignSpace.LG), dp(DesignSpace.LG), dp(DesignSpace.LG))
                }
                when (recallMode) {
                    RecallDisplayMode.HIDDEN -> {
                        arabicBox.isClickable = true
                        arabicBox.isFocusable = true
                        arabicBox.contentDescription = "Arabic hidden for recall. Tap to reveal."
                        arabicBox.setOnClickListener {
                            recallMode = RecallDisplayMode.REVEALED
                            renderDynamicSections()
                        }
                        arabicBox.addView(
                            TextView(context).apply {
                                text = "•••  Arabic hidden for recall  •••"
                                setTextColor(colors.textPrimary)
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                                gravity = Gravity.CENTER
                            }
                        )
                        arabicBox.addView(
                            TextView(context).apply {
                                text = "Recite from memory, try First word for a cue, or reveal below."
                                setTextColor(colors.textSecondary)
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                                gravity = Gravity.CENTER
                                setLineSpacing(0f, 1.35f)
                                setPadding(0, dp(DesignSpace.XS), 0, dp(DesignSpace.MD))
                            }
                        )
                        arabicBox.addView(
                            makeButton(
                                label = "Tap to reveal",
                                bgColor = colors.primary,
                                textColor = colors.onPrimary
                            ) {
                                recallMode = RecallDisplayMode.REVEALED
                                renderDynamicSections()
                            },
                            LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            )
                        )
                    }

                    RecallDisplayMode.FIRST_WORD -> {
                        arabicBox.isClickable = true
                        arabicBox.isFocusable = true
                        arabicBox.contentDescription = "First-word cue shown. Tap to reveal full Arabic."
                        arabicBox.setOnClickListener {
                            recallMode = RecallDisplayMode.REVEALED
                            renderDynamicSections()
                        }
                        arabicBox.addView(
                            TextView(context).apply {
                                text = "First-word cue"
                                setTextColor(colors.textMuted)
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                                gravity = Gravity.CENTER_HORIZONTAL
                                setPadding(0, 0, 0, dp(DesignSpace.SM))
                            }
                        )
                        arabicBox.addView(
                            TextView(context).apply {
                                text = firstWordCue(activeCard)
                                setTextColor(colors.textPrimary)
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
                                textDirection = View.TEXT_DIRECTION_RTL
                                gravity = Gravity.END
                                setLineSpacing(0f, 1.8f)
                            }
                        )
                        arabicBox.addView(
                            makeButton(
                                label = "Tap to reveal",
                                bgColor = colors.primary,
                                textColor = colors.onPrimary
                            ) {
                                recallMode = RecallDisplayMode.REVEALED
                                renderDynamicSections()
                            },
                            LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply {
                                topMargin = dp(DesignSpace.MD)
                            }
                        )
                    }

                    RecallDisplayMode.REVEALED -> {
                        arabicBox.addView(
                            TextView(context).apply {
                                text = passageArabic(activeCard)
                                setTextColor(colors.textPrimary)
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 23f)
                                textDirection = View.TEXT_DIRECTION_RTL
                                gravity = Gravity.END
                                setLineSpacing(0f, 1.8f)
                            }
                        )
                    }
                }
                pCard.addView(arabicBox)

                // 4-column Recall Rating Bar with live next-interval previews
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
                    RatingSpec("Again", RecallQuality.AGAIN, colors.statusDangerBg, colors.statusDanger, colors.borderSubtle, false),
                    RatingSpec("Hard", RecallQuality.HARD, colors.surfaceElevated, colors.accentWarm, colors.borderSubtle, false),
                    RatingSpec("Good", RecallQuality.GOOD, colors.primary, colors.onPrimary, null, true),
                    RatingSpec("Easy", RecallQuality.EASY, colors.surfaceSelected, colors.accent, colors.accent, false)
                )
                ratings.forEachIndexed { idx, spec ->
                    val previewCard = SpacedRepetitionEngine.review(activeCard, spec.quality, nowMs)
                    val previewText = formatCompactInterval(
                        previewCard.intervalDays,
                        previewCard.lastReviewMs,
                        previewCard.nextReviewMs
                    )
                    val ratingBtn = LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER
                        background = roundedBg(spec.bg, spec.stroke, DesignRadius.SM)
                        stateListAnimator = null
                        elevation = 0f
                        isClickable = true
                        isFocusable = true
                        minimumHeight = dp(52)
                        setPadding(dp(4), dp(8), dp(4), dp(8))
                        contentDescription = "${spec.label}, next review in $previewText"
                        setOnClickListener {
                            val reviewNow = System.currentTimeMillis()
                            val updated = SpacedRepetitionEngine.review(activeCard, spec.quality, reviewNow)
                            userDataStore.upsertMemorizationCard(updated)
                            val nextLabel = formatInterval(
                                updated.intervalDays,
                                updated.lastReviewMs,
                                updated.nextReviewMs
                            )
                            onToast("Saved · next review in $nextLabel")
                            recallMode = RecallDisplayMode.HIDDEN
                            val nextDue = userDataStore.getDueMemorizationCards(reviewNow)
                                .firstOrNull { it.id != updated.id }
                            activeCardId = nextDue?.id ?: updated.id
                            renderDynamicSections()
                        }
                    }
                    ratingBtn.addView(
                        TextView(context).apply {
                            text = spec.label
                            setTextColor(spec.fg)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                            typeface = Typeface.create(
                                "sans-serif-medium",
                                if (spec.bold) Typeface.BOLD else Typeface.NORMAL
                            )
                            gravity = Gravity.CENTER
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                        }
                    )
                    ratingBtn.addView(
                        TextView(context).apply {
                            text = previewText
                            setTextColor(spec.fg)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                            alpha = 0.85f
                            gravity = Gravity.CENTER
                            maxLines = 1
                            setPadding(0, dp(1), 0, 0)
                        }
                    )
                    recallRow.addView(
                        ratingBtn,
                        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                            if (idx < ratings.lastIndex) marginEnd = dp(DesignSpace.XS)
                        }
                    )
                }
                pCard.addView(recallRow)

                // Utility row: Listen (Surah) | Reset | Delete
                val utilityRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    weightSum = 3.5f
                    setPadding(0, dp(DesignSpace.MD), 0, 0)
                }
                utilityRow.addView(
                    makeButton(
                        label = "Listen (Surah)",
                        bgColor = colors.surfaceElevated,
                        textColor = colors.textPrimary,
                        strokeColor = colors.borderSubtle,
                        textSizeSp = 12f,
                        horizontalPadDp = 8
                    ) {
                        onPlaySurah(activeCard.surahNumber)
                    },
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.5f).apply {
                        marginEnd = dp(DesignSpace.XS)
                    }
                )
                utilityRow.addView(
                    makeButton(
                        label = "Reset",
                        bgColor = Color.TRANSPARENT,
                        textColor = colors.textSecondary,
                        strokeColor = colors.borderSubtle,
                        textSizeSp = 12f,
                        horizontalPadDp = 8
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
                        recallMode = RecallDisplayMode.HIDDEN
                        onToast("Card reset to New")
                        renderDynamicSections()
                    },
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = dp(DesignSpace.XS)
                    }
                )
                utilityRow.addView(
                    makeButton(
                        label = "Delete",
                        bgColor = colors.statusDangerBg,
                        textColor = colors.statusDanger,
                        strokeColor = colors.borderSubtle,
                        textSizeSp = 12f,
                        horizontalPadDp = 8
                    ) {
                        AlertDialog.Builder(context)
                            .setTitle("Delete memorization card?")
                            .setMessage("Remove ${cardTitle(activeCard)} from your local memorization queue?")
                            .setPositiveButton("Delete") { _, _ ->
                                userDataStore.deleteMemorizationCard(activeCard.id)
                                if (activeCardId == activeCard.id) activeCardId = null
                                recallMode = RecallDisplayMode.HIDDEN
                                onToast("Memorization card deleted")
                                renderDynamicSections()
                            }
                            .setNegativeButton("Cancel", null)
                            .show()
                    },
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                )
                pCard.addView(utilityRow)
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
                    val isCurrent = card.id == activeCardId
                    row.addView(
                        makeButton(
                            label = if (isCurrent) "Active" else "Open",
                            bgColor = if (isCurrent) colors.surfaceSelected else colors.surfaceElevated,
                            textColor = if (isCurrent) colors.accent else colors.textPrimary,
                            strokeColor = if (isCurrent) colors.accent else colors.borderSubtle
                        ) {
                            activeCardId = card.id
                            recallMode = RecallDisplayMode.HIDDEN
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

        // Dynamic Active Practice 3-Mode Recall Flashcard
        addCard(practiceContainer)

        // Collapsible Start / Add Range Card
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
