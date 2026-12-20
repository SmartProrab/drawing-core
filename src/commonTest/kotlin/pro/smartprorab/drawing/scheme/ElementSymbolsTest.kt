package pro.smartprorab.drawing.scheme

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Знаки элементов — векторы smart_3 (`kp-elements.spec.ts`). */
class ElementSymbolsTest {

    @Test
    fun `DC-SCH-04 знак известного типа из реестра · неизвестного — по форме`() {
        assertEquals(5.5, ElementSymbols.of("LIGHT", ElementShape.POINT).radius)
        val unknown = ElementSymbols.of("NEW_METRIC", ElementShape.POINT, "Спот")
        assertEquals("С", unknown.letter)
        assertNotNull(unknown.path)
        assertNotNull(ElementSymbols.of("NEW_LINE", ElementShape.LINE).dash)
        assertNull(ElementSymbols.of("NEW_AREA", ElementShape.AREA).dash)
    }

    @Test
    fun `DC-SCH-05 знаки светильника · люстры · окна и двери`() {
        val chandelier = ElementSymbols.of("CHANDELIER", ElementShape.POINT)
        val light = ElementSymbols.of("LIGHT", ElementShape.POINT)
        assertTrue(chandelier.path!!.contains("H9"))
        assertTrue(light.path!!.contains("L3.2 3.2"))
        assertEquals("#ca8a04", light.color)
        assertEquals("#b45309", chandelier.color)

        val door = ElementSymbols.opening(OpeningKind.DOOR)
        val window = ElementSymbols.opening(OpeningKind.WINDOW)
        assertTrue(door.leaf)
        assertEquals(false, window.leaf)
        assertEquals("Дверь", OpeningKind.DOOR.title)
        assertEquals("Окно", OpeningKind.WINDOW.title)
        // разделительный профиль — тоже элемент схемы (ломаная, знак по умолчанию как в smart_3)
        val separator = ElementSymbols.of("SEPARATOR", ElementShape.LINE)
        assertEquals("#475569", separator.color)
        assertEquals("6 3", separator.dash)
        assertEquals(3.0, separator.width)
    }

    @Test
    fun `словарь типов smart_3 — формы по единицам и поиск`() {
        assertEquals(ElementShape.POINT, SchemeElementTypes.LIGHT.shape)
        assertEquals(ElementShape.LINE, SchemeElementTypes.LEVEL_CHANGE.shape)
        assertEquals(ElementShape.AREA, SchemeElementTypes.HIGH_WORK.shape)
        assertEquals("LIGHT", SchemeElementTypes.byCode("LIGHT")?.code)
        assertNull(SchemeElementTypes.byCode("NOPE"))
        assertEquals(ElementShape.POINT, SchemeElementTypes.shapeOfUnit("шт"))
        assertEquals(ElementShape.AREA, SchemeElementTypes.shapeOfUnit("м²"))
        assertEquals(ElementShape.LINE, SchemeElementTypes.shapeOfUnit("пог. м"))
    }
}
