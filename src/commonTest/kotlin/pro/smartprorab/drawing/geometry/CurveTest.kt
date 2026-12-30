@file:Suppress("NonAsciiCharacters")

package pro.smartprorab.drawing.geometry

import pro.smartprorab.drawing.edit.deleteVertex
import pro.smartprorab.drawing.edit.insertVertex
import pro.smartprorab.drawing.edit.mirrored
import pro.smartprorab.drawing.edit.split
import pro.smartprorab.drawing.model.Contour
import pro.smartprorab.drawing.model.Curve
import pro.smartprorab.drawing.model.Point
import kotlin.math.PI
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Кривые стороны контура: геометрия дуги, площадь/периметр, проверки, нормализация, правка (drawing-core.md 5.6). */
class CurveTest {

    /** Прямоугольник 3000 × 2000 по часовой: A(0,0), B(0,2000), C(3000,2000), D(3000,0). */
    private fun rectCw() = Contour(listOf(Point(0, 0), Point(0, 2000), Point(3000, 2000), Point(3000, 0)))

    @Test
    fun `полукруг наружу на стороне AB добавляет площадь и длину дуги`() {
        // AB = 2000, стрелка +1000 наружу (влево от A→B) — полуокружность радиуса 1000.
        val c = rectCw().withCurve(0, 1, 1000)

        assertEquals(76L, c.areaTenthsM2()) // 6,0 + π/2 ≈ 7,5708 м² → 7,6
        assertEquals(-7_570_796.3, c.signedAreaMm2(), 0.1)
        assertEquals(8000.0 + PI * 1000.0, c.perimeterMm(), 0.01)
        assertEquals(111L, c.perimeterTenthsM())
        val row = c.curveRows().single()
        assertEquals(0, row.from)
        assertEquals(1, row.to)
        assertEquals("AB", row.label)
        assertEquals(1000, row.sagittaMm)
        assertEquals(3142, row.lengthMm)
        assertEquals(1000, row.radiusMm)
        assertTrue(c.validate().isEmpty())
    }

    @Test
    fun `полукруг внутрь вычитает площадь - периметр тот же`() {
        val c = rectCw().withCurve(0, 1, -1000)

        assertEquals(44L, c.areaTenthsM2()) // 6,0 − π/2 ≈ 4,4292 м² → 4,4
        assertEquals(8000.0 + PI * 1000.0, c.perimeterMm(), 0.01)
        assertTrue(c.validate().isEmpty())
    }

    @Test
    fun `выборка дуги начинается в A - заканчивается в B и проходит через середину выгиба`() {
        val c = rectCw()
        val pts = curvePolyline(c.points[0], c.points[1], 1000, 8)

        assertEquals(9, pts.size)
        assertEquals(c.points[0], pts.first())
        assertEquals(c.points[1], pts.last())
        // Полуокружность влево от A→B: середина — (-1000, 1000).
        assertEquals(Point(-1000, 1000), pts[4])
        val outline = c.withCurve(0, 1, 1000).outlinePoints()
        assertTrue(outline.any { it.x < -900 })
        assertFalse(outline.any { it == Point(0, 0) && outline.indexOf(it) > 0 })
    }

    @Test
    fun `невалидные кривые дают коды - а допустимые - нет`() {
        val base = rectCw()
        assertEquals(setOf(ContourIssue.CURVE_INVALID), base.copy(curves = listOf(Curve(0, 2, 100))).validate())
        assertEquals(setOf(ContourIssue.CURVE_INVALID), base.copy(curves = listOf(Curve(1, 0, 100))).validate())
        assertEquals(setOf(ContourIssue.CURVE_INVALID), base.copy(curves = listOf(Curve(0, 1, 0))).validate())
        assertEquals(setOf(ContourIssue.CURVE_INVALID), base.copy(curves = listOf(Curve(0, 1, 2_000_000))).validate())
        assertEquals(
            setOf(ContourIssue.CURVE_DUPLICATE),
            base.copy(curves = listOf(Curve(0, 1, 100), Curve(0, 1, 200))).validate(),
        )
        // Нулевая стрелка в withCurve ничего не меняет; допустимая — заменяет прежнюю на той же стороне.
        assertEquals(base, base.withCurve(0, 1, 0))
        val once = base.withCurve(0, 1, 100).withCurve(0, 1, 200)
        assertEquals(listOf(Curve(0, 1, 200)), once.curves)
        // Невалидная кривая не теряется при нормализации — validate() её покажет.
        val bad = base.copy(curves = listOf(Curve(0, 1, 0), Curve(3, 1, 100)))
        assertEquals(setOf(ContourIssue.CURVE_INVALID), bad.normalized().validate())
        assertEquals(base, once.withoutCurve(0, 1))
        assertEquals(once, once.withoutCurve(1, 2))
    }

