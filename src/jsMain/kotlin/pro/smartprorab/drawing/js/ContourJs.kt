@file:OptIn(ExperimentalJsExport::class)
@file:JsExport
package pro.smartprorab.drawing.js

/** Контур с выбранными диагоналями: точки `[[x, y], …]` и пары индексов `[[i, j], …]`. */
class ContourJs(
    val points: Array<Array<Int>>,
    val diagonals: Array<Array<Int>>,
)

/** Результат построения по сторонам и диагоналям: контур с выбранными диагоналями и невязки длин. */
class DiagonalBuildResultJs(
    val contour: ContourJs,
    val maxErrorMm: Double,
    val rmsErrorMm: Double,
    val checkedCount: Int,
)
