package pro.smartprorab.drawing.geometry

import pro.smartprorab.drawing.model.Contour
import pro.smartprorab.drawing.model.Curve
import pro.smartprorab.drawing.model.DrawingLimits
import pro.smartprorab.drawing.model.Point
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

/** Кривая для отрисовки: сторона, подпись, стрелка, длина дуги и радиус (мм, округлены). */
data class CurveRow(
    val from: Int,
    val to: Int,
    val label: String,
    val sagittaMm: Int,
    val lengthMm: Int,
    val radiusMm: Int,
)

/** Геометрия дуги между [a] и [b] со знаком стрелки [sagittaMm] (плюс — влево от a→b). */
internal data class ArcGeometry(
    val chordMm: Double,
    val radiusMm: Double,
    val angleRad: Double,
    val lengthMm: Double,
    val segmentAreaMm2: Double,
)

/** Допустимая кривая: сторона соседняя по направлению обхода, стрелка ненулевая и в пределах чертежа. */
fun isValidCurve(pointsSize: Int, from: Int, to: Int, sagittaMm: Int): Boolean {
    if (pointsSize < 3) return false
    if (from !in 0 until pointsSize || to != (from + 1) % pointsSize) return false
    if (sagittaMm == 0) return false
    return abs(sagittaMm.toLong()) <= DrawingLimits.MAX_COORDINATE_MM
}

fun isValidCurve(pointsSize: Int, curve: Curve): Boolean =
    isValidCurve(pointsSize, curve.from, curve.to, curve.sagittaMm)

fun Contour.isValidCurve(value: Curve): Boolean = isValidCurve(points.size, value)

/** Кривая на стороне [side] (от вершины side к следующей); невалидные и дубли пропускаются. */
fun Contour.curveOn(side: Int): Curve? = curves.firstOrNull { it.from == side && isValidCurve(it) }

/** Геометрия дуги; `null` — нулевая стрелка, нулевая хорда или кривая не на этой стороне. */
internal fun arcGeometry(a: Point, b: Point, sagittaMm: Int): ArcGeometry? {
    if (sagittaMm == 0) return null
    val chord = hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble())
    if (chord <= 0.0) return null
    val s = abs(sagittaMm.toDouble())
    val radius = (chord * chord / 4.0 + s * s) / (2.0 * s)
    val angle = 4.0 * kotlin.math.atan(2.0 * s / chord)
    val segmentArea = radius * radius / 2.0 * (angle - sin(angle))
    return ArcGeometry(chord, radius, angle, radius * angle, segmentArea)
}

/** Стрелка и длина дуги для стороны; `null` — сторона прямая. */
private fun Contour.arcFor(side: Int): ArcGeometry? {
    val c = curveOn(side) ?: return null
    return arcGeometry(points[side], points[(side + 1) % points.size], c.sagittaMm)
}

/**
 * Длина кривой дуги от [a] к [b] со стрелкой [sagittaMm] (плюс — влево от a→b).
 * Возвращает точки дуги от `a` до `b` включительно; для прямой/вырожденной — отрезок из двух точек.
 * [segments] — число сегментов ломаной (минимум 2); вызывающий сам выбирает точность.
 */
fun curvePolyline(a: Point, b: Point, sagittaMm: Int, segments: Int = 16): List<Point> {
    val count = segments.coerceAtLeast(2)
    val g = arcGeometry(a, b, sagittaMm) ?: return listOf(a, b)
    val chordAngle = atan2((b.y - a.y).toDouble(), (b.x - a.x).toDouble())
    val nx = -sin(chordAngle)
    val ny = cos(chordAngle)
    val mx = (a.x + b.x) / 2.0
    val my = (a.y + b.y) / 2.0
    val s = sagittaMm.toDouble()
    val sign = sign(s)
    // Центр окружности: для малой дуги — напротив выгиба, для большой (>180°) — с той же стороны.
    val offset = s - sign * g.radiusMm
    val cx = mx + nx * offset
    val cy = my + ny * offset
    val start = atan2(a.y - cy, a.x - cx)
    val sweep = -sign * g.angleRad
    return List(count + 1) { i ->
        if (i == 0) a
        else if (i == count) b
        else {
            val angle = start + sweep * i / count
            Point((cx + g.radiusMm * cos(angle)).roundToInt(), (cy + g.radiusMm * sin(angle)).roundToInt())
        }
    }
}

/** Ломаная контура с учётом кривых: прямые стороны — отрезки, кривые — выборка по 15° (не больше 48). */
fun Contour.outlinePoints(): List<Point> {
    if (curves.isEmpty()) return points
    val n = points.size
    if (n < 2) return points
    val out = ArrayList<Point>(n * 2)
    for (i in 0 until n) {
        val a = points[i]
        val b = points[(i + 1) % n]
        out += a
        val c = curveOn(i)
        if (c != null) {
            val g = arcGeometry(a, b, c.sagittaMm)
            if (g != null) {
                val segments = ceil(g.angleRad / (PI / 12.0)).toInt().coerceIn(4, 48)
                val sampled = curvePolyline(a, b, c.sagittaMm, segments)
                out += sampled.subList(1, sampled.size - 1)
            }
        }
    }
    return out
}

/** Все выбранные кривые для отрисовки; невалидные пропускаются (их покажет `validate()`). */
fun Contour.curveRows(): List<CurveRow> = curves.mapNotNull { c ->
    if (!isValidCurve(c)) return@mapNotNull null
    val g = arcGeometry(points[c.from], points[c.to], c.sagittaMm) ?: return@mapNotNull null
    CurveRow(
        from = c.from,
        to = c.to,
        label = vertexLabel(c.from) + vertexLabel(c.to),
        sagittaMm = c.sagittaMm,
        lengthMm = g.lengthMm.roundToInt(),
        radiusMm = g.radiusMm.roundToInt(),
    )
}

/** Добавить/заменить кривую стороны [from] → [to]. Недопустимая пара или нулевая стрелка — без изменений. */
fun Contour.withCurve(from: Int, to: Int, sagittaMm: Int): Contour {
    if (!isValidCurve(points.size, from, to, sagittaMm)) return this
    val value = Curve(from, to, sagittaMm)
    return copy(curves = curves.filterNot { it.from == from && it.to == to } + value)
}

/** Убрать кривую со стороны [from] → [to]; отсутствующая — без изменений. */
fun Contour.withoutCurve(from: Int, to: Int): Contour =
    copy(curves = curves.filterNot { it.from == from && it.to == to })

/** Убрать кривую со стороны [side] (индекс начальной вершины). */
fun Contour.withoutCurve(side: Int): Contour = copy(curves = curves.filterNot { it.from == side })

/** Стрелка стороны: `0` — убрать кривую (сторона снова прямая). */
fun Contour.setCurveSagitta(from: Int, to: Int, sagittaMm: Int): Contour =
    if (sagittaMm == 0) withoutCurve(from, to) else withCurve(from, to, sagittaMm)

/** Подпись кривой стороны: `AB`. */
fun Curve.label(): String = vertexLabel(from) + vertexLabel(to)
