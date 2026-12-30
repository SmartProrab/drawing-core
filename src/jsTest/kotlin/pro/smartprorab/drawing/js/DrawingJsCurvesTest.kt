package pro.smartprorab.drawing.js

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** JS-фасад кривых и свободного контура (0.5.0). */
class DrawingJsCurvesTest {

    // Прямоугольник по часовой: A(0,0), B(0,2000), C(3000,2000), D(3000,0).
    private val rect = arrayOf(arrayOf(0, 0), arrayOf(0, 2_000), arrayOf(3_000, 2_000), arrayOf(3_000, 0))

    @Test
    fun `DC-JS-CURVE-01 кривые задают площадь, периметр, строки и выборку дуги`() {
        val curves = addCurve(rect, emptyArray(), 0, 1, 1000)
        assertEquals(setOf(listOf(0, 1, 1000)), curves.map { it.toList() }.toSet())
        assertEquals(7.6, areaM2WithCurves(rect, curves))
        assertTrue(perimeterMWithCurves(rect, curves) > 11.0)

        val row = curveRows(rect, curves).single()
        assertEquals("AB", row.label)
        assertEquals(0, row.from)
        assertEquals(1, row.to)
        assertEquals(1000, row.sagittaMm)
        assertEquals(3142, row.lengthMm)
        assertEquals(1000, row.radiusMm)

        val polyline = curvePolyline(rect, 0, 1, 1000, 8)
        assertEquals(9, polyline.size)
        assertEquals(listOf(0, 0), polyline.first().toList())
        assertEquals(listOf(0, 2000), polyline.last().toList())
        assertEquals(listOf(-1000, 1000), polyline[4].toList())
        assertTrue(outlinePoints(rect, curves).any { it[0] < -900 })
    }

    @Test
    fun `DC-JS-CURVE-02 стрелка, снятие, проверка, нормализация и зеркало`() {
        val curves = setCurveSagitta(rect, emptyArray(), 0, 1, 1000)
        assertEquals(setOf(listOf(0, 1, 1000)), curves.map { it.toList() }.toSet())
        assertEquals(emptyList(), removeCurve(curves, 0, 1).map { it.toList() })
        assertEquals(emptyList(), setCurveSagitta(rect, curves, 0, 1, 0).map { it.toList() })

        assertEquals(listOf("CURVE_INVALID"), validateContourWithCurves(rect, emptyArray(), arrayOf(arrayOf(0, 2, 100))).toList())
        assertEquals(
            listOf("CURVE_DUPLICATE"),
            validateContourWithCurves(rect, emptyArray(), arrayOf(arrayOf(0, 1, 100), arrayOf(0, 1, 200))).toList(),
        )
        assertTrue(validateContourWithCurves(rect, arrayOf(arrayOf(0, 2)), curves).isEmpty())

        // CCW-прямоугольник с наружной дугой (стрелка -500) → нормализация: CW, стрелка +500.
        val ccw = arrayOf(arrayOf(0, 0), arrayOf(1_000, 0), arrayOf(1_000, 1_000), arrayOf(0, 1_000))
        val normalized = normalizeContourWithCurves(ccw, arrayOf(arrayOf(0, 2)), arrayOf(arrayOf(0, 1, -500)))
        assertEquals(3, normalized.curves.single().size)
        assertEquals(listOf(3, 0, 500), normalized.curves.single().toList())

        val mirrored = mirrorContourWithCurves(rect, emptyArray(), curves)
        assertTrue(mirrored.curves.single()[2] > 0, "выгиб наружу сохраняется")
        assertEquals(areaM2WithCurves(rect, curves), areaM2WithCurves(mirrored.points, mirrored.curves))
        assertEquals(perimeterMWithCurves(rect, curves), perimeterMWithCurves(mirrored.points, mirrored.curves))
    }

    @Test
    fun `DC-JS-CURVE-03 правка вершин переносит кривые, а свободный штрих упрощается`() {
        val curves = addCurve(rect, emptyArray(), 1, 2, 300)
        val inserted = insertVertexWithGeometry(rect, emptyArray(), curves, 0, 0.5)
        assertEquals(5, inserted.points.size)
        assertEquals(setOf(listOf(2, 3, 300)), inserted.curves.map { it.toList() }.toSet())

        val kept = deleteVertexWithGeometry(rect, arrayOf(arrayOf(0, 2)), addCurve(rect, emptyArray(), 1, 2, 300), 0)
        assertEquals(3, kept?.points?.size)
        assertEquals(setOf(listOf(0, 1, 300)), kept?.curves?.map { it.toList() }?.toSet())

        val stroke = (0..4).flatMap { i ->
            when (i) {
                0 -> (0..10).map { k -> arrayOf(k * 100, 0) }
                1 -> (0..10).map { k -> arrayOf(1000, k * 100) }
                2 -> (0..10).map { k -> arrayOf(1000 - k * 100, 1000) }
                else -> (0..10).map { k -> arrayOf(0, 1000 - k * 100) }
            }
        }.toTypedArray()
        val simplified = simplifyStroke(stroke, 80)
        assertEquals(4, simplified.size)
        assertEquals(listOf(0, 0), simplified.first().toList())
    }

    @Test
    fun `DC-JS-CURVE-04 перекрытие контуров с кривыми`() {
        val curves = addCurve(rect, emptyArray(), 0, 1, 1000)
        assertEquals(listOf(listOf(0, 1)), overlappingContoursWithCurves(arrayOf(rect, rect.copyOf()), arrayOf(curves, emptyArray())).map { it.toList() })
        assertEquals(emptyList(), overlappingContoursWithCurves(arrayOf(rect), arrayOf(curves)).map { it.toList() })
    }
}
