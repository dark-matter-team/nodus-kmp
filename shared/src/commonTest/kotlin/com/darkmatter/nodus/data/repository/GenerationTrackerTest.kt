package com.darkmatter.nodus.data.repository

import com.darkmatter.nodus.data.model.GenerationStatus
import com.darkmatter.nodus.data.model.KnowledgeLevel
import com.darkmatter.nodus.data.storage.PendingGenerationStorage
import com.darkmatter.nodus.testutil.ApiTestEnvironment
import com.darkmatter.nodus.testutil.FakeResponse
import com.darkmatter.nodus.testutil.InMemorySettings
import com.darkmatter.nodus.testutil.errorJson
import com.darkmatter.nodus.testutil.ok
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodedPath
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class GenerationTrackerTest {

    private fun trackerWith(env: ApiTestEnvironment, savedId: String?): Pair<GenerationTracker, PendingGenerationStorage> {
        val storage = PendingGenerationStorage(InMemorySettings())
        if (savedId != null) storage.saveId(savedId)
        return GenerationTracker(storage, env.roadmapRepository) to storage
    }

    @Test
    fun nothingSavedMeansNoRequest() = runBlocking {
        val env = ApiTestEnvironment { FakeResponse(ok, "{}") }
        val (tracker, _) = trackerWith(env, savedId = null)

        assertEquals(false, tracker.checkSavedGeneration())
        assertEquals(true, env.engine.requests.isEmpty())
    }

    @Test
    fun generatingGenerationIsResumedAndIdIsKept() = runBlocking {
        val env = ApiTestEnvironment { FakeResponse(ok, """{"generationId":"g1","status":"Generating"}""") }
        val (tracker, storage) = trackerWith(env, savedId = "g1")

        assertEquals(true, tracker.checkSavedGeneration())

        assertEquals("/api/v1/generations/g1", env.engine.requests.single().url.encodedPath)
        assertEquals(GenerationStatus.Generating, tracker.takeResume()?.status)
        assertNull(tracker.takeResume()) // віддається лише один раз
        assertEquals("g1", storage.getId())
    }

    @Test
    fun failedGenerationComesBackWithItsFormValues() = runBlocking {
        val env = ApiTestEnvironment {
            FakeResponse(
                ok,
                """{"generationId":"g1","status":"Failed","error":"AI timeout","goalPrompt":"Learn Python",
                    "knowledgeLevel":"Intermediate","hoursPerWeek":7}""",
            )
        }
        val (tracker, _) = trackerWith(env, savedId = "g1")

        assertEquals(true, tracker.checkSavedGeneration())

        val generation = assertNotNull(tracker.takeResume())
        assertEquals("AI timeout", generation.error)
        assertEquals("Learn Python", generation.goalPrompt)
        assertEquals(KnowledgeLevel.Intermediate, generation.knowledgeLevel)
        assertEquals(7, generation.hoursPerWeek)
    }

    @Test
    fun completedGenerationIsForgotten() = runBlocking {
        val env = ApiTestEnvironment { FakeResponse(ok, """{"generationId":"g1","status":"Completed","roadmapId":"r1"}""") }
        val (tracker, storage) = trackerWith(env, savedId = "g1")

        assertEquals(false, tracker.checkSavedGeneration())

        assertNull(storage.getId())
        assertNull(tracker.takeResume())
    }

    @Test
    fun cancelledGenerationIsForgotten() = runBlocking {
        val env = ApiTestEnvironment { FakeResponse(ok, """{"generationId":"g1","status":"Cancelled"}""") }
        val (tracker, storage) = trackerWith(env, savedId = "g1")

        assertEquals(false, tracker.checkSavedGeneration())

        assertNull(storage.getId())
    }

    @Test
    fun unknownGenerationIsForgotten() = runBlocking {
        val env = ApiTestEnvironment { FakeResponse(HttpStatusCode.NotFound, errorJson("Not found")) }
        val (tracker, storage) = trackerWith(env, savedId = "g1")

        assertEquals(false, tracker.checkSavedGeneration())

        assertNull(storage.getId())
    }

    @Test
    fun networkErrorKeepsTheIdForNextLaunch() = runBlocking {
        val env = ApiTestEnvironment { throw IllegalStateException("connection refused") }
        val (tracker, storage) = trackerWith(env, savedId = "g1")

        assertEquals(false, tracker.checkSavedGeneration())

        assertEquals("g1", storage.getId())
    }
}
