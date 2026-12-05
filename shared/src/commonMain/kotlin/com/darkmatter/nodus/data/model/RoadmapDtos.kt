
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

/**
 * Статус асинхронної генерації (рядок Status у таблиці Generations).
 * Queued і Generating: ще працює; решта: фінальні стани, після них опитування зупиняємо.
 */
@Serializable
enum class GenerationStatus {
    Queued,
    Generating,
    Completed,
    Failed,
    Cancelled;

    val isFinished: Boolean
        get() = this == Completed || this == Failed || this == Cancelled
}

/** POST /api/roadmaps/generate. [hoursPerWeek]: скільки годин на тиждень користувач готовий вчитися. */
@Serializable
data class GenerateRoadmapRequest(
    val goalPrompt: String,
    val knowledgeLevel: KnowledgeLevel,
    val hoursPerWeek: Int,
)

/**
 * Відповідь POST /api/roadmaps/generate (202) та GET /api/generations/{id}.
 * [roadmapId] з'являється, коли status = Completed; [error] заповнений, коли status = Failed.
 * Назви полів ще треба звірити з контрактом KNU-89.
 */
@Serializable
data class GenerationDto(
    val id: String,
    val status: GenerationStatus,
    val error: String? = null,
    val roadmapId: String? = null,
)

@Serializable
data class UpdateRoadmapStatusRequest(val status: RoadmapStatus)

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

/** Дерево з усіма вузлами: GET /api/roadmaps/{id}. */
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
