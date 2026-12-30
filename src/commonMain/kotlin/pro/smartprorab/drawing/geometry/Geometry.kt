package pro.smartprorab.drawing.geometry

import pro.smartprorab.drawing.model.Contour
import pro.smartprorab.drawing.model.Drawing
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToLong
import kotlin.math.roundToInt
import kotlin.math.sign

/** 0,1 м² в мм², умноженное на 2: удвоенная площадь → десятые м². */
private const val TWICE_TENTH_M2_IN_MM2 = 200_000L
/** 0,1 м в мм. */
private const val TENTH_M_IN_MM = 100.0

/**
 * Удвоенная знаковая площадь по формуле Гаусса, мм². Точная, без округления.
 * > 0 — обход против часовой стрелки, < 0 — по часовой (x вправо, y вверх).
 * Нормализованный обход — по часовой: у сохранённых контуров значение < 0.
 * Замыкание неявное: последняя вершина соединяется с первой.
 */
fun Contour.twiceSignedAreaMm2(): Long {
    var sum = 0L
    for (i in points.indices) {
        val a = points[i]
        val b = points[(i + 1) % points.size]
        sum += a.x.toLong() * b.y - b.x.toLong() * a.y
    }
    return sum
}

/**
 * Знаковая площадь контура, мм²: многоугольник по вершинам плюс/минус круговые сегменты кривых.
 * Для контура без кривых совпадает с половиной [twiceSignedAreaMm2]. Положительная — обход против
 * часовой, отрицательная — по часовой.
 */
fun Contour.signedAreaMm2(): Double {
    var area = twiceSignedAreaMm2() / 2.0
    if (curves.isEmpty()) return area
    for (i in points.indices) {
        val c = curveOn(i) ?: continue
        val g = arcGeometry(points[i], points[(i + 1) % points.size], c.sagittaMm) ?: continue
        // Положительная стрелка выгибает дугу влево от стороны; для CCW это внутрь (минус сегмент),
        // для CW — наружу (знаковая площадь становится отрицательнее).
        area -= sign(c.sagittaMm.toDouble()) * g.segmentAreaMm2
    }
    return area
}

/** Площадь в десятых м², half-up. Кривые стороны учитываются круговыми сегментами. */
fun Contour.areaTenthsM2(): Long {
    // Для прямых сторон сохраняем точную целочисленную формулу (без плавающей арифметики).
    if (curves.isEmpty()) return (abs(twiceSignedAreaMm2()) + TWICE_TENTH_M2_IN_MM2 / 2) / TWICE_TENTH_M2_IN_MM2
    return ((abs(signedAreaMm2()) + 50_000.0) / 100_000.0).toLong()
}

/** Периметр в мм с учётом замыкающей стороны; кривая сторона — длина её дуги. */
fun Contour.perimeterMm(): Double {
    if (points.size < 2) return 0.0
    var sum = 0.0
    for (i in points.indices) {
        val a = points[i]
        val b = points[(i + 1) % points.size]
        val arc = arcGeometry(a, b, curveOn(i)?.sagittaMm ?: 0)
        sum += arc?.lengthMm ?: hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble())
    }
    return sum
}

/** Периметр в десятых м, half-up. */
fun Contour.perimeterTenthsM(): Long =
    (perimeterMm() / TENTH_M_IN_MM).roundToLong()

/**
 * Площадь чертежа в десятых м² — **сумма округлённых** площадей контуров:
 * так её видит пользователь у каждого контура, и итог не расходится с суммой на экране.
 */
fun Drawing.areaTenthsM2(): Long = contours.sumOf { it.areaTenthsM2() }

/** Периметр чертежа в десятых м — сумма округлённых периметров контуров. */
fun Drawing.perimeterTenthsM(): Long = contours.sumOf { it.perimeterTenthsM() }