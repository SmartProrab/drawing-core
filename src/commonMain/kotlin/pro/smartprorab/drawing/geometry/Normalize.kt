package pro.smartprorab.drawing.geometry

import pro.smartprorab.drawing.model.Contour
import pro.smartprorab.drawing.model.Diagonal
import pro.smartprorab.drawing.model.Point

/**
 * Приведение к виду хранения (drawing-core.md, 4):
 * 1. убрать подряд идущие одинаковые точки (и последнюю, если она равна первой — замыкание неявное);
 * 2. обход против часовой → по часовой, **вершина A остаётся первой**: [A, последняя, …, B].
 * 3. индексы диагоналей пересчитываются по тем же правилам: повтор точки получает индекс предыдущей,
 *    разворот обхода — зеркальная перестановка индексов; концы диагонали упорядочиваются.
 */
fun Contour.normalized(): Contour {
    val n = points.size
    // Индекс старой вершины → индекс в списке без подряд идущих и замыкающих повторов.
    val remap = IntArray(n) { it }
    val unique = ArrayList<Point>(n)
    var lastUnique = -1
    for (i in 0 until n) {
        if (i > 0 && points[i] == points[i - 1]) {
            remap[i] = lastUnique
        } else {
            unique += points[i]
            lastUnique = unique.lastIndex
            remap[i] = lastUnique
        }
    }
    if (unique.size > 1 && unique.first() == unique.last()) {
        val dropped = unique.lastIndex
        unique.removeAt(dropped)
        for (i in remap.indices) if (remap[i] == dropped) remap[i] = 0
    }

    val clockwise = if (unique.size >= 3 && copy(points = unique).twiceSignedAreaMm2() > 0) {
        val m = unique.size
        for (i in remap.indices) if (remap[i] > 0) remap[i] = m - remap[i]
        listOf(unique.first()) + unique.drop(1).reversed()
    } else {
        unique.toList()
    }
    val mappedDiagonals = diagonals.map { d ->
        val from = if (d.from in remap.indices) remap[d.from] else d.from
        val to = if (d.to in remap.indices) remap[d.to] else d.to
        diagonal(from, to)
    }
    return copy(points = clockwise, diagonals = mappedDiagonals)
}
