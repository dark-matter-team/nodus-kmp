
package com.darkmatter.nodus.data.repository

import com.darkmatter.nodus.core.network.ApiResult
import com.darkmatter.nodus.core.network.ErrorKind
import com.darkmatter.nodus.data.model.GenerationDto
import com.darkmatter.nodus.data.model.GenerationStatus
import com.darkmatter.nodus.data.model.KnowledgeLevel
import com.darkmatter.nodus.data.model.NodeCategory
import com.darkmatter.nodus.data.model.NodeResourceDto
import com.darkmatter.nodus.data.model.NodeStatus
import com.darkmatter.nodus.data.model.PublicRoadmapFullDto
import com.darkmatter.nodus.data.model.PublicRoadmapSummaryDto
import com.darkmatter.nodus.data.model.RoadmapFullDto
import com.darkmatter.nodus.data.model.RoadmapStatus
import com.darkmatter.nodus.data.model.RoadmapSummaryDto
import com.darkmatter.nodus.testutil.ApiTestEnvironment
import com.darkmatter.nodus.testutil.FakeResponse
import com.darkmatter.nodus.testutil.bodyText
import com.darkmatter.nodus.testutil.errorJson
import com.darkmatter.nodus.testutil.nodeJson
import com.darkmatter.nodus.testutil.ok
import com.darkmatter.nodus.testutil.roadmapJson
import io.ktor.http.HttpHeaders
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
import kotlin.test.assertNull

class RoadmapRepositoryTest {

    @Test
    fun myRoadmapsAreParsedWithEnumsAsStrings() = runBlocking {
        val env = ApiTestEnvironment {
            FakeResponse(
                ok,
                """[{"id":"r1","title":"Python","status":"Active","knowledgeLevel":"Beginner",
                    "timeCommitment":"1 hour a day","totalNodesCount":5,"completedNodesCount":2,"isPublic":false}]""",
            )
        }

        val result = env.roadmapRepository.getMyRoadmaps()

        val roadmap = assertIs<ApiResult.Success<List<RoadmapSummaryDto>>>(result).data.single()
        assertEquals(RoadmapStatus.Active, roadmap.status)
        assertEquals(KnowledgeLevel.Beginner, roadmap.knowledgeLevel)
        assertEquals(2, roadmap.completedNodesCount)
        val request = env.engine.requests.single()
        assertEquals(HttpMethod.Get, request.method)
        assertEquals("/api/roadmaps", request.url.encodedPath)
        assertEquals("Bearer ${ApiTestEnvironment.TEST_TOKEN}", request.headers[HttpHeaders.Authorization])
    }

    @Test
    fun listKeepsWorkingWhenTimeCommitmentIsRemoved() = runBlocking {
        // Відповідь після KNU-89 на бекенді: є лише hoursPerWeek
        val env = ApiTestEnvironment {
            FakeResponse(
                ok,
                """[{"id":"r1","title":"Python","status":"Archived","knowledgeLevel":"Advanced",
                    "hoursPerWeek":5,"totalNodesCount":5,"completedNodesCount":5,"isPublic":true}]""",
            )
        }

        val roadmap = assertIs<ApiResult.Success<List<RoadmapSummaryDto>>>(env.roadmapRepository.getMyRoadmaps())
            .data.single()

        assertEquals(5, roadmap.hoursPerWeek)
        assertNull(roadmap.timeCommitment)
        assertEquals(RoadmapStatus.Archived, roadmap.status)
    }

    @Test
    fun listParsesTodaysResponseWithBothTimeFields() = runBlocking {
        val env = ApiTestEnvironment {
            FakeResponse(
                ok,
                """[{"id":"r1","title":"Python","status":"Active","knowledgeLevel":"Beginner","hoursPerWeek":2,
                    "timeCommitment":"2 h/week","totalNodesCount":5,"completedNodesCount":0,"isPublic":false}]""",
            )
        }

        val roadmap = assertIs<ApiResult.Success<List<RoadmapSummaryDto>>>(env.roadmapRepository.getMyRoadmaps())
            .data.single()

        assertEquals(2, roadmap.hoursPerWeek)
        assertEquals("2 h/week", roadmap.timeCommitment)
    }

