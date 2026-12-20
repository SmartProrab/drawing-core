package pro.smartprorab.drawing.geometry

import pro.smartprorab.drawing.model.Contour
import pro.smartprorab.drawing.model.Diagonal
import pro.smartprorab.drawing.model.Point
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Измеренная диагональ для построения: длина между вершинами [from] и [to] (индексы, как у [Contour.points]).
 * Направление не важно: пара упорядочивается (`from < to`).
 */
data class DiagonalLength(val from: Int, val to: Int, val lengthMm: Int)

/**
 * Результат построения по сторонам и диагоналям (drawing-core.md 5.5, как в старом SmartDraw).
 * Длины — целые мм. [maxErrorMm] и [rmsErrorMm] — расхождение введённых размеров с построенным контуром:
 * невязку не распределяем, показываем числом, решает монтажник (порогов нет, как и у построения по углам).
 */
data class DiagonalBuildResult(
    val contour: Contour,
    val maxErrorMm: Double,
    val rmsErrorMm: Double,
    /** Сколько размеров проверено: все стороны и все переданные диагонали. */
    val checkedCount: Int,
)

/**
 * Построить контур по длинам всех сторон и диагоналям (триангуляция, как в web SP).
 *
 * Сторона `i` — от вершины `i` к `i+1`; последняя замыкает контур на `A`. Нужно столько диагоналей, чтобы каждую
 * следующую вершину можно было поставить по двум известным расстояниям (обычно веер из `A`: `AC`, `AD`, …).
 * Начало — [start], сторона `AB` — [startDirectionDeg] (против часовой от оси x); обход получается по часовой.
 * Если диагоналей не хватает, треугольник не сходится или пара не является диагональю — `IllegalArgumentException`.
 * Итоговый контур хранит переданные диагонали; невязка возвращается в [DiagonalBuildResult].
 */
fun buildByDiagonals(
    sideLengthsMm: List<Int>,
    diagonals: List<DiagonalLength>,
    start: Point = Point(0, 0),
    startDirectionDeg: Double = 0.0,
): DiagonalBuildResult {
    val n = sideLengthsMm.size
    require(n >= 3) { "нужно хотя бы 3 стороны" }
    sideLengthsMm.forEachIndexed { i, length ->
        require(length > 0) { "длина стороны $i должна быть > 0: $length" }
    }

    val known = Array(n) { DoubleArray(n) { Double.NaN } }
    for (i in 0 until n) {
        val j = (i + 1) % n
        known[i][j] = sideLengthsMm[i].toDouble()
        known[j][i] = sideLengthsMm[i].toDouble()
    }

    val seen = mutableSetOf<Diagonal>()
    for (d in diagonals) {
        require(isValidDiagonal(n, d.from, d.to)) {
            "не диагональ: ${d.from}–${d.to} (нужны несоседние вершины 0…${n - 1})"
        }
        require(d.lengthMm > 0) { "длина диагонали ${vLabel(d.from)}${vLabel(d.to)} должна быть > 0: ${d.lengthMm}" }
        val pair = diagonal(d.from, d.to)
        require(seen.add(pair)) { "диагональ ${vLabel(pair.from)}${vLabel(pair.to)} указана дважды" }
        known[pair.from][pair.to] = d.lengthMm.toDouble()
        known[pair.to][pair.from] = d.lengthMm.toDouble()
    }

    // A и B — первая сторона по известному направлению.
    val x = DoubleArray(n) { Double.NaN }
    val y = DoubleArray(n) { Double.NaN }
    x[0] = start.x.toDouble()
    y[0] = start.y.toDouble()
    val rad = startDirectionDeg * PI / 180
    x[1] = x[0] + sideLengthsMm[0] * cos(rad)
    y[1] = y[0] + sideLengthsMm[0] * sin(rad)

    val placed = BooleanArray(n)
    placed[0] = true
    placed[1] = true
    val placedList = mutableListOf(0, 1)
    val triangleToleranceMm = 2.0

    while (placedList.size < n) {
        var chosenK = -1
        var chosen: Candidate? = null
        var chosenAnchors = -1
        for (k in 0 until n) {
            if (placed[k]) continue
            val anchors = placedList.filter { known[k][it].isFinite() }
            if (anchors.size < 2) continue

            val allPairs = anchors.flatMapIndexed { ai, p -> anchors.drop(ai + 1).map { q -> p to q } }
            // Сначала только полные треугольники: у опорной пары тоже известна длина.
            val complete = allPairs.filter { known[it.first][it.second].isFinite() }
            if (complete.isEmpty()) continue

            val candidates = mutableListOf<Candidate>()
            for ((p, q) in complete) {
                for ((cx, cy) in circleIntersections(
                    x[p], y[p], known[k][p],
                    x[q], y[q], known[k][q],
                    triangleToleranceMm,
                )) {
                    var score = 0.0
                    for (a in anchors) {
                        val error = hypot(cx - x[a], cy - y[a]) - known[k][a]
                        score += error * error
                    }
                    candidates += Candidate(cx, cy, p, q, score)
                }
            }
            if (candidates.isEmpty()) continue

            val bestScore = candidates.minOf { it.score }
            val nearBest = candidates.filter { it.score <= bestScore + 1e-6 }
            val candidate = nearBest.firstOrNull { isPreferredSide(it, placedList, x, y, placedList.size == 2) }
                ?: nearBest.first()

            val current = chosen
            if (current == null || anchors.size > chosenAnchors ||
                anchors.size == chosenAnchors && candidate.score < current.score
            ) {
                chosenK = k
                chosen = candidate
                chosenAnchors = anchors.size
            }
        }

        require(chosenK >= 0 && chosen != null) {
            "недостаточно диагоналей: нельзя определить положение вершины ${vLabel(placedList.size)}"
        }
        x[chosenK] = chosen.x
        y[chosenK] = chosen.y
        placed[chosenK] = true
        placedList += chosenK
    }

    val rounded = (0 until n).map { Point(x[it].roundToInt(), y[it].roundToInt()) }
    val errors = ArrayList<Double>(n + diagonals.size)
    for (i in 0 until n) {
        val j = (i + 1) % n
        errors += hypot((rounded[j].x - rounded[i].x).toDouble(), (rounded[j].y - rounded[i].y).toDouble()) -
            sideLengthsMm[i]
    }
    for (d in diagonals) {
        val pair = diagonal(d.from, d.to)
        errors += hypot(
            (rounded[pair.to].x - rounded[pair.from].x).toDouble(),
            (rounded[pair.to].y - rounded[pair.from].y).toDouble(),
        ) - d.lengthMm
    }

    val contour = Contour(
        points = rounded,
        diagonals = diagonals.map { diagonal(it.from, it.to) },
    ).normalized()
    return DiagonalBuildResult(
        contour = contour,
        maxErrorMm = errors.maxOfOrNull { abs(it) } ?: 0.0,
        rmsErrorMm = if (errors.isEmpty()) 0.0 else sqrt(errors.sumOf { it * it } / errors.size),
        checkedCount = errors.size,
    )
}

