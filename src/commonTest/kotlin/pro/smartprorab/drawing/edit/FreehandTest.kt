@file:Suppress("NonAsciiCharacters")

package pro.smartprorab.drawing.edit

import pro.smartprorab.drawing.model.Point
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Свободный штрих пальцем/мышью → вершины контура (drawing-core.md 5.7). */
class FreehandTest {

    @Test
    fun `почти прямоугольный штрих упрощается до четырёх углов`() {
        val stroke = buildList {
            for (y in 0..1000 step 50) add(Point(0, y))
            for (x in 0..2000 step 50) add(Point(x, 1000))
            for (y in 1000 downTo 0 step 50) add(Point(2000, y))
            for (x in 2000 downTo 0 step 50) add(Point(x, 0))
        }
        val simplified = simplifyStroke(stroke, toleranceMm = 80)

        assertEquals(listOf(Point(0, 0), Point(0, 1000), Point(2000, 1000), Point(2000, 0)), simplified)
    }

    @Test
    fun `повторы и замыкающая точка убираются - допуск ноль сохраняет изломы`() {
        val raw = listOf(
            Point(0, 0), Point(0, 0), Point(500, 100), Point(1000, 0), Point(1000, 800), Point(0, 0),
        )
        assertEquals(listOf(Point(0, 0), Point(500, 100), Point(1000, 0), Point(1000, 800)), simplifyStroke(raw, 0))
        assertEquals(listOf(Point(0, 0), Point(1000, 0), Point(1000, 800)), simplifyStroke(raw, 150))
    }

    @Test
    fun `почти прямая линия честно возвращает две вершины - контур ещё не готов`() {
        val stroke = (0..1000 step 20).map { Point(it, it / 20) }
        assertEquals(listOf(Point(0, 0), Point(1000, 50)), simplifyStroke(stroke, toleranceMm = 20))
    }

    @Test
    fun `число вершин ограничивается параметром`() {
        // Зигзаг из 101 точки: при малом допуске упрощение оставило бы слишком много вершин.
        val zigzag = (0..100).map { i -> Point(i * 100, if (i % 2 == 0) 0 else 300) }
        val simplified = simplifyStroke(zigzag, toleranceMm = 1, maxPoints = 8)

        assertTrue(simplified.size <= 8)
        assertEquals(zigzag.first(), simplified.first())
        assertEquals(zigzag.last(), simplified.last())
    }
}
