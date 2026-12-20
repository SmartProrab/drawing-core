package pro.smartprorab.drawing.scheme

/**
 * Условный знак элемента для отрисовки (перенесено из `kp-elements.ts`).
 * Только данные: цвет, радиус круга, путь SVG в координатах −9…9 вокруг точки, буква, штриховка и толщина.
 * Отрисовку и масштаб делает клиент (SVG или Compose Canvas).
 */
data class ElementSymbol(
    val color: String,
    /** Радиус круга точечного знака. */
    val radius: Double? = null,
    /** Путь знака (`d` атрибута SVG): линии внутри круга или сам знак. */
    val path: String? = null,
    /** Буква внутри знака. */
    val letter: String? = null,
    /** Штриховка линии: `stroke-dasharray`. */
    val dash: String? = null,
    val width: Double? = null,
)

/** Знак проёма: цвет, толщина и признак дверной створки. */
data class OpeningSymbol(
    val color: String,
    val width: Double,
    /** Дверь — дуга створки, окно — вторая параллельная линия. */
    val leaf: Boolean,
)

object ElementSymbols {
    /** Известные знаки; для неизвестного типа — [of] по форме. */
    val known: Map<String, ElementSymbol> = mapOf(
        // люстра — круг с лучами
        "CHANDELIER" to ElementSymbol(
            color = "#b45309",
            radius = 5.0,
            path = "M-9 0H-6.5M6.5 0H9M0 -9V-6.5M0 6.5V9M-6.4 -6.4L-4.6 -4.6M4.6 4.6L6.4 6.4M-6.4 6.4L-4.6 4.6M4.6 -4.6L6.4 -6.4",
        ),
        // светильник — круг с крестом
        "LIGHT" to ElementSymbol(
            color = "#ca8a04",
            radius = 5.5,
            path = "M-3.2 -3.2L3.2 3.2M-3.2 3.2L3.2 -3.2",
        ),
        // датчик ОПС — круг с буквой
        "FIRE_SENSOR" to ElementSymbol(color = "#dc2626", radius = 6.0, letter = "П"),
        // диффузор — квадрат с чертой
        "DIFFUSER" to ElementSymbol(
            color = "#0284c7",
            path = "M-5.5 -5.5H5.5V5.5H-5.5ZM-3 0H3",
        ),
        // обход трубы — кольцо
        "PIPE" to ElementSymbol(
            color = "#64748b",
            radius = 5.5,
            path = "M-2.2 0A2.2 2.2 0 1 0 2.2 0A2.2 2.2 0 1 0 -2.2 0",
        ),
        // ниша — длинный штрих
        "NICHE" to ElementSymbol(color = "#7c3aed", dash = "9 4", width = 3.0),
        // переход уровня — частый пунктир
        "LEVEL_CHANGE" to ElementSymbol(color = "#0891b2", dash = "2 4", width = 3.0),
        // наружный контур (рихтовочная пластина) — сплошная толстая
        "OUTER_CONTOUR" to ElementSymbol(color = "#9333ea", width = 4.0),
        // разделительный профиль — как неизвестная ломаная в smart_3: пунктир по умолчанию
        "SEPARATOR" to ElementSymbol(color = "#475569", dash = "6 3", width = 3.0),
        // работа на высоте — заливка участка
        "HIGH_WORK" to ElementSymbol(color = "#ea580c"),
    )

    val openingSigns: Map<OpeningKind, OpeningSymbol> = mapOf(
        OpeningKind.DOOR to OpeningSymbol("#0284c7", 1.5, leaf = true),
        OpeningKind.WINDOW to OpeningSymbol("#0891b2", 2.0, leaf = false),
    )

    /**
     * Знак по типу: известный берётся из [known], неизвестный — по форме:
     * точка — ромб с первой буквой названия, ломаная — пунктир, контур — заливка.
     */
    fun of(type: String, shape: ElementShape, name: String = ""): ElementSymbol {
        known[type]?.let { return it }
        return when (shape) {
            ElementShape.POINT -> ElementSymbol(
                color = "#475569",
                path = "M0 -6.5L6.5 0L0 6.5L-6.5 0Z",
                letter = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "",
            )
            ElementShape.LINE -> ElementSymbol(color = "#475569", dash = "6 3", width = 3.0)
            ElementShape.AREA -> ElementSymbol(color = "#475569")
        }
    }

    fun opening(kind: OpeningKind): OpeningSymbol = openingSigns.getValue(kind)
}
