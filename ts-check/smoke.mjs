// Модуль из npm-пакета загружается в Node как ES-модуль и считает то же, что тесты.
import * as dc from "../build/dist/js/productionLibrary/drawing-core.mjs"

const rect = [[0, 0], [0, 5600], [3230, 5600], [3230, 0]]
const checks = [
    ["areaM2", dc.areaM2(rect), 18.1],
    ["perimeterM", dc.perimeterM(rect), 17.7],
    ["label", dc.label(26), "AA"],
    ["validate", dc.validate(rect).length, 0],
    ["deleteVertex null", dc.deleteVertex([[0, 0], [0, 1000], [1000, 0]], 0), null],
    ["possibleDiagonals", dc.possibleDiagonals(rect).length, 2],
    ["diagonalRows AC", dc.diagonalRows(rect, [[0, 2]])[0].label, "AC"],
    ["diagonalRows mm", dc.diagonalRows(rect, [[0, 2]])[0].lengthMm, 6465],
    ["buildByDiagonals sides", dc.buildByDiagonals([3230, 5600, 3230, 5600], [[0, 2, 6465], [1, 3, 6465]], 0, 0, 0).contour.points.length, 4],
    ["elementSymbol LIGHT", dc.elementSymbol("LIGHT", "POINT", "").radius, 5.5],
    ["openingSymbol DOOR", dc.openingSymbol("DOOR").leaf, true],
    ["nearestWalls side", dc.nearestWalls(rect, 500, 700)[0].side, 0],
    ["opening placement width", dc.openingPlacement(rect, [[0, 1000], [0, 1900]])?.widthMm, 900],
    ["element types count", dc.elementTypes().length, 10],
    ["SEPARATOR type", dc.elementType("SEPARATOR")?.shape, "LINE"],
    ["pointElement anchor", dc.pointElement("e", "LIGHT", 503, 698, rect, 10).anchors[0].distMm, 500],
    ["openingFromTaps width", dc.openingFromTaps("d", "DOOR", 10, 1000, 10, 1900, rect, 10)?.points[0][1], 1000],
]
let failed = false
for (const [name, actual, expected] of checks) {
    const ok = actual === expected
    failed ||= !ok
    console.log(`${ok ? "ok  " : "FAIL"} ${name}: ${actual}${ok ? "" : ` (ожидалось ${expected})`}`)
}
try {
    dc.build([[90, 3230], [90, 5600]], "ADJUST", 0, 0, 0)
    console.log("FAIL build: ошибка ввода не брошена"); failed = true
} catch (e) {
    console.log(`ok   build: ошибка ввода → ${e.constructor.name}: ${e.message}`)
}
process.exit(failed ? 1 : 0)
