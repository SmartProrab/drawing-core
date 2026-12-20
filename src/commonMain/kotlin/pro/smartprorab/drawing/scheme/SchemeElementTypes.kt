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
    val SEPARATOR = ElementType("SEPARATOR", "Разделительный профиль", "пог. м", ElementShape.LINE)

    /**
     * Все активные типы элементов smart_3: метрики помещения с `aggregate = SUM`, кроме вычисляемого `PERIMETER`
     * (`HEIGHT` не суммируется и в палитру элементов не входит).
     */
    val all: List<ElementType> = listOf(
        CHANDELIER, LIGHT, FIRE_SENSOR, DIFFUSER, PIPE, LEVEL_CHANGE, NICHE, HIGH_WORK, OUTER_CONTOUR, SEPARATOR,
    )

    fun byCode(code: String): ElementType? = all.firstOrNull { it.code == code }

    /** Тип из строки справочника: форму определяет единица метрики. */
    fun fromMetric(code: String, name: String, unit: String): ElementType =
        ElementType(code, name, unit, shapeOfUnit(unit))

    /** Форма по единице метрики — то же правило, что в smart_3: `шт` → точка, `м²` → контур, иначе ломаная. */
    fun shapeOfUnit(unit: String): ElementShape = when {
        unit.contains("м²") -> ElementShape.AREA
        unit.contains("шт") -> ElementShape.POINT
        else -> ElementShape.LINE
    }
}
