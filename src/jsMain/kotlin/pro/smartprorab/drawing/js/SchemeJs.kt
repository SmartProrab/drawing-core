@file:OptIn(ExperimentalJsExport::class)
@file:JsExport
package pro.smartprorab.drawing.js

import pro.smartprorab.drawing.model.Point
import pro.smartprorab.drawing.scheme.ElementShape
import pro.smartprorab.drawing.scheme.ElementSymbol
import pro.smartprorab.drawing.scheme.ElementSymbols
import pro.smartprorab.drawing.scheme.ElementType
import pro.smartprorab.drawing.scheme.MIN_OPENING_MM
import pro.smartprorab.drawing.scheme.OpeningKind
import pro.smartprorab.drawing.scheme.OpeningSource
import pro.smartprorab.drawing.scheme.OpeningSymbol
import pro.smartprorab.drawing.scheme.SchemeElement
import pro.smartprorab.drawing.scheme.SchemeElementTypes
import pro.smartprorab.drawing.scheme.SchemeDimension
import pro.smartprorab.drawing.scheme.SchemeOpening
import pro.smartprorab.drawing.scheme.WallDistance
import pro.smartprorab.drawing.scheme.elementValue as elementValueOf
import pro.smartprorab.drawing.scheme.anchorDimensions as anchorDimensionsOf
import pro.smartprorab.drawing.scheme.footOnWall as footOnWallOf
import pro.smartprorab.drawing.scheme.formatCount as formatCountOf
import pro.smartprorab.drawing.scheme.lengthMm as openingLengthOf
import pro.smartprorab.drawing.scheme.maxPoints as maxPointsOf
import pro.smartprorab.drawing.scheme.minPoints as minPointsOf
import pro.smartprorab.drawing.scheme.movedBy as elementMovedByOf
import pro.smartprorab.drawing.scheme.movedTo as elementMovedToOf
import pro.smartprorab.drawing.scheme.movedTo as openingMovedToOf
import pro.smartprorab.drawing.scheme.openingFromTaps as openingFromTapsOf
import pro.smartprorab.drawing.scheme.nearestWalls as nearestWallsOf
import pro.smartprorab.drawing.scheme.openingGlyph as openingGlyphOf
import pro.smartprorab.drawing.scheme.openingPlacement as openingPlacementOf
import pro.smartprorab.drawing.scheme.openingPoints
import pro.smartprorab.drawing.scheme.pointElement as pointElementOf
import pro.smartprorab.drawing.scheme.positionFromWalls as positionFromWallsOf
import pro.smartprorab.drawing.scheme.snapToGrid as snapToGridOf
import pro.smartprorab.drawing.scheme.snapToWall as snapToWallOf
import pro.smartprorab.drawing.scheme.validateElement as validateElementOf
import pro.smartprorab.drawing.scheme.validateElementShape as validateElementShapeOf
import pro.smartprorab.drawing.scheme.validateOpening as validateOpeningOf
import pro.smartprorab.drawing.scheme.withAnchor as withAnchorOf
import pro.smartprorab.drawing.scheme.withKind as openingWithKindOf

// --- модели для TypeScript ---

class ElementTypeJs(
    val code: String,
    val name: String,
    val unit: String,
    val shape: String,
)

class ElementSymbolJs(
    val color: String,
    val radius: Double?,
    val path: String?,
    val letter: String?,
    val dash: String?,
    val width: Double?,
)

class OpeningSymbolJs(
    val color: String,
    val width: Double,
    val leaf: Boolean,
)

class WallDistanceJs(val side: Int, val distMm: Int)

class WallSnapJs(val side: Int, val at: Array<Int>, val distMm: Double)

class OpeningPlacementJs(
    val side: Int,
    val lenMm: Int,
    val offsetMm: Int,
    val widthMm: Int,
)

class OpeningGlyphJs(
    val from: Array<Int>,
    val to: Array<Int>,
    val normalX: Double,
    val normalY: Double,
    val widthMm: Double,
    val leafEnd: Array<Int>,
)

class SchemeElementJs(
    val key: String,
    val type: String,
    val points: Array<Array<Int>>,
    val anchors: Array<WallDistanceJs>,
)

class SchemeOpeningJs(
    val key: String,
    val kind: String,
    val points: Array<Array<Int>>,
    val source: String,
)

class SchemeDimensionJs(
    val from: Array<Int>,
    val to: Array<Int>,
    val text: String,
)

