package com.darkmatter.nodus.ui.screens.roadmap

import androidx.compose.ui.geometry.Offset
import com.darkmatter.nodus.data.model.NodeDto
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/*
 * Розкладка дерева "сузір'ям" лише для малювання (координати в dp, корінь угорі): довжина лінії до вузла
 * росте з коренем із його годин, брати стоять на різній висоті, дерево росте вшир, а лінії не перетинаються.
 * Позиції на бекенді не змінюються: додавання й переміщення вузлів і далі рахують у його сітці (NodeEditing).
 *
 * Як гарантується відсутність перетинів: кожне піддерево займає власну смугу по горизонталі, смуги братів
 * не перекриваються, а всі вузли піддерева лежать не вище за його корінь. Лінії з різних смуг не перетинаються.
 * Лінія від батька до бічної дитини проходить над смугами братів, що ближчі до центру; дитину відсувають
 * убік, доки лінія над кожною такою смугою не опиниться вище за її корінь.
 */

/** Половина ширини підпису під зіркою (LabelWidth у TreeCanvas). */
internal const val LAYOUT_LABEL_HALF = 100f

/** Найнижчий низ підпису від центру зірки: звідси починаються лінії до дітей (зірка, відступ, два рядки, відступ). */
internal const val LAYOUT_LABEL_BOTTOM = 22f + 6f + 40f + 6f

/** Де лінія закінчується над центром зірки дитини (як drawEdge у TreeCanvas). */
internal const val LAYOUT_EDGE_END = 22f * 1.15f

/** Найкоротша лінія: місце під зірку й підпис батька та зірку дитини. */
internal const val MIN_EDGE = 130f

/** Найдовша лінія, щоб великі вузли не розтягували полотно на кілька екранів. */
internal const val MAX_EDGE = 360f

/** Приріст довжини на одиницю кореня з годин: 1 год це MIN_EDGE, 4 год 245 dp, від 9 год MAX_EDGE. */
private const val EDGE_PER_SQRT_HOUR = 115f

/** Відступ між смугами сусідніх піддерев. */
private const val SIBLING_GAP = 20f

/** Верх зірки разом із сяйвом і запасом: лінія над чужим піддеревом проходить не нижче. */
private const val STAR_CLEARANCE = 32f

/** Довжина лінії до вузла з [minutes] хвилинами: корінь із годин, обмежений MIN_EDGE..MAX_EDGE. */
internal fun edgeLength(minutes: Int): Float {
    val hours = minutes.coerceAtLeast(0) / 60f
    return (MIN_EDGE + EDGE_PER_SQRT_HOUR * (sqrt(hours) - 1f)).coerceIn(MIN_EDGE, MAX_EDGE)
}

/** Центри зірок у dp для кожного вузла [nodes]. Вузли без батька в дереві (корені, сироти) стоять у ряд угорі. */
internal fun constellationLayout(nodes: List<NodeDto>): Map<String, Offset> {
    if (nodes.isEmpty()) return emptyMap()
    val byId = nodes.associateBy { it.id }
    val gridOrder = compareBy<NodeDto>({ it.positionY }, { it.positionX })
    val children = nodes
        .filter { it.parentNodeId != null && it.parentNodeId in byId && it.parentNodeId != it.id }
        .groupBy { it.parentNodeId!! }
        .mapValues { (_, list) -> list.sortedWith(gridOrder) }

    val visited = mutableSetOf<String>()
    fun layout(node: NodeDto): Block {
        visited += node.id
        val kids = children[node.id].orEmpty().filter { it.id !in visited }
        return arrangeChildren(node.id, kids.map { it to layout(it) })
    }

    // Корені за сіткою бекенда; вузли, недосяжні від коренів (цикл у даних), теж стають коренями
    val roots = nodes.filter { it.parentNodeId == null || it.parentNodeId !in byId || it.parentNodeId == it.id }
        .sortedWith(gridOrder)
    val blocks = mutableListOf<Block>()
    roots.forEach { if (it.id !in visited) blocks += layout(it) }
    nodes.sortedWith(gridOrder).forEach { if (it.id !in visited) blocks += layout(it) }

    val result = mutableMapOf<String, Offset>()
    var cursor = 0f
    blocks.forEachIndexed { index, block ->
        val x = if (index == 0) 0f else cursor + SIBLING_GAP - block.left
        block.positions.forEach { (id, p) -> result[id] = Offset(p.x + x, p.y) }
        cursor = x + block.right
    }
    return result
}

