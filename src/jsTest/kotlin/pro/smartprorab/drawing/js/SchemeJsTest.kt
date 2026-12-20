package pro.smartprorab.drawing.js

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** JS-фасад схемы помещения: светильник, люстра, окно, дверь, привязка к стенам. */
class SchemeJsTest {

    private val room = arrayOf(arrayOf(0, 0), arrayOf(0, 5_600), arrayOf(3_230, 5_600), arrayOf(3_230, 0))

    @Test
    fun `DC-JS-SCH-01 знаки элементов и проёмов`() {
        assertEquals(5.5, elementSymbol("LIGHT", "POINT", "").radius)
        assertEquals("С", elementSymbol("NEW", "POINT", "Спот").letter)
        assertEquals("#b45309", elementSymbol("CHANDELIER", "POINT", "").color)
        assertTrue(openingSymbol("DOOR").leaf)
        assertFalse(openingSymbol("WINDOW").leaf)
        assertEquals("LIGHT", elementType("LIGHT")?.code)
        assertEquals("POINT", elementShapeOfUnit("шт"))
        assertEquals(10, elementTypes().size)
        assertTrue(elementTypes().any { it.code == "SEPARATOR" })
        assertEquals("LINE", elementTypeOf("CUSTOM", "Свой", "пог. м").shape)
    }

    @Test
    fun `DC-JS-SCH-02 значения и формат счёта`() {
        assertEquals(1.0, elementValue(arrayOf(arrayOf(0, 0)), "POINT"))
        assertEquals(7.0, elementValue(arrayOf(arrayOf(0, 0), arrayOf(3_000, 0), arrayOf(3_000, 4_000)), "LINE"))
        assertEquals("7,0", formatCount(7.04, "LINE"))
        assertEquals(1, minPoints("POINT"))
        assertEquals(200, maxPoints("AREA"))
    }

    @Test
    fun `DC-JS-SCH-03 привязка к стенам`() {
        assertEquals(listOf(0 to 500, 3 to 700), nearestWalls(room, 500, 700).map { it.side to it.distMm })
        assertEquals(
            listOf(800, 1_200),
            positionFromWalls(room, arrayOf(arrayOf(0, 800), arrayOf(3, 1_200)), 500, 700)?.toList(),
        )
        assertEquals(listOf(0, 700), footOnWall(room, 0, 500, 700).toList())
        val snap = snapToWall(room, 90, 2_000)
        assertNotNull(snap)
        assertEquals(0, snap.side)
        assertEquals(listOf(0, 2_000), snap.at.toList())
    }

    @Test
    fun `DC-JS-SCH-04 окно и дверь на стене`() {
        assertEquals(
            listOf(0 to 1_000, 0 to 900),
            openingPlacement(room, arrayOf(arrayOf(0, 1_000), arrayOf(0, 1_900)))?.let {
                listOf(it.side to it.offsetMm, it.side to it.widthMm)
            },
        )
        assertEquals(
            listOf(listOf(0, 2_000), listOf(0, 3_200)),
            placeOpening(room, 0, 2_000, 1_200)?.map { it.toList() },
        )
        val glyph = openingGlyph(arrayOf(arrayOf(0, 0), arrayOf(0, 1_000)))
        assertNotNull(glyph)
        assertEquals(1_000.0, glyph.widthMm)
        assertEquals(listOf(-1_000, 0), glyph.leafEnd.toList())
        assertEquals(1_000, openingLengthMm(arrayOf(arrayOf(0, 0), arrayOf(0, 1_000))))
    }

    @Test
    fun `DC-JS-SCH-05 проверки элемента и проёма`() {
        assertTrue(validateElement(arrayOf(arrayOf(100, 100)), "LIGHT", emptyArray(), emptyArray()).isEmpty())
        assertEquals(
            listOf("TOO_MANY_POINTS"),
            validateElement(arrayOf(arrayOf(0, 0), arrayOf(1, 1)), "LIGHT", emptyArray(), emptyArray()).toList(),
        )
        assertEquals(
            listOf("TOO_MANY_POINTS"),
            validateElementByShape(arrayOf(arrayOf(0, 0), arrayOf(1, 1)), "POINT", emptyArray(), emptyArray()).toList(),
        )
        assertTrue(validateElementByShape(arrayOf(arrayOf(100, 100)), "POINT", emptyArray(), emptyArray()).isEmpty())
        assertEquals(listOf("TOO_SHORT"), validateOpening(arrayOf(arrayOf(0, 0), arrayOf(0, 299))).toList())
        assertEquals(300, minOpeningMm())
    }

    @Test
    fun `DC-JS-SCH-06 все элементы и правка схемы через JS`() {
        // установка точечного элемента на сетку и привязки к стенам
        val light = pointElement("e", "LIGHT", 503.0, 698.0, room, 10)
        assertEquals(listOf(listOf(500, 700)), light.points.map { it.toList() })
        assertEquals(listOf(0 to 500, 3 to 700), light.anchors.map { it.side to it.distMm })

        // правка расстояния до стены — элемент переезжает
        val moved = setElementAnchor(light, room, 0, 0, 900)
        assertEquals(listOf(listOf(900, 700)), moved.points.map { it.toList() })
        assertEquals(listOf(0 to 900, 3 to 700), moved.anchors.map { it.side to it.distMm })

        // перенос и размерные линии
        val movedTo = moveElementTo(light, 503.0, 698.0, room, 10)
        assertEquals(listOf(listOf(500, 700)), movedTo.points.map { it.toList() })
        val dims = elementAnchorDimensions(light, room)
        assertEquals(2, dims.size)
        assertEquals(listOf(0, 700), dims[0].to.toList())
        assertEquals("500", dims[0].text)
        assertEquals(500, snapToGrid(503.0, 10))

        // линия: сдвиг по сетке
        val shifted = moveElementBy(
            SchemeElementJs("l", "NICHE", arrayOf(arrayOf(0, 0), arrayOf(3_000, 0)), emptyArray()),
            503.0,
            -698.0,
            room,
            10,
        )
        assertEquals(listOf(listOf(500, -700), listOf(3_500, -700)), shifted.points.map { it.toList() })

        // проём двумя щелчками и перенос вдоль стены
        val door = openingFromTaps("d", "DOOR", 10.0, 1_000.0, 10.0, 1_900.0, room, 10)
        assertNotNull(door)
        assertEquals(listOf(listOf(0, 1_000), listOf(0, 1_900)), door.points.map { it.toList() })
        val shiftedDoor = moveOpeningTo(door, room, 5.0, 1_500.0, 10)
        assertEquals(listOf(listOf(0, 1_050), listOf(0, 1_950)), shiftedDoor.points.map { it.toList() })
        assertEquals("WINDOW", openingWithKind(shiftedDoor, "WINDOW").kind)
    }
}
