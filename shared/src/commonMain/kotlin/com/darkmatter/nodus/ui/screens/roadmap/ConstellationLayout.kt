package com.darkmatter.nodus.ui.screens.roadmap

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.darkmatter.nodus.data.model.NodeDto
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Розкладка дерева "сузір'ям" лише для малювання (координати в dp, корінь угорі, вісь Y донизу).
 * Довжина лінії між зірками відповідає годинам вузла (корінь із годин), а напрямок кожної гілки продовжує
 * напрямок батьківської з невеликим відхиленням: дерево загалом тече вниз, але ламано, як справжні сузір'я.
 * Відхилення стабільне (хеш id вузла), тож те саме дерево щоразу має той самий вигляд.
 *
 * Лінії йдуть від зірки до зірки, тому підпис стоїть біля зірки там, де його не перетинає жодна лінія.
 * Кожну нову зірку ставлять лише туди, де її лінія не перетинає інших ліній, зірок і підписів, а сама зірка
 * з підписом нічого не накриває: спершу перебирають кути, і лише коли жоден не підходить, подовжують лінію.
 * Позиції на бекенді не змінюються: додавання й переміщення вузлів і далі рахують у його сітці (NodeEditing).
 */

/** Радіус зірки на полотні (StarRadius у TreeCanvas). */
internal const val LAYOUT_STAR_RADIUS = 22f

/** Лінія закінчується на краю зірки, не заходячи на неї (як drawEdge у TreeCanvas). */
internal const val LAYOUT_EDGE_TRIM = LAYOUT_STAR_RADIUS * 1.15f

/** Половина квадрата, що вміщує зірку разом із сяйвом і кільцем вибору. */
internal const val LAYOUT_STAR_HALF = LAYOUT_STAR_RADIUS * 1.4f

/** Відступ підпису від зірки. */
private const val LABEL_GAP = 6f

/** Найменший проміжок між лініями, зірками й підписами різних вузлів. */
private const val CLEARANCE = 6f

/** Найкоротша лінія: між зірками ще вміщується підпис. */
internal const val MIN_EDGE = 130f

/** Найдовша лінія, щоб великі вузли не розтягували полотно на кілька екранів. */
internal const val MAX_EDGE = 360f

/** Приріст довжини на одиницю кореня з годин: 1 год це MIN_EDGE, 4 год 245 dp, від 9 год MAX_EDGE. */
private const val EDGE_PER_SQRT_HOUR = 115f

/** Розмір підпису, поки його не виміряли (тести, порожня назва). */
internal val DEFAULT_LABEL_SIZE = Size(160f, 20f)

private const val DEG = (PI / 180).toFloat()

/** Наскільки дитина тягнеться назад донизу від напрямку батька: менше значення дає звивистіші гілки. */
private const val HEADING_KEEP = 0.55f

/** Найбільше випадкове відхилення гілки від розрахованого напрямку. */
private const val JITTER = 18f * DEG

/** Кут між сусідніми братами в розкиді і найширший розкид усіх братів. */
private const val SIBLING_STEP = 42f * DEG
private const val MAX_SPREAD = 150f * DEG

/** Бажаний напрямок не виходить за ці межі від "строго вниз"; пошук вільного місця може йти до MAX_ANGLE. */
private const val MAX_PREFERRED = 105f * DEG
private const val MAX_ANGLE = 180f * DEG

/** Лінії з однієї зірки розходяться щонайменше на цей кут, щоб не зливатися. */
private const val MIN_EDGE_ANGLE = 22f * DEG

/** Пошук місця: крок кута і подовження лінії, якщо на точній довжині вільного кута нема. */
private const val ANGLE_STEP = 6f * DEG
private val LENGTH_FACTORS = floatArrayOf(1f, 1.15f, 1.3f, 1.5f, 1.75f, 2f, 2.5f, 3f, 4f, 5f, 6f, 8f)

/** Відстань між окремими деревами (кілька коренів або сироти). */
private const val COMPONENT_GAP = 60f

