package com.darkmatter.nodus.ui.screens.goallab

import com.darkmatter.nodus.data.model.RoadmapSummaryDto
import kotlin.math.roundToInt

/** Частка виконаних вузлів від 0 до 1; порожнє дерево має прогрес 0. */
internal fun RoadmapSummaryDto.progress(): Float =
    if (totalNodesCount <= 0) 0f else (completedNodesCount.toFloat() / totalNodesCount).coerceIn(0f, 1f)

/** Рядок під назвою, як у макеті: "50% Progress | 2/4 Nodes Completed". */
internal fun RoadmapSummaryDto.progressLabel(): String =
    "${(progress() * 100).roundToInt()}% Progress | $completedNodesCount/$totalNodesCount Nodes Completed"

/**
 * "Beginner | 5 Hours Per Week". Поки бекенд віддає й старий timeCommitment, він запасний;
 * без обох лишається тільки рівень.
 */
internal fun RoadmapSummaryDto.detailsLabel(): String {
    val time = hoursPerWeek?.let(::hoursPerWeekLabel) ?: timeCommitment?.takeIf { it.isNotBlank() }
    return listOfNotNull(knowledgeLevel.name, time).joinToString(" | ")
}

/** "1 Hour Per Week", "5 Hours Per Week": так само в Goal Lab і в каталозі. */
internal fun hoursPerWeekLabel(hours: Int): String = if (hours == 1) "1 Hour Per Week" else "$hours Hours Per Week"
