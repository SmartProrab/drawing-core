package pro.smartprorab.drawing.scheme

import pro.smartprorab.drawing.model.Point
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Сколько точек нужно, чтобы элемент формы [shape] считался готовым. */
fun minPoints(shape: ElementShape): Int = when (shape) {
    ElementShape.POINT -> 1
    ElementShape.LINE -> 2
    ElementShape.AREA -> 3
}

/** Сколько точек допустимо у элемента формы [shape] (как в smart_3: точка — одна, ломаная и контур — до 200). */
fun maxPoints(shape: ElementShape): Int = when (shape) {
    ElementShape.POINT -> 1
    ElementShape.LINE, ElementShape.AREA -> 200
}

/**
 * Значение элемента для метрики: штука — 1, ломаная — длина в метрах, контур — площадь в м².
 * Точки — в мм; результат не округляется, формат для показа — [formatCount].
 */
fun elementValue(points: List<Point>, shape: ElementShape): Double = when (shape) {
    ElementShape.POINT -> 1.0
    ElementShape.LINE -> {
        var mm = 0.0
        for (i in 1 until points.size) {
            mm += hypot((points[i].x - points[i - 1].x).toDouble(), (points[i].y - points[i - 1].y).toDouble())
        }
        mm / 1_000.0
    }
    ElementShape.AREA -> {
        var twice = 0L
        for (i in points.indices) {
            val a = points[i]
            val b = points[(i + 1) % points.size]
            twice += a.x.toLong() * b.y - b.x.toLong() * a.y
        }
        abs(twice) / 2.0 / 1_000_000.0
    }
}

fun SchemeElement.value(shape: ElementShape): Double = elementValue(points, shape)

/** Количество в метрике: штуки — целое, метры и м² — с одним знаком после запятой. */
fun formatCount(value: Double, shape: ElementShape): String =
    if (shape == ElementShape.POINT) value.roundToInt().toString()
    else {
        val tenths = (value * 10).roundToInt()
        "${tenths / 10},${abs(tenths % 10)}"
    }

/**
 * Счёт элементов по типам: штуки, длина ломаной (м) или площадь контура (м²).
 * Неизвестный код типа пропускается — его проверяет [validateElement].
 */
fun countElements(
    elements: List<SchemeElement>,
    types: List<ElementType>,
): Map<String, Double> {
    val byCode = types.associateBy { it.code }
    val sums = linkedMapOf<String, Double>()
    for (element in elements) {
        val type = byCode[element.type] ?: continue
        sums[element.type] = (sums[element.type] ?: 0.0) + elementValue(element.points, type.shape)
    }
    return sums
}

/** Длина проёма в мм. */
fun SchemeOpening.lengthMm(): Int {
    if (points.size < 2) return 0
    return hypot((points[1].x - points[0].x).toDouble(), (points[1].y - points[0].y).toDouble()).roundToInt()
}

/** Положение проёма на стене: сторона, длина стены, отступ от её начала и ширина, мм. */
data class OpeningPlacement(
    val side: Int,
    val lenMm: Int,
    val offsetMm: Int,
    val widthMm: Int,
)

/**
 * Найти стену проёма и его положение на ней: середина отрезка проецируется на ближайшую стену,
 * отступ и ширина — вдоль стороны. `null` — проём не отрезок или стен нет.
 */
fun openingPlacement(contour: List<Point>, opening: SchemeOpening): OpeningPlacement? {
    if (opening.points.size != 2 || contour.size < 3) return null
    val midX = (opening.points[0].x + opening.points[1].x) / 2.0
    val midY = (opening.points[0].y + opening.points[1].y) / 2.0
    val snap = snapToWall(contour, midX, midY) ?: return null
    val a = contour[snap.side]
    val b = contour[(snap.side + 1) % contour.size]
    val len = hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble())
    if (len < 1e-6) return null
    val dirX = (b.x - a.x) / len
    val dirY = (b.y - a.y) / len
    val along = { p: Point -> (p.x - a.x) * dirX + (p.y - a.y) * dirY }
    val t0 = minOf(along(opening.points[0]), along(opening.points[1]))
    val t1 = maxOf(along(opening.points[0]), along(opening.points[1]))
    return OpeningPlacement(
        side = snap.side,
        lenMm = len.roundToInt(),
        offsetMm = t0.roundToInt(),
        widthMm = (t1 - t0).roundToInt(),
    )
}

/**
 * Поставить проём на стену [side] с отступом [offsetMm] от её начала и шириной [widthMm].
 * Ширина не меньше [MIN_OPENING_MM], концы не выходят за стену. Слишком короткая стена — без изменений.
 */
fun placeOpening(
    contour: List<Point>,
    opening: SchemeOpening,
    side: Int,
    offsetMm: Int,
    widthMm: Int,
): SchemeOpening {
    val points = openingPoints(contour, side, offsetMm, widthMm)
    return if (points == null) opening else opening.copy(points = points)
}

/** Точки проёма на стороне [side]: отступ и ширина ограничены длиной стены, ширина — не меньше 300 мм. */
fun openingPoints(contour: List<Point>, side: Int, offsetMm: Int, widthMm: Int): List<Point>? {
    if (side !in contour.indices) return null
    val a = contour[side]
    val b = contour[(side + 1) % contour.size]
    val len = hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble())
    if (len < MIN_OPENING_MM) return null
    val width = maxOf(MIN_OPENING_MM.toDouble(), minOf(widthMm.toDouble(), len))
    val offset = maxOf(0.0, minOf(offsetMm.toDouble(), len - width))
    val dirX = (b.x - a.x) / len
    val dirY = (b.y - a.y) / len
    fun at(t: Double) = Point((a.x + dirX * t).roundToInt(), (a.y + dirY * t).roundToInt())
    return listOf(at(offset), at(offset + width))
}

/** Минимальная ширина проёма — как в smart_3. */
const val MIN_OPENING_MM = 300

/**
 * Геометрия условного знака проёма для отрисовки в мировых координатах:
 * единичная нормаль к стене (поворот направления `from → to` на 90° против часовой) и конец дверной створки.
 * Для двери створка — `from → leafEnd`, дуга радиуса [widthMm] до `to`; для окна вторая линия —
 * `from + normal * d` → `to + normal * d`, сдвиг `d` выбирает клиент по масштабу.
 */
data class OpeningGlyph(
    val from: Point,
    val to: Point,
    val normalX: Double,
    val normalY: Double,
    val widthMm: Double,
    val leafEnd: Point,
)

fun openingGlyph(opening: SchemeOpening): OpeningGlyph? {
    if (opening.points.size != 2) return null
    val a = opening.points[0]
    val b = opening.points[1]
    val len = hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble())
    if (len < 1e-6) return null
    val nx = -(b.y - a.y) / len
    val ny = (b.x - a.x) / len
    val leafEnd = Point((a.x + nx * len).roundToInt(), (a.y + ny * len).roundToInt())
    return OpeningGlyph(a, b, nx, ny, len, leafEnd)
}