// --- типы и знаки ---

/** Известные типы элементов smart_3 (`CHANDELIER`, `LIGHT`, … — все, что есть в справочнике метрик). */
fun elementTypes(): Array<ElementTypeJs> = SchemeElementTypes.all.map { it.toElementTypeJs() }.toTypedArray()

fun elementType(code: String): ElementTypeJs? = SchemeElementTypes.byCode(code)?.toElementTypeJs()

/** Тип из строки справочника: форму определяет единица метрики (`шт`, `м²`, остальное — ломаная). */
fun elementTypeOf(code: String, name: String, unit: String): ElementTypeJs =
    SchemeElementTypes.fromMetric(code, name, unit).toElementTypeJs()

/** Форма элемента по единице метрики: `шт` → POINT, `м²` → AREA, иначе LINE. */
fun elementShapeOfUnit(unit: String): String = SchemeElementTypes.shapeOfUnit(unit).name

/** Знак элемента по типу и форме; неизвестный тип — знак по форме (ромб с буквой / пунктир / заливка). */
fun elementSymbol(type: String, shape: String, name: String): ElementSymbolJs =
    ElementSymbols.of(type, shapeOf(shape), name).toElementSymbolJs()

/** Знак проёма: дверь — дуга створки, окно — вторая параллельная линия. */
fun openingSymbol(kind: String): OpeningSymbolJs = ElementSymbols.opening(openingKind(kind)).toOpeningSymbolJs()

fun minPoints(shape: String): Int = minPointsOf(shapeOf(shape))

fun maxPoints(shape: String): Int = maxPointsOf(shapeOf(shape))

// --- счёт элементов ---

/** Значение элемента для метрики: штука — 1, ломаная — метры, контур — м². */
fun elementValue(points: Array<Array<Int>>, shape: String): Double =
    elementValueOf(points.map { (x, y) -> Point(x, y) }, shapeOf(shape))

fun formatCount(value: Double, shape: String): String = formatCountOf(value, shapeOf(shape))

// --- расстановка и правка элементов (перенос useSchemeEditor.ts) ---

/** Координата на сетке [gridMm]; 10 мм — шаг редактора smart_3. */
fun snapToGrid(valueMm: Double, gridMm: Int): Int = snapToGridOf(valueMm, gridMm)

/** Точечный элемент (светильник, люстра, …) по щелчку: координаты на сетке и привязки к двум стенам. */
fun pointElement(
    key: String,
    typeCode: String,
    xMm: Double,
    yMm: Double,
    contour: Array<Array<Int>>,
    gridMm: Int,
): SchemeElementJs =
    pointElementOf(key, typeCode, xMm, yMm, contour.map { (x, y) -> Point(x, y) }, gridMm).toElementJs()

/** Перенести элемент так, чтобы его первая точка встала в ([xMm], [yMm]) на сетке. */
fun moveElementTo(
    element: SchemeElementJs,
    xMm: Double,
    yMm: Double,
    contour: Array<Array<Int>>,
    gridMm: Int,
): SchemeElementJs =
    element.toElementModel().elementMovedToOf(xMm, yMm, contour.map { (x, y) -> Point(x, y) }, gridMm).toElementJs()

/** Сдвинуть элемент на дельту с округлением по сетке (перетаскивание ломаной/контура). */
fun moveElementBy(
    element: SchemeElementJs,
    dxMm: Double,
    dyMm: Double,
    contour: Array<Array<Int>>,
    gridMm: Int,
): SchemeElementJs =
    element.toElementModel().elementMovedByOf(dxMm, dyMm, contour.map { (x, y) -> Point(x, y) }, gridMm).toElementJs()

/** Исправить привязку точечного элемента к стене — элемент переезжает на новое расстояние. */
fun setElementAnchor(
    element: SchemeElementJs,
    contour: Array<Array<Int>>,
    index: Int,
    side: Int,
    distMm: Int,
): SchemeElementJs =
    element.toElementModel().withAnchorOf(contour.map { (x, y) -> Point(x, y) }, index, side, distMm).toElementJs()

/** Размерные линии выбранного точечного элемента до его стен. */
fun elementAnchorDimensions(
    element: SchemeElementJs,
    contour: Array<Array<Int>>,
): Array<SchemeDimensionJs> =
    element.toElementModel().anchorDimensionsOf(contour.map { (x, y) -> Point(x, y) })
        .map { SchemeDimensionJs(arrayOf(it.from.x, it.from.y), arrayOf(it.to.x, it.to.y), it.text) }
        .toTypedArray()