    @Test
    fun nodeResourcesAndTreeDescriptionAreParsed() = runBlocking {
        val resources = """[{"title":"Python docs","url":"https://docs.python.org","type":"Documentation","isFree":true}]"""
        val tree = roadmapJson("r1", nodeJson("n1", resources = resources))
            .replace("\"nodes\"", "\"description\":\"Learn Python step by step\",\"nodes\"")
        val env = ApiTestEnvironment { FakeResponse(ok, tree) }

        val result = assertIs<ApiResult.Success<RoadmapFullDto>>(env.roadmapRepository.getRoadmap("r1")).data

        assertEquals("Learn Python step by step", result.description)
        assertEquals(
            NodeResourceDto("Python docs", "https://docs.python.org", "Documentation", isFree = true),
            result.nodes.single().resources.single(),
        )
    }

    @Test
    fun fullTreeIsParsedWithNodesAndChecklist() = runBlocking {
        val checklist = """[{"id":"c1","title":"Install Python","isCompleted":true,"sortOrder":1}]"""
        val env = ApiTestEnvironment {
            FakeResponse(ok, roadmapJson("r1", nodeJson("n1", checklist = checklist) + "," + nodeJson("n2", "n1", "Locked")))
        }

        val result = env.roadmapRepository.getRoadmap("r1")

        val tree = assertIs<ApiResult.Success<RoadmapFullDto>>(result).data
        assertEquals(listOf("Python", "AI"), tree.tags)
        val (root, child) = tree.nodes
        assertNull(root.parentNodeId)
        assertEquals(NodeCategory.Theory, root.category)
        assertEquals(150.5, root.positionY)
        assertEquals(true, root.checklist.single().isCompleted)
        assertEquals("n1", child.parentNodeId)
        assertEquals(NodeStatus.Locked, child.status)
        assertEquals("/api/roadmaps/r1", env.engine.requests.single().url.encodedPath)
    }

    @Test
    fun missingTreeReturnsServerMessage() = runBlocking {
        val env = ApiTestEnvironment { FakeResponse(HttpStatusCode.NotFound, errorJson("Дерево не знайдено")) }

        val result = env.roadmapRepository.getRoadmap("r404")

        assertEquals(ApiResult.Error(ErrorKind.Client, 404, "Дерево не знайдено"), result)
    }

    @Test
    fun startGenerationSendsGoalLevelAndHoursPerWeek() = runBlocking {
        val env = ApiTestEnvironment {
            FakeResponse(HttpStatusCode.Accepted, """{"generationId":"g1","status":"Queued"}""")
        }

        val result = env.roadmapRepository.startGeneration(" Learn Python ", KnowledgeLevel.Intermediate, 7)

        val generation = assertIs<ApiResult.Success<GenerationDto>>(result).data
        assertEquals("g1", generation.generationId)
        assertEquals(GenerationStatus.Queued, generation.status)
        val request = env.engine.requests.single()
        assertEquals(HttpMethod.Post, request.method)
        assertEquals("/api/v1/generations", request.url.encodedPath)
        val body = Json.parseToJsonElement(request.bodyText()).jsonObject
        assertEquals("Learn Python", body["goalPrompt"]?.jsonPrimitive?.content)
        assertEquals("Intermediate", body["knowledgeLevel"]?.jsonPrimitive?.content)
        assertEquals("7", body["hoursPerWeek"]?.jsonPrimitive?.content)
    }

    @Test
    fun startGenerationWhileAnotherIsActiveReturnsConflict() = runBlocking {
        val env = ApiTestEnvironment { FakeResponse(HttpStatusCode.Conflict, errorJson("Генерація вже триває")) }

        val result = env.roadmapRepository.startGeneration("Learn Python", KnowledgeLevel.Beginner, 5)

        assertEquals(ApiResult.Error(ErrorKind.Client, 409, "Генерація вже триває"), result)
    }

    @Test
    fun completedGenerationHasRoadmapId() = runBlocking {
        val env = ApiTestEnvironment { FakeResponse(ok, """{"generationId":"g1","status":"Completed","roadmapId":"r1"}""") }

        val result = env.roadmapRepository.getGeneration("g1")

        val generation = assertIs<ApiResult.Success<GenerationDto>>(result).data
        assertEquals(GenerationStatus.Completed, generation.status)
        assertEquals(true, generation.status.isFinished)
        assertEquals("r1", generation.roadmapId)
        assertNull(generation.error)
        val request = env.engine.requests.single()
        assertEquals(HttpMethod.Get, request.method)
        assertEquals("/api/v1/generations/g1", request.url.encodedPath)
    }

