package pro.smartprorab.drawing.geometry

import pro.smartprorab.drawing.edit.deleteVertex
import pro.smartprorab.drawing.edit.insertVertex
import pro.smartprorab.drawing.edit.mirrored
import pro.smartprorab.drawing.edit.split
import pro.smartprorab.drawing.model.Contour
import pro.smartprorab.drawing.model.Diagonal
import pro.smartprorab.drawing.model.Drawing
import pro.smartprorab.drawing.model.Point
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Диагонали контура: выбор, подписи, проверки и перенос индексов при правках. */
class DiagonalTest {

    private fun contour(vararg mm: Pair<Int, Int>) = Contour(mm.map { (x, y) -> Point(x, y) })

    private val rect = Contour(
        listOf(Point(0, 0), Point(0, 5_600), Point(3_230, 5_600), Point(3_230, 0)),
        diagonals = listOf(Diagonal(0, 2), Diagonal(1, 3)),
    )

    @Test
    fun `DC-DIA-01 возможные диагонали — только несоседние пары`() {
        assertEquals(
            listOf(Diagonal(0, 2), Diagonal(1, 3)),
            rect.possibleDiagonals(),
        )
        assertEquals(emptyList(), contour(0 to 0, 1_000 to 0, 1_000 to 1_000).possibleDiagonals())
        // пятиугольник: 5 диагоналей, стороны и замыкающая пара не входят
        assertEquals(
            listOf(Diagonal(0, 2), Diagonal(0, 3), Diagonal(1, 3), Diagonal(1, 4), Diagonal(2, 4)),
            contour(0 to 0, 0 to 1000, 500 to 1500, 1000 to 1000, 1000 to 0).possibleDiagonals(),
        )
    }

    @Test
    fun `DC-DIA-02 подписи и длины выбранных диагоналей`() {
        val rows = rect.diagonalRows()

        assertEquals(listOf("AC", "BD"), rows.map { it.label })
        assertEquals(6_465, rows[0].lengthMm)
        assertEquals(rows[0].lengthMm, rect.diagonalMm(0, 2))
        assertEquals(Diagonal(0, 2), diagonal(2, 0))
    }

    @Test
    fun `DC-DIA-03 добавить · убрать и переключить диагональ`() {
        val empty = contour(0 to 0, 0 to 5_600, 3_230 to 5_600, 3_230 to 0)

        val added = empty.withDiagonal(2, 0)
        assertEquals(listOf(Diagonal(0, 2)), added.diagonals)
        assertEquals(added, added.withDiagonal(0, 2))
        assertTrue(added.toggleDiagonal(0, 2).diagonals.isEmpty())
        assertEquals(listOf(Diagonal(1, 3)), empty.addDiagonal(3, 1).diagonals)
        assertEquals(empty, empty.addDiagonal(0, 1)) // сторона — не диагональ
        assertEquals(empty, empty.addDiagonal(0, 0))
        assertEquals(added, added.withoutDiagonal(0, 1))
        assertEquals(listOf(Diagonal(1, 3)), rect.removeDiagonal(0, 2).diagonals)
    }

    @Test
    fun `DC-DIA-04 проверка — недопустимая и повторная диагональ`() {
        val bad = contour(0 to 0, 0 to 5_600, 3_230 to 5_600, 3_230 to 0)

        assertEquals(
            setOf(ContourIssue.DIAGONAL_INVALID),
            bad.copy(diagonals = listOf(Diagonal(0, 1))).validate(),
        )
        assertEquals(
            setOf(ContourIssue.DIAGONAL_INVALID),
            bad.copy(diagonals = listOf(Diagonal(0, 7))).validate(),
        )
        assertEquals(
            setOf(ContourIssue.DIAGONAL_INVALID),
            bad.copy(diagonals = listOf(Diagonal(2, 2))).validate(),
        )
        assertEquals(
            setOf(ContourIssue.DIAGONAL_DUPLICATE),
            bad.copy(diagonals = listOf(Diagonal(0, 2), Diagonal(2, 0))).validate(),
        )
        assertTrue(rect.validate().isEmpty())
        assertTrue(Drawing(listOf(rect)).validate().isValid)
    }