private data class Candidate(val x: Double, val y: Double, val p: Int, val q: Int, val score: Double)

private fun vLabel(index: Int): String = vertexLabel(index)

/** Два пересечения окружностей (центры p, q; радиусы rp, rq); допуск — на округление длин. */
private fun circleIntersections(
    px: Double, py: Double, rp: Double,
    qx: Double, qy: Double, rq: Double,
    tolerance: Double,
): List<Pair<Double, Double>> {
    val dx = qx - px
    val dy = qy - py
    val d = hypot(dx, dy)
    if (d < 1e-9) return emptyList()
    if (d > rp + rq + tolerance || d < abs(rp - rq) - tolerance) return emptyList()
    val a = (rp * rp - rq * rq + d * d) / (2 * d)
    val h2 = max(0.0, rp * rp - a * a)
    val h = sqrt(h2)
    val bx = px + a * dx / d
    val by = py + a * dy / d
    if (h < 1e-9) return listOf(bx to by)
    val rx = -dy / d * h
    val ry = dx / d * h
    return listOf((bx + rx) to (by + ry), (bx - rx) to (by - ry))
}

/**
 * Первая вершина после A–B ставится справа от AB (обход по часовой), следующие — напротив уже построенной
 * части относительно опорной хорды. Это выбирает из двух зеркальных решений внутри помещения.
 */
private fun isPreferredSide(
    candidate: Candidate,
    placed: List<Int>,
    xs: DoubleArray,
    ys: DoubleArray,
    firstTriangle: Boolean,
): Boolean {
    val chordP = if (firstTriangle) 0 else candidate.p
    val chordQ = if (firstTriangle) 1 else candidate.q
    val chordX = xs[chordQ] - xs[chordP]
    val chordY = ys[chordQ] - ys[chordP]
    fun sideOfPoint(px: Double, py: Double): Double =
        chordX * (py - ys[chordP]) - chordY * (px - xs[chordP])

    if (firstTriangle) return sideOfPoint(candidate.x, candidate.y) < -1e-6
    val p = candidate.p
    val q = candidate.q
    val reference = placed.filter { it != p && it != q }
        .maxByOrNull { abs(sideOfPoint(xs[it], ys[it])) }
        ?: return false
    val referenceSide = sideOfPoint(xs[reference], ys[reference])
    if (abs(referenceSide) < 1e-6) return false
    return sideOfPoint(candidate.x, candidate.y) * referenceSide < 0
}
