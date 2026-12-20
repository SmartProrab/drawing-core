package pro.smartprorab.drawing.geometry

import pro.smartprorab.drawing.model.Contour
import pro.smartprorab.drawing.model.Diagonal
import kotlin.math.abs

/** Диагональ для отрисовки: пара индексов, подпись вершин и длина в мм. */
data class DiagonalRow(val from: Int, val to: Int, val label: String, val lengthMm: Int)

/** Упорядочить концы диагонали: направление не задаёт, поэтому `(2, 0)` и `(0, 2)` — одна диагональ. */
fun diagonal(from: Int, to: Int): Diagonal = if (from <= to) Diagonal(from, to) else Diagonal(to, from)

/** Пара задаёт диагональ: обе вершины существуют, не совпадают и не соседние (сторона — не диагональ). */
fun isValidDiagonal(pointsSize: Int, from: Int, to: Int): Boolean {
    if (from !in 0 until pointsSize || to !in 0 until pointsSize || from == to) return false
    val distance = abs(from - to)
    return distance != 1 && distance != pointsSize - 1
}

fun Contour.isValidDiagonal(value: Diagonal): Boolean =
    isValidDiagonal(points.size, value.from, value.to)

/** Подпись диагонали: имена её концов, например `AC`. */
fun Diagonal.label(): String = vertexLabel(from) + vertexLabel(to)

/** Все возможные диагонали контура: пары несоседних вершин, по одной на пару, `from < to`. */
fun Contour.possibleDiagonals(): List<Diagonal> = buildList {
    for (i in points.indices) {
        for (j in i + 2 until points.size) {
            if (i == 0 && j == points.lastIndex) continue
            add(Diagonal(i, j))
        }
    }
}

/**
 * Выбранные диагонали для отрисовки и подписей. Пары, которые уже не являются диагоналями
 * (например, после удаления вершины), пропускаются — их покажет `validate()`.
 */
fun Contour.diagonalRows(): List<DiagonalRow> = diagonals.mapNotNull { d ->
    if (!isValidDiagonal(d)) return@mapNotNull null
    val value = diagonal(d.from, d.to)
    DiagonalRow(value.from, value.to, value.label(), diagonalMm(value.from, value.to))
}

/** Добавить диагональ, если пара допустима и её ещё нет. Иначе контур не меняется. */
fun Contour.withDiagonal(from: Int, to: Int): Contour {
    if (!isValidDiagonal(points.size, from, to)) return this
    val value = diagonal(from, to)
    if (diagonals.any { diagonal(it.from, it.to) == value }) return this
    return copy(diagonals = diagonals + value)
}

/** Убрать выбранную диагональ; несуществующая или недопустимая пара ничего не меняет. */
fun Contour.withoutDiagonal(from: Int, to: Int): Contour {
    if (!isValidDiagonal(points.size, from, to)) return this
    val value = diagonal(from, to)
    return copy(diagonals = diagonals.filterNot { diagonal(it.from, it.to) == value })
}

/** Переключить диагональ: есть — убрать, нет — добавить. */
fun Contour.toggleDiagonal(from: Int, to: Int): Contour =
    if (isValidDiagonal(points.size, from, to) && diagonals.any { diagonal(it.from, it.to) == diagonal(from, to) }) {
        withoutDiagonal(from, to)
    } else {
        withDiagonal(from, to)
    }

fun Contour.addDiagonal(from: Int, to: Int): Contour = withDiagonal(from, to)

fun Contour.removeDiagonal(from: Int, to: Int): Contour = withoutDiagonal(from, to)
