package n7.fidgetwidgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RemoteViews
import androidx.compose.remote.player.view.RemoteComposePlayer
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.ui.Ds
import n7.fidgetwidgets.ui.Ds.add
import n7.fidgetwidgets.ui.Ds.dp

/**
 * One widget's page: the widget itself on a stage (it can be tapped), its settings, and
 * "add to home screen". Also what the launcher opens as the widget's settings.
 */
open class WidgetActivity : Activity() {
    /** Set by subclasses that always show the same widget. */
    protected open val fixedId: String? = null

    private lateinit var entry: CatalogEntry
    private var sizeIndex = 0
    private var placed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Opened by the launcher for a placed widget ("Edit"): which widget, and which of its sizes,
        // comes from the copy's provider.
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        placed = widgetId != AppWidgetManager.INVALID_APPWIDGET_ID
        val provider = if (placed) AppWidgetManager.getInstance(this).getAppWidgetInfo(widgetId)?.provider?.className else null
        val byProvider = provider?.let { name -> Catalog.everything.firstOrNull { e -> (e.sizes + e.retired).any { it.provider.name == name } } }
        entry = Catalog.find(fixedId ?: intent.getStringExtra(EXTRA_ID)) ?: byProvider ?: return finish()
        // Report success, so a widget the launcher is placing is kept.
        if (placed) setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        sizeIndex = savedInstanceState?.getInt(STATE_SIZE)
            ?: entry.sizes.indexOfFirst { it.provider.name == provider }.coerceAtLeast(0)
        build()
        // a vote left on a page while offline goes out now
        Feedback.sync(this)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_SIZE, sizeIndex)
    }

    private fun build() {
        val size = entry.sizes[sizeIndex.coerceIn(0, entry.sizes.lastIndex)]
        // Best first: a view the app runs itself, a document the in-app player runs, a still picture.
        val stage = FrameLayout(this)
        var player: RemoteComposePlayer? = null
        var still: ImageView? = null

        fun show(view: View) {
            if (view.parent !== stage) {
                stage.removeAllViews()
                stage.addView(view)
            }
        }

        /** Shows the widget as it is now; [animate] plays the change that just happened. */
        fun reload(animate: Boolean) {
            val live = entry.liveView?.invoke(this, size)
            val document = entry.document
            if (live != null) {
                stage.removeAllViews()
                stage.addView(live)
                return
            }
            if (document != null && WidgetEngine.remoteComposeAvailable()) {
                val ready = player ?: runCatching {
                    RemoteComposePlayer(this).apply {
                        setDefaultMaxFps(120); setDefaultMaxAvgFps(120); setMaxFps(120); setMaxAvgFps(120)
                    }
                }.getOrNull()
                // A document that fails to build or load falls back to the still picture: say why in the log.
                val loaded = ready != null && runCatching { ready.setDocument(document(this, size, animate)) }
                    .onFailure { android.util.Log.e("WidgetActivity", "document of ${entry.id} failed", it) }.isSuccess
                if (loaded && ready != null) {
                    player = ready
                    show(ready)
                    return
                }
            }
            val image = still ?: ImageView(this).also { still = it }
            image.setImageBitmap(entry.picture(this, size))
            show(image)
        }
        reload(animate = false)

        val widget = FrameLayout(this).apply {
            addView(stage)
            entry.tap?.takeIf { entry.catchTap }?.let { tap ->
                // The in-app player has no host to deliver the document's tap to, so catch it on top.
                addView(View(context).apply {
                    contentDescription = entry.hint
                    setOnClickListener {
                        tap(context)
                        reload(animate = true)
                    }
                })
            }
        }

        Ds.screen(this) {
            add(Ds.topBar(this@WidgetActivity, size.label))
            // As on a home screen: a 4-cell-wide widget spans the page, a 2-cell one half of that.
            val room = Ds.contentWidth(this@WidgetActivity)
            val cellsWide = size.label.substringBefore('×').toIntOrNull() ?: 2
            val width = if (cellsWide >= 4) room - dp(40) else maxOf(dp(170), (room - dp(40)) / 2)
            add(Ds.stage(context, widget, width, (width / size.aspect).toInt()), top = Ds.GAP_M)

            add(Ds.panel(context) {
                add(Ds.title(context, entry.name, sizeSp = 22f))
                add(Ds.text(context, entry.hint, 12f, Ds.MUTED), top = 4)
                if (entry.visited) add(android.widget.LinearLayout(context).apply {
                    orientation = android.widget.LinearLayout.HORIZONTAL
                    gravity = android.view.Gravity.CENTER_VERTICAL
                    addView(Ds.ghostBadge(context), android.widget.LinearLayout.LayoutParams(dp(26), dp(26)).apply { marginEnd = dp(10) })
                    addView(Ds.text(context, "Сюда приходит в гости Глитч: поставь его на экран рядом", 12f, Ds.ACCENT), android.widget.LinearLayout.LayoutParams(0, -2, 1f))
                }, top = 10)
                if (entry.sizes.size > 1 && !placed) {
                    add(Ds.divider(context), top = 14, height = 1)
                    add(Ds.label(context, "Размер"), top = 14)
                    add(Ds.segmented(context, entry.sizes.map { it.label }, sizeIndex) {
                        sizeIndex = it
                        build()
                    }, top = 8)
                }
                entry.settings?.let { settings ->
                    add(Ds.divider(context), top = 14, height = 1)
                    add(LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        val key = entry.layoutKey?.invoke(context)
                        settings {
                            // A setting that changes which other settings exist needs the page laid out again.
                            if (entry.layoutKey?.invoke(context) != key) build() else reload(animate = false)
                        }
                    }, top = 14)
                }
                // Gone when the owner closed the feedback form, or if it could not be built.
                Feedback.block(context, entry.id)?.let { block ->
                    add(Ds.divider(context), top = 14, height = 1)
                    add(block, top = 14)
                }
                // One copy of each size: a second press used to put another copy on the home screen. Android cannot swap a placed
                // widget for another size (or take one off) from the app: the other size goes next to it, the old one is removed by hand.
                val here = n7.fidgetwidgets.ink.InkWidgets.placed(context, size.provider)
                val otherHere = entry.sizes.filter { it.provider != size.provider && n7.fidgetwidgets.ink.InkWidgets.placed(context, it.provider) }
                if (!placed && !here && otherHere.isNotEmpty())
                    add(Ds.text(context, "На экране уже стоит ${otherHere.joinToString { it.label }}. Этот размер встанет рядом, старый убери долгим нажатием на нём.", 12f, Ds.MUTED), top = 14)
                fun pin() {
                    // The launcher's "add" sheet shows this picture of the widget as it is now.
                    // Kept small: the picture travels to the launcher in one parcel, and a big one sometimes did not show (30.11.2026).
                    val full = entry.picture(context, size)
                    val k = minOf(1f, 640f / maxOf(full.width, full.height))
                    val small = if (k < 1f) android.graphics.Bitmap.createScaledBitmap(full, (full.width * k).toInt(), (full.height * k).toInt(), true) else full
                    val picture = RemoteViews(packageName, R.layout.widget_classic).apply {
                        setImageViewBitmap(R.id.image, small)
                    }
                    val extras = Bundle().apply { putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, picture) }
                    getSystemService(AppWidgetManager::class.java)
                        .requestPinAppWidget(ComponentName(context, size.provider), extras, null)
                }
                val action = if (placed) Ds.pill(context, "Готово", filled = true) { finish() }
                else if (here) Ds.pill(context, "Уже на экране", filled = false)
                else Ds.pill(context, "Добавить на экран", filled = true) { pin() }
                add(Ds.atEnd(context, action), top = 18)
                // The launcher sometimes takes a widget (it counts as placed) but never puts it on the home screen (seen on the
                // Nothing launcher, 30.11.2026); the app cannot see that, so the owner can always add it again.
                if (here && !placed) add(Ds.atEnd(context, Ds.link(context, "Не видно на экране? Добавить снова") { pin() }), top = 8)
            }, top = Ds.GAP_M)
        }
    }

    /**
     * Back from the launcher's "add" sheet: the button shows whether this size is now on the home screen. The page is laid
     * out again only when that changed: building it anew every time shook the whole page (the owner, 30.11.2026).
     */
    private var placedKey: List<Boolean>? = null
    private fun placedNow() = entry.sizes.map { n7.fidgetwidgets.ink.InkWidgets.placed(this, it.provider) } +
        n7.fidgetwidgets.engine.ScreenFx.settingsKey(this)
    override fun onResume() {
        super.onResume()
        if (!::entry.isInitialized) return
        val now = placedNow()
        if (placedKey != null && placedKey != now) build()
        placedKey = now
    }

    /** Leaving a page that was opened on its own (not from the gallery) lands in the gallery. */
    override fun finish() {
        if (isTaskRoot && !placed) startActivity(Intent(this, MainActivity::class.java))
        super.finish()
    }

    companion object {
        const val EXTRA_ID = "widget"
        private const val STATE_SIZE = "size"
    }
}
