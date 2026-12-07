
package com.darkmatter.nodus.data.repository

import com.darkmatter.nodus.core.network.ApiResult
import com.darkmatter.nodus.core.network.apiCall
import com.darkmatter.nodus.data.api.RoadmapApi
import com.darkmatter.nodus.data.model.CreateGenerationRequest
import com.darkmatter.nodus.data.model.GenerationDto
import com.darkmatter.nodus.data.model.KnowledgeLevel
import com.darkmatter.nodus.data.model.PublicRoadmapFullDto
import com.darkmatter.nodus.data.model.PublicRoadmapSummaryDto
import com.darkmatter.nodus.data.model.PublishRoadmapRequest
import com.darkmatter.nodus.data.model.RoadmapFullDto
import com.darkmatter.nodus.data.model.RoadmapStatus
import com.darkmatter.nodus.data.model.RoadmapSummaryDto

class RoadmapRepository(private val api: RoadmapApi) {

    suspend fun getPublicRoadmaps(
        search: String? = null,
        tag: String? = null,
        level: KnowledgeLevel? = null,
    ): ApiResult<List<PublicRoadmapSummaryDto>> = apiCall { api.getPublicRoadmaps(search, tag, level) }

    suspend fun getPublicRoadmap(id: String): ApiResult<PublicRoadmapFullDto> = apiCall { api.getPublicRoadmap(id) }

    /** Повертає id нового приватного дерева. */
    suspend fun clonePublicRoadmap(id: String): ApiResult<String> = apiCall { api.clonePublicRoadmap(id).newRoadmapId }

    /**
     * Запускає фонову генерацію дерева під ціль. Повертає Generation зі статусом Queued;
     * готове дерево з'явиться, коли [getGeneration] поверне Completed.
     * Помилка 409: генерація вже триває. Помилка 429: забагато запусків підряд.
     */
    suspend fun startGeneration(
        goal: String,
        knowledgeLevel: KnowledgeLevel,
        hoursPerWeek: Int,
    ): ApiResult<GenerationDto> = apiCall {
        api.startGeneration(CreateGenerationRequest(goal.trim(), knowledgeLevel, hoursPerWeek))
    }

    /** Поточний стан генерації за її id. */
    suspend fun getGeneration(id: String): ApiResult<GenerationDto> = apiCall { api.getGeneration(id) }

    /** Генерації, що ще триває. Після 409 беремо звідси ту, що вже йде, і продовжуємо її опитування. */
    suspend fun getActiveGenerations(): ApiResult<List<GenerationDto>> = apiCall { api.getActiveGenerations() }

    /** Скасовує генерацію. Якщо вона вже завершилась, сервер поверне помилку (409 або подібну). */
    suspend fun cancelGeneration(id: String): ApiResult<GenerationDto> = apiCall { api.cancelGeneration(id) }

    suspend fun getMyRoadmaps(): ApiResult<List<RoadmapSummaryDto>> = apiCall { api.getMyRoadmaps() }

    /** 404 "Дерево не знайдено", якщо дерева немає або воно чуже. */
    suspend fun getRoadmap(id: String): ApiResult<RoadmapFullDto> = apiCall { api.getRoadmap(id) }

    suspend fun updateRoadmapStatus(id: String, status: RoadmapStatus): ApiResult<Unit> =
        apiCall { api.updateRoadmapStatus(id, status) }

    suspend fun deleteRoadmap(id: String): ApiResult<Unit> = apiCall { api.deleteRoadmap(id) }

    /** 400 з причиною (порожня чи задовга назва, дерево без вузлів), 404 для чужого дерева. */
    suspend fun publishRoadmap(id: String, request: PublishRoadmapRequest): ApiResult<PublicRoadmapSummaryDto> =
        apiCall { api.publishRoadmap(id, request) }
}
