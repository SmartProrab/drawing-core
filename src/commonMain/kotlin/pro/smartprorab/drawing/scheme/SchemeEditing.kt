package pro.smartprorab.drawing.scheme

import pro.smartprorab.drawing.model.Point
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Шаг сетки для расстановки элементов — как в smart_3, мм. */
const val SCHEME_GRID_MM = 10

/** Координата на сетке [gridMm], half-up; `gridMm <= 0` — без привязки. */
fun snapToGrid(valueMm: Double, gridMm: Int = SCHEME_GRID_MM): Int =
    if (gridMm <= 0) valueMm.roundToInt() else (valueMm / gridMm).roundToInt() * gridMm

fun Point.snappedToGrid(gridMm: Int = SCHEME_GRID_MM): Point =
    Point(snapToGrid(x.toDouble(), gridMm), snapToGrid(y.toDouble(), gridMm))

/**
 * Точечный элемент по щелчку: координата округляется на сетку, привязки к стенам считаются сразу
 * (как `addElement` в `useSchemeEditor`). Для ломаной/контура используйте [SchemeElement] с точками напрямую.
 */
fun pointElement(
    key: String,
    typeCode: String,
    xMm: Double,
    yMm: Double,
    contour: List<Point>,
    gridMm: Int = SCHEME_GRID_MM,
): SchemeElement {
    val p = Point(snapToGrid(xMm, gridMm), snapToGrid(yMm, gridMm))
    return SchemeElement(key = key, type = typeCode, points = listOf(p), anchors = nearestWalls(contour, p))
}

/** Привязки элемента к стенам: у точечного — две ближайшие непараллельные, у остальных — пусто. */
fun SchemeElement.anchorsFor(contour: List<Point>): List<WallDistance> =
    if (points.size == 1) nearestWalls(contour, points[0]) else emptyList()

/** Пересчитать привязки элемента после переноса/деформации. */
fun SchemeElement.withRefreshedAnchors(contour: List<Point>): SchemeElement =
    copy(anchors = anchorsFor(contour))

/**
 * Изменить одну привязку точечного элемента (сторону и/или расстояние) и переставить его на пересечение
 * смещённых стен — как `setAnchor` в редакторе smart_3. Если стен меньше двух или они параллельны,
 * элемент остаётся на месте, но исправленная привязка сохраняется.
 */
fun SchemeElement.withAnchor(
    contour: List<Point>,
    index: Int,
    side: Int? = null,
    distMm: Int? = null,
): SchemeElement {
    if (points.size != 1 || index !in anchors.indices) return this
    val updated = anchors.mapIndexed { i, a ->
        if (i == index) WallDistance(side ?: a.side, distMm ?: a.distMm) else a
    }
    val moved = positionFromWalls(contour, updated, points[0])
    return if (moved == null) copy(anchors = updated) else copy(points = listOf(moved), anchors = updated)
}

/**
 * Перенести элемент так, чтобы его первая точка встала в ([xMm], [yMm]) на сетке; для точечного
 * пересчитываются привязки. Для ломаной/контура остальные точки смещаются на ту же дельту.
 */
fun SchemeElement.movedTo(
    xMm: Double,
    yMm: Double,
    contour: List<Point>,
    gridMm: Int = SCHEME_GRID_MM,
): SchemeElement {
    if (points.isEmpty()) return this
    val target = Point(snapToGrid(xMm, gridMm), snapToGrid(yMm, gridMm))
    val dx = target.x - points[0].x
    val dy = target.y - points[0].y
    val moved = points.map { Point(it.x + dx, it.y + dy) }
    return copy(
        points = moved,
        anchors = if (moved.size == 1) nearestWalls(contour, target) else anchors,
    )
}

/**
 * Сдвинуть элемент на [dxMm]/[dyMm] с округлением дельты к сетке (перетаскивание ломаной и контура).
 * Для точечного элемента с переданным [contour] привязки пересчитываются.
 */
fun SchemeElement.movedBy(
    dxMm: Double,
    dyMm: Double,
    contour: List<Point>? = null,
    gridMm: Int = SCHEME_GRID_MM,
): SchemeElement {
    val dx = snapToGrid(dxMm, gridMm)
    val dy = snapToGrid(dyMm, gridMm)
    val moved = points.map { Point(it.x + dx, it.y + dy) }
    val anchors = if (moved.size == 1 && contour != null) nearestWalls(contour, moved[0]) else anchors
    return copy(points = moved, anchors = anchors)
}

/** Размерная линия от точечного элемента к стене: от точки, основание перпендикуляра и подпись мм. */
data class SchemeDimension(val from: Point, val to: Point, val text: String)

/** Размерные линии выбранного точечного элемента до его стен — как `dims` в редакторе smart_3. */
fun SchemeElement.anchorDimensions(contour: List<Point>): List<SchemeDimension> {
    if (points.size != 1) return emptyList()
    val p = points[0]
    return anchors.map { a ->
        SchemeDimension(p, footOnWall(contour, a.side, p), a.distMm.toString())
    }
}

/** Сменить вид проёма (дверь ↔ окно) без изменения его положения. */
fun SchemeOpening.withKind(kind: OpeningKind): SchemeOpening = copy(kind = kind)

/**
 * Поставить проём двумя щелчками у стены — как `tapOpening` в редакторе smart_3:
 * оба конца прижимаются к стене первого щелчка и сетке, ширина — не меньше [MIN_OPENING_MM].
 * `null` — стен нет, концы на разных стенах/слишком близко или проём короче 300 мм.
 */
fun openingFromTaps(
    contour: List<Point>,
    kind: OpeningKind,
    startX: Double,
    startY: Double,
    endX: Double,
    endY: Double,
    key: String = "",
    gridMm: Int = SCHEME_GRID_MM,
): SchemeOpening? {
    if (contour.size < 3) return null
    val startSnap = snapToWall(contour, startX, startY) ?: return null
    val side = startSnap.side
    val a = contour[side]
    val b = contour[(side + 1) % contour.size]
    val vx = (b.x - a.x).toDouble()
    val vy = (b.y - a.y).toDouble()
    val length2 = vx * vx + vy * vy
    if (length2 < 1e-6) return null
    val start = Point(snapToGrid(startSnap.x, gridMm), snapToGrid(startSnap.y, gridMm))
    val t = (((endX - a.x) * vx + (endY - a.y) * vy) / length2).coerceIn(0.0, 1.0)
    val end = Point(snapToGrid(a.x + vx * t, gridMm), snapToGrid(a.y + vy * t, gridMm))
    if (hypot((end.x - start.x).toDouble(), (end.y - start.y).toDouble()) < MIN_OPENING_MM) return null
    return SchemeOpening(key, kind, listOf(start, end))
}

/**
 * Перетащить проём вдоль его стены: курсор держит середину, ширина сохраняется,
 * отступ и концы ограничены стеной — как `onOpeningDrag` в редакторе smart_3.
 */
fun SchemeOpening.movedTo(
    contour: List<Point>,
    xMm: Double,
    yMm: Double,
    gridMm: Int = SCHEME_GRID_MM,
): SchemeOpening {
    val place = openingPlacement(contour, this) ?: return this
    val a = contour[place.side]
    val b = contour[(place.side + 1) % contour.size]
    val length = hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble())
    if (length < 1e-6) return this
    val along = ((xMm - a.x) * (b.x - a.x) + (yMm - a.y) * (b.y - a.y)) / length
    val offset = snapToGrid(along - place.widthMm / 2.0, gridMm)
    return placeOpening(contour, this, place.side, offset, place.widthMm)
}
