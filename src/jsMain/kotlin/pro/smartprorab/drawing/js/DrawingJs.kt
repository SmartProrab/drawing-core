@file:OptIn(ExperimentalJsExport::class)
@file:JsExport
package pro.smartprorab.drawing.js

import pro.smartprorab.drawing.edit.Snap
import pro.smartprorab.drawing.edit.SnapOptions
import pro.smartprorab.drawing.edit.deleteVertex
import pro.smartprorab.drawing.edit.insertVertex
import pro.smartprorab.drawing.edit.moveVertex
import pro.smartprorab.drawing.edit.mirrored
import pro.smartprorab.drawing.edit.split
import pro.smartprorab.drawing.edit.translate
import pro.smartprorab.drawing.geometry.BuildMode
import pro.smartprorab.drawing.geometry.DiagonalLength
import pro.smartprorab.drawing.geometry.SideInput
import pro.smartprorab.drawing.geometry.areaTenthsM2
import pro.smartprorab.drawing.geometry.buildContour
import pro.smartprorab.drawing.geometry.buildByDiagonals
import pro.smartprorab.drawing.geometry.diagonal
import pro.smartprorab.drawing.geometry.diagonalRows
import pro.smartprorab.drawing.geometry.diagonalMm
import pro.smartprorab.drawing.geometry.interiorAnglesDeg
import pro.smartprorab.drawing.geometry.isValidDiagonal
import pro.smartprorab.drawing.geometry.normalized
import pro.smartprorab.drawing.geometry.perimeterTenthsM
import pro.smartprorab.drawing.geometry.possibleDiagonals
import pro.smartprorab.drawing.geometry.reversedWalk
import pro.smartprorab.drawing.geometry.sideDirectionDeg
import pro.smartprorab.drawing.geometry.sidesAndAngles
import pro.smartprorab.drawing.geometry.toggleDiagonal
import pro.smartprorab.drawing.geometry.validate
import pro.smartprorab.drawing.geometry.vertexLabel
import pro.smartprorab.drawing.geometry.withDiagonal
import pro.smartprorab.drawing.geometry.withoutDiagonal
import pro.smartprorab.drawing.model.Contour
import pro.smartprorab.drawing.model.Diagonal
import pro.smartprorab.drawing.model.Drawing
import pro.smartprorab.drawing.model.Point
import kotlin.math.roundToInt

// --- вычисления ---
fun areaM2(points: Array<Array<Int>>): Double = points.toContour().areaTenthsM2().toInt() / 10.0

fun perimeterM(points: Array<Array<Int>>): Double = points.toContour().perimeterTenthsM().toInt() / 10.0

fun diagonalMm(points: Array<Array<Int>>, i: Int, j: Int): Int = points.toContour().diagonalMm(i, j)

fun interiorAnglesDeg(points: Array<Array<Int>>): Array<Double> =
    points.toContour().interiorAnglesDeg().toTypedArray()

fun sidesAndAngles(points: Array<Array<Int>>): Array<SideRowJs> =
    points.toContour().sidesAndAngles().map { SideRowJs(it.label, it.lengthMm, it.angleDeg) }.toTypedArray()

fun sideDirectionDeg(points: Array<Array<Int>>, i: Int): Double = points.toContour().sideDirectionDeg(i)

fun label(i: Int): String = vertexLabel(i)

// --- нормализация и проверки ---
fun normalize(points: Array<Array<Int>>): Array<Array<Int>> = points.toContour().normalized().toJs()

fun validate(points: Array<Array<Int>>): Array<String> =
    points.toContour().validate().map { it.name }.toTypedArray()

// --- диагонали ---

/** Все возможные диагонали: пары индексов несоседних вершин, `from < to`. */
fun possibleDiagonals(points: Array<Array<Int>>): Array<Array<Int>> =
    points.toContour().possibleDiagonals().map { arrayOf(it.from, it.to) }.toTypedArray()

/** Выбранные диагонали с подписями и длинами; недопустимые пары пропускаются. */
fun diagonalRows(points: Array<Array<Int>>, diagonals: Array<Array<Int>>): Array<DiagonalRowJs> =
    points.toContour(diagonals).diagonalRows()
        .map { DiagonalRowJs(it.from, it.to, it.label, it.lengthMm) }.toTypedArray()

