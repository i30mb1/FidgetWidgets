package n7.fidgetwidgets.lab.e

import n7.fidgetwidgets.CatalogEntry
import n7.fidgetwidgets.WidgetSize
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.lab.core.LabPart
import n7.fidgetwidgets.ui.Ds
import n7.fidgetwidgets.ui.Ds.add

/** Part e of the trial widgets: 11 «Запотевшее стекло», 12 «Дзен-сад», 13 «Одна линия». */
object PartE : LabPart {
    private fun entry(id: String, name: String, hint: String, size: WidgetSize, def: InkDef, store: Store, egg: () -> Unit) = CatalogEntry(
        id = id, name = name, group = "Новые", hint = hint, sizes = listOf(size),
        picture = { context, _ -> def.preview(context) },
        document = { context, _, _ -> def.document(context, WidgetEngine.profile(), homeScreen = false) },
        catchTap = false,
        settings = { changed ->
            add(Ds.switchRow(context, "Вибрация", "Отклик на тап", store.haptics(context)) { store.setHaptics(context, it); changed() })
            add(Ds.pill(context, "Показать пасхалку", false) { egg(); changed() }, top = 12)
        },
    )

    override fun entries(): List<CatalogEntry> = listOf(
        CatalogEntry(id = "lab_fog", name = "Запотевшее стекло", group = "Новые",
            hint = "За матовым стеклом — часы. Протирай тапами и движением вверх-вниз (вбок нельзя: свайп вбок забирает рабочий стол); по протёртому сбегают капли, а через пару минут стекло запотевает снова. Протри его всё целиком — и посмотри, что будет.",
            sizes = listOf(WidgetSize("2×2", FogWidget::class.java, 1f), WidgetSize("4×2", FogWideWidget::class.java, 2f)),
            picture = { context, size -> (if (size.aspect > 1.5f) FogWideDef else FogDef).preview(context) },
            document = { context, size, _ -> (if (size.aspect > 1.5f) FogWideDef else FogDef).document(context, WidgetEngine.profile(), homeScreen = false) },
            catchTap = false,
            settings = { changed ->
                add(Ds.switchRow(context, "Вибрация", "Отклик на тап", FogStore.haptics(context)) { FogStore.setHaptics(context, it); changed() })
                add(Ds.pill(context, "Показать пасхалку", false) { FogDef.demo = true; FogWideDef.demo = true; changed() }, top = 12)
            },
        ),
        /* old 2×2-only entry, kept for reference
        entry("lab_fog", "Запотевшее стекло",
            "За матовым стеклом — часы. Тапни или проведи пальцем вверх-вниз, чтобы протереть; по протёртому сбегают капли, а за полчаса стекло запотевает снова. Протри его всё целиком — и посмотри, что будет.",
            WidgetSize("2×2", FogWidget::class.java, 1f), FogDef, FogDef.store) { FogDef.demo = true }, */
        entry("lab_line", "Одна линия",
            "Обойди все точки одной линией: веди пальцем от точки к точке (или тапай соседнюю с концом линии). Назад на прошлую точку или тап по концу — шаг назад. Тупик — линия краснеет и всё сначала. Решил — следующая, чуть сложнее. Реши десять подряд без тупиков — и посмотри, что будет.",
            WidgetSize("2×2", LineWidget::class.java, 1f), LineDef, LineDef.store) { LineDef.demo = true },
    )

    override fun defs(): List<InkDef> = listOf(FogDef, FogWideDef, LineDef)
}
