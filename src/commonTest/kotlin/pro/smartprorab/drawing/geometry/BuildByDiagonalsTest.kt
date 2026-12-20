package pro.smartprorab.drawing.geometry

import pro.smartprorab.drawing.model.Diagonal
import pro.smartprorab.drawing.model.Point
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Построение по сторонам и диагоналям — триангуляция, как в старом SmartDraw. */
class BuildByDiagonalsTest {

    @Test
    fun `DC-BLD-DIA-01 прямоугольник по сторонам и двум диагоналям`() {
        val result = buildByDiagonals(
            sideLengthsMm = listOf(3_230, 5_600, 3_230, 5_600),
            diagonals = listOf(
                DiagonalLength(0, 2, 6_465),
                DiagonalLength(1, 3, 6_465),
            ),
        )

        val expected = listOf(Point(0, 0), Point(3_230, 0), Point(3_230, -5_600), Point(0, -5_600))
        expected.zip(result.contour.points).forEach { (a, b) ->
            assertTrue(abs(a.x - b.x) <= 1 && abs(a.y - b.y) <= 1, "точка $b вместо $a")
        }
        assertEquals(listOf(Diagonal(0, 2), Diagonal(1, 3)), result.contour.diagonals)
        assertEquals(18.1, result.contour.areaTenthsM2() / 10.0)
        assertEquals(6, result.checkedCount)
        assertTrue(result.maxErrorMm <= 1.0)
        assertTrue(result.contour.validate().isEmpty())
    }

    @Test
    fun `DC-BLD-DIA-02 Г-образный контур по вееру диагоналей из A`() {
        val result = buildByDiagonals(
            sideLengthsMm = listOf(4_000, 2_000, 2_000, 2_000, 2_000, 4_000),
            diagonals = listOf(
                DiagonalLength(0, 2, 4_472),
                DiagonalLength(0, 3, 2_828),
                DiagonalLength(0, 4, 4_472),
            ),
            startDirectionDeg = 90.0,
        )

        val expected = listOf(
            Point(0, 0), Point(0, 4_000), Point(2_000, 4_000),
            Point(2_000, 2_000), Point(4_000, 2_000), Point(4_000, 0),
        )
        assertEquals(expected.size, result.contour.points.size)
        expected.zip(result.contour.points).forEach { (a, b) ->
            assertTrue(abs(a.x - b.x) <= 1 && abs(a.y - b.y) <= 1, "точка $b вместо $a")
        }
        assertEquals(12.0, result.contour.areaTenthsM2() / 10.0)
        assertTrue(result.maxErrorMm <= 1.0)
        assertTrue(result.contour.validate().isEmpty())
    }

    @Test
    fun `DC-BLD-DIA-03 одна диагональ на четырёхугольник ищет выпуклое решение`() {
        // одной AC достаточно: D ставится напротив B относительно диагонали
        val result = buildByDiagonals(
            sideLengthsMm = listOf(3_000, 4_000, 3_000, 4_000),
            diagonals = listOf(DiagonalLength(0, 2, 5_000)),
        )

        assertEquals(4, result.contour.points.size)
        // диагональ A–C идёт внутри: B и D по разные стороны
        val a = result.contour.points[0]
        val b = result.contour.points[1]
        val c = result.contour.points[2]
        val d = result.contour.points[3]
        val ab = (c.x - a.x).toLong() * (b.y - a.y) - (c.y - a.y).toLong() * (b.x - a.x)
        val ad = (c.x - a.x).toLong() * (d.y - a.y) - (c.y - a.y).toLong() * (d.x - a.x)
        assertTrue(ab * ad < 0, "B и D должны быть по разные стороны диагонали AC")
        assertTrue(result.contour.validate().isEmpty())
    }

    @Test
    fun `DC-BLD-DIA-04 невязка диагонали показывается числом · а не бросается`() {
        val result = buildByDiagonals(
            sideLengthsMm = listOf(3_230, 5_600, 3_230, 5_600),
            diagonals = listOf(DiagonalLength(0, 2, 6_600), DiagonalLength(1, 3, 6_465)),
        )

        assertTrue(result.maxErrorMm > 100)
        assertTrue(result.rmsErrorMm > 0)
        assertEquals(6, result.checkedCount)
        assertTrue(result.contour.validate().isEmpty())
    }

    @Test
    fun `DC-BLD-DIA-05 без диагоналей и с неверной парой — ошибка ввода`() {
        assertFailsWith<IllegalArgumentException> {
            buildByDiagonals(listOf(3_000, 4_000, 3_000, 4_000), emptyList())
        }
        assertFailsWith<IllegalArgumentException> {
            buildByDiagonals(listOf(3_000, 4_000, 3_000, 4_000), listOf(DiagonalLength(0, 1, 3_000)))
        }
        assertFailsWith<IllegalArgumentException> {
            buildByDiagonals(
                listOf(3_000, 4_000, 3_000, 4_000),
                listOf(DiagonalLength(0, 2, 5_000), DiagonalLength(2, 0, 5_000)),
            )
        }
        assertFailsWith<IllegalArgumentException> {
            buildByDiagonals(listOf(1_000, 1_000), emptyList())
        }
    }
}
