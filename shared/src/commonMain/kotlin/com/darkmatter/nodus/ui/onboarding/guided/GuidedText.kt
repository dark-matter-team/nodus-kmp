package com.darkmatter.nodus.ui.onboarding.guided

import com.darkmatter.nodus.data.model.NodeDto
import com.darkmatter.nodus.data.model.NodeStatus
import com.darkmatter.nodus.data.model.RoadmapFullDto
import kotlin.math.roundToInt

/** "Tree Progress" з кроку 3: скільки вузлів пройдено, доступно (active) і заблоковано. */
data class TreeProgress(val total: Int, val done: Int, val active: Int, val locked: Int) {
    val percent: Int get() = if (total == 0) 0 else (done * 100f / total).roundToInt()
}

internal fun RoadmapFullDto.treeProgress() = TreeProgress(
    total = nodes.size,
    done = nodes.count { it.status == NodeStatus.Completed },
    active = nodes.count { it.status == NodeStatus.Available },
    locked = nodes.count { it.status == NodeStatus.Locked },
)

/** Вузол, з якого онбординг пропонує почати: перший доступний, а якщо таких нема, просто перший. */
internal fun RoadmapFullDto.firstStepNode(): NodeDto? =
    nodes.firstOrNull { it.status == NodeStatus.Available } ?: nodes.firstOrNull()

internal fun NodeDto.tasksLeft(): Int = checklist.count { !it.isCompleted }

/** Рядок під чеклистом: "2 tasks left to complete the star". */
internal fun tasksLeftLabel(tasksLeft: Int): String = when (tasksLeft) {
    0 -> "All tasks done: the star is ready to complete"
    1 -> "1 task left to complete the star"
    else -> "$tasksLeft tasks left to complete the star"
}