    @Test
    fun failedGenerationHasErrorText() = runBlocking {
        val env = ApiTestEnvironment { FakeResponse(ok, """{"generationId":"g1","status":"Failed","error":"AI timeout"}""") }

        val result = env.roadmapRepository.getGeneration("g1")

        val generation = assertIs<ApiResult.Success<GenerationDto>>(result).data
        assertEquals(GenerationStatus.Failed, generation.status)
        assertEquals(true, generation.status.isFinished)
        assertEquals("AI timeout", generation.error)
        assertNull(generation.roadmapId)
    }

    @Test
    fun generationWithAllBackendFieldsIsParsed() = runBlocking {
        // Те, що справді віддає GenerationDto бекенда: зайві для нас поля мають ігноруватись
        val env = ApiTestEnvironment {
            FakeResponse(
                ok,
                """{"generationId":"g1","goalPrompt":"Learn Python","knowledgeLevel":"Beginner","hoursPerWeek":5,
                    "status":"Generating","roadmapId":null,"error":null,"createdAt":"2026-12-05T10:00:00Z",
                    "startedAt":"2026-12-05T10:00:01Z","finishedAt":null}""",
            )
        }

        val generation = assertIs<ApiResult.Success<GenerationDto>>(env.roadmapRepository.getGeneration("g1")).data

        assertEquals("g1", generation.generationId)
        assertEquals(GenerationStatus.Generating, generation.status)
        assertNull(generation.roadmapId)
        assertNull(generation.error)
        assertEquals("Learn Python", generation.goalPrompt)
        assertEquals(KnowledgeLevel.Beginner, generation.knowledgeLevel)
        assertEquals(5, generation.hoursPerWeek)
    }

    @Test
    fun activeGenerationsAreRequestedWithActiveTrue() = runBlocking {
        val env = ApiTestEnvironment {
            FakeResponse(ok, """[{"generationId":"g1","status":"Generating"},{"generationId":"g2","status":"Queued"}]""")
        }

        val result = env.roadmapRepository.getActiveGenerations()

        val list = assertIs<ApiResult.Success<List<GenerationDto>>>(result).data
        assertEquals(listOf("g1", "g2"), list.map { it.generationId })
        val request = env.engine.requests.single()
        assertEquals(HttpMethod.Get, request.method)
        assertEquals("/api/v1/generations", request.url.encodedPath)
        assertEquals("true", request.url.parameters["active"])
    }

    @Test
    fun cancelGenerationPostsToCancelUrl() = runBlocking {
        val env = ApiTestEnvironment { FakeResponse(ok, """{"generationId":"g1","status":"Cancelled"}""") }

        val result = env.roadmapRepository.cancelGeneration("g1")

        val generation = assertIs<ApiResult.Success<GenerationDto>>(result).data
        assertEquals(GenerationStatus.Cancelled, generation.status)
        val request = env.engine.requests.single()
        assertEquals(HttpMethod.Post, request.method)
        assertEquals("/api/v1/generations/g1/cancel", request.url.encodedPath)
        assertEquals("Bearer ${ApiTestEnvironment.TEST_TOKEN}", request.headers[HttpHeaders.Authorization])
    }

    @Test
    fun statusUpdateSendsEnumName() = runBlocking {
        val env = ApiTestEnvironment { FakeResponse(ok, """{"id":"r1","status":"Archived"}""") }

        val result = env.roadmapRepository.updateRoadmapStatus("r1", RoadmapStatus.Archived)

        assertEquals(ApiResult.Success(Unit), result)
        val request = env.engine.requests.single()
        assertEquals(HttpMethod.Patch, request.method)
        assertEquals("/api/roadmaps/r1/status", request.url.encodedPath)
        assertEquals("Archived", Json.parseToJsonElement(request.bodyText()).jsonObject["status"]?.jsonPrimitive?.content)
    }

