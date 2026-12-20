package pro.smartprorab.drawing.scheme

import pro.smartprorab.drawing.model.Point
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Привязка элементов и проёмов к стенам — векторы smart_3 (`walls.spec.ts`). */
class WallsTest {

    // 3230 × 5600 по часовой: сторона 0 — левая, 1 — верхняя, 2 — правая, 3 — нижняя
    private val room = listOf(Point(0, 0), Point(0, 5_600), Point(3_230, 5_600), Point(3_230, 0))

    @Test
    fun `DC-SCH-01 две ближайшие непараллельные стены с расстояниями`() {
        assertEquals(
            listOf(WallDistance(0, 500), WallDistance(3, 700)),
            nearestWalls(room, Point(500, 700)),
        )
        val nearBottom = nearestWalls(room, Point(1_600, 100))
        assertEquals(WallDistance(3, 100), nearBottom[0])
        assertTrue(nearBottom[1].side == 0 || nearBottom[1].side == 2)
    }

    @Test
    fun `DC-SCH-02 положение по расстояниям до двух стен`() {
        val p = positionFromWalls(
            room,
            listOf(WallDistance(0, 800), WallDistance(3, 1_200)),
            Point(500, 700),
        )
        assertEquals(Point(800, 1_200), p)
        assertNull(positionFromWalls(room, listOf(WallDistance(0, 1)), Point(1, 1)))
        assertNull(
            positionFromWalls(room, listOf(WallDistance(0, 1), WallDistance(2, 1)), Point(1, 1)),
        )
    }

    @Test
    fun `DC-SCH-03 основание размерной линии и привязка проёма к стене`() {
        assertEquals(Point(0, 700), footOnWall(room, 0, Point(500, 700)))
        val snap = snapToWall(room, Point(90, 2_000))
        assertEquals(0, snap?.side)
        assertEquals(Point(0, 2_000), snap?.at)
        assertEquals(90.0, snap?.distMm)
    }

    @Test
    fun `расстояние до стены и вырожденный контур`() {
        assertEquals(600.0, distanceToWall(room, 3, Point(100, 600)))
        assertEquals(emptyList(), nearestWalls(emptyList(), Point(0, 0)))
        assertNull(snapToWall(emptyList(), Point(0, 0)))
    }
}
