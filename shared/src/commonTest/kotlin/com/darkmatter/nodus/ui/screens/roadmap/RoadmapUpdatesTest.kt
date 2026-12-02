package com.darkmatter.nodus.ui.screens.roadmap

import com.darkmatter.nodus.data.model.ChecklistItemDto
import com.darkmatter.nodus.data.model.CompleteNodeResponse
import com.darkmatter.nodus.data.model.NodeCategory
import com.darkmatter.nodus.data.model.NodeDto
import com.darkmatter.nodus.data.model.NodeStatus
import com.darkmatter.nodus.data.model.RoadmapFullDto
import com.darkmatter.nodus.data.model.RoadmapStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RoadmapUpdatesTest {

    private fun item(id: String, done: Boolean) = ChecklistItemDto(id = id, title = id, isCompleted = done, sortOrder = 0)

    private fun node(id: String, status: NodeStatus, vararg items: ChecklistItemDto) = NodeDto(
        id = id,
        title = id,
        description = "",
        category = NodeCategory.Theory,
        estimatedMinutes = 30,
        status = status,
        positionX = 0.0,
        positionY = 0.0,
        checklist = items.toList(),
    )

    private val roadmap = RoadmapFullDto(
        id = "r",
        title = "Python",
        status = RoadmapStatus.Active,
        isPublic = false,
        nodes = listOf(
            node("root", NodeStatus.Available, item("a", true), item("b", false)),
            node("child", NodeStatus.Locked, item("c", false)),
            node("other", NodeStatus.Locked),
        ),
    )

    @Test
    fun completeIsAllowedOnlyForAvailableNodeWithFullChecklist() {
        assertFalse(roadmap.nodes[0].canComplete())
        assertTrue(roadmap.withChecklistItem("b", true).nodes[0].canComplete())
        assertTrue(node("empty", NodeStatus.Available).canComplete())
        assertFalse(node("locked", NodeStatus.Locked).canComplete())
        assertFalse(node("done", NodeStatus.Completed).canComplete())
    }

    @Test
    fun checklistIsEditableOnlyOnAvailableNode() {
        assertTrue(roadmap.nodes[0].canEditChecklist())
        assertFalse(roadmap.nodes[1].canEditChecklist())
    }

    @Test
    fun toggledItemChangesOnlyItself() {
        val updated = roadmap.withChecklistItem("b", true)

        assertEquals(true, updated.checklistItemValue("b"))
        assertEquals(true, updated.checklistItemValue("a"))
        assertEquals(false, updated.checklistItemValue("c"))
        assertNull(updated.checklistItemValue("missing"))
    }

    @Test
    fun rollbackRestoresPreviousValue() {
        val optimistic = roadmap.withChecklistItem("b", true)

        val rolledBack = optimistic.withChecklistItem("b", false)

        assertEquals(roadmap, rolledBack)
    }

    @Test
    fun completionMarksNodeAndUnlocksOnlyListedChildren() {
        val updated = roadmap.afterCompletion(CompleteNodeResponse("root", listOf("child"), isRoadmapCompleted = false))

        assertEquals(
            listOf(NodeStatus.Completed, NodeStatus.Available, NodeStatus.Locked),
            updated.nodes.map { it.status },
        )
        assertEquals(RoadmapStatus.Active, updated.status)
    }

    @Test
    fun lastNodeCompletesTheTree() {
        val updated = roadmap.afterCompletion(CompleteNodeResponse("root", emptyList(), isRoadmapCompleted = true))

        assertEquals(RoadmapStatus.Completed, updated.status)
    }
}
