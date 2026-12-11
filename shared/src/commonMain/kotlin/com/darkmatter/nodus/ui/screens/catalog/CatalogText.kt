package com.darkmatter.nodus.ui.screens.catalog

import com.darkmatter.nodus.data.model.NodeDto
import com.darkmatter.nodus.data.model.NodeStatus
import com.darkmatter.nodus.data.model.RoadmapSummaryDto

/**
 * Вузли для перегляду чужого дерева: усі однакові зірки, як у макеті "Public Tree (Preview)".
 * Статуси автора (що він уже пройшов) для того, хто вибирає дерево, нічого не значать.
 */
internal fun List<NodeDto>.asPreviewNodes(): List<NodeDto> = map { it.copy(status = NodeStatus.Available) }

/** Чи є публічне дерево в просторі користувача: нема (можна клонувати), це його дерево, це його копія. */
enum class InSpace { None, Own, Copy }

/**
 * Що з каталогу вже є в просторі користувача: його власні дерева (публічне дерево має той самий id)
 * і копії ([copies]: id публічного дерева -> id копії). Такі дерева не клонують, а відкривають.
 */
class MySpace(val ownIds: Set<String>, val copies: Map<String, String>) {

    /** Дерево, яке відкриває кнопка в каталозі замість клонування, або null, якщо його ще нема. */
    fun target(publicId: String): String? = if (publicId in ownIds) publicId else copies[publicId]

    fun isOwn(publicId: String): Boolean = publicId in ownIds

    fun state(publicId: String): InSpace = when {
        isOwn(publicId) -> InSpace.Own
        publicId in copies -> InSpace.Copy
        else -> InSpace.None
    }

    companion object {
        val Empty = MySpace(emptySet(), emptyMap())
    }
}

/**
 * Простір за списком своїх дерев (GET /api/roadmaps) і копіями, зробленими за цю сесію ([sessionCopies]):
 * бекенд поки не віддає clonedFromId. Копія, яку вже видалили, зі списку зникає.
 */
internal fun mySpace(mine: List<RoadmapSummaryDto>, sessionCopies: Map<String, String>): MySpace {
    val ids = mine.mapTo(HashSet()) { it.id }
    val fromBackend = mine.mapNotNull { roadmap -> roadmap.clonedFromId?.let { it to roadmap.id } }.toMap()
    return MySpace(ids, sessionCopies.filterValues { it in ids } + fromBackend)
}
