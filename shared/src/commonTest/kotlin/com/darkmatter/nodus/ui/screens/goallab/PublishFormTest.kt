package com.darkmatter.nodus.ui.screens.goallab

import com.darkmatter.nodus.data.model.KnowledgeLevel
import com.darkmatter.nodus.data.model.PublishRoadmapRequest
import com.darkmatter.nodus.data.model.RoadmapStatus
import com.darkmatter.nodus.data.model.RoadmapSummaryDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class PublishFormTest {

    private fun form(title: String = "Python", tags: String = "") =
        PublishForm(title = title, description = "  From zero  ", tags = tags, level = KnowledgeLevel.Intermediate)

    @Test
    fun titleMustNotBeBlankOrTooLong() {
        assertNotNull(form(title = "   ").titleError())
        assertNotNull(form(title = "a".repeat(PUBLISH_TITLE_MAX_LENGTH + 1)).titleError())
        assertNull(form(title = "  " + "a".repeat(PUBLISH_TITLE_MAX_LENGTH) + "  ").titleError())
    }

    @Test
    fun tagsAreSplitByCommasWithoutEmptyOnes() {
        assertEquals(listOf("Python", "AI", "data"), parseTags("Python, AI,, data , "))
        assertEquals(emptyList(), parseTags("  "))
    }

    @Test
    fun requestIsTrimmed() {
        assertEquals(
            PublishRoadmapRequest("Python", "From zero", listOf("python", "ai"), KnowledgeLevel.Intermediate),
            form(title = " Python ", tags = "python, ai").toRequest(),
        )
    }

    @Test
    fun formStartsFromTreeTitleAndLevel() {
        val roadmap = RoadmapSummaryDto(
            id = "r1",
            title = "Kotlin",
            status = RoadmapStatus.Active,
            knowledgeLevel = KnowledgeLevel.Advanced,
            totalNodesCount = 3,
            completedNodesCount = 0,
            isPublic = false,
        )

        assertEquals(PublishForm("Kotlin", "", "", KnowledgeLevel.Advanced), PublishForm.from(roadmap))
    }

    @Test
    fun publishedTreeIsMarkedPublicWithNewTitleAndLevel() {
        val roadmap = RoadmapSummaryDto(
            id = "r1",
            title = "Kotlin",
            status = RoadmapStatus.Active,
            knowledgeLevel = KnowledgeLevel.Beginner,
            totalNodesCount = 3,
            completedNodesCount = 0,
            isPublic = false,
        )
        val content = GoalLabUiState.Content(listOf(roadmap, roadmap.copy(id = "r2")))

        val updated = content.published("r1", form(title = " Kotlin Apps "))

        assertEquals(roadmap.copy(title = "Kotlin Apps", isPublic = true, knowledgeLevel = KnowledgeLevel.Intermediate), updated.roadmaps[0])
        assertEquals(roadmap.copy(id = "r2"), updated.roadmaps[1])
    }
}
