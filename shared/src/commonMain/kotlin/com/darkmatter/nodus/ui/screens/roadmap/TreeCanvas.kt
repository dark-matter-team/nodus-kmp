package com.darkmatter.nodus.ui.screens.roadmap

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkmatter.nodus.data.model.NodeDto
import com.darkmatter.nodus.data.model.NodeStatus
import com.darkmatter.nodus.ui.theme.NodusColors
import com.darkmatter.nodus.ui.theme.khandFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val StarRadius = 22.dp
private val LabelWidth = 200.dp
private val LabelGap = 6.dp
private val LabelHeight = 40.dp

/** Кольори підписів і ребер: світлі для туманності, темно-фіолетові для світлої панелі. */
private class TreeInk(val label: Color, val labelLocked: Color, val edge: Color, val edgeLocked: Color)

private val DarkInk = TreeInk(NodusColors.TreeLabel, NodusColors.TreeLabelLocked, NodusColors.TreeEdge, NodusColors.TreeEdgeLocked)
private val LightInk = TreeInk(
    label = Color(0xFF652C81),
    labelLocked = Color(0xFF9C6FB4),
    edge = Color(0xFF8E58C8).copy(alpha = 0.8f),
    edgeLocked = Color(0xFFA884C4).copy(alpha = 0.6f),
)

private const val MIN_SCALE = 0.3f
private const val MAX_SCALE = 2.5f

// Початковий масштаб: менше 0.7 підписи вже не прочитати, більше 1.2 дрібне дерево виглядає роздутим
private const val FIT_MIN_SCALE = 0.7f
private const val FIT_MAX_SCALE = 1.2f
private const val WHEEL_ZOOM_STEP = 1.1f

/**
 * Дерево на полотні: вузли-зірки за координатами бекенда, пунктирне ребро від кожного вузла
 * до батька, підписи під зірками. Зсув і зум пальцями (на десктопі перетягування мишею
 * й коліщатко). [fitKey] змінюється лише з іншим деревом: тоді полотно знову вміщує його у вікно,
 * а оновлення вузлів того самого дерева (чеклист, завершення) зсув і зум не скидають.
 * [onNodeClick] отримує вузол під тапом або null, якщо тапнули в порожнє місце.
 * [dark]: полотно лежить на темному фоні (treeBackdrop темної теми чи туманність екрана).
 */
