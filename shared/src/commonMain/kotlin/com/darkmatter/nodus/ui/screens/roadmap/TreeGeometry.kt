package com.darkmatter.nodus.ui.screens.roadmap

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.darkmatter.nodus.data.model.NodeDto
import kotlin.math.min

/**
 * Геометрія полотна без Compose: координати вузлів бекенд уже розставив (рівень × 280,
 * рядок × 160, у dp), тут лише рамка дерева, вміщення у вікно, зум і влучання тапом.
 * Усі значення в пікселях; [unit] переводить координати бекенда (dp) у пікселі.
 */
internal class TreeGeometry(private val nodes: List<NodeDto>, private val unit: Float) {

    fun positionOf(node: NodeDto): Offset = Offset(node.positionX.toFloat() * unit, node.positionY.toFloat() * unit)

    /** Пари батько → дитина; вузол без батька або з батьком поза деревом ребра не має. */
    val edges: List<Pair<NodeDto, NodeDto>> = nodes.mapNotNull { child ->
        val parent = child.parentNodeId?.let { id -> nodes.firstOrNull { it.id == id } }
        parent?.let { it to child }
    }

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
         * і не більше за [maxScale]. Якщо на [minScale] дерево не вміщується (широке дерево
         * на телефоні), воно прилягає до лівого чи верхнього краю: видно корінь, решту докручують.
         */
        fun fit(bounds: Rect, viewport: Size, minScale: Float, maxScale: Float): CanvasTransform {
            val scale = min(viewport.width / bounds.width, viewport.height / bounds.height)
                .coerceIn(minScale, maxScale)
            fun axisOffset(start: Float, length: Float, viewportLength: Float): Float =
                if (length * scale <= viewportLength) (viewportLength - length * scale) / 2f - start * scale
                else -start * scale
            val offset = Offset(
                x = axisOffset(bounds.left, bounds.width, viewport.width),
                y = axisOffset(bounds.top, bounds.height, viewport.height),
            )
            return CanvasTransform(scale, offset)
        }
    }
}
