package pro.smartprorab.drawing.edit

import pro.smartprorab.drawing.model.DrawingLimits
import pro.smartprorab.drawing.model.Point
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Упрощение свободного штриха (палец/мышь) до контура-многоугольника: алгоритм Рамера — Дугласа — Пекера.
 *
 * Возвращает вершины в порядке штриха, без подряд идущих повторов и без замыкающей точки, равной первой
 * (замыкание контура неявное). Точность [toleranceMm] — максимальное отклонение выброшенной точки от
 * хорды, мм. Результат может быть короче трёх вершин (например, почти прямая линия) — тогда контур ещё не
 * готов, вызывающий клиент просит нарисовать его заново. [maxPoints] ограничивает число вершин: если
 * после упрощения их больше, допуск увеличивается, пока не уложимся (но не меньше исходного).
 */
fun simplifyStroke(
    points: List<Point>,
    toleranceMm: Int = 80,
    maxPoints: Int = DrawingLimits.MAX_POINTS,
): List<Point> {
    require(toleranceMm >= 0) { "допуск не может быть отрицательным: $toleranceMm" }
    require(maxPoints >= 3) { "нужно хотя бы 3 вершины: $maxPoints" }

    // Убрать подряд идущие повторы.
    val clean = ArrayList<Point>(points.size)
    for (p in points) if (clean.isEmpty() || clean.last() != p) clean.add(p)
    if (clean.size <= 2) return clean

    // Замкнутый штрих (палец вернулся к началу): упрощаем кольцо с первой точкой на обоих концах,
    // иначе последний отрезок «срезает» угол и даёт лишнюю вершину. В результат замыкающая не входит.
    val first = clean.first()
    val last = clean.last()
    val closed = last == first || hypot((last.x - first.x).toDouble(), (last.y - first.y).toDouble()) <= toleranceMm
    val work = if (closed && last != first) clean + first else clean

    var tolerance = toleranceMm.toDouble()
    var simplified = rdp(work, tolerance)
    var guard = 0
    while (simplified.size > maxPoints && guard++ < 8) {
        tolerance = maxOf(tolerance * 1.6, tolerance + 1.0)
        simplified = rdp(work, tolerance)
    }
    // Если допуск 0 всё равно оставил больше maxPoints (редкая ломаная с сотнями изломов) — режем по индексам.
    if (simplified.size > maxPoints) {
        val step = (simplified.size - 1).toDouble() / (maxPoints - 1)
        simplified = (0 until maxPoints).map { i -> simplified[(i * step).toInt().coerceAtMost(simplified.lastIndex)] }
    }
    if (simplified.size > 1 && simplified.last() == simplified.first()) simplified = simplified.dropLast(1)
    return simplified
}

/** Рамер — Дуглас — Пекер для открытой ломаной: концы всегда сохраняются. */
private fun rdp(points: List<Point>, toleranceMm: Double): List<Point> {
    if (points.size <= 2 || toleranceMm <= 0.0) return points.toList()
    val keep = BooleanArray(points.size)
    keep[0] = true
    keep[points.lastIndex] = true
    val stack = ArrayDeque<Pair<Int, Int>>()
    stack.addLast(0 to points.lastIndex)
    while (stack.isNotEmpty()) {
        val (first, last) = stack.removeLast()
        if (last <= first + 1) continue
        var far = -1
        var maxDistance = -1.0
        for (i in first + 1 until last) {
            val d = pointToSegmentDistance(points[i], points[first], points[last])
            if (d > maxDistance) {
                maxDistance = d
                far = i
            }
        }
        if (far >= 0 && maxDistance > toleranceMm) {
            keep[far] = true
            stack.addLast(first to far)
            stack.addLast(far to last)
        }
    }
    return points.filterIndexed { i, _ -> keep[i] }
}

private fun pointToSegmentDistance(p: Point, a: Point, b: Point): Double {
    val dx = (b.x - a.x).toDouble()
    val dy = (b.y - a.y).toDouble()
    val len2 = dx * dx + dy * dy
    if (len2 == 0.0) return hypot((p.x - a.x).toDouble(), (p.y - a.y).toDouble())
    val t = (((p.x - a.x) * dx + (p.y - a.y) * dy) / len2).coerceIn(0.0, 1.0)
    val px = a.x + t * dx
    val py = a.y + t * dy
    return hypot(p.x - px, p.y - py)
}