/** Проверка контура вместе с диагоналями: коды [ContourIssue], пусто — можно сохранять. */
fun validateContour(points: Array<Array<Int>>, diagonals: Array<Array<Int>>): Array<String> =
    points.toContour(diagonals).validate().map { it.name }.toTypedArray()

/** Нормализовать контур и пересчитать индексы его диагоналей. */
fun normalizeContour(points: Array<Array<Int>>, diagonals: Array<Array<Int>>): ContourJs {
    val contour = points.toContour(diagonals).normalized()
    return ContourJs(contour.toJs(), contour.diagonalsToJs())
}

/** Добавить диагональ, если пара допустима и её ещё нет. */
fun addDiagonal(
    points: Array<Array<Int>>,
    diagonals: Array<Array<Int>>,
    i: Int,
    j: Int
): Array<Array<Int>> = points.toContour(diagonals).withDiagonal(i, j).diagonalsToJs()

/** Убрать диагональ; несуществующая пара ничего не меняет. */
fun removeDiagonal(diagonals: Array<Array<Int>>, i: Int, j: Int): Array<Array<Int>> =
    diagonals.map { (a, b) -> diagonal(a, b) }
        .filterNot { it == diagonal(i, j) }
        .map { arrayOf(it.from, it.to) }.toTypedArray()

/** Добавить или убрать диагональ. */
fun toggleDiagonal(
    points: Array<Array<Int>>,
    diagonals: Array<Array<Int>>,
    i: Int,
    j: Int
): Array<Array<Int>> = points.toContour(diagonals).toggleDiagonal(i, j).diagonalsToJs()

/** Вставить вершину на стороне [side] и сдвинуть индексы диагоналей вместе с вершинами. */
fun insertVertexWithDiagonals(
    points: Array<Array<Int>>,
    diagonals: Array<Array<Int>>,
    side: Int,
    t: Double
): ContourJs {
    val contour = points.toContour(diagonals).insertVertex(side, t)
    return ContourJs(contour.toJs(), contour.diagonalsToJs())
}

/** Удалить вершину; диагонали к ней уходят, остальные индексы пересчитываются. `null` — осталось бы < 3 вершин. */
fun deleteVertexWithDiagonals(
    points: Array<Array<Int>>,
    diagonals: Array<Array<Int>>,
    i: Int
): ContourJs? {
    val contour = points.toContour(diagonals).deleteVertex(i) ?: return null
    return ContourJs(contour.toJs(), contour.diagonalsToJs())
}

/** Отразить контур по вертикальной оси через середину его габарита; диагонали остаются при своих вершинах. */
fun mirrorContour(points: Array<Array<Int>>, diagonals: Array<Array<Int>>): ContourJs {
    val contour = points.toContour(diagonals).mirrored()
    return ContourJs(contour.toJs(), contour.diagonalsToJs())
}

/** Разрезать контур ломаной; у каждой части остаются только диагонали с обеими вершинами внутри неё. */
fun splitContour(
    points: Array<Array<Int>>,
    diagonals: Array<Array<Int>>,
    cut: Array<Array<Int>>
): Array<ContourJs>? = points.toContour(diagonals).split(cut.map { (x, y) -> Point(x, y) })
    ?.let { (a, b) -> arrayOf(ContourJs(a.toJs(), a.diagonalsToJs()), ContourJs(b.toJs(), b.diagonalsToJs())) }

// --- построение ---
/** mode — "AUTO_CLOSE" или "ADJUST"; rows — [[angleDeg, lengthMm], …]. */
fun build(
    rows: Array<Array<Double>>,
    mode: String,
    startX: Int,
    startY: Int,
    startDirectionDeg: Double
): BuildResultJs {
    val r = buildContour(rows.toInputs(), BuildMode.valueOf(mode), Point(startX, startY), startDirectionDeg)
    return BuildResultJs(r.contour.toJs(), r.angularMisclosureDeg, r.linearMisclosureMm, r.linearMisclosureRatio)
}

