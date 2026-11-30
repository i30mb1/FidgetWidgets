package n7.fidgetwidgets.lab.a

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import n7.fidgetwidgets.CatalogEntry
import n7.fidgetwidgets.WidgetSize
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.lab.core.LabPart
import n7.fidgetwidgets.ui.Ds
import n7.fidgetwidgets.ui.Ds.add

/** Trial widgets, part a: 01 «Перекат» and 02 «Капля на обоях». */
object PartA : LabPart {
    override fun defs(): List<InkDef> = listOf(RollDef)

    override fun entries(): List<CatalogEntry> = listOf(
        CatalogEntry(
            id = "lab_roll", name = "Перекат", group = "Новые",
            hint = "Поставь два-три лотка рядом. Тап у края наклоняет лоток, и шарик скатывается в соседний. Погоняй его туда-сюда без остановки — он что-то задумает.",
            sizes = listOf(WidgetSize("2×2", RollWidget::class.java, 1f)),
            picture = { context, _ -> RollDef.preview(context) },
            document = { context, _, _ -> RollDef.document(context, WidgetEngine.profile(), homeScreen = false) },
            layoutKey = { RollGame.pageEggAt },
            catchTap = false,
            settings = { changed ->
                add(Ds.label(context, "Порядок лотков"))
                add(Ds.segmented(context, listOf("Как добавлены", "Наоборот"), if (RollGame.reversed(context)) 1 else 0) {
                    RollGame.setReversed(context, it == 1)
                    RollGame.pushAll(context)
                    changed()
                }, top = 8)
                add(Ds.text(context, "Первый добавленный лоток считается левым. Если шарик уходит не в тот лоток, переверни порядок. Когда лотков два, шарик уходит в другой с любого края.", 12f, Ds.MUTED), top = 8)
                add(Ds.divider(context), top = 14, height = 1)
                add(Ds.pill(context, "Показать пасхалку", false) {
                    RollGame.showEgg(context)
                    changed()
                }, top = 14)
            },
        ),
    )
}