@Composable
internal fun TreeCanvas(
    nodes: List<NodeDto>,
    fitKey: Any,
    selectedNodeId: String?,
    onNodeClick: (NodeDto?) -> Unit,
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    val ink = if (dark) DarkInk else LightInk
    val density = LocalDensity.current
    val geometry = remember(nodes, density) { TreeGeometry(nodes, unit = density.density) }
    val currentOnNodeClick by rememberUpdatedState(onNodeClick)

    val starRadius = with(density) { StarRadius.toPx() }
    val labelGap = with(density) { LabelGap.toPx() }
    val labelWidth = with(density) { LabelWidth.toPx() }
    val labelHeight = with(density) { LabelHeight.toPx() }

    val textMeasurer = rememberTextMeasurer()
    val fontFamily = khandFontFamily()
    val labels = remember(nodes, textMeasurer, fontFamily, ink) {
        nodes.associate { node ->
            val color = if (node.status == NodeStatus.Locked) ink.labelLocked else ink.label
            node.id to textMeasurer.measure(
                text = node.title,
                style = TextStyle(fontFamily = fontFamily, fontSize = 14.sp, color = color, textAlign = TextAlign.Center),
                overflow = TextOverflow.Ellipsis,
                maxLines = 2,
                constraints = Constraints(maxWidth = labelWidth.toInt()),
            )
        }
    }

    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        val viewport = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        // Вміщуємо дерево раз, щойно відомий розмір, і знову лише для іншого дерева. Подальші зміни
        // розміру (картка вузла під полотном, ресайз вікна) зсув і зум не скидають.
        // Жести нижче прив'язані саме до цього стану
        val transformState = remember(fitKey, viewport.isEmpty()) {
            val bounds = geometry.bounds(margin = labelWidth / 2f)
            mutableStateOf(
                if (bounds == null || viewport.isEmpty()) {
                    CanvasTransform(1f, Offset.Zero)
                } else {
                    CanvasTransform.fit(bounds, viewport, FIT_MIN_SCALE, FIT_MAX_SCALE, rootX = geometry.rootX())
                },
            )
        }
        var transform by transformState

        // Вибрана зірка лишається на виду: на телефоні картка вузла з'являється під полотном
        // і зменшує його, тож зірка біля нижнього краю опинилась би під карткою
        LaunchedEffect(selectedNodeId, viewport) {
            val selected = nodes.firstOrNull { it.id == selectedNodeId } ?: return@LaunchedEffect
            if (viewport.isEmpty()) return@LaunchedEffect
            transform = transform.keepVisible(
                point = geometry.positionOf(selected),
                viewport = viewport,
                margin = starRadius * 1.5f + labelGap + labelHeight,
            )
        }

        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(transformState) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        transform = transform.zoomAround(centroid, zoom, MIN_SCALE, MAX_SCALE).pan(pan)
                    }
                }
                .pointerInput(geometry, transformState) {
                    detectTapGestures { position ->
                        geometry.nodeAt(
                            contentPoint = transform.toContent(position),
                            halfWidth = labelWidth / 2f,
                            above = starRadius * 1.3f,
                            below = starRadius + labelGap + labelHeight,
                        ).let(currentOnNodeClick)
                    }
                }
                // Коліщатко миші на десктопі: зум навколо курсора
                .pointerInput(transformState) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type != PointerEventType.Scroll) continue
                            val change = event.changes.first()
                            val factor = if (change.scrollDelta.y > 0) 1f / WHEEL_ZOOM_STEP else WHEEL_ZOOM_STEP
                            transform = transform.zoomAround(change.position, factor, MIN_SCALE, MAX_SCALE)
                            event.changes.forEach { it.consume() }
                        }
                    }
                },
        ) {
            withTransform({
                translate(transform.offset.x, transform.offset.y)
                scale(transform.scale, transform.scale, pivot = Offset.Zero)
            }) {
                geometry.edges.forEach { (parent, child) ->
                    // Ребро виходить з-під підпису батька, а не перетинає його
                    val labelBottom = starRadius + labelGap + (labels[parent.id]?.size?.height ?: 0) + labelGap
                    drawEdge(geometry.positionOf(parent), geometry.positionOf(child), child.status, starRadius, labelBottom, ink)
                }
                nodes.forEach { node ->
                    val center = geometry.positionOf(node)
                    drawStar(center, node.status, starRadius, selected = node.id == selectedNodeId)
                    labels[node.id]?.let { drawLabel(it, center, starRadius + labelGap) }
                }
            }
        }
    }
}

/**
 * Одна зірка поза полотном (легенда станів в онбордингу, заголовок чеклиста), намальована так само,
 * як на дереві. [active]: доступний вузол виглядає як вибраний (Active).
 */
@Composable
internal fun StarIcon(status: NodeStatus, active: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawStar(center, status, radius = size.minDimension / 2f * 0.85f, selected = active && status == NodeStatus.Available)
    }
}

private class StarStyle(val border: Color, val fill: Color)

/** Стани з макета "Frame 2": Active це доступний вузол, відкритий зараз. */
private fun starStyle(status: NodeStatus, active: Boolean): StarStyle = when {
    status == NodeStatus.Completed -> StarStyle(NodusColors.StarCompletedBorder, NodusColors.StarCompletedFill)
    status == NodeStatus.Locked -> StarStyle(NodusColors.StarLockedBorder, NodusColors.StarLockedFill)
    active -> StarStyle(NodusColors.StarActiveBorder, NodusColors.StarActiveFill)
    else -> StarStyle(NodusColors.StarAvailableBorder, NodusColors.StarAvailableFill)
}

/**
 * Пунктир від батька до дитини. Дитина нижче (звичайне дерево згори вниз): плавна S-крива від низу
 * підпису батька ([labelBottom] від його центру) до верху зірки дитини. Інакше (вузол перетягнули вище
 * чи вбік) пряма від краю до краю зірок.
 */
private fun DrawScope.drawEdge(from: Offset, to: Offset, childStatus: NodeStatus, starRadius: Float, labelBottom: Float, ink: TreeInk) {
    val color = if (childStatus == NodeStatus.Locked) ink.edgeLocked else ink.edge
    val stroke = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())))
    val start = Offset(from.x, from.y + labelBottom)
    val end = Offset(to.x, to.y - starRadius * 1.15f)
    if (end.y - start.y >= starRadius) {
        val midY = (start.y + end.y) / 2f
        val curve = Path().apply {
            moveTo(start.x, start.y)
            cubicTo(start.x, midY, end.x, midY, end.x, end.y)
        }
        drawPath(curve, color, style = stroke)
        return
    }
    val direction = to - from
    val length = direction.getDistance()
    if (length <= starRadius * 2.2f) return
    val step = direction / length * (starRadius * 1.1f)
    drawLine(color, start = from + step, end = to - step, strokeWidth = stroke.width, pathEffect = stroke.pathEffect)
}

