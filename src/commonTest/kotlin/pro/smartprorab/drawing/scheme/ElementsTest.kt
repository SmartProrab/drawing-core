package pro.smartprorab.drawing.scheme

import pro.smartprorab.drawing.model.Point
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Элементы и проёмы схемы: счёт, постановка на стену, проверки. */
class ElementsTest {

    private val room = listOf(Point(0, 0), Point(0, 5_600), Point(3_230, 5_600), Point(3_230, 0))

    @Test
    fun `DC-SCH-06 значение элемента — штука · метры или квадратные метры`() {
        assertEquals(1.0, elementValue(listOf(Point(0, 0)), ElementShape.POINT))
        assertEquals(
            7.0,
            elementValue(
                listOf(Point(0, 0), Point(3_000, 0), Point(3_000, 4_000)),
                ElementShape.LINE,
            ),
        )
        assertEquals(
            6.0,
            elementValue(
                listOf(Point(0, 0), Point(2_000, 0), Point(2_000, 3_000), Point(0, 3_000)),
                ElementShape.AREA,
            ),
        )
        assertEquals(1, minPoints(ElementShape.POINT))
        assertEquals(2, minPoints(ElementShape.LINE))
        assertEquals(3, minPoints(ElementShape.AREA))
    }

    @Test
    fun `DC-SCH-07 формат счёта и сумма по типам`() {
        assertEquals("3", formatCount(3.0, ElementShape.POINT))
        assertEquals("7,0", formatCount(7.04, ElementShape.LINE))
        assertEquals("12,3", formatCount(12.3, ElementShape.AREA))
        val elements = listOf(
            SchemeElement("a", "LIGHT", listOf(Point(100, 100))),
            SchemeElement("b", "LIGHT", listOf(Point(200, 200))),
            SchemeElement("c", "NICHE", listOf(Point(0, 0), Point(2_500, 0))),
        )
        val counts = countElements(elements, listOf(SchemeElementTypes.LIGHT, SchemeElementTypes.NICHE))
        assertEquals(2.0, counts["LIGHT"])
        assertEquals(2.5, counts["NICHE"])
    }

    @Test
    fun `DC-SCH-08 дверь и окно садятся на стену и двигаются по ней`() {
        val a = Point(0, 1_000)
        val b = Point(0, 1_900)
        val door = SchemeOpening("d", OpeningKind.DOOR, listOf(a, b))
        assertEquals(900, door.lengthMm())
        assertEquals(
            OpeningPlacement(side = 0, lenMm = 5_600, offsetMm = 1_000, widthMm = 900),
            openingPlacement(room, door),
        )

        val window = placeOpening(room, SchemeOpening("w", OpeningKind.WINDOW, emptyList()), 0, 2_000, 1_200)
        assertEquals(listOf(Point(0, 2_000), Point(0, 3_200)), window.points)
        assertEquals(1_200, window.lengthMm())
        // ширина меньше минимума и выход за конец стены ограничиваются
        val clamped = placeOpening(room, window, 0, 9_000, 100)
        assertEquals(listOf(Point(0, 5_300), Point(0, 5_600)), clamped.points)
    }

    @Test
    fun `DC-SCH-09 геометрия знака двери и окна`() {
        val door = SchemeOpening("d", OpeningKind.DOOR, listOf(Point(0, 0), Point(0, 1_000)))
        val g = openingGlyph(door)
        assertNotNull(g)
        assertEquals(1_000.0, g.widthMm)
        // нормаль по правилу smart_3: к стене x = 0 — влево; створка от (0,0) в (-1000,0)
        assertEquals(-1.0, g.normalX)
        assertEquals(0.0, g.normalY)
        assertEquals(Point(-1_000, 0), g.leafEnd)
        assertNull(openingGlyph(SchemeOpening("x", OpeningKind.DOOR, listOf(Point(0, 0)))))
    }

    @Test
    fun `DC-SCH-10 проверки элементов и проёмов — как в smart_3`() {
        val light = SchemeElement("l", "LIGHT", listOf(Point(400, 400)))
        assertTrue(validateElement(light, SchemeElementTypes.LIGHT).isEmpty())
        assertTrue(validateElement(light.copy(points = listOf(Point(0, 0), Point(1, 1))), SchemeElementTypes.LIGHT).contains(ElementIssue.TOO_MANY_POINTS))
        assertTrue(validateElement(light.copy(type = "NOPE"), null).contains(ElementIssue.UNKNOWN_TYPE))
        assertTrue(
            validateElement(
                light.copy(anchors = listOf(WallDistance(0, 100), WallDistance(0, 200))),
                SchemeElementTypes.LIGHT,
            ).contains(ElementIssue.DUPLICATE_ANCHOR),
        )
        assertTrue(
            validateElement(
                light.copy(points = listOf(Point(1_000_001, 0))),
                SchemeElementTypes.LIGHT,
            ).contains(ElementIssue.OUT_OF_BOUNDS),
        )

        assertTrue(validateOpening(SchemeOpening("o", OpeningKind.WINDOW, listOf(Point(0, 0), Point(0, 500)))).isEmpty())
        assertTrue(validateOpening(SchemeOpening("o", OpeningKind.WINDOW, listOf(Point(0, 0), Point(0, 299)))).contains(OpeningIssue.TOO_SHORT))
        assertTrue(validateOpening(SchemeOpening("o", OpeningKind.DOOR, listOf(Point(0, 0)))).contains(OpeningIssue.NOT_SEGMENT))
    }

    @Test
    fun `DC-SCH-11 проверка содержимого схемы`() {
        val content = SchemeContent(
            elements = listOf(
                SchemeElement("same", "LIGHT", listOf(Point(100, 100))),
                SchemeElement("same", "LIGHT", listOf(Point(100, 100))),
                SchemeElement("bad", "LIGHT", emptyList()),
            ),
            openings = listOf(
                SchemeOpening("same", OpeningKind.DOOR, listOf(Point(0, 0), Point(0, 500))),
                SchemeOpening("same", OpeningKind.WINDOW, listOf(Point(0, 500), Point(0, 700))),
            ),
        )

        val check = content.validate(SchemeElementTypes.all)

        assertTrue(!check.isValid)
        assertEquals(setOf("same"), check.duplicateElementKeys)
        assertEquals(setOf("same"), check.duplicateOpeningKeys)
        assertEquals(setOf(ElementIssue.TOO_FEW_POINTS), check.elements[2])
        assertEquals(setOf(OpeningIssue.TOO_SHORT), check.openings[1])
    }
}