    @Test
    fun deleteAcceptsNoContent() = runBlocking {
        val env = ApiTestEnvironment { FakeResponse(HttpStatusCode.NoContent) }

        val result = env.roadmapRepository.deleteRoadmap("r1")

        assertEquals(ApiResult.Success(Unit), result)
        assertEquals(HttpMethod.Delete, env.engine.requests.single().method)
    }

    @Test
    fun networkFailureGivesConnectionMessage() = runBlocking {
        val env = ApiTestEnvironment { throw IllegalStateException("connection refused") }

        val result = env.roadmapRepository.getMyRoadmaps()

        assertEquals(ApiResult.Error(ErrorKind.Network), result)
    }

    @Test
    fun publicSearchIsSentAsQueryAndHoursAreOptional() = runBlocking {
        // Перший елемент як зараз на бекенді, другий як після KNU-110
        val env = ApiTestEnvironment {
            FakeResponse(
                ok,
                """[{"id":"p1","title":"Python","publicDescription":null,"authorNickname":"tester1",
                     "authorAvatarUrl":null,"knowledgeLevel":"Beginner","tags":["python"],"nodesCount":4,"clonesCount":2},
                    {"id":"p2","title":"Kotlin","authorNickname":"tester2","knowledgeLevel":"Advanced",
                     "hoursPerWeek":10,"tags":[],"nodesCount":7,"clonesCount":0}]""",
            )
        }

        val result = env.roadmapRepository.getPublicRoadmaps(search = "py")

        val roadmaps = assertIs<ApiResult.Success<List<PublicRoadmapSummaryDto>>>(result).data
        assertNull(roadmaps[0].hoursPerWeek)
        assertEquals(10, roadmaps[1].hoursPerWeek)
        val request = env.engine.requests.single()
        assertEquals("/api/public-roadmaps", request.url.encodedPath)
        assertEquals("py", request.url.parameters["search"])
    }

    @Test
    fun publicRoadmapComesWithNodes() = runBlocking {
        val env = ApiTestEnvironment {
            FakeResponse(
                ok,
                """{"id":"p1","title":"Python","publicDescription":"From zero","authorNickname":"tester1",
                    "authorAvatarUrl":null,"knowledgeLevel":"Beginner","hoursPerWeek":5,"tags":["python"],"clonesCount":2,
                    "nodes":[${nodeJson("n1", status = "Completed")},${nodeJson("n2", parentNodeId = "n1", status = "Locked")}]}""",
            )
        }

        val result = env.roadmapRepository.getPublicRoadmap("p1")

        val roadmap = assertIs<ApiResult.Success<PublicRoadmapFullDto>>(result).data
        assertEquals(listOf("n1", "n2"), roadmap.nodes.map { it.id })
        assertEquals(NodeStatus.Completed, roadmap.nodes[0].status)
        assertEquals("/api/public-roadmaps/p1", env.engine.requests.single().url.encodedPath)
    }

    @Test
    fun missingPublicRoadmapGivesNotFound() = runBlocking {
        val env = ApiTestEnvironment { FakeResponse(HttpStatusCode.NotFound, errorJson("Public roadmap not found")) }

        val result = env.roadmapRepository.getPublicRoadmap("gone")

        assertEquals(ApiResult.Error(ErrorKind.Client, 404, "Public roadmap not found"), result)
    }

    @Test
    fun cloneReturnsNewPrivateRoadmapId() = runBlocking {
        val env = ApiTestEnvironment { FakeResponse(ok, """{"newRoadmapId":"r-copy"}""") }

        val result = env.roadmapRepository.clonePublicRoadmap("p1")

        assertEquals(ApiResult.Success("r-copy"), result)
        val request = env.engine.requests.single()
        assertEquals(HttpMethod.Post, request.method)
        assertEquals("/api/public-roadmaps/p1/clone", request.url.encodedPath)
        assertEquals("Bearer ${ApiTestEnvironment.TEST_TOKEN}", request.headers[HttpHeaders.Authorization])
    }

    @Test
    fun cloneOfMissingRoadmapKeepsBackendText() = runBlocking {
        val env = ApiTestEnvironment { FakeResponse(HttpStatusCode.NotFound, errorJson("Public roadmap not found")) }

        val result = env.roadmapRepository.clonePublicRoadmap("gone")

        assertEquals(ApiResult.Error(ErrorKind.Client, 404, "Public roadmap not found"), result)
    }
}
