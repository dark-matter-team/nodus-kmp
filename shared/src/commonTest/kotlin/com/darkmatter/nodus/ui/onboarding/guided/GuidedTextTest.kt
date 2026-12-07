package com.darkmatter.nodus.ui.onboarding.guided

import com.darkmatter.nodus.data.model.ChecklistItemDto
import com.darkmatter.nodus.data.model.NodeCategory
import com.darkmatter.nodus.data.model.NodeDto
import com.darkmatter.nodus.data.model.NodeStatus
import com.darkmatter.nodus.data.model.RoadmapFullDto
import com.darkmatter.nodus.data.model.RoadmapStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GuidedTextTest {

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

    private fun roadmap(vararg nodes: NodeDto) =
        RoadmapFullDto(id = "r", title = "Python", status = RoadmapStatus.Active, isPublic = false, nodes = nodes.toList())

    @Test
    fun progressCountsEveryState() {
        val progress = roadmap(
            node("a", NodeStatus.Completed),
            node("b", NodeStatus.Available),
            node("c", NodeStatus.Locked),
            node("d", NodeStatus.Locked),
        ).treeProgress()

        assertEquals(TreeProgress(total = 4, done = 1, active = 1, locked = 2), progress)
        assertEquals(25, progress.percent)
    }

    @Test
    fun emptyTreeHasZeroPercent() {
        assertEquals(0, roadmap().treeProgress().percent)
    }

    @Test
    fun firstStepIsTheFirstAvailableNode() {
        assertEquals("b", roadmap(node("a", NodeStatus.Completed), node("b", NodeStatus.Available)).firstStepNode()?.id)
        assertEquals("a", roadmap(node("a", NodeStatus.Locked)).firstStepNode()?.id)
        assertNull(roadmap().firstStepNode())
    }

    @Test
    fun tasksLeftCountsUncheckedItems() {
        val star = node("a", NodeStatus.Available, item("1", true), item("2", false), item("3", false))

        assertEquals(2, star.tasksLeft())
        assertEquals("2 tasks left to complete the star", tasksLeftLabel(2))
        assertEquals("1 task left to complete the star", tasksLeftLabel(1))
        assertEquals("All tasks done: the star is ready to complete", tasksLeftLabel(0))
    }
}
