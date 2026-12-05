package com.darkmatter.nodus.ui.screens.profile

import com.darkmatter.nodus.data.model.RoadmapStatus
import com.darkmatter.nodus.data.model.RoadmapSummaryDto

/** Лічильники з "Dashboard Summary": архівні дерева не рахуються ні там, ні там. */
data class RoadmapStats(val active: Int, val completed: Int)

internal fun List<RoadmapSummaryDto>.toStats() = RoadmapStats(
    active = count { it.status == RoadmapStatus.Active },
    completed = count { it.status == RoadmapStatus.Completed },
)

private val MonthNames = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December",
)

private val YearMonth = Regex("""^(\d{4})-(\d{2})""")

/**
 * "Member since November 2026" з createdAt бекенда (ISO 8601, UTC). Місяць береться з дати
 * в UTC: на межі місяців у іншому часовому поясі може відрізнятися на один, для профілю це не важливо.
 * null, якщо дати нема або формат невідомий.
 */
internal fun memberSinceLabel(createdAt: String?): String? {
    val match = createdAt?.let { YearMonth.find(it.trim()) } ?: return null
    val (year, month) = match.destructured
    val name = MonthNames.getOrNull(month.toInt() - 1) ?: return null
    return "Member since $name $year"
}