// --- привязка к стенам ---

/** Две ближайшие непараллельные стены к точке: сторона и расстояние в мм. */
fun nearestWalls(points: Array<Array<Int>>, x: Int, y: Int): Array<WallDistanceJs> =
    nearestWallsOf(points.map { (px, py) -> Point(px, py) }, Point(x, y))
        .map { WallDistanceJs(it.side, it.distMm) }.toTypedArray()

/** Точка по расстояниям до двух стен: `[[side, distMm], …]`; null — стен меньше двух или они параллельны. */
fun positionFromWalls(
    points: Array<Array<Int>>,
    walls: Array<Array<Int>>,
    nearX: Int,
    nearY: Int
): Array<Int>? {
    val p = positionFromWallsOf(
        points.map { (px, py) -> Point(px, py) },
        walls.map { (side, dist) -> WallDistance(side, dist) },
        Point(nearX, nearY),
    ) ?: return null
    return arrayOf(p.x, p.y)
}

/** Основание перпендикуляра из точки на стену — для размерной линии. */
fun footOnWall(points: Array<Array<Int>>, side: Int, x: Int, y: Int): Array<Int> {
    val p = footOnWallOf(points.map { (px, py) -> Point(px, py) }, side, Point(x, y))
    return arrayOf(p.x, p.y)
}

/** Ближайшая стена к точке и проекция на неё: `{ side, at: [x, y], distMm }`. */
fun snapToWall(points: Array<Array<Int>>, x: Int, y: Int): WallSnapJs? {
    val s = snapToWallOf(points.map { (px, py) -> Point(px, py) }, Point(x, y)) ?: return null
    return WallSnapJs(s.side, arrayOf(s.at.x, s.at.y), s.distMm)
}

// --- окна и двери ---

fun openingLengthMm(points: Array<Array<Int>>): Int {
    val pts = points.map { (x, y) -> Point(x, y) }
    return if (pts.size < 2) 0 else SchemeOpening("", OpeningKind.DOOR, pts).openingLengthOf()
}

/** Сторона, длина стены, отступ и ширина проёма; null — проём не отрезок или стен нет. */
fun openingPlacement(points: Array<Array<Int>>, opening: Array<Array<Int>>): OpeningPlacementJs? {
    val contour = points.map { (x, y) -> Point(x, y) }
    val o = opening.map { (x, y) -> Point(x, y) }
    val p = openingPlacementOf(contour, SchemeOpening("", OpeningKind.DOOR, o)) ?: return null
    return OpeningPlacementJs(p.side, p.lenMm, p.offsetMm, p.widthMm)
}

/** Точки проёма на стене: отступ от её начала и ширина, мм; null — стена короче 300 мм. */
fun placeOpening(
    points: Array<Array<Int>>,
    side: Int,
    offsetMm: Int,
    widthMm: Int
): Array<Array<Int>>? =
    openingPoints(points.map { (x, y) -> Point(x, y) }, side, offsetMm, widthMm)
        ?.map { arrayOf(it.x, it.y) }?.toTypedArray()

/** Геометрия условного знака проёма: нормаль к стене, конец створки, флаг дуги и ширина. */
fun openingGlyph(points: Array<Array<Int>>): OpeningGlyphJs? {
    val o = SchemeOpening("", OpeningKind.DOOR, points.map { (x, y) -> Point(x, y) })
    val g = openingGlyphOf(o) ?: return null
    return OpeningGlyphJs(
        arrayOf(g.from.x, g.from.y),
        arrayOf(g.to.x, g.to.y),
        g.normalX,
        g.normalY,
        g.widthMm,
        arrayOf(g.leafEnd.x, g.leafEnd.y),
    )
}

/** Поставить проём двумя щелчками у стены; null — слишком коротко или стена не найдена. */
fun openingFromTaps(
    key: String,
    kind: String,
    startX: Double,
    startY: Double,
    endX: Double,
    endY: Double,
    contour: Array<Array<Int>>,
    gridMm: Int,
): SchemeOpeningJs? =
    openingFromTapsOf(
        contour.map { (x, y) -> Point(x, y) },
        openingKind(kind),
        startX,
        startY,
        endX,
        endY,
        key,
        gridMm,
    )?.toOpeningJs()

