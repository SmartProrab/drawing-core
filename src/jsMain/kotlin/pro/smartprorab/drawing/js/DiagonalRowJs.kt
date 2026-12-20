@file:OptIn(ExperimentalJsExport::class)
@file:JsExport
package pro.smartprorab.drawing.js

/** Диагональ для отрисовки: индексы концов, подпись вершин (`AC`) и длина в мм. */
class DiagonalRowJs(
    val from: Int,
    val to: Int,
    val label: String,
    val lengthMm: Int,
)
