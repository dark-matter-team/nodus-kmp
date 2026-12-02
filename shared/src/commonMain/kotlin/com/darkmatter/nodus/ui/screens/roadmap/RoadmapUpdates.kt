package com.darkmatter.nodus.ui.screens.roadmap

import com.darkmatter.nodus.data.model.CompleteNodeResponse
import com.darkmatter.nodus.data.model.NodeDto
import com.darkmatter.nodus.data.model.NodeStatus
import com.darkmatter.nodus.data.model.RoadmapFullDto
import com.darkmatter.nodus.data.model.RoadmapStatus

/** Пункти відмічаються лише на доступному вузлі: заблокований ще не відкрито, пройдений уже зараховано. */
internal fun NodeDto.canEditChecklist(): Boolean = status == NodeStatus.Available

/** Як на бекенді: завершити можна лише доступний вузол з усіма виконаними пунктами (порожній чеклист теж). */
internal fun NodeDto.canComplete(): Boolean = status == NodeStatus.Available && checklist.all { it.isCompleted }

/** Значення пункту [itemId] у дереві або null, якщо такого пункту немає. */
internal fun RoadmapFullDto.checklistItemValue(itemId: String): Boolean? =
    nodes.firstNotNullOfOrNull { node -> node.checklist.firstOrNull { it.id == itemId }?.isCompleted }

/** Дерево, де пункт [itemId] має значення [isCompleted]; решта без змін. */
internal fun RoadmapFullDto.withChecklistItem(itemId: String, isCompleted: Boolean): RoadmapFullDto = copy(
    nodes = nodes.map { node ->
        if (node.checklist.none { it.id == itemId }) {
            node
        } else {
            node.copy(checklist = node.checklist.map { if (it.id == itemId) it.copy(isCompleted = isCompleted) else it })
        }
    },
)

/** Після POST /complete: вузол пройдено, розблоковані діти стають доступними, дерево може завершитися. */
internal fun RoadmapFullDto.afterCompletion(response: CompleteNodeResponse): RoadmapFullDto {
    val unlocked = response.unlockedNodeIds.toSet()
    return copy(
        status = if (response.isRoadmapCompleted) RoadmapStatus.Completed else status,
        nodes = nodes.map { node ->
            when {
                node.id == response.completedNodeId -> node.copy(status = NodeStatus.Completed)
                node.id in unlocked && node.status == NodeStatus.Locked -> node.copy(status = NodeStatus.Available)
                else -> node
            }
        },
    )
}
