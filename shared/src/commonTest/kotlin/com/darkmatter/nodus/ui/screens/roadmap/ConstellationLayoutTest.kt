package com.darkmatter.nodus.ui.screens.roadmap

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.darkmatter.nodus.data.model.NodeCategory
import com.darkmatter.nodus.data.model.NodeDto
import com.darkmatter.nodus.data.model.NodeStatus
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
    fun lineLengthsFollowHoursWhenThereIsRoom() {
        val nodes = listOf(
            node("root", null),
            node("a", "root", minutes = 240),
            node("b", "a", minutes = 60),
            node("c", "root", minutes = 480, row = 160.0),
        )
        val p = constellationLayout(nodes)

        assertEquals(edgeLength(240), distance(p, "root", "a"), absoluteTolerance = 0.01f)
        assertEquals(edgeLength(60), distance(p, "a", "b"), absoluteTolerance = 0.01f)
        assertEquals(edgeLength(480), distance(p, "root", "c"), absoluteTolerance = 0.01f)
    }

    @Test
    fun treeFlowsDownFromTheRoot() {
        val nodes = listOf(node("root", null), node("a", "root"), node("b", "a"), node("c", "b"))
        val p = constellationLayout(nodes)

        assertTrue(p.getValue("a").center.y > 0f)
        assertTrue(p.getValue("c").center.y > p.getValue("a").center.y)
    }

    @Test
    fun sameTreeAlwaysGetsTheSameShape() {
        val random = Random(7)
        val nodes = randomTree(random)

        val first = constellationLayout(nodes)
        val second = constellationLayout(nodes.shuffled(Random(1)))

        nodes.forEach { assertEquals(first.getValue(it.id).center, second.getValue(it.id).center) }
    }

    @Test
    fun cyclesAndMissingParentsDoNotBreakTheLayout() {
        val nodes = listOf(node("x", "y"), node("y", "x"), node("orphan", "missing"), node("self", "self"))
        val p = constellationLayout(nodes)

        assertEquals(nodes.map { it.id }.toSet(), p.keys)
    }

    @Test
    fun randomTreesHaveNoCrossingLinesAndNothingCoversAnything() {
        val random = Random(42)
        repeat(300) { run ->
            val nodes = randomTree(random)
            val sizes = nodes.associate { it.id to Size(random.nextInt(60, 200).toFloat(), if (random.nextBoolean()) 20f else 40f) }
            val p = constellationLayout(nodes, sizes)
            val byId = nodes.associateBy { it.id }
            val edges = nodes.mapNotNull { child -> child.parentNodeId?.let { byId[it] }?.let { it.id to child.id } }
            val segments = edges.map { (from, to) -> Triple(from, to, edgeSegment(p.getValue(from).center, p.getValue(to).center)) }
            // Зірки й підписи трохи стиснуті, щоб дотик не вважався накладанням
            val boxes = nodes.flatMap { node ->
                val placement = p.getValue(node.id)
                listOf(Triple(node.id, starBox(placement.center).deflate(0.5f), true), Triple(node.id, placement.label.deflate(0.5f), false))
            }

            for (i in boxes.indices) for (j in i + 1 until boxes.size) {
                val (a, boxA) = boxes[i]
                val (b, boxB) = boxes[j]
                if (a != b && boxA.overlaps(boxB)) fail("run $run: $a overlaps $b")
            }
            segments.forEachIndexed { i, (from, to, segment) ->
                segments.drop(i + 1).forEach { (otherFrom, otherTo, other) ->
                    val shared = setOf(from, to).intersect(setOf(otherFrom, otherTo)).isNotEmpty()
                    if (!shared && segmentsCross(segment.first, segment.second, other.first, other.second)) {
                        fail("run $run: $from-$to crosses $otherFrom-$otherTo")
                    }
                }
                boxes.forEach { (id, box, isStar) ->
                    val ownStar = (id == from || id == to) && isStar
                    if (!ownStar && segmentHitsRect(segment.first, segment.second, box)) fail("run $run: $from-$to passes through $id")
                }
            }
        }
    }

    private fun distance(p: Map<String, StarPlacement>, a: String, b: String) = (p.getValue(a).center - p.getValue(b).center).getDistance()

    private fun randomTree(random: Random): List<NodeDto> {
        val nodes = mutableListOf(node("n0", null, minutes = random.nextInt(30, 900)))
        val count = random.nextInt(1, 30)
        for (i in 1..count) {
            val parent = nodes[random.nextInt(nodes.size)]
            nodes += node("n$i", parent.id, minutes = random.nextInt(30, 900), row = random.nextInt(0, 6) * 160.0)
        }
        return nodes
    }

    private fun Rect.deflate(delta: Float) = Rect(left + delta, top + delta, right - delta, bottom - delta)
}
