package n7.fidgetwidgets.lab.d

import android.app.Activity
import android.content.Context
import android.widget.LinearLayout
import n7.fidgetwidgets.CatalogEntry
import n7.fidgetwidgets.WidgetSize
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.lab.core.LabPart
import n7.fidgetwidgets.ui.Ds
import n7.fidgetwidgets.ui.Ds.add
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Part d of the trial widgets: 08 «МКС над тобой», 09 «Сияние», 10 «Пульс Земли» — live public data. */
object PartD : LabPart {
    override fun defs(): List<InkDef> = listOf(IssDef, QuakeDef)

    private fun stamp(context: Context, key: String): String {
        val at = Store.prefs(context).getLong(key, 0L)
        return if (at == 0L) "ещё не загружено (нужен интернет)" else "обновлено " + SimpleDateFormat("d.MM HH:mm", Locale("ru")).format(Date(at))
    }

    /** The place block, shared: where the sky and the city are counted for, and a button to find it once. */
    private fun LinearLayout.place(changed: () -> Unit) {
        add(Ds.label(context, "Место"))
        add(Ds.text(context, Place.label(context), 12f, Ds.MUTED), top = 6)
        val activity = context as? Activity
        if (activity != null) add(Ds.atEnd(context, Ds.pill(context, if (Place.own(context)) "Обновить место" else "Определить место", filled = false) {
            Place.ask(activity) { changed() }
        }), top = 10)
    }

    private fun LinearLayout.buttons(vararg b: Pair<String, () -> Unit>) {
        add(Ds.row(context, *b.map { (name, on) -> Ds.pill(context, name, filled = false) { on() } }.toTypedArray()), top = 10)
    }

    private fun key(context: Context) = listOf(Place.own(context), Place.lat(context), Store.prefs(context).getLong("tleAt", 0L), Store.prefs(context).getLong("kpAt", 0L), Store.prefs(context).getLong("qAt", 0L))

    override fun entries(): List<CatalogEntry> = listOf(
        CatalogEntry(
            id = "lab_iss", name = "МКС над тобой", group = "Новые",
            hint = "Купол твоего неба и следующий видимый пролёт станции: когда, откуда и куда, сколько минут и как высоко. Во время пролёта точка сама летит по дуге — выйди и посмотри. А если магнитная буря достаточно сильная для твоего места и уже темно, над севером купола встаёт полярное сияние (индекс Kp от NOAA, с прогнозом на ночь). Тап — что сейчас со станцией. Коснись в ту минуту, когда она выше всего, и посмотри, что будет.",
            sizes = listOf(WidgetSize("4×2", IssWidget::class.java, 2f)),
            picture = { context, _ -> IssDef.preview(context) },
            document = { context, _, _ -> IssDef.document(context, WidgetEngine.profile(), homeScreen = false) },
            layoutKey = { key(it) },
            catchTap = false,
            settings = { changed ->
                IssFeed.kick(context) { changed() }
                add(Ds.text(context, "Орбита станции (CelesTrak): " + stamp(context, "tleAt") + ". Пролёты считаются на телефоне на 3 дня вперёд: видимый — выше 10°, у тебя сумерки или ночь, а станция освещена Солнцем.", 12f, Ds.MUTED))
                val gm = Kp.geomag(Place.lat(context), Place.lon(context))
                val kpNow = Kp.now(context)
                add(Ds.text(context, "Сияние: " + (if (kpNow == null) "Kp ещё не загружен" else "Kp сейчас " + String.format(Locale.US, "%.1f", kpNow).replace('.', ',')) +
                    ", для твоего места нужно около " + String.format(Locale.US, "%.0f", Kp.need(gm)) + " (геомагнитная широта " + String.format(Locale.US, "%.1f", gm).replace('.', ',') + "°) и тёмное небо. " + stamp(context, "kpAt") + ".", 12f, Ds.MUTED), top = 8)
                add(Ds.divider(context), top = 14, height = 1)
                place(changed)
                add(Ds.divider(context), top = 14, height = 1)
                add(Ds.label(context, "Посмотреть сразу"), top = 14)
                buttons("Пролёт за 20 с" to { IssDef.previewPass.ask(); changed() }, "Пасхалка" to { IssDef.previewEgg.ask(); changed() })
                buttons("Показать сияние" to { IssDef.previewGlow.ask(); changed() })
                add(Ds.text(context, "В показе пролёта можно поймать пасхалку: коснись виджета, когда точка в самой высокой части дуги.", 12f, Ds.MUTED), top = 8)
            },
        ),
        CatalogEntry(
            id = "lab_quake", name = "Пульс Земли", group = "Новые",
            hint = "Карта мира из точек: каждое землетрясение за сутки (USGS, от M 2,5) бьётся кольцами на своём месте — чем сильнее, тем шире, от M 5 красные. Тап рядом с кольцом — магнитуда, место и когда. Постучи по своему городу и посмотри, что будет.",
            sizes = listOf(WidgetSize("4×2", QuakeWidget::class.java, 2f)),
            picture = { context, _ -> QuakeDef.preview(context) },
            document = { context, _, _ -> QuakeDef.document(context, WidgetEngine.profile(), homeScreen = false) },
            layoutKey = { key(it) },
            catchTap = false,
            settings = { changed ->
                QuakeFeed.kick(context) { changed() }
                add(Ds.text(context, "Землетрясения: " + stamp(context, "qAt") + ". На карте — 24 самых сильных за сутки.", 12f, Ds.MUTED))
                add(Ds.divider(context), top = 14, height = 1)
                place(changed)
                add(Ds.divider(context), top = 14, height = 1)
                add(Ds.label(context, "Посмотреть сразу"), top = 14)
                buttons("Пасхалка" to { QuakeDef.previewEgg.ask(); changed() })
            },
        ),
    )
}
