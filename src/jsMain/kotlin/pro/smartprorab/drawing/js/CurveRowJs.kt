@file:OptIn(ExperimentalJsExport::class)
@file:JsExport
package pro.smartprorab.drawing.js

/** Кривая сторона для отрисовки: сторона, подпись, стрелка, длина дуги и радиус (мм). */
class CurveRowJs(
    val from: Int,
    val to: Int,
    val label: String,
    val sagittaMm: Int,
    val lengthMm: Int,
    val radiusMm: Int,
)
