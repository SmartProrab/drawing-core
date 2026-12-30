/**
 * Проверка .d.ts фасада: так web-клиент (Vue 3 + TypeScript) будет вызывать библиотеку.
 * Компилируется `tsc --noEmit` в CI — ошибки типов ломают сборку.
 */
import * as dc from "@smartprorab/drawing-core"

type Pt = [number, number]
const square: Pt[] = [[0, 0], [0, 3000], [3000, 3000], [3000, 0]]

const area: number = dc.areaM2(square)
const perimeter: number = dc.perimeterM(square)
const diagonal: number = dc.diagonalMm(square, 0, 2)
const angles: number[] = dc.interiorAnglesDeg(square)
const direction: number = dc.sideDirectionDeg(square, 0)
const label: string = dc.label(26)

const issues: string[] = dc.validate(square)
const normalized: number[][] = dc.normalize(square)

const rows: dc.SideRowJs[] = dc.sidesAndAngles(square)
const first: { label: string; lengthMm: number; angleDeg: number } = rows[0]

const built: dc.BuildResultJs = dc.build([[90, 3230], [90, 5600], [90, 3230]], "AUTO_CLOSE", 0, 0, 0)
const builtPoints: number[][] = built.points
const misclosure: number = built.linearMisclosureMm + built.linearMisclosureRatio + built.angularMisclosureDeg
const reversed: number[][] = dc.reversedWalk([[90, 3230], [90, 5600], [90, 3230], [90, 5600]])

const moved: dc.MoveResultJs = dc.moveVertex(square, 2, 3040.3, 3060.4, 10, 3, true)
const movedPoints: number[][] = moved.points
const snaps: string[] = moved.snaps

const inserted: number[][] = dc.insertVertex(square, 0, 0.5)
// Kotlin отдаёт nullable как Nullable<T> = T | null | undefined
const deleted = dc.deleteVertex(square, 2)
const deletedCount: number = deleted == null ? 0 : deleted.length
const shifted: number[][] = dc.translate(square, 100, -50)

// 0.2.0: несколько уровней
const levels: number[][][] = [[[0, 0], [0, 3200], [3230, 3200], [3230, 0]], [[0, 3200], [0, 5600], [3230, 5600], [3230, 3200]]]
const overlaps: number[][] = dc.overlappingContours(levels)
const transition: number = dc.levelTransitionMm(levels, [1, 2])
const parts = dc.split(square, [[0, 1500], [3000, 1500]])
const partsCount: number = parts == null ? 0 : parts.length

// 0.3.0: зеркало
const mirrored: number[][][] = dc.mirror(levels)

// 0.4.0: диагонали контура
const diagonalPairs: number[][] = [[0, 2], [1, 3]]
const possible: number[][] = dc.possibleDiagonals(square)
const diagonalRows: dc.DiagonalRowJs[] = dc.diagonalRows(square, diagonalPairs)
const diagonalRow: { from: number; to: number; label: string; lengthMm: number } = diagonalRows[0]
const withDiagonal: number[][] = dc.addDiagonal(square, diagonalPairs, 0, 2)
const withoutDiagonal: number[][] = dc.removeDiagonal(diagonalPairs, 0, 2)
const toggled: number[][] = dc.toggleDiagonal(square, diagonalPairs, 0, 2)
const withDiagonals: dc.ContourJs = dc.normalizeContour(square, diagonalPairs)
const normalizedDiagonalPoints: number[][] = withDiagonals.points
const normalizedDiagonals: number[][] = withDiagonals.diagonals
const diagonalIssues: string[] = dc.validateContour(square, diagonalPairs)
const insertedWithDiagonals: dc.ContourJs = dc.insertVertexWithDiagonals(square, diagonalPairs, 0, 0.5)
const insertedDiagonals: number[][] = insertedWithDiagonals.diagonals
const deletedWithDiagonals: dc.ContourJs | null | undefined = dc.deleteVertexWithDiagonals(square, diagonalPairs, 2)
const deletedDiagonals: number[][] | null | undefined = deletedWithDiagonals?.diagonals
const mirroredContour: dc.ContourJs = dc.mirrorContour(square, diagonalPairs)
const mirroredContourDiagonals: number[][] = mirroredContour.diagonals
const splitContours: dc.ContourJs[] | null | undefined = dc.splitContour(
    square,
    diagonalPairs,
    [[0, 1500], [3000, 1500]],
)
const splitContourCount: number = splitContours == null ? 0 : splitContours.length
const builtByDiagonals: dc.DiagonalBuildResultJs = dc.buildByDiagonals(
    [3230, 5600, 3230, 5600],
    [[0, 2, 6465], [1, 3, 6465]],
    0,
    0,
    0,
)
const builtContour: dc.ContourJs = builtByDiagonals.contour
const builtByDiagonalsPoints: number[][] = builtContour.points
const builtByDiagonalsError: number = builtByDiagonals.maxErrorMm + builtByDiagonals.rmsErrorMm
const builtByDiagonalsChecked: number = builtByDiagonals.checkedCount

