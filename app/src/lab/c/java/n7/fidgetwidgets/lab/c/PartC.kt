package n7.fidgetwidgets.lab.c

import android.Manifest
import android.app.Activity
import android.os.Handler
import android.os.Looper
import n7.fidgetwidgets.CatalogEntry
import n7.fidgetwidgets.WidgetSize
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.lab.core.LabPart
import n7.fidgetwidgets.ui.Ds
import n7.fidgetwidgets.ui.Ds.add

/** Part c of the trial widgets: 05 «Одуванчик», 06 «Металлоискатель», 07 «Градусник телефона». */
object PartC : LabPart {
    override fun defs(): List<InkDef> = listOf(DandelionDef, ThermoDef)

    override fun entries(): List<CatalogEntry> = listOf(
        CatalogEntry(
            id = "lab_dandelion", name = "Одуванчик", group = "Новые",
            hint = "Тапни и подуй в телефон: семена улетают — чем сильнее дуешь, тем больше и дальше. Шар отрастает сам, по семечку за полминуты, — по нему видно, давно ли дули. Дунь со всей силы, пока шар почти целый, и посмотри, что будет.",
            sizes = listOf(WidgetSize("2×2", DandelionWidget::class.java, 1f)),
            picture = { context, _ -> DandelionDef.preview(context) },
            liveView = { context, _ -> LiveInkView(context, DandelionDef) },
            layoutKey = { Dandelions.micGranted(it) },
            tap = { context -> Dandelions.startListening(context) },
            settings = { changed ->
                val granted = Dandelions.micGranted(context)
                add(Ds.text(context, if (granted) "Микрофон разрешён: виджет слушает 3 секунды после тапа и ничего не записывает." else "Виджету нужен микрофон: он слушает 3 секунды после тапа, только громкость, ничего не записывает.", 12f, Ds.MUTED))
                if (!granted) add(Ds.atEnd(context, Ds.pill(context, "Разрешить микрофон", filled = true) {
                    (context as? Activity)?.requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 9395)
                    // the answer comes to the activity: look for it a while, then show the widget and the page anew
                    val h = Handler(Looper.getMainLooper())
                    var tries = 0
                    val look = object : Runnable {
                        override fun run() {
                            if (Dandelions.micGranted(context)) { Dandelions.push(context); changed(); return }
                            if (++tries < 120) h.postDelayed(this, 500)
                        }
                    }
                    h.postDelayed(look, 500)
                }), top = 12)
                add(Ds.atEnd(context, Ds.pill(context, "Показать пасхалку", filled = false) { Dandelions.showEgg(context) }), top = 12)
            },
        ),
        CatalogEntry(
            id = "lab_thermo", name = "Градусник телефона", group = "Новые",
            hint = "Температура батареи столбиком точек и настроение телефона, раз в минуту. В игре или на зарядке выше 40° точки плавятся и капают, капли копятся внизу, остынет — замёрзнут. Тап — замерить сейчас и показать максимум за день. Сильно нагрей и остуди — посмотри, что будет.",
            sizes = listOf(WidgetSize("2×2", ThermoWidget::class.java, 1f)),
            picture = { context, _ -> ThermoDef.preview(context) },
            document = { context, _, _ -> ThermoDef.document(context, WidgetEngine.profile(), homeScreen = false) },
            tap = { context -> Thermo.update(context, tapped = true) },
            settings = { changed ->
                add(Ds.atEnd(context, Ds.pill(context, "Показать пасхалку", filled = false) { Thermo.showEgg(context); changed() }), top = 4)
            },
        ),
    )
}
