package com.darkmatter.nodus.ui.screens.roadmap

import com.darkmatter.nodus.data.model.ChecklistItemDto
import com.darkmatter.nodus.data.model.NodeCategory
import com.darkmatter.nodus.data.model.NodeDto
import com.darkmatter.nodus.data.model.NodeStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NodeEditingTest {

    private fun node(id: String, parent: String?, x: Double, y: Double) = NodeDto(
        id = id,
        parentNodeId = parent,
        title = id,
        description = "",
        category = NodeCategory.Theory,
        estimatedMinutes = 30,
        status = NodeStatus.Locked,
        positionX = x,
        positionY = y,
    )

    // a -> b -> d, a -> c
    private val tree = listOf(
        node("a", null, 0.0, 80.0),
        node("b", "a", 280.0, 0.0),
        node("c", "a", 280.0, 160.0),
        node("d", "b", 560.0, 0.0),
    )

    @Test
    fun parentOptionsExcludeTheNodeAndItsDescendants() {
        assertEquals(listOf("a", "c"), tree.parentOptions("b").map { it.id })
        assertEquals(listOf("a", "b", "c", "d"), tree.parentOptions(null).map { it.id })
    }

    @Test
    fun newChildGoesBelowTheNodesOfItsColumn() {
        assertEquals(280.0 + 280.0 to 160.0, tree.newNodePosition("c"))
        assertEquals(280.0 to 320.0, tree.newNodePosition("a"))
    }

    @Test
    fun newChildStaysNextToItsParentWhenTheColumnIsBusyFarAway() {
        // Батько вгорі, а стовпчик праворуч зайнятий лише внизу: дитина стає навпроти батька, а не під усіма
        val nodes = listOf(
            node("top", null, 0.0, 0.0),
            node("x1", null, 280.0, 480.0),
            node("x2", null, 280.0, 640.0),
        )
        assertEquals(280.0 to 0.0, nodes.newNodePosition("top"))
    }

    @Test
    fun newChildInAnEmptyColumnStandsOppositeTheParent() {
        assertEquals(840.0 to 0.0, tree.newNodePosition("d"))
    }

    @Test
    fun nodeWithoutParentGoesToTheFirstColumn() {
        assertEquals(0.0 to 240.0, tree.newNodePosition(null))
        assertEquals(0.0 to 0.0, emptyList<NodeDto>().newNodePosition(null))
    }

    @Test
    fun movedNodeTakesItsSubtreeAlong() {
        // b (і її дитина d) переходить під c: b стає праворуч від c, d зсувається так само
        val moves = tree.moveSubtree("b", "c").associateBy { it.nodeId }
        assertEquals(setOf("b", "d"), moves.keys)
        assertEquals(560.0, moves.getValue("b").x)
        assertEquals(160.0, moves.getValue("b").y)
        assertEquals(840.0, moves.getValue("d").x)
        assertEquals(160.0, moves.getValue("d").y)
    }

    @Test
    fun formValidationMatchesTheBackend() {
        val form = NodeForm.new(parentId = "a")
        assertEquals("Enter a title", form.error())
        assertNull(form.copy(title = "Ktor").error())
        assertEquals("Title can be at most 200 characters", form.copy(title = "x".repeat(201)).error())
        val longStep = form.copy(title = "Ktor", checklist = listOf(ChecklistDraft(null, "y".repeat(201))))
        assertEquals("A checklist step can be at most 200 characters", longStep.error())
    }

    @Test
    fun updateRequestKeepsItemIdsAndDropsEmptySteps() {
        val existing = tree[1].copy(
            checklist = listOf(ChecklistItemDto("i2", "Second", true, 2), ChecklistItemDto("i1", "First", false, 1)),
        )
        val form = NodeForm.from(existing)
        assertEquals(listOf("First", "Second"), form.checklist.map { it.title })

        val request = form.copy(checklist = form.checklist + ChecklistDraft(null, "  New  ") + ChecklistDraft(null, " ")).toUpdateRequest()
        assertEquals(listOf("i1", "i2", "00000000-0000-0000-0000-000000000000"), request.checklist.map { it.id })
        assertEquals(listOf("First", "Second", "New"), request.checklist.map { it.title })
        assertEquals(listOf(false, true, false), request.checklist.map { it.isCompleted })
        assertEquals("a", request.parentNodeId)
    }

    @Test
    fun minutesSnapToTheSliderSteps() {
        assertEquals(15, snapMinutes(5))
        assertEquals(45, snapMinutes(50))
        assertEquals(600, snapMinutes(2000))
    }
}
