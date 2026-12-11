package com.darkmatter.nodus.ui.screens.roadmap

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.darkmatter.nodus.data.model.NodeDto
import kotlin.math.min

/**
 * Бекенд кладе рівні дерева вздовж X (рівень × 280) і братів вздовж Y (рядок × 160), тобто зліва направо.
 * На екрані дерево росте згори вниз: рядок бекенда стає горизонталлю, рівень вертикаллю. Брати стоять
 * на 220 dp, ширше за підпис (200 dp), а рівні на 170 dp: між ними лише зірка й підпис під нею.
 * Позиції на бекенді не змінюються, тож додавання й переміщення вузлів рахують у його сітці.
 */
private const val SIBLING_SCALE = 220f / 160f
private const val LEVEL_SCALE = 170f / 280f

/**
 * Геометрія полотна без Compose: координати вузлів розставив бекенд, тут лише поворот згори вниз,
 * рамка дерева, вміщення у вікно, зум і влучання тапом.
 * Усі значення в пікселях; [unit] переводить dp у пікселі.
 */
internal class TreeGeometry(private val nodes: List<NodeDto>, private val unit: Float) {

    fun positionOf(node: NodeDto): Offset =
        Offset(node.positionY.toFloat() * SIBLING_SCALE * unit, node.positionX.toFloat() * LEVEL_SCALE * unit)

    /** Пари батько → дитина; вузол без батька або з батьком поза деревом ребра не має. */
    val edges: List<Pair<NodeDto, NodeDto>> = nodes.mapNotNull { child ->
        val parent = child.parentNodeId?.let { id -> nodes.firstOrNull { it.id == id } }
        parent?.let { it to child }
    }

    /** Горизонталь кореня (вузла без батька), щоб широке дерево відкривалося з кореня по центру. */
    fun rootX(): Float? = nodes.firstOrNull { it.parentNodeId == null }?.let { positionOf(it).x }

    /** Рамка навколо центрів вузлів, розширена на [margin] з кожного боку (під зірку й підпис). */
    fun bounds(margin: Float): Rect? {
        if (nodes.isEmpty()) return null
        val points = nodes.map(::positionOf)
        return Rect(
            left = points.minOf { it.x } - margin,
            top = points.minOf { it.y } - margin,
            right = points.maxOf { it.x } + margin,
            bottom = points.maxOf { it.y } + margin,
        )
    }

    /** Вузол під точкою [contentPoint] (координати полотна): прямокутник зірки й підпису під нею. */
    fun nodeAt(contentPoint: Offset, halfWidth: Float, above: Float, below: Float): NodeDto? =
        nodes.firstOrNull { node ->
            val center = positionOf(node)
            contentPoint.x in (center.x - halfWidth)..(center.x + halfWidth) &&
                contentPoint.y in (center.y - above)..(center.y + below)
        }
}

/** Масштаб і зсув полотна: точка полотна p на екрані = p * scale + offset. */
internal data class CanvasTransform(val scale: Float, val offset: Offset) {

    fun toContent(screenPoint: Offset): Offset = (screenPoint - offset) / scale

    /** Зум навколо [focus] (курсор чи центр жесту): точка під ним лишається на місці. */
    fun zoomAround(focus: Offset, factor: Float, minScale: Float, maxScale: Float): CanvasTransform {
        val newScale = (scale * factor).coerceIn(minScale, maxScale)
        val newOffset = focus - (focus - offset) * (newScale / scale)
        return CanvasTransform(newScale, newOffset)
    }

    fun pan(delta: Offset): CanvasTransform = copy(offset = offset + delta)

    /**
     * Якщо точка полотна [point] на екрані ближче за [margin] до краю вікна [viewport] чи поза ним,
     * зсуває полотно так, щоб точка стала в центр вікна; інакше вигляд не змінюється.
     * Так вибрана зірка не ховається під карткою вузла, що зменшує полотно на телефоні.
     */
    fun keepVisible(point: Offset, viewport: Size, margin: Float): CanvasTransform {
        val screen = point * scale + offset
        val visible = screen.x in margin..(viewport.width - margin) && screen.y in margin..(viewport.height - margin)
        if (visible) return this
        return copy(offset = Offset(viewport.width / 2f, viewport.height / 2f) - point * scale)
    }

    companion object {
        /**
         * Початковий вигляд: дерево цілком у вікні й по центру, але не дрібніше за [minScale]
         * і не більше за [maxScale]. Якщо на [minScale] дерево не вміщується (велике дерево
         * на телефоні), воно прилягає до верхнього краю, де корінь, а по горизонталі стає
         * по центру кореня ([rootX], координата полотна), не виходячи за краї дерева; решту докручують.
         */
        fun fit(bounds: Rect, viewport: Size, minScale: Float, maxScale: Float, rootX: Float? = null): CanvasTransform {
            val scale = min(viewport.width / bounds.width, viewport.height / bounds.height)
                .coerceIn(minScale, maxScale)
            fun centered(start: Float, length: Float, viewportLength: Float): Float =
                (viewportLength - length * scale) / 2f - start * scale
            val x = when {
                bounds.width * scale <= viewport.width -> centered(bounds.left, bounds.width, viewport.width)
                rootX == null -> -bounds.left * scale
                else -> (viewport.width / 2f - rootX * scale)
                    .coerceIn(viewport.width - bounds.right * scale, -bounds.left * scale)
            }
            val y = if (bounds.height * scale <= viewport.height) {
                centered(bounds.top, bounds.height, viewport.height)
            } else {
                -bounds.top * scale
            }
            return CanvasTransform(scale, Offset(x, y))
        }
    }
}