/**
 * Зірка з макета: заокруглений контур кольору стану з м'яким краєм (у Figma розмитий на 1–2 px),
 * усередині менша світла зірка (0.82 від зовнішньої). Пройдений вузол має галочку, заблокований замок.
 * Вибраний доступний вузол стає Active; вибраний пройдений чи заблокований отримує кільце.
 */
private fun DrawScope.drawStar(center: Offset, status: NodeStatus, radius: Float, selected: Boolean) {
    val style = starStyle(status, active = selected)
    val outer = roundedStarPath(center, outer = radius)
    drawPath(outer, style.border.copy(alpha = 0.35f), style = Stroke(width = radius * 0.16f, join = StrokeJoin.Round))
    drawPath(outer, style.border)
    drawPath(roundedStarPath(center, outer = radius * 0.82f), style.fill)

    val markStroke = Stroke(width = radius * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (status) {
        NodeStatus.Completed -> drawPath(checkPath(center, radius), NodusColors.StarCompletedMark, style = markStroke)
        NodeStatus.Locked -> drawLock(center, radius, NodusColors.StarLockedBorder)
        NodeStatus.Available -> Unit
    }
    if (selected && status != NodeStatus.Available) {
        drawCircle(NodusColors.StarActiveBorder, radius = radius * 1.35f, center = center, style = Stroke(2.dp.toPx()))
    }
}

private fun DrawScope.drawLabel(layout: TextLayoutResult, starCenter: Offset, offsetBelow: Float) {
    drawText(layout, topLeft = Offset(starCenter.x - layout.size.width / 2f, starCenter.y + offsetBelow))
}

/** П'ятикутна зірка вершиною догори із заокругленими кутами, пропорції з макета (внутрішній радіус 0.47). */
private fun roundedStarPath(center: Offset, outer: Float): Path {
    val vertices = List(10) { i ->
        val radius = if (i % 2 == 0) outer else outer * 0.47f
        val angle = -PI / 2 + i * PI / 5
        Offset(center.x + (radius * cos(angle)).toFloat(), center.y + (radius * sin(angle)).toFloat())
    }
    // Кожен кут зрізаємо квадратичною кривою: від точки на вхідному ребрі до точки на вихідному
    val cut = outer * 0.07f
    fun towards(from: Offset, to: Offset): Offset {
        val direction = to - from
        return from + direction / direction.getDistance() * cut
    }
    return Path().apply {
        vertices.forEachIndexed { i, vertex ->
            val previous = vertices[(i + 9) % 10]
            val next = vertices[(i + 1) % 10]
            val start = towards(vertex, previous)
            if (i == 0) moveTo(start.x, start.y) else lineTo(start.x, start.y)
            val end = towards(vertex, next)
            quadraticTo(vertex.x, vertex.y, end.x, end.y)
        }
        close()
    }
}

private fun checkPath(center: Offset, radius: Float): Path = Path().apply {
    moveTo(center.x - radius * 0.26f, center.y + radius * 0.04f)
    lineTo(center.x - radius * 0.07f, center.y + radius * 0.22f)
    lineTo(center.x + radius * 0.28f, center.y - radius * 0.18f)
}

/** Замок: дужка й корпус, як іконка на заблокованій зірці в макеті. */
private fun DrawScope.drawLock(center: Offset, radius: Float, color: Color) {
    val bodyWidth = radius * 0.4f
    val bodyHeight = radius * 0.3f
    val bodyTop = center.y - radius * 0.02f
    drawRoundRect(
        color = color,
        topLeft = Offset(center.x - bodyWidth / 2f, bodyTop),
        size = Size(bodyWidth, bodyHeight),
        cornerRadius = CornerRadius(radius * 0.05f),
    )
    val shackle = radius * 0.13f
    drawArc(
        color = color,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(center.x - shackle, bodyTop - shackle),
        size = Size(shackle * 2f, shackle * 2f),
        style = Stroke(width = radius * 0.08f),
    )
}