/**
 * Построение по всем сторонам и диагоналям: `sides` — длины сторон `[AB, BC, …]`, `diagonals` — `[[from, to, lengthMm], …]`.
 * Триангуляция, как в SmartDraw; возвращает контур (с диагоналями) и невязки длин в мм.
 */
fun buildByDiagonals(
    sides: Array<Int>,
    diagonals: Array<Array<Int>>,
    startX: Int,
    startY: Int,
    startDirectionDeg: Double
): DiagonalBuildResultJs {
    val r = buildByDiagonals(
        sides.toList(),
        diagonals.map { (from, to, length) -> DiagonalLength(from, to, length) },
        Point(startX, startY),
        startDirectionDeg,
    )
    return DiagonalBuildResultJs(
        ContourJs(r.contour.toJs(), r.contour.diagonalsToJs()),
        r.maxErrorMm,
        r.rmsErrorMm,
        r.checkedCount,
    )
}

fun reversedWalk(rows: Array<Array<Double>>): Array<Array<Double>> =
    rows.toInputs().reversedWalk().map { arrayOf(it.angleDeg, it.lengthMm.toDouble()) }.toTypedArray()

// --- правка ---
fun moveVertex(
    points: Array<Array<Int>>,
    i: Int,
    x: Double,
    y: Double,
    gridMm: Int,
    orthoToleranceDeg: Double,
    snapEnabled: Boolean
): MoveResultJs {
    val r = points.toContour().moveVertex(i, x, y, SnapOptions(gridMm, orthoToleranceDeg, snapEnabled))
    return MoveResultJs(r.contour.toJs(), r.snaps.map(Snap::name).toTypedArray())
}

fun insertVertex(points: Array<Array<Int>>, side: Int, t: Double): Array<Array<Int>> =
    points.toContour().insertVertex(side, t).toJs()

/** `null` — останется меньше 3 вершин. */
fun deleteVertex(points: Array<Array<Int>>, i: Int): Array<Array<Int>>? =
    points.toContour().deleteVertex(i)?.toJs()

fun translate(points: Array<Array<Int>>, dxMm: Int, dyMm: Int): Array<Array<Int>> =
    points.toContour().translate(dxMm, dyMm).toJs()

// --- преобразования (не экспортируются: private) ---
private fun Array<Array<Int>>.toContour(diagonals: Array<Array<Int>> = emptyArray()): Contour =
    Contour(
        points = map { (x, y) -> Point(x, y) },
        diagonals = diagonals.map { (from, to) -> diagonal(from, to) },
    )

private fun Contour.toJs(): Array<Array<Int>> = points.map { arrayOf(it.x, it.y) }.toTypedArray()

private fun Contour.diagonalsToJs(): Array<Array<Int>> =
    diagonals.map { arrayOf(it.from, it.to) }.toTypedArray()

private fun Array<Array<Double>>.toInputs(): List<SideInput> =
    map { (angle, length) -> SideInput(angle, length.roundToInt()) }

// --- 0.2.0: несколько уровней ---

/** Пары индексов перекрывающихся контуров [[i, j], …]; неисправные контуры не проверяются. */
fun overlappingContours(contours: Array<Array<Array<Int>>>): Array<Array<Int>> =
    Drawing(contours.map { it.toContour() }).validate().overlaps
        .map { (i, j) -> arrayOf(i, j) }.toTypedArray()

fun levelTransitionMm(contours: Array<Array<Array<Int>>>, levels: Array<Int>): Int =
    pro.smartprorab.drawing.geometry.levelTransitionMm(contours.map { it.toContour() }, levels.toList())

/** Две части [[…], […]] или null — линия не делит контур. */
fun split(points: Array<Array<Int>>, cut: Array<Array<Int>>): Array<Array<Array<Int>>>? =
    points.toContour().split(cut.map { (x, y) -> Point(x, y) })?.let { (a, b) -> arrayOf(a.toJs(), b.toJs()) }

// --- 0.3.0: зеркало ---

/** Контуры, отражённые вместе по вертикальной оси через середину общего габарита; порядок тот же, обход по часовой. */
fun mirror(contours: Array<Array<Array<Int>>>): Array<Array<Array<Int>>> =
    Drawing(contours.map { it.toContour() }).mirrored().contours.map { it.toJs() }.toTypedArray()
