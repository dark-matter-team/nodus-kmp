package com.darkmatter.nodus.ui.screens.profile

import com.darkmatter.nodus.data.model.KnowledgeLevel
import com.darkmatter.nodus.data.model.RoadmapStatus
import com.darkmatter.nodus.data.model.RoadmapSummaryDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ProfileTextTest {

    private fun roadmap(status: RoadmapStatus) = RoadmapSummaryDto(
        id = status.name,
        title = status.name,
        status = status,
        knowledgeLevel = KnowledgeLevel.Beginner,
        totalNodesCount = 3,
        completedNodesCount = 0,
        isPublic = false,
    )

    @Test
    fun statsCountActiveAndCompletedButNotArchived() {
        val stats = listOf(
            roadmap(RoadmapStatus.Active),
            roadmap(RoadmapStatus.Active),
            roadmap(RoadmapStatus.Completed),
            roadmap(RoadmapStatus.Archived),
        ).toStats()

        assertEquals(RoadmapStats(active = 2, completed = 1), stats)
    }

    @Test
    fun memberSinceUsesMonthAndYearOfCreation() {
        assertEquals("Member since November 2026", memberSinceLabel("2026-11-01T10:00:00Z"))
        assertEquals("Member since January 2025", memberSinceLabel("2025-01-31T23:59:59.1234567"))
    }

    @Test
    fun memberSinceIsHiddenWithoutValidDate() {
        assertNull(memberSinceLabel(null))
        assertNull(memberSinceLabel(""))
        assertNull(memberSinceLabel("2026-13-01T00:00:00Z"))
        assertNull(memberSinceLabel("yesterday"))
    }
}
