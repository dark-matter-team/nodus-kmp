package com.darkmatter.nodus.ui.screens.roadmap

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.darkmatter.nodus.data.model.NodeCategory
import com.darkmatter.nodus.data.model.NodeDto
import com.darkmatter.nodus.data.model.NodeStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TreeGeometryTest {

    private fun node(id: String, parent: String?, x: Double, y: Double) = NodeDto(
        id = id,
        parentNodeId = parent,
        title = id,
        description = "",
        category = NodeCategory.Theory,
        estimatedMinutes = 60,
        status = NodeStatus.Available,
        positionX = x,
        positionY = y,
    )

    // Сітка бекенда (рівень × 280, рядок × 160) лише задає порядок братів; позиції рахує constellationLayout
    private val tree = listOf(
        node("root", null, 0.0, 80.0),
        node("a", "root", 280.0, 0.0),
        node("b", "root", 280.0, 160.0),
        node("orphan", "missing", 560.0, 0.0),
    )

    @Test
    fun treeGrowsTopDownAsConstellationAndIsScaledFromDpToPixels() {
        val geometry = TreeGeometry(tree, unit = 2f)

        // Корені в ряд угорі за сіткою (сирота в рядку 0 ліворуч), діти кореня (по 1 год, лінія 130 dp) під ним по обидва боки
        assertEquals(Offset(0f, 0f), geometry.positionOf(tree[3]))
        assertEquals(Offset(660f, 0f), geometry.positionOf(tree[0]))
        assertEquals(Offset(440f, 260f), geometry.positionOf(tree[1]))
        assertEquals(Offset(880f, 260f), geometry.positionOf(tree[2]))
    }

    @Test
    fun edgesGoFromParentToChildAndSkipMissingParents() {
        val edges = TreeGeometry(tree, unit = 1f).edges

        assertEquals(listOf("root" to "a", "root" to "b"), edges.map { (parent, child) -> parent.id to child.id })
    }

    @Test
    fun boundsCoverAllNodesWithMargin() {
        val bounds = TreeGeometry(tree, unit = 1f).bounds(margin = 10f)

        assertEquals(Rect(-10f, -10f, 450f, 140f), bounds)
        assertNull(TreeGeometry(emptyList(), unit = 1f).bounds(margin = 10f))
    }

    @Test
    fun tapHitsStarOrItsLabel() {
        val geometry = TreeGeometry(tree, unit = 1f)

        assertEquals("a", geometry.nodeAt(Offset(230f, 160f), halfWidth = 50f, above = 20f, below = 60f)?.id)
        assertNull(geometry.nodeAt(Offset(330f, 90f), halfWidth = 50f, above = 20f, below = 60f))
    }

    @Test
    fun fitCentersTreeAndCapsScale() {
        val bounds = Rect(0f, 0f, 1000f, 500f)

        val small = CanvasTransform.fit(bounds, Size(500f, 500f), minScale = 0.3f, maxScale = 1.2f)
        assertEquals(0.5f, small.scale)
        assertEquals(Offset(250f, 250f), bounds.center * small.scale + small.offset)

        val big = CanvasTransform.fit(bounds, Size(5000f, 5000f), minScale = 0.3f, maxScale = 1.2f)
        assertEquals(1.2f, big.scale)
    }

    @Test
    fun wideTreeOnNarrowScreenOpensWithTheRootInTheMiddle() {
        val bounds = Rect(0f, 0f, 1200f, 400f)

        val phone = CanvasTransform.fit(bounds, Size(400f, 800f), minScale = 0.7f, maxScale = 1.2f, rootX = 600f)

        // Корінь по центру екрана, а коли він біля краю дерева, екран не виходить за це дерево
        assertEquals(200f, 600f * phone.scale + phone.offset.x)
        val nearEdge = CanvasTransform.fit(bounds, Size(400f, 800f), minScale = 0.7f, maxScale = 1.2f, rootX = 50f)
        assertEquals(0f, bounds.left * nearEdge.scale + nearEdge.offset.x)
    }

    @Test
    fun wideTreeOnNarrowScreenStartsFromRoot() {
        val bounds = Rect(-100f, 0f, 900f, 400f)

        val phone = CanvasTransform.fit(bounds, Size(400f, 800f), minScale = 0.7f, maxScale = 1.2f)

        assertEquals(0.7f, phone.scale)
        // Лівий край дерева (корінь) біля лівого краю екрана, по вертикалі по центру
        assertEquals(0f, bounds.left * phone.scale + phone.offset.x)
        assertEquals(400f, bounds.center.y * phone.scale + phone.offset.y)
    }

    @Test
    fun zoomKeepsFocusPointInPlace() {
        val start = CanvasTransform(scale = 1f, offset = Offset(100f, 50f))
        val focus = Offset(300f, 200f)
        val contentUnderFocus = start.toContent(focus)

        val zoomed = start.zoomAround(focus, factor = 2f, minScale = 0.3f, maxScale = 2.5f)

        assertEquals(2f, zoomed.scale)
        val back = contentUnderFocus * zoomed.scale + zoomed.offset
        assertTrue((back - focus).getDistance() < 0.001f)
    }

    @Test
    fun zoomIsClamped() {
        val zoomed = CanvasTransform(2f, Offset.Zero).zoomAround(Offset.Zero, factor = 10f, minScale = 0.3f, maxScale = 2.5f)

        assertEquals(2.5f, zoomed.scale)
    }

    @Test
    fun visibleStarKeepsTheView() {
        val transform = CanvasTransform(2f, Offset(10f, 20f))

        // На екрані (210, 220): у вікні 400×400 з запасом 50
        assertEquals(transform, transform.keepVisible(Offset(100f, 100f), Size(400f, 400f), margin = 50f))
    }

    @Test
    fun starUnderTheSheetIsMovedToTheCenter() {
        val transform = CanvasTransform(2f, Offset(10f, 20f))
        // Полотно стало нижчим (з'явилась картка): точка на екрані (210, 220) тепер біля нижнього краю
        val moved = transform.keepVisible(Offset(100f, 100f), Size(400f, 240f), margin = 50f)

        assertEquals(2f, moved.scale)
        assertEquals(Offset(200f, 120f), Offset(100f, 100f) * moved.scale + moved.offset)
    }
}
