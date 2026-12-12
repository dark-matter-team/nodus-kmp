package com.darkmatter.nodus.ui.screens.roadmap

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.darkmatter.nodus.data.model.NodeCategory
import com.darkmatter.nodus.data.model.NodeDto
import com.darkmatter.nodus.data.model.NodeStatus
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

class ConstellationLayoutTest {

    private fun node(id: String, parent: String?, minutes: Int = 60, row: Double = 0.0) = NodeDto(
        id = id,
        parentNodeId = parent,
        title = id,
        description = "",
        category = NodeCategory.Theory,
        estimatedMinutes = minutes,
        status = NodeStatus.Available,
        positionX = 0.0,
        positionY = row,
    )

    @Test
    fun edgeGrowsWithSquareRootOfHoursWithinLimits() {
        assertEquals(MIN_EDGE, edgeLength(0))
        assertEquals(MIN_EDGE, edgeLength(60))
        assertEquals(245f, edgeLength(240))
        assertEquals(MAX_EDGE, edgeLength(540))
        assertEquals(MAX_EDGE, edgeLength(6000))
        assertTrue(edgeLength(120) < edgeLength(180))
    }

    @Test
    fun chainLineLengthsFollowHours() {
        val nodes = listOf(node("root", null), node("a", "root", minutes = 240), node("b", "a", minutes = 60))
        val p = constellationLayout(nodes)

        assertEquals(245f, (p.getValue("a") - p.getValue("root")).getDistance(), absoluteTolerance = 0.01f)
        assertEquals(MIN_EDGE, (p.getValue("b") - p.getValue("a")).getDistance(), absoluteTolerance = 0.01f)
    }

    @Test
    fun longestBranchStandsInTheMiddleAndSiblingsAtDifferentHeights() {
        val nodes = listOf(
            node("root", null),
            node("short", "root", minutes = 60, row = 0.0),
            node("long", "root", minutes = 600, row = 160.0),
            node("mid", "root", minutes = 180, row = 320.0),
        )
        val p = constellationLayout(nodes)

        assertEquals(0f, p.getValue("long").x)
        assertTrue(p.getValue("long").y > p.getValue("mid").y)
        // Коротші по черзі ліворуч і праворуч від найдовшої
        assertTrue(p.getValue("mid").x < 0f && p.getValue("short").x > 0f)
    }

    @Test
    fun equalSiblingsKeepBackendOrderLeftToRight() {
        val nodes = listOf(node("root", null), node("a", "root", row = 0.0), node("b", "root", row = 160.0))
        val p = constellationLayout(nodes)

        assertTrue(p.getValue("a").x < p.getValue("b").x)
        assertEquals(p.getValue("a").y, p.getValue("b").y)
    }

    @Test
    fun cyclesAndMissingParentsDoNotBreakTheLayout() {
        val nodes = listOf(node("x", "y"), node("y", "x"), node("orphan", "missing"), node("self", "self"))
        val p = constellationLayout(nodes)

        assertEquals(nodes.map { it.id }.toSet(), p.keys)
    }

    @Test
    fun randomTreesHaveNoCrossingLinesAndNoOverlappingStars() {
        val random = Random(42)
        repeat(400) { run ->
            val nodes = randomTree(random)
            val positions = constellationLayout(nodes)
            val byId = nodes.associateBy { it.id }
            val edges = nodes.mapNotNull { child -> child.parentNodeId?.let { byId[it] }?.let { it to child } }
            val segments = edges.map { (parent, child) ->
                Triple(parent.id, child.id, positions.getValue(parent.id) + Offset(0f, LAYOUT_LABEL_BOTTOM) to positions.getValue(child.id) - Offset(0f, LAYOUT_EDGE_END))
            }
            val boxes = nodes.associate { it.id to starAndLabel(positions.getValue(it.id)) }

            // Зірки з підписами не накладаються
            val ids = nodes.map { it.id }
            for (i in ids.indices) for (j in i + 1 until ids.size) {
                if (overlap(boxes.getValue(ids[i]), boxes.getValue(ids[j]))) fail("run $run: ${ids[i]} overlaps ${ids[j]}")
            }
            // Лінії не перетинаються між собою і не проходять крізь чужі зірки й підписи
            for (i in segments.indices) {
                val (from, to, segment) = segments[i]
                for (j in i + 1 until segments.size) {
                    val other = segments[j]
                    val shared = setOf(from, to).intersect(setOf(other.first, other.second)).isNotEmpty()
                    if (!shared && intersects(segment, other.third)) fail("run $run: $from-$to crosses ${other.first}-${other.second}")
                }
                boxes.forEach { (id, box) ->
                    if (id != from && id != to && passesThrough(segment, box)) fail("run $run: $from-$to passes through $id")
                }
            }
        }
    }

    private fun randomTree(random: Random): List<NodeDto> {
        val nodes = mutableListOf(node("n0", null, minutes = random.nextInt(30, 900)))
        val count = random.nextInt(1, 30)
        for (i in 1..count) {
            val parent = nodes[random.nextInt(nodes.size)]
            nodes += node("n$i", parent.id, minutes = random.nextInt(30, 900), row = random.nextInt(0, 6) * 160.0)
        }
        return nodes
    }

    /** Зірка (радіус із сяйвом) і підпис під нею, трохи стиснуті, щоб дотик не вважався накладанням. */
    private fun starAndLabel(center: Offset) = Rect(
        left = center.x - LAYOUT_LABEL_HALF + 0.5f,
        top = center.y - LAYOUT_EDGE_END + 0.5f,
        right = center.x + LAYOUT_LABEL_HALF - 0.5f,
        bottom = center.y + LAYOUT_LABEL_BOTTOM - 0.5f,
    )

    private fun overlap(a: Rect, b: Rect) = a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom

    private fun passesThrough(segment: Pair<Offset, Offset>, box: Rect): Boolean {
        val (a, b) = segment
        return (0..200).any { step -> box.contains(a + (b - a) * (step / 200f)) }
    }

    private fun intersects(s1: Pair<Offset, Offset>, s2: Pair<Offset, Offset>): Boolean {
        fun cross(o: Offset, a: Offset, b: Offset) = (a.x - o.x) * (b.y - o.y) - (a.y - o.y) * (b.x - o.x)
        val (p1, p2) = s1
        val (q1, q2) = s2
        val d1 = cross(q1, q2, p1)
        val d2 = cross(q1, q2, p2)
        val d3 = cross(p1, p2, q1)
        val d4 = cross(p1, p2, q2)
        val eps = 1e-3f
        return ((d1 > eps && d2 < -eps) || (d1 < -eps && d2 > eps)) && ((d3 > eps && d4 < -eps) || (d3 < -eps && d4 > eps)) &&
            abs(d1) + abs(d2) > eps
    }
}