    @Test
    fun `нормализация разворачивает обход и меняет знак стрелки - сохраняя форму`() {
        // CCW-квадрат, сторона AB (вправо) выгнута наружу (вправо от A→B) — стрелка -500.
        val ccw = Contour(
            listOf(Point(0, 0), Point(1000, 0), Point(1000, 1000), Point(0, 1000)),
            curves = listOf(Curve(0, 1, -500)),
        )
        val before = ccw.areaTenthsM2() to ccw.perimeterTenthsM()
        val n = ccw.normalized()

        assertTrue(n.twiceSignedAreaMm2() < 0)
        assertEquals(before, n.areaTenthsM2() to n.perimeterTenthsM())
        // Старая сторона 0→1 стала замыкающей 3→0, знак сменился на положительный (наружу при CW).
        assertEquals(listOf(Curve(3, 0, 500)), n.curves)
        assertTrue(n.validate().isEmpty())
    }

    @Test
    fun `нормализация переносит индексы кривых через повтор и замыкающую точку`() {
        val c = Contour(
            listOf(Point(0, 0), Point(0, 0), Point(0, 1000), Point(1000, 1000), Point(1000, 0), Point(0, 0)),
            curves = listOf(Curve(1, 2, 200), Curve(2, 3, -300)),
        )
        val n = c.normalized()
        assertEquals(4, n.points.size)
        // Повтор A свёрнут: из четырёх сторон остались две, которые были прямыми; кривые не потеряны.
        assertEquals(2, n.curves.size)
        assertEquals(setOf(0, 1), n.curves.map { it.from }.toSet())
        assertTrue(n.validate().isEmpty())
    }

    @Test
    fun `кривая сторона не даёт самопересечения - а пересечение с соседним контуром учитывается`() {
        val c = rectCw().withCurve(0, 1, 1000)
        assertFalse(ContourIssue.SELF_INTERSECTION in c.validate())

        // Сосед слева: без кривой зазор 100 мм, наружная дуга радиуса 1000 заходит в него.
        val neighbour = Contour(listOf(Point(-1000, 0), Point(-1000, 2000), Point(-100, 2000), Point(-100, 0)))
        assertFalse(rectCw().overlaps(neighbour))
        assertTrue(c.overlaps(neighbour))
        assertFalse(rectCw().withCurve(0, 1, -1000).overlaps(neighbour))
    }

    @Test
    fun `вставка вершины на прямой стороне сдвигает кривые - на кривой - запрещена`() {
        val c = rectCw().withCurve(0, 1, 300)
        assertFailsWith<IllegalArgumentException> { c.insertVertex(0, 0.5) }

        val other = rectCw().withCurve(1, 2, 300).insertVertex(0, 0.5)
        assertEquals(5, other.points.size)
        assertEquals(listOf(Curve(2, 3, 300)), other.curves)
        assertEquals(rectCw().withCurve(1, 2, 300).areaTenthsM2(), other.areaTenthsM2())
        assertEquals(rectCw().withCurve(1, 2, 300).perimeterTenthsM(), other.perimeterTenthsM())
        assertTrue(other.validate().isEmpty())
    }

    @Test
    fun `удаление вершины уносит её кривые - остальные кривые пересчитываются`() {
        val c = rectCw().withCurve(1, 2, 300).withCurve(3, 0, -200)
        val kept = c.deleteVertex(0)!!
        // Кривая 1→2 осталась стороной 0→1; кривая 3→0 ушла вместе с вершиной 0.
        assertEquals(3, kept.points.size)
        assertEquals(listOf(Curve(0, 1, 300)), kept.curves)
        assertTrue(kept.validate().isEmpty())
    }

    @Test
    fun `зеркало сохраняет выгиб наружу и площадь с периметром`() {
        val c = rectCw().withCurve(0, 1, 1000)
        val m = c.mirrored()

        assertEquals(c.areaTenthsM2(), m.areaTenthsM2())
        assertEquals(c.perimeterTenthsM(), m.perimeterTenthsM())
        assertTrue(m.twiceSignedAreaMm2() < 0)
        assertEquals(1, m.curves.size)
        assertTrue(m.curves.single().sagittaMm > 0, "после зеркала выгиб остался наружу")
        assertTrue(m.validate().isEmpty())
        // Симметрия: повторное зеркало возвращает исходную форму.
        assertEquals(c.areaTenthsM2(), m.mirrored().areaTenthsM2())
    }

    @Test
    fun `разрез контура с кривой не выполняется`() {
        val c = rectCw().withCurve(0, 1, 300)
        assertTrue(c.split(listOf(Point(0, 1000), Point(3000, 1000))) == null)
    }
}
