package com.darkmatter.nodus.ui.screens.roadmap

import com.darkmatter.nodus.data.model.ChecklistItemDto
import com.darkmatter.nodus.data.model.CreateNodeRequest
import com.darkmatter.nodus.data.model.NodeCategory
import com.darkmatter.nodus.data.model.NodeDto
import com.darkmatter.nodus.data.model.UpdateNodeRequest
import kotlin.math.abs

/**
 * Сітка розкладки бекенда (AiRoadmapMapper): рівень × 280, рядок × 160. Позиції вузлів зберігаються в ній;
 * "стовпчик" тут це рівень дерева. Полотно малює дерево власною розкладкою (constellationLayout), а порядок
 * братів за рядком цієї сітки зберігає, коли години однакові.
 */
internal const val LEVEL_SPACING_X = 280.0
internal const val ROW_SPACING_Y = 160.0

/** Межі бекенда: назва вузла й пункту чеклиста (FieldLimits.Title), час вузла в хвилинах для повзунка. */
internal const val NODE_TITLE_MAX_LENGTH = 200
internal const val NODE_MINUTES_MIN = 15
internal const val NODE_MINUTES_MAX = 600
internal const val NODE_MINUTES_STEP = 15
private const val DEFAULT_NODE_MINUTES = 60

/** Новий пункт чеклиста ще не має id; бекенд вставляє пункт з невідомим id (Guid.Empty) як новий. */
private const val NEW_ITEM_ID = "00000000-0000-0000-0000-000000000000"

/** Пункт чеклиста у формі: [id] null у нового, [isCompleted] зберігається при редагуванні. */
internal data class ChecklistDraft(val id: String?, val title: String, val isCompleted: Boolean = false)

/** Поля діалогу вузла. [parentId] null: вузол без батька (початок дерева). */
internal data class NodeForm(
    val title: String,
    val description: String,
    val category: NodeCategory,
    val minutes: Int,
    val parentId: String?,
    val checklist: List<ChecklistDraft>,
) {
    /** Текст помилки перевірки або null, якщо форму можна зберігати (так само перевіряє бекенд). */
    fun error(): String? = when {
        title.isBlank() -> "Enter a title"
        title.trim().length > NODE_TITLE_MAX_LENGTH -> "Title can be at most $NODE_TITLE_MAX_LENGTH characters"
        checklist.any { it.title.trim().length > NODE_TITLE_MAX_LENGTH } ->
            "A checklist step can be at most $NODE_TITLE_MAX_LENGTH characters"
        else -> null
    }

    /** Порожні пункти відкидаються, як і на бекенді. */
    private fun steps(): List<ChecklistDraft> = checklist.filter { it.title.isNotBlank() }

    fun toCreateRequest(x: Double, y: Double) = CreateNodeRequest(
        parentNodeId = parentId,
        title = title.trim(),
        description = description.trim(),
        category = category,
        estimatedMinutes = minutes,
        positionX = x,
        positionY = y,
        checklist = steps().map { it.title.trim() },
    )

    fun toUpdateRequest() = UpdateNodeRequest(
        parentNodeId = parentId,
        title = title.trim(),
        description = description.trim(),
        category = category,
        estimatedMinutes = minutes,
        checklist = steps().mapIndexed { index, step ->
            ChecklistItemDto(id = step.id ?: NEW_ITEM_ID, title = step.title.trim(), isCompleted = step.isCompleted, sortOrder = index + 1)
        },
    )

    companion object {
        fun new(parentId: String?) = NodeForm(
            title = "",
            description = "",
            category = NodeCategory.Theory,
            minutes = DEFAULT_NODE_MINUTES,
            parentId = parentId,
            checklist = listOf(ChecklistDraft(id = null, title = "")),
        )

        fun from(node: NodeDto) = NodeForm(
            title = node.title,
            description = node.description,
            category = node.category,
            minutes = snapMinutes(node.estimatedMinutes),
            parentId = node.parentNodeId,
            checklist = node.checklist.sortedBy { it.sortOrder }.map { ChecklistDraft(it.id, it.title, it.isCompleted) },
        )
    }
}