/**
 * Якщо в тісному дереві хоч одна зірка не знайшла вільного місця, розкладка повторюється з усіма лініями,
 * пропорційно подовженими: співвідношення довжин (години) зберігається, а місця стає більше. Якщо й так тісно,
 * сузір'я розкладається запасним способом (bandLayout), де перетинів не буває за побудовою.
 */
private val RETRY_SCALES = floatArrayOf(1f, 1.5f, 2f)

/** Проміжок між смугами піддерев у запасній розкладці і найбільша випадкова добавка до нього. */
private const val BAND_GAP = 20f
private const val BAND_SLACK = 60f

/** Зірка й підпис вузла в dp. */
internal class StarPlacement(val center: Offset, val label: Rect)

/** Довжина лінії до вузла з [minutes] хвилинами: корінь із годин, обмежений MIN_EDGE..MAX_EDGE. */
internal fun edgeLength(minutes: Int): Float {
    val hours = minutes.coerceAtLeast(0) / 60f
    return (MIN_EDGE + EDGE_PER_SQRT_HOUR * (sqrt(hours) - 1f)).coerceIn(MIN_EDGE, MAX_EDGE)
}

/** Відрізок лінії між зірками [from] і [to], укорочений з обох боків до країв зірок. */
internal fun edgeSegment(from: Offset, to: Offset): Pair<Offset, Offset> {
    val delta = to - from
    val length = delta.getDistance()
    if (length <= LAYOUT_EDGE_TRIM * 2f) return from to from
    val trim = delta / length * LAYOUT_EDGE_TRIM
    return (from + trim) to (to - trim)
}

/** Квадрат зірки з сяйвом. */
internal fun starBox(center: Offset) = Rect(center, LAYOUT_STAR_HALF)

/**
 * Зірки й підписи всіх вузлів [nodes] у dp. [labelSizes] виміряні розміри підписів у dp (без них DEFAULT_LABEL_SIZE).
 * Кілька коренів (сироти, цикл у даних) розкладаються окремими сузір'ями в ряд.
 */
internal fun constellationLayout(nodes: List<NodeDto>, labelSizes: Map<String, Size> = emptyMap()): Map<String, StarPlacement> {
    if (nodes.isEmpty()) return emptyMap()
    val byId = nodes.associateBy { it.id }
    val gridOrder = compareBy<NodeDto>({ it.positionY }, { it.positionX })
    val children = nodes
        .filter { it.parentNodeId != null && it.parentNodeId in byId && it.parentNodeId != it.id }
        .groupBy { it.parentNodeId!! }
        .mapValues { (_, list) -> list.sortedWith(gridOrder) }

    val roots = nodes.filter { it.parentNodeId == null || it.parentNodeId !in byId || it.parentNodeId == it.id }.sortedWith(gridOrder)
    val visited = mutableSetOf<String>()
    val components = mutableListOf<Map<String, StarPlacement>>()
    // Вузли, недосяжні від коренів (цикл у даних), теж стають коренями
    (roots + nodes.sortedWith(gridOrder)).forEach { root ->
        if (root.id !in visited) components += placeComponent(root, children, labelSizes, visited)
    }

    val result = mutableMapOf<String, StarPlacement>()
    var cursor = 0f
    components.forEachIndexed { index, component ->
        val bounds = component.values.map { it.label }.plus(component.values.map { starBox(it.center) }).reduce(Rect::unionWith)
        val shift = Offset(if (index == 0) 0f else cursor + COMPONENT_GAP - bounds.left, 0f)
        component.forEach { (id, p) -> result[id] = StarPlacement(p.center + shift, p.label.translate(shift)) }
        cursor = bounds.right + shift.x
    }
    return result
}

/** Одне сузір'я від [root]: хаотичне, а якщо в ньому лишився конфлікт навіть із довшими лініями, запасне смугами. */
private fun placeComponent(
    root: NodeDto,
    children: Map<String, List<NodeDto>>,
    labelSizes: Map<String, Size>,
    visited: MutableSet<String>,
): Map<String, StarPlacement> {
    for (scale in RETRY_SCALES) {
        val attemptVisited = visited.toMutableSet()
        val constellation = Constellation(children, labelSizes, attemptVisited, scale)
        val placed = constellation.place(root)
        if (!constellation.hadConflict) {
            visited += attemptVisited
            return placed
        }
    }
    val centers = mutableMapOf<String, Offset>()
    bandLayout(root, children, labelSizes, visited).positions.forEach { (id, p) -> centers[id] = p }
    return placeLabels(root, centers, children, labelSizes)
}