// 0.4.0: элементы схемы — светильник, люстра, окно, дверь
const elementTypeList: dc.ElementTypeJs[] = dc.elementTypes()
const lightType: dc.ElementTypeJs | null | undefined = dc.elementType("LIGHT")
const lightSymbol: dc.ElementSymbolJs = dc.elementSymbol("LIGHT", "POINT", "Светильник")
const lightRadius: number | null | undefined = lightSymbol.radius
const lightPath: string | null | undefined = lightSymbol.path
const doorSymbol: dc.OpeningSymbolJs = dc.openingSymbol("DOOR")
const doorLeaf: boolean = doorSymbol.leaf
const elementPoints: number = dc.elementValue([[0, 0]], "POINT")
const countText: string = dc.formatCount(7.04, "LINE")
const minElementPoints: number = dc.minPoints("AREA")
const walls: dc.WallDistanceJs[] = dc.nearestWalls(square, 500, 700)
const nearestWall: { side: number; distMm: number } = walls[0]
const wallPosition: number[] | null | undefined = dc.positionFromWalls(
    square,
    [[0, 800], [3, 1200]],
    500,
    700,
)
const wallFoot: number[] = dc.footOnWall(square, 0, 500, 700)
const wallSnap: dc.WallSnapJs | null | undefined = dc.snapToWall(square, 90, 2000)
const snapSide: number | null | undefined = wallSnap?.side
const openingPlace: dc.OpeningPlacementJs | null | undefined = dc.openingPlacement(
    square,
    [[0, 1000], [0, 1900]],
)
const openingWidth: number | null | undefined = openingPlace?.widthMm
const placedOpening: number[][] | null | undefined = dc.placeOpening(square, 0, 2000, 1200)
const openingGlyph: dc.OpeningGlyphJs | null | undefined = dc.openingGlyph([[0, 0], [0, 1000]])
const openingNormX: number | null | undefined = openingGlyph?.normalX
const openingLength: number = dc.openingLengthMm([[0, 0], [0, 1000]])
const elementIssues: string[] = dc.validateElement([[100, 100]], "LIGHT", [], [])
const elementShapeIssues: string[] = dc.validateElementByShape([[100, 100]], "POINT", [], [])
const openingIssues: string[] = dc.validateOpening([[0, 0], [0, 500]])
const openingMin: number = dc.minOpeningMm()

// 0.4.0: все элементы схемы и перенос редактора (расстановка, привязки, размерные линии)
const allElementTypes: dc.ElementTypeJs[] = dc.elementTypes()
const separatorType: dc.ElementTypeJs | null | undefined = dc.elementType("SEPARATOR")
const customType: dc.ElementTypeJs = dc.elementTypeOf("CUSTOM", "Свой", "пог. м")
const gridValue: number = dc.snapToGrid(503, 10)
const pointElement: dc.SchemeElementJs = dc.pointElement("e", "LIGHT", 503, 698, square, 10)
const pointElementAnchors: dc.WallDistanceJs[] = pointElement.anchors
const movedElement: dc.SchemeElementJs = dc.moveElementTo(pointElement, 503, 698, square, 10)
const shiftedElement: dc.SchemeElementJs = dc.moveElementBy(pointElement, 10, -20, square, 10)
const anchoredElement: dc.SchemeElementJs = dc.setElementAnchor(pointElement, square, 0, 0, 900)
const anchorDimensions: dc.SchemeDimensionJs[] = dc.elementAnchorDimensions(pointElement, square)
const anchorText: string = anchorDimensions[0].text
const openingFromTaps: dc.SchemeOpeningJs | null | undefined = dc.openingFromTaps(
    "d",
    "DOOR",
    10,
    1000,
    10,
    1900,
    square,
    10,
)
const openingFromTapsKind: string | null | undefined = openingFromTaps?.kind
const movedOpening: dc.SchemeOpeningJs | null | undefined =
    openingFromTaps == null ? null : dc.moveOpeningTo(openingFromTaps, square, 5, 1500, 10)
