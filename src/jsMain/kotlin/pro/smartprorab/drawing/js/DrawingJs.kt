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
import pro.smartprorab.drawing.edit.simplifyStroke as simplifyStrokeEdit
import pro.smartprorab.drawing.edit.translate
import pro.smartprorab.drawing.geometry.BuildMode
import pro.smartprorab.drawing.geometry.DiagonalLength
import pro.smartprorab.drawing.geometry.SideInput
import pro.smartprorab.drawing.geometry.areaTenthsM2
import pro.smartprorab.drawing.geometry.buildContour
import pro.smartprorab.drawing.geometry.buildByDiagonals
import pro.smartprorab.drawing.geometry.curvePolyline as curvePolylinePoints
import pro.smartprorab.drawing.geometry.curveRows
import pro.smartprorab.drawing.geometry.diagonal
import pro.smartprorab.drawing.geometry.diagonalRows
import pro.smartprorab.drawing.geometry.diagonalMm
import pro.smartprorab.drawing.geometry.interiorAnglesDeg
import pro.smartprorab.drawing.geometry.isValidDiagonal
import pro.smartprorab.drawing.geometry.levelTransitionMm as levelTransitionCurves
import pro.smartprorab.drawing.geometry.normalized
import pro.smartprorab.drawing.geometry.outlinePoints
import pro.smartprorab.drawing.geometry.perimeterTenthsM
import pro.smartprorab.drawing.geometry.possibleDiagonals
import pro.smartprorab.drawing.geometry.reversedWalk
import pro.smartprorab.drawing.geometry.setCurveSagitta
import pro.smartprorab.drawing.geometry.sideDirectionDeg
import pro.smartprorab.drawing.geometry.sidesAndAngles
import pro.smartprorab.drawing.geometry.toggleDiagonal
import pro.smartprorab.drawing.geometry.validate
import pro.smartprorab.drawing.geometry.vertexLabel
import pro.smartprorab.drawing.geometry.withCurve
import pro.smartprorab.drawing.geometry.withDiagonal
import pro.smartprorab.drawing.geometry.withoutCurve
import pro.smartprorab.drawing.geometry.withoutDiagonal
import pro.smartprorab.drawing.model.Contour
import pro.smartprorab.drawing.model.Curve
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
    return contour.toContourJs()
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
    return contour.toContourJs()
}

/** Удалить вершину; диагонали к ней уходят, остальные индексы пересчитываются. `null` — осталось бы < 3 вершин. */
fun deleteVertexWithDiagonals(
    points: Array<Array<Int>>,
    diagonals: Array<Array<Int>>,
    i: Int
): ContourJs? {
    val contour = points.toContour(diagonals).deleteVertex(i) ?: return null
    return contour.toContourJs()
}

/** Отразить контур по вертикальной оси через середину его габарита; диагонали остаются при своих вершинах. */
fun mirrorContour(points: Array<Array<Int>>, diagonals: Array<Array<Int>>): ContourJs {
    val contour = points.toContour(diagonals).mirrored()
    return contour.toContourJs()
}

/** Разрезать контур ломаной; у каждой части остаются только диагонали с обеими вершинами внутри неё. */
fun splitContour(
    points: Array<Array<Int>>,
    diagonals: Array<Array<Int>>,
    cut: Array<Array<Int>>
): Array<ContourJs>? = points.toContour(diagonals).split(cut.map { (x, y) -> Point(x, y) })
    ?.let { (a, b) -> arrayOf(a.toContourJs(), b.toContourJs()) }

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
        r.contour.toContourJs(),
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
private fun Array<Array<Int>>.toContour(
    diagonals: Array<Array<Int>> = emptyArray(),
    curves: Array<Array<Int>> = emptyArray(),
): Contour =
    Contour(
        points = map { (x, y) -> Point(x, y) },
        diagonals = diagonals.map { (from, to) -> diagonal(from, to) },
        curves = curves.map { c ->
            if (c.size == 3) Curve(c[0], c[1], c[2]) else Curve(-1, -1, 0)
        },
    )

private fun Contour.toJs(): Array<Array<Int>> = points.map { arrayOf(it.x, it.y) }.toTypedArray()

private fun Contour.diagonalsToJs(): Array<Array<Int>> =
    diagonals.map { arrayOf(it.from, it.to) }.toTypedArray()

private fun Contour.curvesToJs(): Array<Array<Int>> =
    curves.map { arrayOf(it.from, it.to, it.sagittaMm) }.toTypedArray()

private fun Contour.toContourJs(): ContourJs = ContourJs(toJs(), diagonalsToJs(), curvesToJs())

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

// --- 0.5.0: кривые стороны и свободный контур ---

/** Кривые стороны контура для отрисовки: сторона, подпись, стрелка, длина дуги и радиус. */
fun curveRows(points: Array<Array<Int>>, curves: Array<Array<Int>>): Array<CurveRowJs> =
    points.toContour(curves = curves).curveRows()
        .map { CurveRowJs(it.from, it.to, it.label, it.sagittaMm, it.lengthMm, it.radiusMm) }.toTypedArray()

/** Добавить/заменить кривую на стороне from→to (`sagittaMm != 0`). Возвращает новый список кривых. */
fun addCurve(
    points: Array<Array<Int>>,
    curves: Array<Array<Int>>,
    from: Int,
    to: Int,
    sagittaMm: Int
): Array<Array<Int>> = points.toContour(curves = curves).withCurve(from, to, sagittaMm).curvesToJs()