/** Піддерево запасної розкладки: центри зірок відносно його кореня і смуга [left]..[right] по горизонталі. */
private class Band(val positions: Map<String, Offset>, val left: Float, val right: Float)

/** Дитина, поставлена під батьком у запасній розкладці. */
private class BandChild(val band: Band, val x: Float, val dy: Float) {
    val absLeft get() = x + band.left
    val absRight get() = x + band.right
}

/**
 * Запасна розкладка без перетинів за побудовою: кожне піддерево займає власну смугу під батьком, смуги братів
 * не перекриваються, а лінія до бічної дитини проходить вище за корені ближчих до центру братів. Проміжки між
 * смугами трохи нерівні (хеш id), довжина лінії за годинами, наскільки дозволяє відступ убік.
 */
private fun bandLayout(node: NodeDto, children: Map<String, List<NodeDto>>, labelSizes: Map<String, Size>, visited: MutableSet<String>): Band {
    visited += node.id
    val half = max(LAYOUT_STAR_HALF, (labelSizes[node.id] ?: DEFAULT_LABEL_SIZE).width / 2f) + BAND_GAP / 2f
    val kids = children[node.id].orEmpty().filter { it.id !in visited }
    visited += kids.map { it.id }
    if (kids.isEmpty()) return Band(mapOf(node.id to Offset.Zero), -half, half)
    val bands = kids.associate { kid -> kid.id to bandLayout(kid, children, labelSizes, visited) }

    val longestFirst = kids.sortedByDescending { edgeLength(it.estimatedMinutes) }
    val center = if (longestFirst.size % 2 == 1) longestFirst.first() else null
    val rest = if (center != null) longestFirst.drop(1) else longestFirst
    val leftSide = rest.filterIndexed { i, _ -> i % 2 == 0 }
    val rightSide = rest.filterIndexed { i, _ -> i % 2 == 1 }

    val placedCenter = center?.let { BandChild(bands.getValue(it.id), 0f, edgeLength(it.estimatedMinutes)) }
    val all = listOfNotNull(placedCenter) +
        placeBandSide(rightSide, bands, placedCenter, sign = 1f) +
        placeBandSide(leftSide, bands, placedCenter, sign = -1f)

    val positions = mutableMapOf(node.id to Offset.Zero)
    all.forEach { child -> child.band.positions.forEach { (id, p) -> positions[id] = Offset(p.x + child.x, p.y + child.dy) } }
    return Band(positions, min(-half, all.minOf { it.absLeft }), max(half, all.maxOf { it.absRight }))
}

private fun placeBandSide(side: List<NodeDto>, bands: Map<String, Band>, center: BandChild?, sign: Float): List<BandChild> {
    // Дзеркальні координати: сторона завжди праворуч; far це край смуги, ближчий до наступних дітей
    class Inner(val far: Float, val top: Float)
    val inner = mutableListOf<Inner>()
    center?.let { inner += Inner(if (sign > 0) it.absRight else -it.absLeft, it.dy - LAYOUT_STAR_HALF - CLEARANCE) }
    return side.map { kid ->
        val band = bands.getValue(kid.id)
        val near = if (sign > 0) band.left else -band.right
        val far = if (sign > 0) band.right else -band.left
        val length = edgeLength(kid.estimatedMinutes)
        val slack = (jitter(kid.id) / JITTER + 1f) * BAND_SLACK / 2f
        var x = (inner.lastOrNull()?.far ?: -BAND_GAP / 2f) + BAND_GAP + slack - near
        // Лінія з центру батька в центр дитини проходить над коренем кожного внутрішнього брата
        inner.forEach { brother -> if (brother.top > 0f && brother.far > 0f) x = max(x, length * brother.far / brother.top) }
        val dy = sqrt(max(length * length - x * x, MIN_EDGE * MIN_EDGE))
        inner += Inner(x + far, dy - LAYOUT_STAR_HALF - CLEARANCE)
        BandChild(band, sign * x, dy)
    }
}

