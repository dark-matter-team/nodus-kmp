package com.darkmatter.nodus.data.model

import kotlinx.serialization.Serializable

// Моделі RoadmapsController бекенда (DTOs/RoadmapDtos.cs).
// Enum бекенд серіалізує рядками (JsonStringEnumConverter): значення збігаються з іменами констант.

@Serializable
enum class RoadmapStatus {
    Active,
    Completed,
    Archived,
}

/** POST /api/roadmaps/generate. [timeCommitment] вільний текст, наприклад "1 година на день". */
@Serializable
data class GenerateRoadmapRequest(
    val goalPrompt: String,
    val knowledgeLevel: KnowledgeLevel,
    val timeCommitment: String,
)

@Serializable
data class UpdateRoadmapStatusRequest(val status: RoadmapStatus)

/**
 * POST /api/roadmaps/{id}/publish: дерево з'являється в публічному каталозі. Публікувати можна
 * повторно, тоді поля оновлюються. Бекенд перейменовує дерево на [title], а теги обрізає й
 * переводить у нижній регістр. Відповідь: картка дерева в каталозі.
 */
@Serializable
data class PublishRoadmapRequest(
    val title: String,
    val publicDescription: String,
    val tags: List<String>,
    val knowledgeLevel: KnowledgeLevel,
)

/**
 * Елемент GET /api/roadmaps: дерева поточного користувача.
 * [hoursPerWeek] замінює [timeCommitment]: бекенд прибирає старе поле разом з асинхронною
 * генерацією (KNU-89), тому обидва необов'язкові й список не ламається ні до, ні після.
 */
@Serializable
data class RoadmapSummaryDto(
    val id: String,
    val title: String,
    val status: RoadmapStatus,
    val knowledgeLevel: KnowledgeLevel,
    val hoursPerWeek: Int? = null,
    val timeCommitment: String? = null,
    val totalNodesCount: Int,
    val completedNodesCount: Int,
    val isPublic: Boolean,
)

/** Дерево з усіма вузлами: GET /api/roadmaps/{id} і відповідь генерації. */
@Serializable
data class RoadmapFullDto(
    val id: String,
    val title: String,
    val status: RoadmapStatus,
    val isPublic: Boolean,
    val tags: List<String> = emptyList(),
    val nodes: List<NodeDto> = emptyList(),
    /** Короткий опис дерева від ШІ. */
    val description: String? = null,
)
