package com.darkmatter.nodus.ui.screens.profile

import com.darkmatter.nodus.data.model.RoadmapStatus
import com.darkmatter.nodus.data.model.RoadmapSummaryDto
import kotlinx.datetime.LocalDate
import kotlinx.datetime.format.MonthNames
import kotlinx.datetime.format.char

/** Лічильники з "Dashboard Summary": архівні дерева не рахуються ні там, ні там. */
data class RoadmapStats(val active: Int, val completed: Int)

internal fun List<RoadmapSummaryDto>.toStats() = RoadmapStats(
    active = count { it.status == RoadmapStatus.Active },
    completed = count { it.status == RoadmapStatus.Completed },
)

private val MonthYear = LocalDate.Format {
    monthName(MonthNames.ENGLISH_FULL)
    char(' ')
    year()
}

/**
 * "Member since November 2026" з createdAt бекенда (ISO 8601, UTC). Береться лише дата: бекенд може
 * віддати час і з "Z", і без нього, а місяць в UTC на межі місяців відрізняється щонайбільше на один.
 * null, якщо дати нема або формат невідомий.
 */
internal fun memberSinceLabel(createdAt: String?): String? {
    val date = createdAt?.trim()?.take(ISO_DATE_LENGTH)?.let { LocalDate.Formats.ISO.parseOrNull(it) } ?: return null
    return "Member since ${MonthYear.format(date)}"
}

// "2026-11-03"
private const val ISO_DATE_LENGTH = 10