/** Підписи для готових зірок [centers] запасної розкладки: від кореня вглиб, кожен там, де вільно. */
private fun placeLabels(
    root: NodeDto,
    centers: Map<String, Offset>,
    children: Map<String, List<NodeDto>>,
    labelSizes: Map<String, Size>,
): Map<String, StarPlacement> {
    val parentOf = children.flatMap { (parent, kids) -> kids.map { it.id to parent } }.toMap()
    val segments = centers.keys.mapNotNull { id ->
        parentOf[id]?.takeIf { it in centers }?.let { parent -> edgeSegment(centers.getValue(parent), centers.getValue(id)) }
    }
    val stars = centers.mapValues { (_, c) -> starBox(c) }
    val labels = mutableMapOf<String, Rect>()
    val order = ArrayDeque(listOf(root.id))
    val bfs = mutableListOf<String>()
    while (order.isNotEmpty()) {
        val id = order.removeFirst()
        if (id !in centers || id in bfs) continue
        bfs += id
        order.addAll(children[id].orEmpty().map { it.id })
    }
    (bfs + centers.keys.filter { it !in bfs }).forEach { id ->
        val center = centers.getValue(id)
        val size = labelSizes[id] ?: DEFAULT_LABEL_SIZE
        val parent = parentOf[id]?.let { centers[it] }
        val awayRight = parent == null || center.x >= parent.x
        val preferred = if (children[id].isNullOrEmpty()) LEAF_LABEL_ANGLES else BRANCH_LABEL_ANGLES
        val angles = (preferred + ALL_LABEL_ANGLES).distinct().map { if (awayRight) it else 180f - it }
        val candidates = (LABEL_RINGS + FALLBACK_LABEL_RINGS).asSequence().flatMap { ring -> angles.asSequence().map { labelRectAt(center, size, it, ring) } }
        labels[id] = candidates.firstOrNull { rect ->
            val padded = rect.inflate(CLEARANCE)
            !rectTouchesStar(padded, center) &&
                stars.none { (other, box) -> other != id && box.overlaps(padded) } &&
                labels.values.none { it.overlaps(padded) } &&
                segments.none { (a, b) -> segmentHitsRect(a, b, padded) }
        } ?: labelRectAt(center, size, 90f, 0f)
    }
    return centers.mapValues { (id, c) -> StarPlacement(c, labels.getValue(id)) }
}

/**
 * Розставляє одне сузір'я від кореня рівень за рівнем: спершу дітей усіх вузлів одного рівня, потім наступного.
 * Так дерево росте назовні від кореня і гілки не загортаються навколо ще не розставлених братів.
 */
