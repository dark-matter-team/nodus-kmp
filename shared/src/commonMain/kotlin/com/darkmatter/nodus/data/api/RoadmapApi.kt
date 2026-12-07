
package com.darkmatter.nodus.data.api

import com.darkmatter.nodus.data.model.CloneRoadmapResponse
import com.darkmatter.nodus.data.model.CreateGenerationRequest
import com.darkmatter.nodus.data.model.GenerationDto
import com.darkmatter.nodus.data.model.KnowledgeLevel
import com.darkmatter.nodus.data.model.PublicRoadmapFullDto
import com.darkmatter.nodus.data.model.PublicRoadmapSummaryDto
import com.darkmatter.nodus.data.model.PublishRoadmapRequest
import com.darkmatter.nodus.data.model.RoadmapFullDto
import com.darkmatter.nodus.data.model.RoadmapStatus
import com.darkmatter.nodus.data.model.RoadmapSummaryDto
import com.darkmatter.nodus.data.model.UpdateRoadmapStatusRequest
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody

/** Дерева користувача (RoadmapsController, усі запити з Bearer) і публічний каталог. */
class RoadmapApi(private val client: HttpClient) {

    suspend fun getPublicRoadmaps(
        search: String? = null,
        tag: String? = null,
        level: KnowledgeLevel? = null,
    ): List<PublicRoadmapSummaryDto> {
        return client.get("/api/public-roadmaps") {
            parameter("search", search)
            parameter("tag", tag)
            parameter("level", level?.name)
        }.body()
    }

    suspend fun getPublicRoadmap(id: String): PublicRoadmapFullDto =
        client.get("/api/public-roadmaps/$id").body()

    /** Копія публічного дерева в акаунт (Bearer): корінь Available, решта Locked, прогрес з нуля. */
    suspend fun clonePublicRoadmap(id: String): CloneRoadmapResponse =
        client.post("/api/public-roadmaps/$id/clone").body()

    /**
     * Запускає фонову генерацію: бекенд одразу відповідає 202 і Generation (без дерева).
     * 409, якщо в користувача вже є активна генерація; 429, якщо перевищено ліміт запусків.
     * Стан генерації далі читаємо через [getGeneration].
     */
    suspend fun startGeneration(request: CreateGenerationRequest): GenerationDto =
        client.post("/api/v1/generations") { setBody(request) }.body()

    /** Поточний стан генерації; опитуємо приблизно кожні 3 с, поки статус не фінальний. */
    suspend fun getGeneration(id: String): GenerationDto =
        client.get("/api/v1/generations/$id").body()

    /** Генерації користувача, що ще триває (Queued або Generating). Потрібно для підхоплення після 409. */
    suspend fun getActiveGenerations(): List<GenerationDto> =
        client.get("/api/v1/generations") { parameter("active", "true") }.body()

    /** Скасовує генерацію; у відповіді її актуальний стан (зазвичай Cancelled). */
    suspend fun cancelGeneration(id: String): GenerationDto =
        client.post("/api/v1/generations/$id/cancel").body()

    suspend fun getMyRoadmaps(): List<RoadmapSummaryDto> =
        client.get("/api/roadmaps").body()

    suspend fun getRoadmap(id: String): RoadmapFullDto =
        client.get("/api/roadmaps/$id").body()

    suspend fun updateRoadmapStatus(id: String, status: RoadmapStatus) {
        client.patch("/api/roadmaps/$id/status") { setBody(UpdateRoadmapStatusRequest(status)) }
    }

    suspend fun deleteRoadmap(id: String) {
        client.delete("/api/roadmaps/$id")
    }

    suspend fun publishRoadmap(id: String, request: PublishRoadmapRequest): PublicRoadmapSummaryDto =
        client.post("/api/roadmaps/$id/publish") { setBody(request) }.body()
}
