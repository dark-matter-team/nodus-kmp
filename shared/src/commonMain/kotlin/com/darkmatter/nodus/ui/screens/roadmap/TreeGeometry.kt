package com.darkmatter.nodus.ui.screens.roadmap

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.darkmatter.nodus.data.model.NodeDto
import kotlin.math.min

/**
 * Геометрія полотна без Compose: зірки й підписи "сузір'ям" (constellationLayout: довжина лінії за годинами вузла,
 * без перетинів), рамка дерева, вміщення у вікно, зум і влучання тапом. Позиції з бекенда тут не потрібні:
 * він і далі зберігає свою сітку, у якій рахують додавання й переміщення вузлів.
 * Усі значення в пікселях; [unit] переводить dp у пікселі, [labelSizes] виміряні підписи в dp.
 */
internal class TreeGeometry(
    private val nodes: List<NodeDto>,
    private val unit: Float,
    labelSizes: Map<String, Size> = emptyMap(),
) {

    private val layout = constellationLayout(nodes, labelSizes)

    fun positionOf(node: NodeDto): Offset = (layout[node.id]?.center ?: Offset.Zero) * unit

    /** Лівий верхній кут підпису вузла: підпис стоїть збоку, згори чи знизу від зірки, де його не перетинають лінії. */
    fun labelTopLeft(node: NodeDto): Offset = (layout[node.id]?.label?.topLeft ?: Offset.Zero) * unit

    private fun starRect(node: NodeDto): Rect = starBox(layout[node.id]?.center ?: Offset.Zero).scaled()

    private fun labelRect(node: NodeDto): Rect = (layout[node.id]?.label ?: Rect.Zero).scaled()

    private fun Rect.scaled() = Rect(left * unit, top * unit, right * unit, bottom * unit)

    /** Пари батько → дитина; вузол без батька або з батьком поза деревом ребра не має. */
    val edges: List<Pair<NodeDto, NodeDto>> = nodes.mapNotNull { child ->
        val parent = child.parentNodeId?.let { id -> nodes.firstOrNull { it.id == id } }
        parent?.let { it to child }
    }

    /** Горизонталь кореня (вузла без батька), щоб широке дерево відкривалося з кореня по центру. */
    fun rootX(): Float? = nodes.firstOrNull { it.parentNodeId == null }?.let { positionOf(it).x }

    /** Рамка навколо всіх зірок і підписів, розширена на [margin] з кожного боку. */
    fun bounds(margin: Float): Rect? {
        if (nodes.isEmpty()) return null
        return nodes.flatMap { listOf(starRect(it), labelRect(it)) }.reduce(Rect::unionWith).inflate(margin)
    }

    /** Вузол під точкою [contentPoint] (координати полотна): його зірка або підпис. */
    fun nodeAt(contentPoint: Offset): NodeDto? =
        nodes.firstOrNull { starRect(it).contains(contentPoint) || labelRect(it).contains(contentPoint) }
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