/** Піддерево з позиціями відносно його кореня і смугою [left]..[right] по горизонталі. */
private class Block(val positions: Map<String, Offset>, val left: Float, val right: Float)

/** Дитина, вже поставлена під батьком: центр зірки ([x], [dy]) відносно батька і її смуга. */
private class Placed(val block: Block, val x: Float, val dy: Float) {
    val absLeft get() = x + block.left
    val absRight get() = x + block.right
}

/**
 * Ставить дітей під вузлом [id]: найдовші лінії посередині, коротші по черзі ліворуч і праворуч від них
 * (при рівних годинах зліва направо за сіткою бекенда),
 * кожна дитина якомога ближче до центру, але без накладання смуг і з лінією над внутрішніми братами.
 */
private fun arrangeChildren(id: String, kids: List<Pair<NodeDto, Block>>): Block {
    if (kids.isEmpty()) return Block(mapOf(id to Offset.Zero), -LAYOUT_LABEL_HALF, LAYOUT_LABEL_HALF)

    // Стабільне сортування: при рівних годинах лишається порядок сітки бекенда
    val longestFirst = kids.sortedByDescending { (node, _) -> edgeLength(node.estimatedMinutes) }
    val center: Pair<NodeDto, Block>?
    val rightSide = mutableListOf<Pair<NodeDto, Block>>()
    val leftSide = mutableListOf<Pair<NodeDto, Block>>()
    if (longestFirst.size % 2 == 1) {
        center = longestFirst.first()
        longestFirst.drop(1).forEachIndexed { i, kid -> if (i % 2 == 0) leftSide += kid else rightSide += kid }
    } else {
        center = null
        longestFirst.forEachIndexed { i, kid -> if (i % 2 == 0) leftSide += kid else rightSide += kid }
    }

    val placedCenter = center?.let { (node, block) -> Placed(block, 0f, edgeLength(node.estimatedMinutes)) }
    val right = placeSide(rightSide, placedCenter, sign = 1f)
    val left = placeSide(leftSide, placedCenter, sign = -1f)

    val all = listOfNotNull(placedCenter) + right + left
    val positions = mutableMapOf(id to Offset.Zero)
    all.forEach { placed ->
        placed.block.positions.forEach { (childId, p) -> positions[childId] = Offset(p.x + placed.x, p.y + placed.dy) }
    }
    return Block(
        positions = positions,
        left = min(-LAYOUT_LABEL_HALF, all.minOf { it.absLeft }),
        right = max(LAYOUT_LABEL_HALF, all.maxOf { it.absRight }),
    )
}

/**
 * Одна сторона від центру ([sign] 1 праворуч, -1 ліворуч), від внутрішніх дітей до зовнішніх. Розрахунок
 * іде в дзеркальних координатах (сторона завжди праворуч), тож для лівої сторони смуга блоку віддзеркалюється.
 */
private fun placeSide(side: List<Pair<NodeDto, Block>>, center: Placed?, sign: Float): List<Placed> {
    // Внутрішні смуги в дзеркальних координатах: far це край, ближчий до наступних дітей цієї сторони
    class Inner(val far: Float, val top: Float)
    val inner = mutableListOf<Inner>()
    center?.let { inner += Inner(far = if (sign > 0) it.absRight else -it.absLeft, top = it.dy - STAR_CLEARANCE) }

    val placed = mutableListOf<Placed>()
    side.forEach { (node, block) ->
        val near = if (sign > 0) block.left else -block.right
        val far = if (sign > 0) block.right else -block.left
        val length = edgeLength(node.estimatedMinutes)

        // Смуга не заходить на внутрішніх братів, а без центральної дитини і на протилежну сторону
        var x = (inner.lastOrNull()?.far ?: -SIBLING_GAP / 2f) + SIBLING_GAP - near
        // Лінія від низу підпису батька до верху зірки дитини лежить вище за корінь кожного внутрішнього брата
        val drop = length - LAYOUT_EDGE_END - LAYOUT_LABEL_BOTTOM
        inner.forEach { brother ->
            val room = brother.top - LAYOUT_LABEL_BOTTOM
            if (room > 0f && brother.far > 0f) x = max(x, drop * brother.far / room)
        }
        // Довжина лінії відповідає годинам, наскільки дозволяє відступ убік; лінія лише підіймається, тож умови вище лишаються
        val dy = sqrt(max(length * length - x * x, MIN_EDGE * MIN_EDGE))

        placed += Placed(block, sign * x, dy)
        inner += Inner(far = x + far, top = dy - STAR_CLEARANCE)
    }
    return placed
}
