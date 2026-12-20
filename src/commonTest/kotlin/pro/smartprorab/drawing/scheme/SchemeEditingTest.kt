package pro.smartprorab.drawing.scheme

import pro.smartprorab.drawing.model.Point
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Расстановка и правка элементов схемы — перенос `useSchemeEditor.ts` без Vue-состояния. */
class SchemeEditingTest {

    private val room = listOf(Point(0, 0), Point(0, 5_600), Point(3_230, 5_600), Point(3_230, 0))

    @Test
    fun `DC-SCH-12 точечный элемент ставится на сетку · привязки считаются сами`() {
        val element = pointElement("e", "LIGHT", 503.0, 698.0, room)

        assertEquals(listOf(Point(500, 700)), element.points)
        assertEquals(listOf(WallDistance(0, 500), WallDistance(3, 700)), element.anchors)
        assertEquals(500, snapToGrid(503.0))
        assertEquals(700, snapToGrid(698.0))
        assertEquals(Point(500, 700), Point(503, 698).snappedToGrid())
    }

    @Test
    fun `DC-SCH-13 расстояние до стены правится числом — элемент переезжает`() {
        val element = pointElement("e", "LIGHT", 500.0, 700.0, room)

        val moved = element.withAnchor(room, 0, distMm = 900)
        assertEquals(listOf(Point(900, 700)), moved.points)
        assertEquals(listOf(WallDistance(0, 900), WallDistance(3, 700)), moved.anchors)
        // неверный индекс — без изменений
        assertEquals(element, element.withAnchor(room, 9, distMm = 900))
    }

    @Test
    fun `DC-SCH-14 проём ставится двумя щелчками и едет вдоль стены`() {
        val door = openingFromTaps(room, OpeningKind.DOOR, 10.0, 1_000.0, 10.0, 1_900.0, key = "d")
        assertNotNull(door)
        assertEquals(listOf(Point(0, 1_000), Point(0, 1_900)), door.points)
        assertEquals(900, door.lengthMm())
        // слишком короткий проём не ставится
        assertNull(openingFromTaps(room, OpeningKind.DOOR, 10.0, 1_000.0, 10.0, 1_290.0))

        val moved = door.movedTo(room, 5.0, 1_500.0)
        assertEquals(listOf(Point(0, 1_050), Point(0, 1_950)), moved.points)
        assertEquals(OpeningKind.WINDOW, moved.withKind(OpeningKind.WINDOW).kind)
    }

    @Test
    fun `DC-SCH-15 перенос линии и контура округляется по сетке · привязки и размерные линии`() {
        val line = SchemeElement(
            "l",
            "NICHE",
            listOf(Point(0, 0), Point(3_000, 0)),
        )
        assertEquals(
            listOf(Point(500, -700), Point(3_500, -700)),
            line.movedBy(503.0, -698.0).points,
        )
        assertEquals(
            listOf(Point(500, 0), Point(3_500, 0)),
            line.movedTo(503.0, 2.0, room).points,
        )
        assertEquals(emptyList(), line.anchorsFor(room))

        val light = pointElement("e", "LIGHT", 500.0, 700.0, room)
        val dims = light.anchorDimensions(room)
        assertEquals(2, dims.size)
        assertEquals(Point(0, 700), dims[0].to)
        assertEquals("500", dims[0].text)
        assertEquals(Point(500, 0), dims[1].to)
        assertEquals("700", dims[1].text)
    }

    @Test
    fun `DC-SCH-16 тип из справочника и все известные элементы перенесены`() {
        assertEquals(ElementShape.AREA, SchemeElementTypes.fromMetric("CUSTOM", "Свой", "м²").shape)
        assertEquals(ElementShape.POINT, SchemeElementTypes.fromMetric("CUSTOM", "Свой", "шт").shape)
        assertEquals(10, SchemeElementTypes.all.size)
        assertEquals(
            listOf(
                "CHANDELIER", "LIGHT", "FIRE_SENSOR", "DIFFUSER", "PIPE",
                "LEVEL_CHANGE", "NICHE", "HIGH_WORK", "OUTER_CONTOUR", "SEPARATOR",
            ),
            SchemeElementTypes.all.map { it.code },
        )
        SchemeElementTypes.all.forEach { type ->
            assertNotNull(ElementSymbols.known[type.code], "нет знака для ${type.code}")
        }
        assertEquals("SEPARATOR", SchemeElementTypes.byCode("SEPARATOR")?.code)
        assertEquals(ElementShape.LINE, SchemeElementTypes.SEPARATOR.shape)
    }
}
