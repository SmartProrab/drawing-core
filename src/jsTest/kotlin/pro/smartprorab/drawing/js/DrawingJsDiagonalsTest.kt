package pro.smartprorab.drawing.js

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** JS-фасад диагоналей: пары индексов, подписи, проверки и перенумерация при нормализации. */
class DrawingJsDiagonalsTest {

    private val rect = arrayOf(arrayOf(0, 0), arrayOf(0, 5_600), arrayOf(3_230, 5_600), arrayOf(3_230, 0))

    @Test
    fun `DC-JS-DIA-01 возможные и выбранные диагонали`() {
        assertEquals(listOf(0 to 2, 1 to 3), possibleDiagonals(rect).map { it[0] to it[1] })
        val rows = diagonalRows(rect, arrayOf(arrayOf(2, 0), arrayOf(1, 3)))
        assertEquals(listOf("AC", "BD"), rows.map { it.label })
        assertEquals(listOf(0, 2), rows[0].let { arrayOf(it.from, it.to) }.toList())
        assertEquals(6_465, rows[0].lengthMm)
        assertEquals(0, diagonalRows(rect, arrayOf(arrayOf(0, 1))).size)
    }

    @Test
    fun `DC-JS-DIA-02 добавить, убрать и переключить диагональ`() {
        assertEquals(listOf(listOf(0, 2)), addDiagonal(rect, emptyArray(), 2, 0).map { it.toList() })
        assertEquals(emptyList(), addDiagonal(rect, emptyArray(), 0, 1).map { it.toList() })
        assertEquals(emptyList(), toggleDiagonal(rect, arrayOf(arrayOf(0, 2)), 0, 2).map { it.toList() })
        assertEquals(listOf(listOf(1, 3)), toggleDiagonal(rect, emptyArray(), 1, 3).map { it.toList() })
        assertEquals(listOf(listOf(1, 3)), removeDiagonal(arrayOf(arrayOf(0, 2), arrayOf(1, 3)), 0, 2).map { it.toList() })
    }

    @Test
    fun `DC-JS-DIA-03 проверка и нормализация с диагоналями`() {
        assertEquals(listOf("DIAGONAL_INVALID"), validateContour(rect, arrayOf(arrayOf(0, 1))).toList())
        assertEquals(
            listOf("DIAGONAL_DUPLICATE"),
            validateContour(rect, arrayOf(arrayOf(0, 2), arrayOf(2, 0))).toList(),
        )
        assertTrue(validateContour(rect, arrayOf(arrayOf(0, 2))).isEmpty())

        // обход против часовой: A, B, C, D → A, D, C, B; диагональ B–D остаётся B–D
        val ccw = arrayOf(arrayOf(0, 0), arrayOf(2_000, 0), arrayOf(2_000, 1_000), arrayOf(0, 1_000))
        val normalized = normalizeContour(ccw, arrayOf(arrayOf(1, 3)))
        assertEquals(listOf(0, 0, 0, 1_000, 2_000, 1_000, 2_000, 0), normalized.points.flatMap { it.toList() })
        assertEquals(listOf(listOf(1, 3)), normalized.diagonals.map { it.toList() })
    }

    @Test
    fun `DC-JS-DIA-04 построение по сторонам и диагоналям`() {
        val result = buildByDiagonals(
            arrayOf(3_230, 5_600, 3_230, 5_600),
            arrayOf(arrayOf(0, 2, 6_465), arrayOf(1, 3, 6_465)),
            0,
            0,
            0.0,
        )

        assertEquals(4, result.contour.points.size)
        assertEquals(listOf(listOf(0, 2), listOf(1, 3)), result.contour.diagonals.map { it.toList() })
        assertEquals(6, result.checkedCount)
        assertTrue(result.maxErrorMm <= 1.0)
        assertEquals(18.1, areaM2(result.contour.points))
    }

    @Test
    fun `DC-JS-DIA-05 правки контура переносят диагонали`() {
        val inserted = insertVertexWithDiagonals(rect, arrayOf(arrayOf(0, 2)), 0, 0.5)
        assertEquals(5, inserted.points.size)
        assertEquals(listOf(listOf(0, 3)), inserted.diagonals.map { it.toList() })
        assertEquals(listOf(listOf(0, 2)), mirrorContour(rect, arrayOf(arrayOf(0, 2))).diagonals.map { it.toList() })

        val l = arrayOf(
            arrayOf(0, 0), arrayOf(0, 3_000), arrayOf(1_000, 3_000),
            arrayOf(1_000, 1_000), arrayOf(3_000, 1_000), arrayOf(3_000, 0),
        )
        val deleted = deleteVertexWithDiagonals(l, arrayOf(arrayOf(0, 3), arrayOf(1, 4)), 4)
        assertEquals(listOf(listOf(0, 3)), deleted?.diagonals?.map { it.toList() })

        val splitSource = arrayOf(
            arrayOf(0, 0), arrayOf(0, 4_000), arrayOf(2_000, 4_000),
            arrayOf(4_000, 4_000), arrayOf(4_000, 0),
        )
        val parts = splitContour(
            splitSource,
            arrayOf(arrayOf(0, 2), arrayOf(1, 4)),
            arrayOf(arrayOf(2_000, 4_000), arrayOf(2_000, 0)),
        )
        assertEquals(listOf(listOf(0, 2)), parts?.get(0)?.diagonals?.map { it.toList() })
        assertEquals(emptyList(), parts?.get(1)?.diagonals?.map { it.toList() })
    }
}
