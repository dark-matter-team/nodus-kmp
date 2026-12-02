package com.darkmatter.nodus.ui.screens.roadmap

/** Оцінка часу вузла: "45 min", "2 h", "1 h 30 min". */
internal fun formatMinutes(minutes: Int): String {
    if (minutes < 60) return "${minutes.coerceAtLeast(0)} min"
    val hours = minutes / 60
    val rest = minutes % 60
    return if (rest == 0) "$hours h" else "$hours h $rest min"
}