/** Перетащить проём вдоль его стены: курсор держит середину, ширина сохраняется. */
fun moveOpeningTo(
    opening: SchemeOpeningJs,
    contour: Array<Array<Int>>,
    xMm: Double,
    yMm: Double,
    gridMm: Int,
): SchemeOpeningJs =
    opening.toOpeningModel().openingMovedToOf(contour.map { (x, y) -> Point(x, y) }, xMm, yMm, gridMm).toOpeningJs()

/** Сменить вид проёма (дверь ↔ окно) без изменения положения. */
fun openingWithKind(opening: SchemeOpeningJs, kind: String): SchemeOpeningJs =
    opening.toOpeningModel().openingWithKindOf(openingKind(kind)).toOpeningJs()

// --- проверки ---

/** Коды проблем элемента: UNKNOWN_TYPE, TOO_FEW_POINTS, TOO_MANY_POINTS, OUT_OF_BOUNDS, … */
fun validateElement(
    points: Array<Array<Int>>,
    typeCode: String,
    anchorSides: Array<Int>,
    anchorDistsMm: Array<Int>
): Array<String> {
    val element = SchemeElement(
        key = "",
        type = typeCode,
        points = points.map { (x, y) -> Point(x, y) },
        anchors = anchorSides.indices.mapNotNull { i ->
            val side = anchorSides.getOrNull(i) ?: return@mapNotNull null
            WallDistance(side, anchorDistsMm.getOrNull(i) ?: 0)
        },
    )
    return validateElementOf(element, SchemeElementTypes.byCode(typeCode)).map { it.name }.toTypedArray()
}

/** Проверка элемента по форме (`POINT`, `LINE`, `AREA`) — для типа из серверного справочника. */
fun validateElementByShape(
    points: Array<Array<Int>>,
    shape: String,
    anchorSides: Array<Int>,
    anchorDistsMm: Array<Int>
): Array<String> {
    val anchors = anchorSides.indices.mapNotNull { i ->
        val side = anchorSides.getOrNull(i) ?: return@mapNotNull null
        WallDistance(side, anchorDistsMm.getOrNull(i) ?: 0)
    }
    return validateElementShapeOf(points.map { (x, y) -> Point(x, y) }, shapeOf(shape), anchors)
        .map { it.name }.toTypedArray()
}

/** Коды проблем проёма: NOT_SEGMENT, TOO_SHORT, OUT_OF_BOUNDS. */
fun validateOpening(points: Array<Array<Int>>): Array<String> =
    validateOpeningOf(SchemeOpening("", OpeningKind.DOOR, points.map { (x, y) -> Point(x, y) }))
        .map { it.name }.toTypedArray()

/** Минимальная ширина проёма, мм (300 — как в smart_3). */
fun minOpeningMm(): Int = MIN_OPENING_MM

// --- преобразования ---

private fun shapeOf(value: String): ElementShape =
    ElementShape.valueOf(value.trim().uppercase())

private fun openingKind(value: String): OpeningKind =
    OpeningKind.valueOf(value.trim().uppercase())

private fun ElementType.toElementTypeJs() = ElementTypeJs(code, name, unit, shape.name)

private fun ElementSymbol.toElementSymbolJs() = ElementSymbolJs(color, radius, path, letter, dash, width)

private fun OpeningSymbol.toOpeningSymbolJs() = OpeningSymbolJs(color, width, leaf)

private fun SchemeElement.toElementJs() = SchemeElementJs(
    key,
    type,
    points.map { arrayOf(it.x, it.y) }.toTypedArray(),
    anchors.map { WallDistanceJs(it.side, it.distMm) }.toTypedArray(),
)

private fun SchemeElementJs.toElementModel() = SchemeElement(
    key,
    type,
    points.map { (x, y) -> Point(x, y) },
    anchors.map { WallDistance(it.side, it.distMm) },
)

private fun SchemeOpening.toOpeningJs() = SchemeOpeningJs(
    key,
    kind.code,
    points.map { arrayOf(it.x, it.y) }.toTypedArray(),
    source.name,
)

private fun SchemeOpeningJs.toOpeningModel() = SchemeOpening(
    key,
    openingKind(kind),
    points.map { (x, y) -> Point(x, y) },
    runCatching { OpeningSource.valueOf(source.trim().uppercase()) }.getOrDefault(OpeningSource.MANUAL),
)
