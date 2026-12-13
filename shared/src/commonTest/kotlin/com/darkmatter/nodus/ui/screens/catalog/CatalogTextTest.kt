package com.darkmatter.nodus.ui.screens.catalog

import com.darkmatter.nodus.data.model.NodeCategory
import com.darkmatter.nodus.data.model.NodeDto
import com.darkmatter.nodus.data.model.KnowledgeLevel
import com.darkmatter.nodus.data.model.NodeStatus
import com.darkmatter.nodus.data.model.RoadmapStatus
import com.darkmatter.nodus.data.model.RoadmapSummaryDto
import com.darkmatter.nodus.ui.screens.goallab.hoursPerWeekLabel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CatalogTextTest {

    private fun node(id: String, status: NodeStatus) = NodeDto(
        id = id,
        title = id,
        description = "",
        category = NodeCategory.Practice,
        estimatedMinutes = 30,
        status = status,
        positionX = 1.0,
        positionY = 2.0,
    )

    @Test
    fun previewShowsEveryNodeTheSameWayAndKeepsTheRest() {
        val nodes = listOf(node("a", NodeStatus.Completed), node("b", NodeStatus.Locked), node("c", NodeStatus.Available))

        val preview = nodes.asPreviewNodes()

        assertEquals(List(3) { NodeStatus.Available }, preview.map { it.status })
        assertEquals(nodes.map { it.copy(status = NodeStatus.Available) }, preview)
    }

    @Test
    fun hoursPerWeekUsesSingularForOneHour() {
        assertEquals("1 Hour Per Week", hoursPerWeekLabel(1))
        assertEquals("5 Hours Per Week", hoursPerWeekLabel(5))
    }

    private fun mine(id: String, clonedFrom: String? = null) = RoadmapSummaryDto(
        id = id,
        title = id,
        status = RoadmapStatus.Active,
        knowledgeLevel = KnowledgeLevel.Beginner,
        totalNodesCount = 1,
        completedNodesCount = 0,
        isPublic = false,
        clonedFromId = clonedFrom,
    )

    @Test
    fun ownTreeOpensItselfAndACopyOpensTheCopy() {
        val space = mySpace(listOf(mine("own"), mine("copy", clonedFrom = "public")), sessionCopies = emptyMap())

        assertEquals("own", space.target("own"))
        assertEquals("copy", space.target("public"))
        assertNull(space.target("other"))
    }

    @Test
    fun copyMadeThisSessionCountsUntilItIsDeleted() {
        val sessionCopies = mapOf("public" to "copy")

        assertEquals("copy", mySpace(listOf(mine("copy")), sessionCopies).target("public"))
        assertNull(mySpace(emptyList(), sessionCopies).target("public"))
    }
}
