package pro.smartprorab.drawing.model

/**
 * Диагональ контура — отрезок между вершинами [from] и [to] (индексы в [Contour.points]).
 * Каноническая запись — `from <= to`: порядок концов не задаёт направление.
 * Проверка пары, подпись и длина — в `geometry/Diagonals.kt`.
 */
data class Diagonal(val from: Int, val to: Int)
