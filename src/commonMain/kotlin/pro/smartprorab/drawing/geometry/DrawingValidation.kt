package pro.smartprorab.drawing.geometry

enum class ContourIssue {
    TOO_FEW_POINTS,
    TOO_MANY_POINTS,
    ZERO_AREA,
    SELF_INTERSECTION,
    OUT_OF_BOUNDS,
    /** Диагональ соединяет несуществующие, совпадающие или соседние вершины. */
    DIAGONAL_INVALID,
    /** Одна и та же диагональ указана больше одного раза. */
    DIAGONAL_DUPLICATE,
    /** Кривая не на соседней стороне, нулевая/слишком большая стрелка или концы не по порядку обхода. */
    CURVE_INVALID,
    /** На одну сторону указано больше одной кривой. */
    CURVE_DUPLICATE,
}

enum class DrawingIssue { NO_CONTOURS, TOO_MANY_CONTOURS, CONTOURS_OVERLAP }

/** Проблемы чертежа: общие + по каждому контуру (индекс → проблемы). Пусто — можно сохранять. */
data class DrawingValidation(
    val drawing: Set<DrawingIssue>,
    val contours: Map<Int, Set<ContourIssue>>,
    /** Пары перекрывающихся контуров (i < j); неисправные контуры не проверяются. */
    val overlaps: List<Pair<Int, Int>> = emptyList()
) {
    val isValid: Boolean get() = drawing.isEmpty() && contours.isEmpty()
}
