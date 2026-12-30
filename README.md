# drawing-core

Геометрия чертежа помещения — **одна реализация** для backend `smart_3` (jvm), мобильного приложения (android, ios) и web-клиента (js + TypeScript).

- Решение: [ADR-0003](https://github.com/SmartProrab/smart_3/blob/main/docs/adr/0003-drawing-core-shared-geometry.md)
- Спецификация: [`docs/libraries/drawing-core.md`](https://github.com/SmartProrab/smart_3/blob/main/docs/libraries/drawing-core.md) в `smart_3`
- Задачи: SmartProrab/smart_3 #78–#82
- История: перенесено из `kmp-mobile-app/drawing/domain` с коммитами (#12, #13 там)

## Сборка и тесты

```bash
./gradlew jvmTest jsNodeTest testAndroidHostTest     # Linux
./gradlew allTests                                    # + iOS-симулятор, только macOS
./gradlew jsBrowserProductionLibraryDistribution      # npm-пакет в build/dist/js/productionLibrary
```

## Использование из TypeScript

Фасад — `src/jsMain/kotlin/pro/smartprorab/drawing/js/DrawingJs.kt`, типы — `drawing-core.d.mts` в пакете.
Точка — `[x, y]` в мм (x вправо, y вверх), строка таблицы — `[angleDeg, lengthMm]`.

```ts
// только на экране чертежа — динамический импорт
const dc = await import("@smartprorab/drawing-core")

const rect = [[0, 0], [0, 5600], [3230, 5600], [3230, 0]]
dc.areaM2(rect)                     // 18.1
dc.validate(rect)                   // [] — можно сохранять, иначе коды ContourIssue
dc.build([[90, 3230], [90, 5600], [90, 3230]], "AUTO_CLOSE", 0, 0, 0).points
const moved = dc.moveVertex(rect, 2, 3240.3, 5650.4, 10, 3, true)
moved.snaps                         // ["PREV_HORIZONTAL", "NEXT_VERTICAL"] — направляющие
dc.deleteVertex([[0, 0], [0, 1000], [1000, 0]], 0)  // null — меньше 3 вершин нельзя

// диагонали — выбранные пары вершин, не стороны: площадь и периметр не меняются
const diagonals = [[0, 2], [1, 3]]
dc.possibleDiagonals(rect)               // все пары несоседних вершин
dc.diagonalRows(rect, diagonals)         // [{ from, to, label: "AC", lengthMm }]
dc.addDiagonal(rect, diagonals, 1, 3)    // добавить пару (без повтора)
dc.normalizeContour(rect, diagonals)     // { points, diagonals } — индексы пересчитаны
dc.validateContour(rect, diagonals)      // коды ошибок, включая DIAGONAL_INVALID / DIAGONAL_DUPLICATE
dc.buildByDiagonals([3230, 5600, 3230, 5600], [[0, 2, 6465], [1, 3, 6465]], 0, 0, 0)
// контур, диагонали и невязки длин: maxErrorMm, rmsErrorMm, checkedCount

// элементы схемы помещения: все 10 типов метрик; окно и дверь — проёмы
const light = dc.elementSymbol("LIGHT", "POINT", "Светильник")  // знак: цвет, радиус, путь, толщина
const door = dc.openingSymbol("DOOR")                           // { color, width, leaf: true }
dc.elementValue([[0, 0]], "POINT")       // 1
dc.elementTypes()                        // все 10 типов элементов smart_3, включая SEPARATOR
const spot = dc.pointElement("e", "LIGHT", 503, 698, rect, 10) // точка на сетке + привязки к стенам
dc.setElementAnchor(spot, rect, 0, 0, 900) // расстояние до стены → элемент переезжает
dc.moveElementBy(spot, 10, -20, rect, 10)  // сдвиг по сетке
dc.elementAnchorDimensions(spot, rect)     // размерные линии до стен
const window = dc.openingFromTaps("w", "WINDOW", 10, 1000, 10, 1900, rect, 10)
dc.moveOpeningTo(window!, rect, 5, 1500, 10) // проём едет вдоль стены, ширина сохраняется
dc.nearestWalls(rect, 500, 700)          // две ближайшие непараллельные стены и расстояния
dc.positionFromWalls(rect, [[0, 800], [3, 1200]], 500, 700) // [800, 1200]
dc.openingPlacement(rect, [[0, 1000], [0, 1900]]) // сторона, отступ, ширина
dc.placeOpening(rect, 0, 2000, 1200)     // точки окна/двери на стене
```

- Значений по умолчанию нет (сетка 10 мм, допуск 3° задаёт обёртка web-клиента).
- Ошибки ввода (`build` с неверной таблицей, неизвестный режим) — исключение `Error` с текстом.
- `.d.ts` проверяется в CI (`ts-check/check.ts`, `tsc --noEmit`), ES-модуль запускается в Node (`ts-check/smoke.mjs`).

### Кривые стороны и свободный контур (0.5.0)

Кривая — **дуга окружности на стороне** контура (`Contour.curves: List<Curve>`): сторона `from → to`
соседняя по обходу, `sagittaMm` — стрелка (выгиб) в мм. Знак: плюс — дуга выходит влево от направления
стороны, минус — вправо; у нормализованного контура (обход по часовой) плюс — **наружу**, минус — внутрь.
Кривая — форма самой стороны: она меняет площадь (круговой сегмент) и периметр (длина дуги), участвует в
проверках, нормализации, зеркале, вставке/удалении вершин и переносах; на разрез ломаной контур с кривыми
не режется. Одна сторона — не более одной кривой (`CURVE_INVALID` / `CURVE_DUPLICATE`).

```ts
const curves = dc.addCurve(rect, [], 0, 1, 1000)       // AB выгнута наружу полукругом R=1000
dc.setCurveSagitta(rect, curves, 0, 1, -300)            // та же сторона внутрь
dc.areaM2WithCurves(rect, curves)                       // площадь с круговыми сегментами
dc.perimeterMWithCurves(rect, curves)                   // периметр с длинами дуг
dc.curveRows(rect, curves)                              // [{from,to,label,sagittaMm,lengthMm,radiusMm}]
dc.curvePolyline(rect, 0, 1, 1000, 16)                  // точки дуги для холста
dc.outlinePoints(rect, curves)                          // ломаная контура с выборкой дуг
dc.validateContourWithCurves(rect, [], curves)          // коды проверок, включая CURVE_*
dc.normalizeContourWithCurves(rect, [], curves)         // { points, diagonals, curves } — индексы и знак пересчитаны
dc.overlappingContoursWithCurves([rect, other], [curves, []])
dc.levelTransitionMmWithCurves([rect, other], [1, 2], [curves, []])
dc.mirrorContourWithCurves(rect, [], curves)            // выгиб наружу сохраняется
dc.insertVertexWithGeometry(rect, [], [], 0, 0.5)       // на кривой стороне — исключение
dc.deleteVertexWithGeometry(rect, [], curves, 2)        // кривые удалённой вершины уходят

// свободный штрих пальцем/мышью → вершины контура; затем стороны/углы правятся таблицей `build`
dc.simplifyStroke(strokePoints, 80)                     // Рамер — Дуглас — Пекер; может вернуть < 3 точек
```

Диагонали и кривые можно передавать вместе: `validateContourWithCurves`, `normalizeContourWithCurves`,
`insertVertexWithGeometry`/`deleteVertexWithGeometry`, `mirrorContourWithCurves` пересчитывают и то, и другое.
Старые функции `areaM2(points)`, `validate(points)`, `normalizeContour(points, diagonals)` по-прежнему работают
с прямыми сторонами; для кривых есть вариант `*WithCurves`. В Kotlin те же операции — `Contour.curves`,
`curveRows()`, `signedAreaMm2()`, `areaTenthsM2()`, `perimeterMm()`, `normalize`/`validate` учитывают кривые.

### Диагонали и элементы схемы

Диагонали — **выбранные пользователем** пары вершин (`from`, `to` — индексы, `from <= to`), а не самостоятельные стороны.
Они хранятся рядом с точками контура (`Contour.diagonals`), не влияют на площадь и периметр и нужны для чертежей полотен:
показывают длину между вершинами и помогают проверить геометрию. Библиотека даёт возможные диагонали, добавляет и убирает
выбранные, считает подписи (`AC`) и длины; нормализация, вставка/удаление вершины, зеркало и разрез пересчитывают индексы.
Недопустимая (соседняя, совпадающая, вне вершин) или повторная диагональ — коды `DIAGONAL_INVALID` / `DIAGONAL_DUPLICATE`
в `Contour.validate()`; формат старых замеров SP с парами букв (`"AC"`) читается и сохраняется обратно.

Для построения по замерам есть `buildByDiagonals(sideLengthsMm, diagonals, start, startDirectionDeg)`: все стороны
плюс диагонали, которых достаточно для триангуляции (обычно веер из `A` — `AC`, `AD`, …). Вершины ставятся
по двум известным расстояниям, первая — справа от `AB` (обход по часовой), следующие — напротив уже построенной части;
так из двух зеркальных решений выбирается помещение. Длины не подгоняются: расхождение возвращается в
`maxErrorMm` / `rmsErrorMm` (мм) и не бросает исключение; ошибкой ввода считаются только нехватка диагоналей,
недопустимая пара и несходящийся треугольник (`IllegalArgumentException`). Это перенос способа старого SmartDraw
на чистую геометрию — углы, как и раньше, задаёт `build`.

Элементы перенесены из `smart_3` целиком: `kp-elements.ts`, `walls.ts` и чистая логика `useSchemeEditor.ts`
(без Vue-состояния и жестов):

| Что | Модель | Геометрия |
|---|---|---|
| Все 10 типов: светильник, люстра, датчик ОПС, диффузор, обход труб, ниша, переход уровня, работа на высоте, наружный контур, разделитель | `ElementType`, `ElementShape`, `SchemeElement` | `ElementSymbols.of`, `elementValue`, `formatCount`, `minPoints` |
| Привязка к стенам | `WallDistance` | `distanceToWall`, `nearestWalls`, `positionFromWalls`, `footOnWall`, `snapToWall` |
| Окно, дверь | `SchemeOpening`, `OpeningKind` | `openingPlacement`, `placeOpening`, `openingGlyph`, `validateOpening` |
| Расстановка и правка | `SchemeElement`, `SchemeOpening` | `pointElement`, `withAnchor`, `movedTo`/`movedBy`, `openingFromTaps`, `moveOpeningTo`, `anchorDimensions` |

`SchemeElementTypes.all` — все 10 типов элементов из справочника `structure.metric_type` (метрики помещения с
`aggregate = SUM`, кроме вычисляемого `PERIMETER`): `CHANDELIER`, `LIGHT`, `FIRE_SENSOR`, `DIFFUSER`, `PIPE`,
`LEVEL_CHANGE`, `NICHE`, `HIGH_WORK`, `OUTER_CONTOUR`, `SEPARATOR`. Форма — по единице: `шт` → `POINT`, `м²` → `AREA`,
иначе `LINE`. Типы могут приходить и из справочника сервера: `ElementType` / `elementTypeOf` принимают код, название
и единицу, а для неизвестного кода `ElementSymbols.of` строит знак по форме. `SchemeContent.validate(types)` проверяет
элементы, проёмы и уникальность ключей. Отрисовка (SVG, Compose Canvas), камера и жесты остаются на клиенте —
библиотека отдаёт данные и координаты в мм.

### Размер пакета (v0.5.0, без сжатия и минификации)

| Файл | Размер |
|---|---|
| `drawing-core.mjs` | 230 КБ |
| `kotlin-kotlin-stdlib.mjs` | 157 КБ |
| `drawing-core.d.mts` | 15 КБ |
| всего с source maps | ~810 КБ |

Сборщик web-клиента (Vite) минифицирует и сжимает при сборке; модуль грузится только на экране чертежа.

## Выпуск

Версия — `libVersion` в `gradle.properties`. PR, меняющий код библиотеки, поднимает её (проверка `Version bumped`). После мержа в `main` `release.yml` прогоняет тесты на всех целях, публикует в GitHub Packages и ставит тег `vX.Y.Z` с GitHub Release. Версия не поднята — выпуска нет.

Перед push — `scripts/check.sh`: ветка, слитая с `origin/main`, те же шаги, что CI, в отдельной рабочей копии (на macOS — и iOS).

| Потребитель | Артефакт |
|---|---|
| backend, мобилка | Maven `pro.smartprorab:drawing-core:X.Y.Z` (`https://maven.pkg.github.com/SmartProrab/drawing-core`) |
| web-client | npm `@smartprorab/drawing-core@X.Y.Z` (`https://npm.pkg.github.com`) |

Версии — semver: формат и правила расчёта меняются только в мажорной версии.

### Подключение

Gradle (backend, мобилка) — нужен токен с `read:packages`:

```kotlin
repositories {
    maven {
        url = uri("https://maven.pkg.github.com/SmartProrab/drawing-core")
        credentials { username = providers.gradleProperty("gpr.user").get(); password = providers.gradleProperty("gpr.key").get() }
    }
}
dependencies { implementation("pro.smartprorab:drawing-core:X.Y.Z") }
```

npm (web) — `.npmrc`:

```
@smartprorab:registry=https://npm.pkg.github.com
//npm.pkg.github.com/:_authToken=${NPM_TOKEN}
```