/** Убрать кривую со стороны from→to. */
fun removeCurve(curves: Array<Array<Int>>, from: Int, to: Int): Array<Array<Int>> =
    curves.filterNot { it.size >= 2 && it[0] == from && it[1] == to }.map { it.copyOf() }.toTypedArray()

/** Задать стрелку кривой; `0` — убрать кривую. */
fun setCurveSagitta(
    points: Array<Array<Int>>,
    curves: Array<Array<Int>>,
    from: Int,
    to: Int,
    sagittaMm: Int
): Array<Array<Int>> =
    points.toContour(curves = curves).setCurveSagitta(from, to, sagittaMm).curvesToJs()

/** Точки дуги от вершины from к to (включительно) для холста; прямая/невалидная — [a, b]. */
fun curvePolyline(
    points: Array<Array<Int>>,
    from: Int,
    to: Int,
    sagittaMm: Int,
    segments: Int = 16
): Array<Array<Int>> {
    if (from !in points.indices || to !in points.indices) return emptyArray()
    val a = points[from]
    val b = points[to]
    return curvePolylinePoints(Point(a[0], a[1]), Point(b[0], b[1]), sagittaMm, segments)
        .map { arrayOf(it.x, it.y) }.toTypedArray()
}

/** Ломаная контура с учётом кривых (для зеркала/экспорта/отрисовки): точки выборки дуг. */
fun outlinePoints(points: Array<Array<Int>>, curves: Array<Array<Int>>): Array<Array<Int>> =
    points.toContour(curves = curves).outlinePoints().map { arrayOf(it.x, it.y) }.toTypedArray()

/** Площадь с учётом кривых, м². */
fun areaM2WithCurves(points: Array<Array<Int>>, curves: Array<Array<Int>>): Double =
    points.toContour(curves = curves).areaTenthsM2().toInt() / 10.0

/** Периметр с учётом кривых (длина дуг), м. */
fun perimeterMWithCurves(points: Array<Array<Int>>, curves: Array<Array<Int>>): Double =
    points.toContour(curves = curves).perimeterTenthsM().toInt() / 10.0

/** Проверка контура вместе с диагоналями и кривыми; пусто — можно сохранять. */
fun validateContourWithCurves(
    points: Array<Array<Int>>,
    diagonals: Array<Array<Int>>,
    curves: Array<Array<Int>>
): Array<String> = points.toContour(diagonals, curves).validate().map { it.name }.toTypedArray()

/** Нормализовать контур и пересчитать индексы диагоналей и кривых. */
fun normalizeContourWithCurves(
    points: Array<Array<Int>>,
    diagonals: Array<Array<Int>>,
    curves: Array<Array<Int>>
): ContourJs = points.toContour(diagonals, curves).normalized().toContourJs()

/** Пары перекрывающихся контуров с учётом их кривых; curves — параллельный массив. */
fun overlappingContoursWithCurves(
    contours: Array<Array<Array<Int>>>,
    curves: Array<Array<Array<Int>>>
): Array<Array<Int>> =
    Drawing(contours.mapIndexed { i, p -> p.toContour(curves = curves.getOrElse(i) { emptyArray<Array<Int>>() }) })
        .validate().overlaps.map { (i, j) -> arrayOf(i, j) }.toTypedArray()

/** Переход уровня с учётом кривых сторон (общая граница аппроксимируется выборкой дуг). */
fun levelTransitionMmWithCurves(
    contours: Array<Array<Array<Int>>>,
    levels: Array<Int>,
    curves: Array<Array<Array<Int>>>
): Int = levelTransitionCurves(
    contours.mapIndexed { i, p -> p.toContour(curves = curves.getOrElse(i) { emptyArray<Array<Int>>() }) },
    levels.toList(),
)

/** Отразить контур: диагонали и кривые остаются при своих вершинах; знак кривой меняется при развороте. */
fun mirrorContourWithCurves(
    points: Array<Array<Int>>,
    diagonals: Array<Array<Int>>,
    curves: Array<Array<Int>>
): ContourJs = points.toContour(diagonals, curves).mirrored().toContourJs()

/** Вставить вершину на прямой стороне; диагонали и кривые пересчитываются. На кривой стороне — исключение. */
fun insertVertexWithGeometry(
    points: Array<Array<Int>>,
    diagonals: Array<Array<Int>>,
    curves: Array<Array<Int>>,
    side: Int,
    t: Double
): ContourJs = points.toContour(diagonals, curves).insertVertex(side, t).toContourJs()

/** Удалить вершину: диагонали/кривые к ней уходят, остальные индексы пересчитываются. */
fun deleteVertexWithGeometry(
    points: Array<Array<Int>>,
    diagonals: Array<Array<Int>>,
    curves: Array<Array<Int>>,
    i: Int
): ContourJs? = points.toContour(diagonals, curves).deleteVertex(i)?.toContourJs()

/**
 * Упростить свободный штрих (палец/мышь) до вершин контура: Рамер — Дуглас — Пекер.
 * [toleranceMm] — максимальное отклонение выброшенной точки от хорды, мм. Возвращает вершины без
 * замыкающей повтора; может быть меньше трёх — тогда контур ещё не готов.
 */
fun simplifyStroke(points: Array<Array<Int>>, toleranceMm: Int): Array<Array<Int>> =
    simplifyStrokeEdit(points.map { (x, y) -> Point(x, y) }, toleranceMm)
        .map { arrayOf(it.x, it.y) }.toTypedArray()