private class Constellation(
    private val children: Map<String, List<NodeDto>>,
    private val labelSizes: Map<String, Size>,
    private val visited: MutableSet<String>,
    private val scale: Float,
) {
    /** Хоч одна зірка стала на місце з перетином чи накладанням (тоді розкладку повторюють із довшими лініями). */
    var hadConflict = false
        private set

    private class Obstacle(val rect: Rect, val owner: String, val isStar: Boolean)
    private class Segment(val a: Offset, val b: Offset, val from: String, val to: String)

    private val placed = LinkedHashMap<String, StarPlacement>()
    private val heading = mutableMapOf<String, Float>()
    private val obstacles = mutableListOf<Obstacle>()
    private val segments = mutableListOf<Segment>()

    fun place(root: NodeDto): Map<String, StarPlacement> {
        visited += root.id
        val label = chooseLabel(root.id, Offset.Zero, parent = null, segment = null) ?: labelRect(root.id, Offset.Zero, 90f, 0f)
        add(root.id, Offset.Zero, label, segment = null)
        heading[root.id] = 0f
        val queue = ArrayDeque(listOf(root))
        while (queue.isNotEmpty()) queue.addAll(placeFamily(queue.removeFirst()))
        return placed
    }

    /** Ставить дітей [parent] і повертає їх (довші гілки першими), щоб далі розставити їхніх дітей. */
    private fun placeFamily(parent: NodeDto): List<NodeDto> {
        val kids = children[parent.id].orEmpty().filter { it.id !in visited }
        if (kids.isEmpty()) return emptyList()
        visited += kids.map { it.id }

        // Найдовші гілки посередині віяла, коротші по черзі ліворуч і праворуч; при рівних годинах лишається порядок сітки
        val longestFirst = kids.sortedByDescending { edgeLength(it.estimatedMinutes) }
        val leftToRight = ArrayDeque<NodeDto>()
        longestFirst.forEachIndexed { i, kid -> if (i % 2 == 1) leftToRight.addFirst(kid) else leftToRight.addLast(kid) }
        val spread = min(MAX_SPREAD, SIBLING_STEP * (kids.size - 1))
        val base = heading.getValue(parent.id) * HEADING_KEEP
        val preferred = leftToRight.mapIndexed { i, kid ->
            val offset = if (kids.size == 1) 0f else -spread / 2f + spread * i / (kids.size - 1)
            kid.id to (base + offset + jitter(kid.id)).coerceIn(-MAX_PREFERRED, MAX_PREFERRED)
        }.toMap()

        // Важливіші (довші) гілки обирають місце першими
        longestFirst.forEach { kid -> placeChild(parent.id, kid, preferred.getValue(kid.id)) }
        return longestFirst
    }

    private fun placeChild(parentId: String, kid: NodeDto, preferred: Float) {
        val from = placed.getValue(parentId).center
        val length = edgeLength(kid.estimatedMinutes) * scale
        for (factor in LENGTH_FACTORS) {
            for (angle in anglesAround(preferred)) {
                val center = from + direction(angle) * (length * factor)
                val (a, b) = edgeSegment(from, center)
                val segment = Segment(a, b, parentId, kid.id)
                if (!starFits(center) || !edgeFits(segment, center)) continue
                val label = chooseLabel(kid.id, center, parent = from, segment = segment) ?: continue
                add(kid.id, center, label, segment)
                heading[kid.id] = angle
                return
            }
        }
        hadConflict = true
        // Запасний варіант для дуже тісних дерев: місце з найменшою кількістю конфліктів
        var best: Triple<Float, Offset, Int>? = null
        for (factor in LENGTH_FACTORS) {
            for (angle in anglesAround(preferred)) {
                val center = from + direction(angle) * (length * factor)
                val (a, b) = edgeSegment(from, center)
                val score = conflicts(Segment(a, b, parentId, kid.id), center)
                if (best == null || score < best.third) best = Triple(angle, center, score)
                if (score == 0) break
            }
        }
        val (angle, center, _) = best!!
        val (a, b) = edgeSegment(from, center)
        val segment = Segment(a, b, parentId, kid.id)
        add(kid.id, center, chooseLabel(kid.id, center, parent = from, segment = segment) ?: labelRect(kid.id, center, 90f, 0f), segment)
        heading[kid.id] = angle
    }

    /** Скільки перетинів і накладань дала б зірка в [center] з лінією [segment]. */
    private fun conflicts(segment: Segment, center: Offset): Int {
        val box = starBox(center).inflate(CLEARANCE)
        val parentCenter = placed.getValue(segment.from).center
        return obstacles.count { it.rect.overlaps(box) } +
            segments.count { segmentHitsRect(it.a, it.b, box) } +
            obstacles.count { !(it.owner == segment.from && it.isStar) && segmentHitsRect(segment.a, segment.b, it.rect.inflate(CLEARANCE)) } +
            segments.count { other ->
                val touchesParent = other.from == segment.from || other.to == segment.from
                !touchesParent && segmentsCross(segment.a, segment.b, other.a, other.b)
            } +
            if (parentCenter == center) 1 else 0
    }

    /** Кути від бажаного назовні по черзі в обидва боки, у межах MAX_ANGLE від "строго вниз". */
    private fun anglesAround(preferred: Float): Sequence<Float> = sequence {
        yield(preferred)
        var step = ANGLE_STEP
        while (step <= 2f * MAX_ANGLE) {
            val right = preferred + step
            val left = preferred - step
            if (abs(right) <= MAX_ANGLE) yield(right)
            if (abs(left) <= MAX_ANGLE) yield(left)
            step += ANGLE_STEP
        }
    }

    /** Зірка не накриває чужих зірок і підписів і не лежить на чужій лінії. */
    private fun starFits(center: Offset): Boolean {
        val box = starBox(center).inflate(CLEARANCE)
        return obstacles.none { it.rect.overlaps(box) } && segments.none { segmentHitsRect(it.a, it.b, box) }
    }

    /**
     * Нова лінія не перетинає інших ліній і не проходить крізь зірки й підписи (крім зірки батька, з якої виходить).
     * Лінії, що сходяться в зірці батька, розходяться щонайменше на MIN_EDGE_ANGLE.
     */
    private fun edgeFits(segment: Segment, center: Offset): Boolean {
        if (obstacles.any { !(it.owner == segment.from && it.isStar) && segmentHitsRect(segment.a, segment.b, it.rect.inflate(CLEARANCE)) }) {
            return false
        }
        val angle = angleOf(center - placed.getValue(segment.from).center)
        return segments.none { other ->
            val touchesParent = other.from == segment.from || other.to == segment.from
            if (touchesParent) {
                val otherCenter = placed.getValue(if (other.from == segment.from) other.to else other.from).center
                angleBetween(angle, angleOf(otherCenter - placed.getValue(segment.from).center)) < MIN_EDGE_ANGLE
            } else {
                segmentsCross(segment.a, segment.b, other.a, other.b)
            }
        }
    }

    /**
     * Місце підпису біля зірки, яке не перетинає жодна лінія і яке нічого не накриває. Підпис ставиться в одному
     * з 16 напрямків навколо зірки, у двох кільцях. Для листа спершу під зіркою, для вузла з дітьми спершу збоку,
     * на боці, протилежному батькові (лінії до дітей ідуть переважно вниз).
     */
    private fun chooseLabel(id: String, center: Offset, parent: Offset?, segment: Segment?): Rect? {
        val awayRight = parent == null || center.x >= parent.x
        val isLeaf = children[id].orEmpty().all { it.id in visited }
        val preferred = if (isLeaf) LEAF_LABEL_ANGLES else BRANCH_LABEL_ANGLES
        // Кути в градусах для підпису праворуч від батька (0 праворуч, 90 донизу); для лівого боку дзеркально
        val angles = (preferred + ALL_LABEL_ANGLES).distinct().map { if (awayRight) it else 180f - it }
        return LABEL_RINGS.asSequence()
            .flatMap { ring -> angles.asSequence().map { labelRect(id, center, it, ring) } }
            .firstOrNull { rect ->
                val padded = rect.inflate(CLEARANCE)
                !rectTouchesStar(padded, center) &&
                    obstacles.none { it.rect.overlaps(padded) } &&
                    segments.none { segmentHitsRect(it.a, it.b, padded) } &&
                    (segment == null || !segmentHitsRect(segment.a, segment.b, padded))
            }
    }

    private fun labelRect(id: String, center: Offset, degrees: Float, ring: Float): Rect =
        labelRectAt(center, labelSizes[id] ?: DEFAULT_LABEL_SIZE, degrees, ring)

    private fun add(id: String, center: Offset, label: Rect, segment: Segment?) {
        placed[id] = StarPlacement(center, label)
        obstacles += Obstacle(starBox(center), id, isStar = true)
        obstacles += Obstacle(label, id, isStar = false)
        segment?.let { segments += it }
    }
}

