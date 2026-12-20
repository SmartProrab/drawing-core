package pro.smartprorab.drawing.scheme

import pro.smartprorab.drawing.model.Point

/**
 * Схема помещения: контур потолка и элементы монтажа.
 * Перенесено из smart_3 (`measure/kp-elements.ts`, `measure/walls.ts`) в общую библиотеку:
 * модели, условные знаки, привязка светильников и люстр к стенам, проёмы (окно и дверь).
 */

/** Форма элемента по единице метрики: штуки — точка, метры — ломаная, м² — контур. */
enum class ElementShape { POINT, LINE, AREA }

/** Тип элемента — строка-код метрики помещения (`LIGHT`, `CHANDELIER`, …); набор приходит из справочника. */
data class ElementType(
    val code: String,
    val name: String,
    val unit: String,
    val shape: ElementShape,
)

/** Расстояние от точечного элемента до стены: сторона [side] (от вершины side к следующей), [distMm] — мм. */
data class WallDistance(val side: Int, val distMm: Int)

/**
 * Элемент монтажа на схеме. [type] — код типа (см. [ElementType]), [points] — мм:
 * у точки одна координата, у ломаной — две и больше, у контура — три и больше.
 * [anchors] — до двух расстояний до непараллельных стен, для точечных элементов.
 */
data class SchemeElement(
    val key: String,
    val type: String,
    val points: List<Point>,
    val anchors: List<WallDistance> = emptyList(),
)

/** Проём на стене: отрезок из двух точек. [DOOR] — дверь, [WINDOW] — окно. */
enum class OpeningKind(val code: String, val title: String) {
    DOOR("DOOR", "Дверь"),
    WINDOW("WINDOW", "Окно"),
}

/** Откуда взят проём: поставил пользователь или перенесён с плана PDF. */
enum class OpeningSource { MANUAL, PLAN }

data class SchemeOpening(
    val key: String,
    val kind: OpeningKind,
    val points: List<Point>,
    val source: OpeningSource = OpeningSource.MANUAL,
)

/** Содержимое схемы — элементы и проёмы; контуры хранит [pro.smartprorab.drawing.model.Drawing]. */
data class SchemeContent(
    val elements: List<SchemeElement> = emptyList(),
    val openings: List<SchemeOpening> = emptyList(),
)
