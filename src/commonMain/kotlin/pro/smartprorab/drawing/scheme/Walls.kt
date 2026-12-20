package pro.smartprorab.drawing.scheme

import pro.smartprorab.drawing.model.Point
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Проекция точки [at] на ближайшую стену [side] и расстояние до неё — привязка проёма. */
data class WallSnap(val side: Int, val at: Point, val distMm: Double)

/** Единичная нормаль стороны [side], повёрнутая к точке [to]; `null` — сторона вырожденная. */
private fun normalToward(contour: List<Point>, side: Int, to: Point): PointF? {
    val a = contour[side]
    val b = contour[(side + 1) % contour.size]
    val length = hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble())
    if (length < 1e-6) return null
    var nx = -(b.y - a.y) / length
    var ny = (b.x - a.x) / length
    val dx = to.x - a.x
    val dy = to.y - a.y
    if (nx * dx + ny * dy < 0) {
        nx = -nx
        ny = -ny
    }
    return PointF(nx, ny)
}

private data class PointF(val x: Double, val y: Double)

/** Расстояние от точки до прямой, на которой лежит стена [side], мм. */
fun distanceToWall(contour: List<Point>, side: Int, p: Point): Double {
    val a = contour[side]
    val n = normalToward(contour, side, p) ?: return Double.POSITIVE_INFINITY
    return abs(n.x * (p.x - a.x) + n.y * (p.y - a.y))
}

/**
 * Две ближайшие непараллельные стены к точке [p]: ближайшая — первая, вторая — ближайшая из стен,
 * не параллельных первой (порог `|sin| > 0.2`). Нужны для привязки светильника/люстры к стенам.
 */
fun nearestWalls(contour: List<Point>, p: Point): List<WallDistance> {
    val n = contour.size
    if (n < 3) return emptyList()
    val distance = contour.indices
        .map { side -> WallDistance(side, distanceToWall(contour, side, p).roundToInt()) }
        .filter { distanceToWall(contour, it.side, p).isFinite() }
        .sortedBy { it.distMm }
    val first = distance.firstOrNull() ?: return emptyList()
    val direction = { side: Int ->
        val a = contour[side]
        val b = contour[(side + 1) % n]
        val length = hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble())
        if (length == 0.0) 0.0 to 0.0
        else (b.x - a.x) / length to (b.y - a.y) / length
    }
    val d0 = direction(first.side)
    val second = distance.firstOrNull { w ->
        val d = direction(w.side)
        abs(d0.first * d.second - d0.second * d.first) > 0.2
    }
    return listOfNotNull(first, second)
}

/**
 * Точка на расстояниях [walls] до двух стен: пересечение прямых, смещённых в сторону [near] (текущего положения).
 * `null` — стен меньше двух, они параллельны или вырождены.
 */
fun positionFromWalls(
    contour: List<Point>,
    walls: List<WallDistance>,
    near: Point,
): Point? {
    if (walls.size < 2) return null
    val rows = mutableListOf<Pair<PointF, Double>>()
    for (w in walls) {
        val n = normalToward(contour, w.side, near) ?: return null
        val a = contour[w.side]
        rows += n to (n.x * a.x + n.y * a.y + w.distMm)
    }
    val (n1, c1) = rows[0]
    val (n2, c2) = rows[1]
    val det = n1.x * n2.y - n1.y * n2.x
    if (abs(det) < 1e-6) return null
    return Point(
        ((c1 * n2.y - n1.y * c2) / det).roundToInt(),
        ((n1.x * c2 - c1 * n2.x) / det).roundToInt(),
    )
}

/** Основание перпендикуляра из [p] на стену [side] — куда тянется размерная линия до стены. */
fun footOnWall(contour: List<Point>, side: Int, p: Point): Point {
    val a = contour[side]
    val n = normalToward(contour, side, p) ?: return a
    val t = n.x * (p.x - a.x) + n.y * (p.y - a.y)
    return Point((p.x - n.x * t).roundToInt(), (p.y - n.y * t).roundToInt())
}

/** Ближайшая сторона контура к [p] и проекция [p] на неё (в пределах стороны). `null` — нет сторон. */
fun snapToWall(contour: List<Point>, p: Point): WallSnap? {
    val snap = snapToWall(contour, p.x.toDouble(), p.y.toDouble()) ?: return null
    return WallSnap(snap.side, Point(snap.x.roundToInt(), snap.y.roundToInt()), snap.distMm)
}

/** Привязка точки с дробными координатами: середина проёма считается без потери точности. */
internal fun snapToWall(contour: List<Point>, x: Double, y: Double): WallSnapD? {
    if (contour.isEmpty()) return null
    var bestSide = -1
    var bestX = 0.0
    var bestY = 0.0
    var bestDist = Double.POSITIVE_INFINITY
    contour.indices.forEach { side ->
        val a = contour[side]
        val b = contour[(side + 1) % contour.size]
        val vx = (b.x - a.x).toDouble()
        val vy = (b.y - a.y).toDouble()
        val length2 = vx * vx + vy * vy
        if (length2 >= 1e-6) {
            val t = (((x - a.x) * vx + (y - a.y) * vy) / length2).coerceIn(0.0, 1.0)
            val atX = a.x + vx * t
            val atY = a.y + vy * t
            val dist = hypot(x - atX, y - atY)
            if (dist < bestDist) {
                bestSide = side
                bestX = atX
                bestY = atY
                bestDist = dist
            }
        }
    }
    if (bestSide < 0) return null
    return WallSnapD(bestSide, bestX, bestY, bestDist)
}

internal data class WallSnapD(val side: Int, val x: Double, val y: Double, val distMm: Double)
