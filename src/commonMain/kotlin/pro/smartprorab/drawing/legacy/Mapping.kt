package pro.smartprorab.drawing.legacy

import pro.smartprorab.drawing.geometry.areaTenthsM2
import pro.smartprorab.drawing.geometry.diagonal
import pro.smartprorab.drawing.geometry.isValidDiagonal
import pro.smartprorab.drawing.geometry.label
import pro.smartprorab.drawing.geometry.perimeterTenthsM
import pro.smartprorab.drawing.geometry.vertexIndex
import pro.smartprorab.drawing.model.Contour
import pro.smartprorab.drawing.model.Diagonal
import pro.smartprorab.drawing.model.Drawing
import pro.smartprorab.drawing.model.Point

/*
 * Формат SP ↔ модель. Нужен переносу `rv_measure` / `jrn_measure` (smart_3, docs/migration/measure.md) и тестам.
 * Площадь и периметр из SP не используются — считаются по точкам (kmp-mobile-app #2, #4).
 * Диагонали SP — пары букв вершин (`AC`); в модели это пары индексов, поэтому переносим их как есть.
 */

fun Measure.toContour(): Contour {
    val source = points.map { it.toPoint() }
    return Contour(points = source, diagonals = diagonals.mapNotNull { parseDiagonal(it, source.size) })
}

fun RoomMeasure.toDrawing(): Drawing = Drawing(contours = measure.map(Measure::toContour))

fun Contour.toMeasure(): Measure = Measure(
    points = points.map(Point::toDto),
    diagonals = diagonals.map { it.label() },
    area = areaTenthsM2() / 10.0,
    perimeter = perimeterTenthsM() / 10.0,
)

/** Помещение и версия — данные хранения SP, в модели их нет. */
fun Drawing.toRoomMeasure(roomId: Int, ver: Long?): RoomMeasure = RoomMeasure(
    roomId = roomId,
    measure = contours.map(Contour::toMeasure),
    area = areaTenthsM2() / 10.0,
    perimeter = perimeterTenthsM() / 10.0,
    ver = ver,
)

/**
 * `AC` → пара индексов. Подпись из нескольких букв неоднозначна (`AA` — это `A`+`A` или вершина `AA`),
 * поэтому перебираем варианты разделения и берём первый, который задаёт допустимую диагональ.
 */
private fun parseDiagonal(label: String, pointsSize: Int): Diagonal? {
    val text = label.trim().uppercase()
    if (text.length < 2) return null
    for (cut in 1 until text.length) {
        val from = vertexIndex(text.substring(0, cut)) ?: continue
        val to = vertexIndex(text.substring(cut)) ?: continue
        if (isValidDiagonal(pointsSize, from, to)) return diagonal(from, to)
    }
    return null
}
