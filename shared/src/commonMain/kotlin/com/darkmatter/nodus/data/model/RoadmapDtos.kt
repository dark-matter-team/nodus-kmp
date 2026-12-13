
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

/** Тіло POST /api/v1/generations. [hoursPerWeek]: скільки годин на тиждень користувач готовий вчитися. */
@Serializable
data class CreateGenerationRequest(
    val goalPrompt: String,
    val knowledgeLevel: KnowledgeLevel,
    val hoursPerWeek: Int,
)

/**
 * Generation з API. Та сама модель у відповідях POST /api/v1/generations (202),
 * GET /api/v1/generations/{id} і POST /api/v1/generations/{id}/cancel.
 * [roadmapId] з'являється, коли status = Completed; [error] заповнений, коли status = Failed.
 * Інші поля бекенда (createdAt, startedAt, finishedAt) нам не потрібні, десеріалізація їх пропускає.
 */
@Serializable
data class GenerationDto(
    val generationId: String,
    val status: GenerationStatus,
    val error: String? = null,
    val roadmapId: String? = null,
    /** Що користувач вводив у формі: потрібно, щоб після перезапуску "Retry" мав усі значення. */
    val goalPrompt: String? = null,
    val knowledgeLevel: KnowledgeLevel? = null,
    val hoursPerWeek: Int? = null,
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
 * [clonedFromId]: публічне дерево, з якого зроблено цю копію (Roadmap.ClonedFromId на бекенді). У відповіді
 * його поки нема, бекенду запропоновано додати; до того каталог знає лише копії, зроблені за цю сесію.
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
    val clonedFromId: String? = null,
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
