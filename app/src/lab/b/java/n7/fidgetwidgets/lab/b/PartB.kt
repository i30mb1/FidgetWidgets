package n7.fidgetwidgets.lab.b

import android.os.Handler
import android.os.Looper
import n7.fidgetwidgets.CatalogEntry
import n7.fidgetwidgets.WidgetSize
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.lab.core.LabPart
import n7.fidgetwidgets.ui.Ds
import n7.fidgetwidgets.ui.Ds.add

/** Trial widgets, part b: 03 «Тук-тук» and 04 «Плёнка на двоих» — two phones paired (for now with a bot). */
object PartB : LabPart {
    private const val BOT = "Друг пока бот — сервер подключим позже. Бот отвечает через пару секунд и иногда приходит сам, раз в несколько минут."

    /** The page reloads after the friend's event has landed (it is posted to the main thread too). */
    private fun later(body: () -> Unit) { Handler(Looper.getMainLooper()).postDelayed(body, 60) }

    override fun entries(): List<CatalogEntry> = listOf(
        CatalogEntry(
            id = "lab_knock", name = "Тук-тук", group = "Новые",
            hint = "Стучи ритм по своему кругу из точек. Секунда тишины — и ритм улетает другу. Друг отвечает: круг вздрагивает, и его ритм бежит красными волнами со щелчками. Попробуй отстучать другу его же ритм — и посмотри, что будет.",
            sizes = listOf(WidgetSize("2×2", KnockWidget::class.java, 1f)),
            picture = { context, _ -> KnockDef.preview(context) },
            document = { context, _, _ -> KnockDef.document(context, WidgetEngine.profile(), homeScreen = false) },
            catchTap = false,
            settings = { changed ->
                add(Ds.text(context, BOT, 13f, Ds.MUTED))
                add(Ds.text(context, "На этой странице круг только рябит от тапов, ритм уходит другу с рабочего стола.", 12f, Ds.MUTED), top = 6)
                add(Ds.row(context,
                    Ds.pill(context, "Друг стучит", false) { BotFriend.knockNow(context); later(changed) },
                    Ds.pill(context, "Пасхалка", false) { KnockDef.egg(context); changed() }), top = 12)
                add(Ds.switchRow(context, "Вибрация", "Щелчки на твои тапы и на ритм друга", KnockDef.haptics(context)) {
                    KnockDef.setHaptics(context, it); changed()
                }, top = 12)
            },
        ),
        CatalogEntry(
            id = "lab_duo", name = "Плёнка на двоих", group = "Новые",
            hint = "Одна пупырчатая плёнка на двоих: тап лопает пузырь, твои — белые, друга — красные. Красное колечко — друг вот-вот лопнет здесь: успей первым. Долопайте лист вдвоём до конца — и посмотри, что будет.",
            sizes = listOf(WidgetSize("4×2", DuoWidget::class.java, 2f)),
            picture = { context, _ -> DuoDef.preview(context) },
            document = { context, _, _ -> DuoDef.document(context, WidgetEngine.profile(), homeScreen = false) },
            catchTap = false,
            settings = { changed ->
                add(Ds.text(context, BOT, 13f, Ds.MUTED))
                add(Ds.text(context, "На этой странице пузыри лопаются, но счёт ведёт виджет на рабочем столе.", 12f, Ds.MUTED), top = 6)
                add(Ds.row(context,
                    Ds.pill(context, "Друг лопает", false) { BotFriend.popNow(context); later(changed) },
                    Ds.pill(context, "Пасхалка", false) { DuoDef.egg(context); changed() },
                    Ds.pill(context, "Новый лист", false) { DuoDef.fresh(context); changed() }), top = 12)
                add(Ds.switchRow(context, "Вибрация", "Щелчок на каждый пузырь", DuoDef.haptics(context)) {
                    DuoDef.setHaptics(context, it); changed()
                }, top = 12)
            },
        ),
    )

    override fun defs(): List<InkDef> = listOf(KnockDef, DuoDef)
}