/** Напрямки підпису (градуси, 0 праворуч, 90 донизу) для листа: спершу під зіркою, потім навскіс і вбік. */
private val LEAF_LABEL_ANGLES = listOf(90f, 60f, 120f, 30f, 150f, 0f, 180f)

/** Для вузла з дітьми: спершу вбік від батька, бо лінії до дітей ідуть донизу. */
private val BRANCH_LABEL_ANGLES = listOf(0f, -30f, 30f, -60f, 180f, -150f, -90f, 150f, -120f)

private val ALL_LABEL_ANGLES = List(16) { it * 22.5f }

/** Відступ підпису від краю зірки: спершу впритул, потім далі, якщо поруч тісно. */
private val LABEL_RINGS = floatArrayOf(0f, 18f, 40f)

/** Ще дальші кільця для запасної розкладки, де зірки вже стоять і підпис мусить знайти місце. */
private val FALLBACK_LABEL_RINGS = floatArrayOf(80f, 140f, 220f)

/** Підпис розміру [size] у напрямку [degrees] від зірки на відстані [ring] від її краю: ближчий до зірки бік прямокутника торкається кільця. */
private fun labelRectAt(center: Offset, size: Size, degrees: Float, ring: Float): Rect {
    val ux = cos(degrees * DEG)
    val uy = sin(degrees * DEG)
    val reach = LAYOUT_STAR_RADIUS + LABEL_GAP + ring
    val labelCenter = Offset(center.x + ux * (reach + size.width / 2f * abs(ux)), center.y + uy * (reach + size.height / 2f * abs(uy)))
    return Rect(Offset(labelCenter.x - size.width / 2f, labelCenter.y - size.height / 2f), size)
}

