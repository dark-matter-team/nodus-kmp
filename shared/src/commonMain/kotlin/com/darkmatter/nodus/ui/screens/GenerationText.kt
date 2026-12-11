package com.darkmatter.nodus.ui.screens

/** Тема з "Quick Example Tags": [label] на пігулці, [goal] текст, що потрапляє в поле цілі. */
internal class ExampleTag(val label: String, val goal: String)

/** Порядок з десктопного макета; на телефоні макет показує перші шість. */
internal val ExampleTags = listOf(
    ExampleTag("UX/UI Design", "UX/UI Design"),
    ExampleTag("AI / ML", "AI and Machine Learning"),
    ExampleTag("Software Dev.", "Software Development"),
    ExampleTag("DevOps", "DevOps"),
    ExampleTag("Data Science", "Data Science"),
    ExampleTag("QA", "QA and Software Testing"),
    ExampleTag("Backend", "Backend Development"),
    ExampleTag("Fullstack", "Fullstack Development"),
    ExampleTag("Frontend", "Frontend Development"),
)

internal const val COMPACT_TAG_COUNT = 6

/** Значення повзунка "Time Commitment": "1 hr/week", "12 hrs/week". */
internal fun hoursPerWeekText(hours: Int): String = if (hours == 1) "1 hr/week" else "$hours hrs/week"

/** Скільки це в середньому на день, до хвилини: "≈ 9 min a day", "≈ 1 h 26 min a day", "≈ 5 h a day". */
internal fun perDayLabel(hoursPerWeek: Int): String {
    val minutes = (hoursPerWeek * 60 + 3) / 7
    val h = minutes / 60
    val m = minutes % 60
    val amount = when {
        h == 0 -> "$m min"
        m == 0 -> "$h h"
        else -> "$h h $m min"
    }
    return "≈ $amount a day"
}

/**
 * Тап по темі: порожнє поле отримує тему, до введеного тексту вона дописується через кому.
 * Тема, що вже є в полі, вдруге не додається.
 */
internal fun withExampleTag(goal: String, tag: ExampleTag): String {
    val current = goal.trimEnd().trimEnd(',').trimEnd()
    return when {
        current.isEmpty() -> tag.goal
        current.contains(tag.goal, ignoreCase = true) -> goal
        else -> "$current, ${tag.goal}"
    }
}
