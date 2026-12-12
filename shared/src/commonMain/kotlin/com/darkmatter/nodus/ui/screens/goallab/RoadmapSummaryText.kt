package com.darkmatter.nodus.ui.screens.goallab

import com.darkmatter.nodus.data.model.NodeDto
import com.darkmatter.nodus.data.model.NodeStatus
import com.darkmatter.nodus.data.model.RoadmapSummaryDto
import kotlin.math.roundToInt

/**
 * Пройдений час дерева: хвилини завершених вузлів і всіх вузлів (estimatedMinutes з бекенда).
 * Прогрес за часом чесніший за прогрес за вузлами: вузли бувають і на 30 хвилин, і на 30 годин.
 */
data class TimeProgress(val doneMinutes: Int, val totalMinutes: Int) {
    val fraction: Float get() = if (totalMinutes <= 0) 0f else (doneMinutes.toFloat() / totalMinutes).coerceIn(0f, 1f)
    val percent: Int get() = (fraction * 100).roundToInt()
}

internal fun List<NodeDto>.timeProgress(): TimeProgress = TimeProgress(
    doneMinutes = filter { it.status == NodeStatus.Completed }.sumOf { it.estimatedMinutes.coerceAtLeast(0) },
    totalMinutes = sumOf { it.estimatedMinutes.coerceAtLeast(0) },
)

/** Години з точністю до десятої: "6", "2.5". */
internal fun hoursText(minutes: Int): String {
    val tenths = (minutes.coerceAtLeast(0) * 10 + 30) / 60
    return if (tenths % 10 == 0) "${tenths / 10}" else "${tenths / 10}.${tenths % 10}"
}

/** "6 of 15 h done". */
internal fun TimeProgress.hoursLabel(): String = "${hoursText(doneMinutes)} of ${hoursText(totalMinutes)} h done"

/**
 * Частка від 0 до 1: за пройденим часом ([time], якщо дерево вже дочитане і має час),
 * інакше за кількістю вузлів. Порожнє дерево має прогрес 0.
 */
internal fun RoadmapSummaryDto.progress(time: TimeProgress? = null): Float = when {
    time != null && time.totalMinutes > 0 -> time.fraction
    totalNodesCount <= 0 -> 0f
    else -> (completedNodesCount.toFloat() / totalNodesCount).coerceIn(0f, 1f)
}

/**
 * Рядок під назвою: "40% Progress | 6 of 15 h done | 2/4 nodes" (години й закриті вузли), а поки годин нема,
 * як у макеті "50% Progress | 2/4 Nodes Completed".
 */
internal fun RoadmapSummaryDto.progressLabel(time: TimeProgress? = null): String {
    val percent = "${(progress(time) * 100).roundToInt()}% Progress"
    return if (time != null && time.totalMinutes > 0) {
        "$percent | ${time.hoursLabel()} | $completedNodesCount/$totalNodesCount nodes"
    } else {
        "$percent | $completedNodesCount/$totalNodesCount Nodes Completed"
    }
}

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
