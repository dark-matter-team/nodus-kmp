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

/** Варіанти "Time Commitment" з макета, годин на тиждень. */
internal val HoursOptions = listOf(2, 5, 10)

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
