package com.example.verses

data class VerseTopicCategory(
    val id: String,
    val label: String,
    val tags: Set<String>
)

object VerseTopicFilters {
    val categories = listOf(
        VerseTopicCategory("hope_trust", "Hope & confidence in Allah", setOf(
            "Trust in Allah", "Hope in Allah's Mercy", "Divine Mercy", "Supplication"
        )),
        VerseTopicCategory("patience", "Patience & resilience", setOf(
            "Patience", "Patience in Hardship", "Trials through Hardship", "Trust in Allah"
        )),
        VerseTopicCategory("love_compassion", "Love & compassion", setOf(
            "Love of Allah", "Love of the Prophet", "Compassion for Creation", "Kindness to Parents",
            "Divine Mercy", "Forgiveness", "Seeking Forgiveness"
        )),
        VerseTopicCategory("reminders", "Reminders & reflection", setOf(
            "Remembrance of Allah", "Reckoning", "Resurrection", "Divine Signs", "Divine Punishment"
        )),
        VerseTopicCategory("guidance", "Guidance & wisdom", setOf(
            "Guidance from Allah", "Guidance of the Quran", "Divine Wisdom", "Wisdom", "Supplication"
        ))
    )

    fun category(id: String?): VerseTopicCategory? = categories.firstOrNull { it.id == id }

    fun matches(categoryId: String?, tags: Set<String>): Boolean {
        val category = category(categoryId) ?: return true
        return tags.any { it in category.tags }
    }
}
