package pro.smartprorab.drawing.scheme

import pro.smartprorab.drawing.model.DrawingLimits
import pro.smartprorab.drawing.model.Point
import kotlin.math.abs

/** Проблема элемента монтажа (правила smart_3, `SchemeContent.elements`). */
enum class ElementIssue {
    UNKNOWN_TYPE,
    TOO_FEW_POINTS,
    TOO_MANY_POINTS,
    OUT_OF_BOUNDS,
    ANCHOR_OUT_OF_BOUNDS,
    DUPLICATE_ANCHOR,
}

/** Проблема проёма (правила smart_3, `SchemeContent.openings`). */
enum class OpeningIssue {
    NOT_SEGMENT,
    TOO_SHORT,
    OUT_OF_BOUNDS,
}

/** Проблемы схемы: по индексам элементов и проёмов + повторяющиеся ключи. Пусто — можно сохранять. */
data class SchemeValidation(
    val elements: Map<Int, Set<ElementIssue>> = emptyMap(),
    val openings: Map<Int, Set<OpeningIssue>> = emptyMap(),
    val duplicateElementKeys: Set<String> = emptySet(),
    val duplicateOpeningKeys: Set<String> = emptySet(),
) {
    val isValid: Boolean get() =
        elements.isEmpty() && openings.isEmpty() && duplicateElementKeys.isEmpty() && duplicateOpeningKeys.isEmpty()
}

/**
 * Проверка элемента по типу из справочника. [type] = `null` — код неизвестен.
 * Число точек — по форме: точка ровно одна, ломаная 2…200, контур 3…200; координаты — в пределах схемы.
 */
fun validateElement(element: SchemeElement, type: ElementType?): Set<ElementIssue> = buildSet {
    if (type == null) {
        add(ElementIssue.UNKNOWN_TYPE)
        return@buildSet
    }
    val size = element.points.size
    when {
        size < minPoints(type.shape) -> add(ElementIssue.TOO_FEW_POINTS)
        size > maxPoints(type.shape) -> add(ElementIssue.TOO_MANY_POINTS)
    }
    if (element.points.any {
            abs(it.x) > DrawingLimits.MAX_COORDINATE_MM || abs(it.y) > DrawingLimits.MAX_COORDINATE_MM
        }
    ) add(ElementIssue.OUT_OF_BOUNDS)
    if (element.anchors.any { it.distMm > DrawingLimits.MAX_COORDINATE_MM }) add(ElementIssue.ANCHOR_OUT_OF_BOUNDS)
    if (element.anchors.map { it.side }.toSet().size != element.anchors.size) add(ElementIssue.DUPLICATE_ANCHOR)
}

/** Проверка элемента по форме — для типа из справочника, которого нет среди известных кодов. */
fun validateElementShape(
    points: List<Point>,
    shape: ElementShape,
    anchors: List<WallDistance> = emptyList(),
): Set<ElementIssue> =
    validateElement(SchemeElement("", "", points, anchors), ElementType("", "", "", shape))

/** Проверка проёма: ровно две точки, не короче 300 мм, координаты в пределах схемы. */
fun validateOpening(opening: SchemeOpening): Set<OpeningIssue> = buildSet {
    if (opening.points.size != 2) add(OpeningIssue.NOT_SEGMENT)
    if (opening.points.any {
            abs(it.x) > DrawingLimits.MAX_COORDINATE_MM || abs(it.y) > DrawingLimits.MAX_COORDINATE_MM
        }
    ) add(OpeningIssue.OUT_OF_BOUNDS)
    if (opening.points.size == 2 && opening.lengthMm() < MIN_OPENING_MM) add(OpeningIssue.TOO_SHORT)
}

/** Проверка всего содержимого схемы: типы элементов, их формы и привязки, проёмы и уникальность ключей. */
fun SchemeContent.validate(types: List<ElementType>): SchemeValidation {
    val byCode = types.associateBy { it.code }
    val elementIssues = elements.withIndex()
        .associate { (i, e) -> i to validateElement(e, byCode[e.type]) }
        .filterValues { it.isNotEmpty() }
    val openingIssues = openings.withIndex()
        .map { (i, o) -> i to validateOpening(o) }
        .filter { it.second.isNotEmpty() }
        .toMap()
    fun duplicates(keys: List<String>): Set<String> =
        keys.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
    return SchemeValidation(
        elements = elementIssues,
        openings = openingIssues,
        duplicateElementKeys = duplicates(elements.map { it.key }),
        duplicateOpeningKeys = duplicates(openings.map { it.key }),
    )
}
