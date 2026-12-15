package n7.fidgetwidgets

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.ui.Ds
import n7.fidgetwidgets.ui.Ds.add
import n7.fidgetwidgets.ui.Ds.dp

/** The gallery: all widgets as tiles, filtered by group. A tile opens the widget's page. */
class MainActivity : Activity() {
    private var group = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A tablet turned sideways rebuilds the page: keep the chosen filter.
        group = savedInstanceState?.getInt(STATE_GROUP) ?: 0
        // ...and how far down the list was (a foldable unfolded, a window resized)
        restoreScroll = savedInstanceState?.getInt(STATE_SCROLL) ?: 0
    }

    private var restoreScroll = 0

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_GROUP, group)
        outState.putInt(STATE_SCROLL, Ds.scrollOf(this))
    }

    override fun onResume() {
        super.onResume()
        // Rebuilt on every return so the tiles show the widgets as they are now.
        build()
        PickerPictures.publish(this)
        // votes that could not go out offline; and whether the feedback form is still open
        Feedback.sync(this)
        // what was bought is checked against Play on every return (a purchase on another phone, a refund)
        billing = Supporter.Billing(this) {}.also { it.connect() }
    }

    private var billing: Supporter.Billing? = null

    override fun onPause() {
        billing?.end(); billing = null
        super.onPause()
    }

    private var tabPicked = false

    private fun build() {
        val live = WidgetEngine.remoteComposeAvailable()
        // opens on the latest ones (the owner, 15.12.2026)
        val groups = listOf("Новые", "Все") + Catalog.groups
        val fromTop = tabPicked; tabPicked = false
        val restore = restoreScroll; restoreScroll = 0
        Ds.screen(this, maxWidthDp = GALLERY_WIDTH, keepScroll = !fromTop, restoreScroll = restore) {
            // the title, and at its end the coffee cup: the one purchase (Supporter.kt, the owner 01.12.2026)
            add(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                addView(Ds.title(context, "Виджеты", "${Catalog.entries.size}"), LinearLayout.LayoutParams(0, -2, 1f))
                addView(Supporter.CupIcon(context).apply {
                    contentDescription = "Угостить кофе"
                    background = Ds.shape(Ds.PANEL, dp(Ds.CONTROL / 2f), Ds.STROKE, dp(1))
                    setPadding(dp(10), dp(10), dp(10), dp(10))
                    setOnClickListener { Supporter.showSheet(this@MainActivity) }
                }, LinearLayout.LayoutParams(dp(Ds.CONTROL), dp(Ds.CONTROL)))
            })
            add(
                Ds.text(
                    context,
                    if (live) "Живые виджеты для рабочего стола. Двигаются сами, без приложения."
                    else "Виджеты для рабочего стола.",
                    14f, Ds.MUTED,
                ),
                top = Ds.GAP_S,
            )
            // Debug builds only: every widget on the home screen as older phones (Android 11-15) get it, to check them all before a release.
            if (live && WidgetEngine.debug(context)) {
                add(Ds.switchRow(context, "Как на старых телефонах", "Для проверки: виджеты картинкой, как на Android 11–15", WidgetEngine.forceClassic(context)) {
                    WidgetEngine.setForceClassic(context, it)
                    refreshAll()
                }, top = Ds.GAP_M)
            }
            // The filter line is wider than the page: it scrolls under both page margins.
            addView(Ds.tabs(context, groups, group) {
                group = it
                tabPicked = true   // another tab starts from the top; a return from a widget's page keeps the place
                build()
            }, LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(Ds.GAP_L)
                marginStart = -dp(Ds.PAGE)
                marginEnd = -dp(Ds.PAGE)
            })

            val shown = when (group) { 0 -> Catalog.newest; 1 -> Catalog.entries; else -> Catalog.entries.filter { it.group == groups[group] } }
            // Two tiles on a phone; one with a very large system font, more on a tablet.
            val perLine = Ds.columns(this@MainActivity, Ds.contentWidth(this@MainActivity, GALLERY_WIDTH))
            // two tiles in a line, all with the same window (4:3): a wide picture is cropped a little at the sides, a square one above and below
            val lines = shown.chunked(perLine)
            lines.forEachIndexed { line, pair ->
                val cards: List<View> = pair.map { entry ->
                    Ds.galleryCard(
                        context, entry.picture(context, entry.sizes[0]), entry.name,
                        "${entry.sizeLabel} · ${entry.group.lowercase()}", live, 4f / 3f, ghost = entry.visited,
                    ) {
                        startActivity(Intent(context, WidgetActivity::class.java).putExtra(WidgetActivity.EXTRA_ID, entry.id))
                    }
                }
                // A short last line keeps the tile width.
                val cells = cards + List(perLine - cards.size) { View(context) }
                add(Ds.row(context, *cells.toTypedArray(), gap = 12), top = if (line == 0) Ds.GAP_M else 12)
            }
        }
    }

    /** Sends every widget on the home screen again (after the test switch: as a document or as a picture). */
    private fun refreshAll() {
        val app = applicationContext
        Thread {
            for (def in n7.fidgetwidgets.ink.InkRegistry.all) try { def.refresh(app) } catch (t: Throwable) { android.util.Log.e("Gallery", "refresh ${def.key}", t) }
            for (go in listOf<() -> Unit>(
                { n7.fidgetwidgets.advent.AdventWidget.refresh(app) }, { n7.fidgetwidgets.bottle.BottleWidget.refresh(app) },
                { n7.fidgetwidgets.bubbles.BubbleWidget.refresh(app) }, { n7.fidgetwidgets.crack.CrackWidget.refresh(app) },
                { n7.fidgetwidgets.pet.YardWidget.refresh(app) }, { n7.fidgetwidgets.spinner.SpinnerWidget.refresh(app) },
                { n7.fidgetwidgets.useless.UselessWidget.refresh(app) }, { n7.fidgetwidgets.excuse.ExcuseWidget.refresh(app) },
                { n7.fidgetwidgets.liquid.LiquidWidget.refresh(app, false) }, { n7.fidgetwidgets.sick.SickWidget.refresh(app, false) },
            )) try { go() } catch (t: Throwable) { android.util.Log.e("Gallery", "refresh", t) }
        }.start()
    }

    private companion object {
        const val STATE_GROUP = "group"
        const val STATE_SCROLL = "scroll"
        /** The gallery may be wider than other pages: more tiles in a line on a tablet. */
        const val GALLERY_WIDTH = 880
    }
}