    @Test
    fun `DC-DIA-05 normalize переносит диагонали при повторе и развороте`() {
        // против часовой: A, B, C, D → по часовой A, D, C, B; диагональ B–D остаётся B–D
        val ccw = Contour(
            listOf(Point(0, 0), Point(2_000, 0), Point(2_000, 1_000), Point(0, 1_000)),
            diagonals = listOf(Diagonal(1, 3)),
        )
        assertEquals(listOf(Diagonal(1, 3)), ccw.normalized().diagonals)

        val five = Contour(
            listOf(
                Point(0, 0), Point(2_000, 0), Point(2_000, 1_000),
                Point(1_000, 2_000), Point(0, 1_000),
            ),
            diagonals = listOf(Diagonal(1, 3)),
        )
        val f = five.normalized()
        assertEquals(listOf(Point(0, 0), Point(0, 1_000), Point(1_000, 2_000), Point(2_000, 1_000), Point(2_000, 0)), f.points)
        assertEquals(listOf(Diagonal(2, 4)), f.diagonals)

        // A, B, B, C, D → A, B, C, D; старая вершина 3 (C) стала индексом 2
        val repeated = contour(0 to 0, 0 to 1_000, 0 to 1_000, 1_000 to 1_000, 1_000 to 0)
            .copy(diagonals = listOf(Diagonal(1, 3)))
        assertEquals(listOf(Diagonal(1, 2)), repeated.normalized().diagonals)
    }

    @Test
    fun `DC-DIA-06 индексы диагоналей следуют за вставкой и удалением вершины`() {
        val original = contour(0 to 0, 0 to 3_000, 1_000 to 3_000, 1_000 to 1_000, 2_000 to 1_000, 2_000 to 0)
            .copy(diagonals = listOf(Diagonal(0, 3), Diagonal(1, 4)))

        // вставка на стороне 0: новая вершина 1, прежние 0..3 → 0, 2..5
        val inserted = original.insertVertex(0, 0.5)
        assertEquals(listOf(Diagonal(0, 4), Diagonal(2, 5)), inserted.diagonals)
        assertEquals(setOf(Diagonal(0, 4), Diagonal(2, 5)), inserted.diagonals.toSet())

        // удаление вершины 3: диагональ 0–3 уходит; 1–4 становится 1–3
        val deleted = original.deleteVertex(3)!!
        assertEquals(listOf(Diagonal(1, 3)), deleted.diagonals)
        // после удаления 1–3 уже не диагональ? В новом контуре 0..4, 1 и 3 не соседние.
        assertFalse(inserted.validate().any { it == ContourIssue.DIAGONAL_INVALID })
    }

    @Test
    fun `DC-DIA-07 зеркало и разрез сохраняют диагонали`() {
        val source = contour(0 to 0, 0 to 4_000, 2_000 to 4_000, 4_000 to 4_000, 4_000 to 0)
            .copy(diagonals = listOf(Diagonal(0, 2), Diagonal(1, 4)))

        val mirrored = source.mirrored()
        assertEquals(setOf(Diagonal(0, 3), Diagonal(1, 4)), mirrored.diagonals.toSet())
        assertEquals(2, mirrored.diagonals.size, "зеркало не должно удваивать диагонали")

        // разрез по вертикали через вершину F(2000, 4000) и сторону AD: диагональ A–F остаётся слева
        val parts = source.split(listOf(Point(2_000, 4_000), Point(2_000, 0)))
        assertTrue(parts != null)
        assertEquals(listOf(Diagonal(0, 2)), parts.first.diagonals)
        assertTrue(parts.second.diagonals.isEmpty())
        assertTrue(parts.first.validate().isEmpty())
        assertTrue(parts.second.validate().isEmpty())
    }
}
