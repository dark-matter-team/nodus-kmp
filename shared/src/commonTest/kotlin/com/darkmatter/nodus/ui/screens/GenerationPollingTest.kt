package com.darkmatter.nodus.ui.screens

import com.darkmatter.nodus.core.network.ApiResult
import com.darkmatter.nodus.core.network.ErrorKind
import com.darkmatter.nodus.data.model.GenerationDto
import com.darkmatter.nodus.data.model.GenerationStatus
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class GenerationPollingTest {

    private val queued = GenerationDto(generationId = "g1", status = GenerationStatus.Queued)

    private fun generation(
        status: GenerationStatus,
        error: String? = null,
        roadmapId: String? = null,
    ) = ApiResult.Success(GenerationDto("g1", status, error, roadmapId))

    /** Віддає підготовлені відповіді сервера по одній, у порядку викликів. */
    private fun responses(vararg results: ApiResult<GenerationDto>): suspend (String) -> ApiResult<GenerationDto> {
        val queue = ArrayDeque(results.toList())
        return { queue.removeFirst() }
    }

    @Test
    fun completedAfterTwoPollsGivesRoadmapId() = runTest {
        val states = mutableListOf<GenerationUiState>()

        pollGeneration(
            started = queued,
            fetch = responses(
                generation(GenerationStatus.Generating),
                generation(GenerationStatus.Completed, roadmapId = "r1"),
            ),
            onState = { states += it },
        )

        assertEquals(
            listOf(
                GenerationUiState.Generating(GenerationStatus.Queued),
                GenerationUiState.Generating(GenerationStatus.Generating),
                GenerationUiState.Completed("r1"),
            ),
            states,
        )
        assertEquals(2 * POLL_INTERVAL_MS, currentTime)
    }

    @Test
    fun alreadyFinishedGenerationDoesNotWait() = runTest {
        val states = mutableListOf<GenerationUiState>()

        pollGeneration(
            started = GenerationDto("g1", GenerationStatus.Completed, roadmapId = "r1"),
            fetch = responses(),
            onState = { states += it },
        )

        assertEquals(listOf<GenerationUiState>(GenerationUiState.Completed("r1")), states)
        assertEquals(0L, currentTime)
    }

    @Test
    fun failedGenerationShowsServerError() = runTest {
        val states = mutableListOf<GenerationUiState>()

        pollGeneration(
            started = queued,
            fetch = responses(generation(GenerationStatus.Failed, error = "AI output is invalid")),
            onState = { states += it },
        )

        assertEquals(GenerationUiState.Failed("AI output is invalid"), states.last())
    }

    @Test
    fun failedGenerationWithoutTextShowsGenericMessage() = runTest {
        val states = mutableListOf<GenerationUiState>()

        pollGeneration(
            started = queued,
            fetch = responses(generation(GenerationStatus.Failed)),
            onState = { states += it },
        )

        assertEquals(GenerationUiState.Failed(GENERIC_FAILURE), states.last())
    }

    @Test
    fun cancelledGenerationShowsCancelledMessage() = runTest {
        val states = mutableListOf<GenerationUiState>()

        pollGeneration(
            started = queued,
            fetch = responses(generation(GenerationStatus.Cancelled)),
            onState = { states += it },
        )

        assertEquals(GenerationUiState.Failed(CANCELLED), states.last())
    }

    @Test
    fun completedWithoutRoadmapIdIsAnError() = runTest {
        val states = mutableListOf<GenerationUiState>()

        pollGeneration(
            started = queued,
            fetch = responses(generation(GenerationStatus.Completed)),
            onState = { states += it },
        )

        assertEquals(GenerationUiState.Failed(NO_ROADMAP), states.last())
    }

    @Test
    fun neverFinishingGenerationEndsWithTimeoutAfterFourMinutes() = runTest {
        val states = mutableListOf<GenerationUiState>()

        pollGeneration(
            started = queued,
            fetch = { generation(GenerationStatus.Generating) },
            onState = { states += it },
        )

        assertEquals(GenerationUiState.Failed(TIMEOUT), states.last())
        assertEquals(MAX_POLLS * POLL_INTERVAL_MS, currentTime)
    }

    @Test
    fun twoNetworkErrorsInARowAreTolerated() = runTest {
        val states = mutableListOf<GenerationUiState>()

        pollGeneration(
            started = queued,
            fetch = responses(
                ApiResult.Error(ErrorKind.Network),
                ApiResult.Error(ErrorKind.Network),
                generation(GenerationStatus.Completed, roadmapId = "r1"),
            ),
            onState = { states += it },
        )

        assertEquals(GenerationUiState.Completed("r1"), states.last())
    }

    @Test
    fun threeNetworkErrorsInARowStopPolling() = runTest {
        val states = mutableListOf<GenerationUiState>()

        pollGeneration(
            started = queued,
            fetch = responses(
                ApiResult.Error(ErrorKind.Network),
                ApiResult.Error(ErrorKind.Network),
                ApiResult.Error(ErrorKind.Network),
            ),
            onState = { states += it },
            errorMessage = { "network error" },
        )

        assertEquals(GenerationUiState.Failed("network error"), states.last())
        assertEquals(MAX_FAILED_POLLS * POLL_INTERVAL_MS, currentTime)
    }

    @Test
    fun conflictOnStartGetsItsOwnMessage() = runTest {
        val failure = ApiResult.Error(ErrorKind.Client, 409, "conflict").toStartFailure()

        assertEquals(GenerationUiState.Failed(ALREADY_GENERATING), failure)
    }

    @Test
    fun rateLimitOnStartShowsTheBackendReason() = runTest {
        val daily = "Daily generation limit reached (10 per day). Try again tomorrow."
        val failure = ApiResult.Error(ErrorKind.Client, 429, daily).toStartFailure()

        assertEquals(GenerationUiState.Failed(daily), failure)
    }

    @Test
    fun rateLimitWithoutTextGetsTheFallbackMessage() = runTest {
        val failure = ApiResult.Error(ErrorKind.Client, 429, null).toStartFailure()

        assertEquals(GenerationUiState.Failed(TOO_MANY_REQUESTS), failure)
    }

    @Test
    fun queuedStatusIsNotFinishedButCancelledIs() {
        assertEquals(false, GenerationStatus.Queued.isFinished)
        assertEquals(true, GenerationStatus.Cancelled.isFinished)
    }
}
