package com.darkmatter.nodus.ui.screens.goallab

import com.darkmatter.nodus.data.model.KnowledgeLevel
import com.darkmatter.nodus.data.model.NodeCategory
import com.darkmatter.nodus.data.model.NodeDto
import com.darkmatter.nodus.data.model.NodeStatus
import com.darkmatter.nodus.data.model.RoadmapStatus
import com.darkmatter.nodus.data.model.RoadmapSummaryDto
import kotlin.test.Test
import kotlin.test.assertEquals

class GoalLabTest {

    private fun roadmap(
        id: String = "r1",
        status: RoadmapStatus = RoadmapStatus.Active,
        completed: Int = 0,
        total: Int = 4,
        hoursPerWeek: Int? = null,
        timeCommitment: String? = null,
    ) = RoadmapSummaryDto(
        id = id,
        title = "Python",
        status = status,
        knowledgeLevel = KnowledgeLevel.Beginner,
        hoursPerWeek = hoursPerWeek,
        timeCommitment = timeCommitment,
        totalNodesCount = total,
        completedNodesCount = completed,
        isPublic = false,
    )

    private val content = GoalLabUiState.Content(
        listOf(
            roadmap("a", RoadmapStatus.Active),
            roadmap("b", RoadmapStatus.Archived),
            roadmap("c", RoadmapStatus.Completed),
        ),
    )

    @Test
    fun activeTreesKeepCompletedOnesAndArchiveHoldsTheRest() {
        assertEquals(listOf("a", "c"), content.activeRoadmaps.map { it.id })
        assertEquals(listOf("b"), content.archivedRoadmaps.map { it.id })
    }

    @Test
    fun archivingAndRestoringMovesTreeBetweenSections() {
        val archived = content.withStatus("a", RoadmapStatus.Archived)
        assertEquals(listOf("c"), archived.activeRoadmaps.map { it.id })
        assertEquals(listOf("a", "b"), archived.archivedRoadmaps.map { it.id })

        val restored = archived.withStatus("b", RoadmapStatus.Active)
        assertEquals(listOf("b", "c"), restored.activeRoadmaps.map { it.id })
    }

    @Test
    fun deletedTreeDisappears() {
        assertEquals(listOf("a", "c"), content.without("b").roadmaps.map { it.id })
    }

    @Test
    fun progressIsShareOfCompletedNodes() {
        assertEquals(0.5f, roadmap(completed = 2, total = 4).progress())
        assertEquals(0f, roadmap(completed = 0, total = 0).progress())
    }

    @Test
    fun progressLabelMatchesMockup() {
        assertEquals("67% Progress | 2/3 Nodes Completed", roadmap(completed = 2, total = 3).progressLabel())
        assertEquals("0% Progress | 0/0 Nodes Completed", roadmap(completed = 0, total = 0).progressLabel())
    }

    private fun node(minutes: Int, status: NodeStatus) = NodeDto(
        id = "n$minutes$status",
        title = "n",
        description = "",
        category = NodeCategory.Theory,
        estimatedMinutes = minutes,
        status = status,
        positionX = 0.0,
        positionY = 0.0,
    )

    @Test
    fun progressCountsTimeNotNodes() {
        // Один короткий вузол з чотирьох пройдено, але за часом це лише 30 хвилин із 15 годин
        val nodes = listOf(
            node(30, NodeStatus.Completed),
            node(120, NodeStatus.Available),
            node(300, NodeStatus.Locked),
            node(450, NodeStatus.Locked),
        )
        val time = nodes.timeProgress()

        assertEquals(TimeProgress(doneMinutes = 30, totalMinutes = 900), time)
        assertEquals(3, time.percent)
        assertEquals("3% Progress | 0.5 of 15 h done | 1/4 nodes", roadmap(completed = 1, total = 4).progressLabel(time))
    }

    @Test
    fun progressFallsBackToNodesWithoutTime() {
        assertEquals(0.25f, roadmap(completed = 1, total = 4).progress(TimeProgress(0, 0)))
        assertEquals("25% Progress | 1/4 Nodes Completed", roadmap(completed = 1, total = 4).progressLabel(null))
    }

    @Test
    fun hoursAreRoundedToTenths() {
        assertEquals("6", hoursText(360))
        assertEquals("2.5", hoursText(150))
        assertEquals("0.3", hoursText(20))
    }

    @Test
    fun detailsLabelPrefersHoursPerWeek() {
        assertEquals("Beginner | 5 Hours Per Week", roadmap(hoursPerWeek = 5, timeCommitment = "old").detailsLabel())
        assertEquals("Beginner | 1 Hour Per Week", roadmap(hoursPerWeek = 1).detailsLabel())
        assertEquals("Beginner | 1 hour a day", roadmap(timeCommitment = "1 hour a day").detailsLabel())
        assertEquals("Beginner", roadmap().detailsLabel())
    }
}
