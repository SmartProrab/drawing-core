package pro.smartprorab.drawing.scheme

/**
 * Известные типы элементов из smart_3 (`structure.metric_type`).
 * Справочник на сервере может добавлять свои типы — для них работают [ElementSymbols.of] и проверки по форме.
 */
object SchemeElementTypes {
    val CHANDELIER = ElementType("CHANDELIER", "Люстра (закладная)", "шт", ElementShape.POINT)
    val LIGHT = ElementType("LIGHT", "Светильник", "шт", ElementShape.POINT)
    val FIRE_SENSOR = ElementType("FIRE_SENSOR", "Датчик ОПС", "шт", ElementShape.POINT)
    val DIFFUSER = ElementType("DIFFUSER", "Диффузор", "шт", ElementShape.POINT)
    val PIPE = ElementType("PIPE", "Обход труб", "шт", ElementShape.POINT)
    val LEVEL_CHANGE = ElementType("LEVEL_CHANGE", "Переход уровня", "пог. м", ElementShape.LINE)
    val NICHE = ElementType("NICHE", "Ниша", "пог. м", ElementShape.LINE)
    val HIGH_WORK = ElementType("HIGH_WORK", "Работа на высоте", "м²", ElementShape.AREA)
    val OUTER_CONTOUR = ElementType("OUTER_CONTOUR", "Наружный контур (рихтовочная пластина)", "м", ElementShape.LINE)

    /** Все известные типы в порядке справочника smart_3. */
    val all: List<ElementType> = listOf(
        CHANDELIER, LIGHT, FIRE_SENSOR, DIFFUSER, PIPE, LEVEL_CHANGE, NICHE, HIGH_WORK, OUTER_CONTOUR,
    )

    fun byCode(code: String): ElementType? = all.firstOrNull { it.code == code }

    /** Форма по единице метрики — то же правило, что в smart_3: `шт` → точка, `м²` → контур, иначе ломаная. */
    fun shapeOfUnit(unit: String): ElementShape = when {
        unit.contains("м²") -> ElementShape.AREA
        unit.contains("шт") -> ElementShape.POINT
        else -> ElementShape.LINE
    }
}
