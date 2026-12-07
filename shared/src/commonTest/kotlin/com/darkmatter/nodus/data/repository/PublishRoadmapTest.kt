package com.darkmatter.nodus.data.repository

import com.darkmatter.nodus.core.network.ApiResult
import com.darkmatter.nodus.core.network.ErrorKind
import com.darkmatter.nodus.data.model.KnowledgeLevel
import com.darkmatter.nodus.data.model.PublicRoadmapSummaryDto
import com.darkmatter.nodus.data.model.PublishRoadmapRequest
import com.darkmatter.nodus.testutil.ApiTestEnvironment
import com.darkmatter.nodus.testutil.FakeResponse
import com.darkmatter.nodus.testutil.bodyText
import com.darkmatter.nodus.testutil.errorJson
import com.darkmatter.nodus.testutil.ok
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodedPath
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** POST /api/roadmaps/{id}/publish (KNU-82). */
class PublishRoadmapTest {

    @Test
    fun publishSendsFormAndReturnsCatalogCard() = runBlocking {
        val env = ApiTestEnvironment {
            FakeResponse(
                ok,
                """{"id":"r1","title":"Python","publicDescription":"From zero","authorNickname":"tester1",
                    "authorAvatarUrl":null,"knowledgeLevel":"Beginner","tags":["python"],"nodesCount":5,"clonesCount":0}""",
            )
        }

        val result = env.roadmapRepository.publishRoadmap(
            "r1",
            PublishRoadmapRequest("Python", "From zero", listOf("python"), KnowledgeLevel.Beginner),
        )

        assertEquals("tester1", assertIs<ApiResult.Success<PublicRoadmapSummaryDto>>(result).data.authorNickname)
        val request = env.engine.requests.single()
        assertEquals(HttpMethod.Post, request.method)
        assertEquals("/api/roadmaps/r1/publish", request.url.encodedPath)
        val body = Json.parseToJsonElement(request.bodyText()).jsonObject
        assertEquals("Python", body["title"]?.jsonPrimitive?.content)
        assertEquals("Beginner", body["knowledgeLevel"]?.jsonPrimitive?.content)
        assertEquals("[\"python\"]", body["tags"].toString())
    }

    @Test
    fun publishingEmptyTreeKeepsBackendReason() = runBlocking {
        val env = ApiTestEnvironment { FakeResponse(HttpStatusCode.BadRequest, errorJson("Cannot publish an empty roadmap")) }

        val result = env.roadmapRepository.publishRoadmap(
            "r1",
            PublishRoadmapRequest("Python", "", emptyList(), KnowledgeLevel.Beginner),
        )

        assertEquals(ApiResult.Error(ErrorKind.Client, 400, "Cannot publish an empty roadmap"), result)
    }
}