/** Хвилини вузла в кроки повзунка: від ШІ можуть прийти 50 чи 2000 хвилин. */
internal fun snapMinutes(minutes: Int): Int {
    val snapped = ((minutes + NODE_MINUTES_STEP / 2) / NODE_MINUTES_STEP) * NODE_MINUTES_STEP
    return snapped.coerceIn(NODE_MINUTES_MIN, NODE_MINUTES_MAX)
}

/** Вузол [nodeId] і всі його нащадки (за parentNodeId). */
internal fun List<NodeDto>.subtreeIds(nodeId: String): Set<String> {
    val children = groupBy { it.parentNodeId }
    val result = mutableSetOf<String>()
    val stack = ArrayDeque(listOf(nodeId))
    while (stack.isNotEmpty()) {
        val id = stack.removeLast()
        if (result.add(id)) children[id].orEmpty().forEach { stack.addLast(it.id) }
    }
    return result
}

/**
 * Можливі батьки для вузла [editingNodeId] (null: новий вузол). Сам вузол і його нащадки не підходять:
 * такий батько створив би цикл. Порядок як на полотні: зліва направо, зверху вниз.
 */
internal fun List<NodeDto>.parentOptions(editingNodeId: String?): List<NodeDto> {
    val excluded = editingNodeId?.let { subtreeIds(it) }.orEmpty()
    return filter { it.id !in excluded }.sortedWith(compareBy({ it.positionX }, { it.positionY }))
}

/**
 * Місце для нового вузла в сітці бекенда: на рівень далі від батька (на екрані нижче), у вільному рядку, найближчому
 * до батька (під ним, якщо там вільно), тож ребро коротке й не перетинає інші гілки.
 * Вільний рядок відстоїть від вузлів стовпчика щонайменше на крок сітки; при рівній відстані нижчий.
 * Без батька: у найлівішому стовпчику під рештою вузлів.
 */
internal fun List<NodeDto>.newNodePosition(parentId: String?): Pair<Double, Double> {
    val parent = parentId?.let { id -> firstOrNull { it.id == id } }
    val x = when {
        parent != null -> parent.positionX + LEVEL_SPACING_X
        isEmpty() -> 0.0
        else -> minOf { it.positionX }
    }
    val column = filter { abs(it.positionX - x) < 1.0 }.map { it.positionY }
    val y = when {
        parent != null -> nearestFreeRow(column, parent.positionY)
        column.isNotEmpty() -> column.max() + ROW_SPACING_Y
        else -> 0.0
    }
    return x to y
}

/** Рядок, найближчий до [target], що не налізає на вузли стовпчика ([column], їхні y). */
private fun nearestFreeRow(column: List<Double>, target: Double): Double {
    val candidates = listOf(target) + column.flatMap { listOf(it - ROW_SPACING_Y, it + ROW_SPACING_Y) }
    return candidates
        .filter { y -> column.none { abs(it - y) < ROW_SPACING_Y - 1.0 } }
        .minWith(compareBy<Double>({ abs(it - target) }, { -it }))
}

/** Нова позиція вузла чи нащадка після зміни батька. */
internal data class NodeMove(val nodeId: String, val x: Double, val y: Double)

/**
 * Вузол [nodeId] отримав батька [newParentId]: він стає на вільне місце біля нового батька,
 * а його нащадки зсуваються на ту саму відстань, тож гілка переїжджає цілою.
 */
internal fun List<NodeDto>.moveSubtree(nodeId: String, newParentId: String?): List<NodeMove> {
    val node = firstOrNull { it.id == nodeId } ?: return emptyList()
    val subtree = subtreeIds(nodeId)
    val (x, y) = filter { it.id !in subtree }.newNodePosition(newParentId)
    val dx = x - node.positionX
    val dy = y - node.positionY
    return filter { it.id in subtree }.map { NodeMove(it.id, it.positionX + dx, it.positionY + dy) }
}