/** Чи заходить прямокутник на коло зірки. */
private fun rectTouchesStar(rect: Rect, center: Offset): Boolean {
    val nearest = Offset(center.x.coerceIn(rect.left, rect.right), center.y.coerceIn(rect.top, rect.bottom))
    return (nearest - center).getDistance() < LAYOUT_STAR_RADIUS
}

/** Одиничний вектор для кута від "строго вниз" (додатний кут праворуч). */
private fun direction(angle: Float) = Offset(sin(angle), cos(angle))

private fun angleOf(v: Offset): Float = atan2(v.x, v.y)

private fun angleBetween(a: Float, b: Float): Float {
    val diff = abs(a - b) % (2f * PI.toFloat())
    return min(diff, 2f * PI.toFloat() - diff)
}

/** Стабільне відхилення в межах ±JITTER з id вузла (FNV-1a, однаковий на всіх платформах). */
private fun jitter(id: String): Float {
    var hash = 0x811C9DC5.toInt()
    id.forEach { hash = (hash xor it.code) * 0x01000193 }
    val unit = ((hash ushr 8) and 0xFFFF) / 65535f
    return (unit * 2f - 1f) * JITTER
}

/** Чи перетинаються відрізки (дотик кінцями не рахується). */
internal fun segmentsCross(p1: Offset, p2: Offset, q1: Offset, q2: Offset): Boolean {
    fun cross(o: Offset, a: Offset, b: Offset) = (a.x - o.x) * (b.y - o.y) - (a.y - o.y) * (b.x - o.x)
    val d1 = cross(q1, q2, p1)
    val d2 = cross(q1, q2, p2)
    val d3 = cross(p1, p2, q1)
    val d4 = cross(p1, p2, q2)
    return ((d1 > 0f && d2 < 0f) || (d1 < 0f && d2 > 0f)) && ((d3 > 0f && d4 < 0f) || (d3 < 0f && d4 > 0f))
}

/** Чи проходить відрізок крізь прямокутник (відсікання Ліанга-Барскі). */
internal fun segmentHitsRect(a: Offset, b: Offset, rect: Rect): Boolean {
    if (rect.contains(a) || rect.contains(b)) return true
    var t0 = 0f
    var t1 = 1f
    val dx = b.x - a.x
    val dy = b.y - a.y
    val checks = arrayOf(-dx to a.x - rect.left, dx to rect.right - a.x, -dy to a.y - rect.top, dy to rect.bottom - a.y)
    for ((p, q) in checks) {
        if (p == 0f) {
            if (q < 0f) return false
        } else {
            val t = q / p
            if (p < 0f) t0 = max(t0, t) else t1 = min(t1, t)
            if (t0 > t1) return false
        }
    }
    return true
}

/** Найменший прямокутник, що вміщує обидва. */
internal fun Rect.unionWith(other: Rect) =
    Rect(min(left, other.left), min(top, other.top), max(right, other.right), max(bottom, other.bottom))