const windowOpening: dc.SchemeOpeningJs | null | undefined =
    movedOpening == null ? null : dc.openingWithKind(movedOpening, "WINDOW")

// 0.5.0: кривые стороны, диагонали вместе с кривыми и свободный контур
const curvePairs: number[][] = [[0, 1, 1000]]
const curveRows: dc.CurveRowJs[] = dc.curveRows(square, curvePairs)
const curveRow: { from: number; to: number; label: string; sagittaMm: number; lengthMm: number; radiusMm: number } = curveRows[0]
const withCurve: number[][] = dc.addCurve(square, [], 0, 1, 1000)
const withoutCurve: number[][] = dc.removeCurve(curvePairs, 0, 1)
const sagittaSet: number[][] = dc.setCurveSagitta(square, withCurve, 0, 1, -300)
const arcSamples: number[][] = dc.curvePolyline(square, 0, 1, 1000, 8)
const outline: number[][] = dc.outlinePoints(square, curvePairs)
const curveArea: number = dc.areaM2WithCurves(square, curvePairs)
const curvePerimeter: number = dc.perimeterMWithCurves(square, curvePairs)
const curveIssues: string[] = dc.validateContourWithCurves(square, diagonalPairs, curvePairs)
const normalizedGeometry: dc.ContourJs = dc.normalizeContourWithCurves(square, diagonalPairs, curvePairs)
const normalizedGeometryCurves: number[][] = normalizedGeometry.curves
const curvedOverlaps: number[][] = dc.overlappingContoursWithCurves([square], [curvePairs])
const curvedTransition: number = dc.levelTransitionMmWithCurves(levels, [1, 2], [[], []])
const mirroredGeometry: dc.ContourJs = dc.mirrorContourWithCurves(square, diagonalPairs, curvePairs)
const insertedGeometry: dc.ContourJs = dc.insertVertexWithGeometry(square, diagonalPairs, [], 0, 0.5)
const deletedGeometry: dc.ContourJs | null | undefined = dc.deleteVertexWithGeometry(square, diagonalPairs, [], 2)
const freehand: number[][] = dc.simplifyStroke([[0, 0], [1000, 10], [1000, 1000], [0, 1000], [0, 0]], 80)

// web подключает пакет динамическим импортом только на экране чертежа
async function lazy(): Promise<number> {
    const lib = await import("@smartprorab/drawing-core")
    return lib.areaM2(square)
}

export {
    area, perimeter, diagonal, angles, direction, label, issues, normalized, first,
    builtPoints, misclosure, reversed, movedPoints, snaps, inserted, deletedCount, shifted, lazy, overlaps, transition, partsCount, mirrored,
    possible, diagonalRow, withDiagonal, withoutDiagonal, toggled, normalizedDiagonalPoints, normalizedDiagonals,
    diagonalIssues, elementTypeList, lightType, lightRadius, lightPath, doorLeaf, elementPoints, countText,
    minElementPoints, nearestWall, wallPosition, wallFoot, wallSnap, snapSide, openingWidth, placedOpening,
    openingNormX, openingLength, elementIssues, openingIssues, openingMin,
    builtByDiagonalsPoints, builtByDiagonalsError, builtByDiagonalsChecked,
    insertedDiagonals, deletedDiagonals, mirroredContourDiagonals, splitContourCount,
    separatorType, customType, gridValue, pointElementAnchors, movedElement, shiftedElement, anchoredElement,
    anchorText, openingFromTapsKind, windowOpening,
    elementShapeIssues, curveRow, withCurve, withoutCurve, sagittaSet, arcSamples, outline, curveArea,
    curvePerimeter, curveIssues, normalizedGeometryCurves, curvedOverlaps, curvedTransition, mirroredGeometry,
    insertedGeometry, deletedGeometry, freehand,
}
