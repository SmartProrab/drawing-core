package pro.smartprorab.drawing.edit

import pro.smartprorab.drawing.geometry.diagonal
import pro.smartprorab.drawing.geometry.isValidDiagonal
import pro.smartprorab.drawing.model.Contour
import pro.smartprorab.drawing.model.Curve
import pro.smartprorab.drawing.model.DrawingLimits
import pro.smartprorab.drawing.model.Point
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt

fun Contour.moveVertex(i: Int, xMm: Double, yMm: Double, snap: SnapOptions = SnapOptions()): MoveResult {
    require(i in points.indices) { "нет вершины $i" }
    if (!snap.enabled) return MoveResult(withPoint(i, Point(xMm.roundToInt(), yMm.roundToInt())), emptySet())

    val n = points.size
    val prev = points[(i - 1 + n) % n]
    val next = points[(i + 1) % n]
    val snaps = mutableSetOf<Snap>()

    // ортогональность: по каждой оси — сосед с меньшим отклонением
    var x: Double? = null
    var y: Double? = null
    if (snap.orthoToleranceDeg > 0 && n >= 2) {
        val candidates = listOf(
            Triple(prev, Snap.PREV_HORIZONTAL, Snap.PREV_VERTICAL),
            Triple(next, Snap.NEXT_HORIZONTAL, Snap.NEXT_VERTICAL)
        )
        var bestH = Double.MAX_VALUE
        var bestV = Double.MAX_VALUE
        var snapH: Snap? = null
        var snapV: Snap? = null
        for ((p, h, v) in candidates) {
            val dx = abs(xMm - p.x)
            val dy = abs(yMm - p.y)
            if (dx == 0.0 && dy == 0.0) continue
            val fromHorizontal = atan2(dy, dx) * 180 / PI // // 0…90
            val fromVertical = 90 - fromHorizontal
            if (fromHorizontal < snap.orthoToleranceDeg && fromHorizontal < bestH) {
                bestH = fromHorizontal
                y = p.y.toDouble()
                snapH = h
            }
            if (fromVertical < snap.orthoToleranceDeg && fromVertical < bestV) {
                bestV = fromVertical
                x = p.x.toDouble()
                snapV = v
            }
        }
        snapH?.let(snaps::add)
        snapV?.let(snaps::add)

    }

    // сетка — только для осей, не выровненных по соседу
    val grid = snap.gridMm
    if (grid > 0 && (x == null || y == null)) {
        if (x == null) x = (xMm / grid).roundToInt() * grid.toDouble()
        if (y == null) y = (yMm / grid).roundToInt() * grid.toDouble()
        snaps += Snap.GRID

    }

    val point = Point((x ?: xMm).roundToInt(), (y ?: yMm).roundToInt())
    return MoveResult(withPoint(i, point), snaps)
}

/** Новая вершина на стороне [side] (от вершины side к следующей), в доле [t] её длины. */
fun Contour.insertVertex(side: Int, t: Double = 0.5): Contour {
    require(side in points.indices) { "нет стороны $side" }
    require(t > 0 && t < 1) { "t вне (0; 1): $t" }
    require(points.size < DrawingLimits.MAX_POINTS) { "больше ${DrawingLimits.MAX_POINTS} вершин" }
    require(curves.none { it.from == side }) { "нельзя вставить вершину на кривую сторону — сначала уберите кривую" }
    val a = points[side]
    val b = points[(side + 1) % points.size]
    val p = Point(
        (a.x + (b.x - a.x) * t).roundToInt(),
        (a.y + (b.y - a.y) * t).roundToInt()
    )
    val insertedAt = side + 1
    // Старые вершины после вставленной сдвигаются на одну; сама диагональ на новую вершину не ссылается.
    val moved = diagonals.map { d ->
        diagonal(
            if (d.from >= insertedAt) d.from + 1 else d.from,
            if (d.to >= insertedAt) d.to + 1 else d.to,
        )
    }
    val movedCurves = curves.mapNotNull { c ->
        val from = if (c.from >= insertedAt) c.from + 1 else c.from
        val to = if (c.to >= insertedAt) c.to + 1 else c.to
        if (to == (from + 1) % (points.size + 1)) Curve(from, to, c.sagittaMm) else null
    }
    return copy(
        points = points.toMutableList().apply { add(insertedAt, p) },
        diagonals = moved,
        curves = movedCurves,
    )
}

/** `null` — удалять нельзя: останется меньше [DrawingLimits.MIN_POINTS] вершин. */
fun Contour.deleteVertex(i: Int): Contour? {
    require(i in points.indices) { "нет вершины $i" }
    if (points.size <= DrawingLimits.MIN_POINTS) return null
    val remaining = points.size - 1
    val kept = diagonals.mapNotNull { d ->
        if (d.from == i || d.to == i) return@mapNotNull null
        val from = if (d.from > i) d.from - 1 else d.from
        val to = if (d.to > i) d.to - 1 else d.to
        // Диагональ, ставшая стороной после удаления вершины, больше не диагональ.
        if (isValidDiagonal(remaining, from, to)) diagonal(from, to) else null
    }
    val keptCurves = curves.mapNotNull { c ->
        if (c.from == i || c.to == i) return@mapNotNull null
        val from = if (c.from > i) c.from - 1 else c.from
        val to = if (c.to > i) c.to - 1 else c.to
        if (to == (from + 1) % remaining) Curve(from, to, c.sagittaMm) else null
    }
    return copy(points = points.filterIndexed { k, _ -> k != i }, diagonals = kept, curves = keptCurves)
}

fun Contour.translate(dxMm: Int, dyMm: Int): Contour =
    copy(points = points.map { Point(it.x + dxMm, it.y + dyMm) })

private fun Contour.withPoint(i: Int, p: Point): Contour =
    copy(points = points.toMutableList().apply { set(i, p) })
