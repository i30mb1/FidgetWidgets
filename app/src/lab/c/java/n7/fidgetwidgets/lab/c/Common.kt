package n7.fidgetwidgets.lab.c

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import androidx.compose.remote.creation.abs
import androidx.compose.remote.creation.clamp
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.R
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.V

/** The palette «Точки» of the live mock-ups (docs/mockups/live/harness.js). */
object Dots {
    const val CARD = 0xFF0B0B0C.toInt()
    const val FG = 0xFFF1EFE9.toInt()
    const val DIM = 0xFF8E8C86.toInt()
    const val FAINT = 0xFF3A3D43.toInt()
    const val RED = 0xFFFF3B41.toInt()
    const val ICE = 0xFFACBECD.toInt()

    /** [rgb] seen through [a] (0..1). */
    fun alpha(rgb: Int, a: Float): Int = ((a.coerceIn(0f, 1f) * 255f).toInt() shl 24) or (rgb and 0xFFFFFF)
    fun fg(a: Float) = alpha(FG, a)

    fun mix(a: Int, b: Int, k0: Float): Int {
        val k = k0.coerceIn(0f, 1f)
        fun ch(s: Int) = (((a shr s) and 255) + (((b shr s) and 255) - ((a shr s) and 255)) * k).toInt()
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    /** A small pseudo-random 0..1 from an index (the same on every build). */
    fun hash(i: Int, salt: Int = 0): Float {
        val s = kotlin.math.sin(i * 12.9898 + salt * 78.233) * 43758.5453
        return (s - kotlin.math.floor(s)).toFloat()
    }
}

/**
 * The documents of part c: an [Ink] drawing plus one memory slot that notes the moment the
 * document was first shown. The drawing reads [t] (the clock) and [e] (seconds since it was shown,
 * which survives the clock starting again every hour): each new document starts its own story at 0.
 */
object LabDoc {
    const val T = 0
    const val E = 1
    const val SIZE = 2
    val t = V(T)
    val e = V(E)
    private const val START = InkDoc.FIRST

    fun build(profile: Profile, w: Float, h: Float, name: String, ink: Ink, background: Int, touchAction: Int?): ByteArray =
        InkDoc.build(
            profile, w, h, name, 1, ink, background, touchAction,
            update = {
                // set once, on the first frame; moved back an hour with the clock
                set(START, with(c) { v(START) + step(abs(v(START)) * -1f + 0.5f) * (clock + InkDoc.SHIFT) - v(InkDoc.BACK) })
            },
            values = {
                val started = with(c) { clamp(0f, 1f, (abs(v(START)) - 0.5f) * 1000f) }
                arrayOf(clock, stored(with(c) { started * (clock - v(START) + InkDoc.SHIFT + back) }))
            },
        )

    fun env(t: Float, shownAt: Float) = floatArrayOf(t, (t - shownAt).coerceAtLeast(0f))
}

/** Sending part c's widgets: a tap goes straight to [LabSensorService] (a start from a widget tap may use the microphone). */
object LabPush {
    fun remote(context: Context) = Build.VERSION.SDK_INT >= 36 && WidgetEngine.useRemoteCompose(context)

    private fun service(context: Context, action: String, request: Int, mutable: Boolean): PendingIntent =
        PendingIntent.getForegroundService(
            context, request, Intent(context, LabSensorService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or (if (mutable) PendingIntent.FLAG_MUTABLE else PendingIntent.FLAG_IMMUTABLE),
        )

    fun document(context: Context, provider: Class<*>, bytes: ByteArray, touchAction: Int, action: String, request: Int) {
        if (Build.VERSION.SDK_INT < 35) return
        val views = RemoteViews(RemoteViews.DrawInstructions.Builder(listOf(bytes)).build())
        // mutable: the launcher adds the document's metadata to it
        views.setOnClickPendingIntent(touchAction, service(context, action, request, mutable = true))
        AppWidgetManager.getInstance(context).updateAppWidget(ComponentName(context, provider), views)
    }

    fun picture(context: Context, provider: Class<*>, bitmap: Bitmap, action: String, request: Int) {
        val views = RemoteViews(context.packageName, R.layout.widget_classic)
        views.setImageViewBitmap(R.id.image, bitmap)
        views.setOnClickPendingIntent(R.id.image, service(context, action, request, mutable = false))
        AppWidgetManager.getInstance(context).updateAppWidget(ComponentName(context, provider), views)
    }

    fun placed(context: Context, provider: Class<*>) = InkWidgets.placed(context, provider)
}

/** The widget's page in the app: plays an [InkDef]'s drawing as it is now, frame after frame (the state may change from the service). */
class LiveInkView(context: Context, private val def: InkDef) : View(context) {
    override fun onDraw(canvas: Canvas) {
        val s = width / def.w
        canvas.save()
        canvas.scale(s, s)
        def.ink(context).toCanvas(canvas, def.env(context, InkDef.now()), InkWidgets.regular, InkWidgets.light)
        canvas.restore()
        postInvalidateOnAnimation()
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val w = MeasureSpec.getSize(widthSpec)
        setMeasuredDimension(w, (w * def.h / def.w).toInt())
    }
}

/** A rounded card, for pictures drawn by hand. */
internal fun Canvas.card(w: Float, h: Float, color: Int = Dots.CARD) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    drawRoundRect(RectF(0f, 0f, w, h), 26f, 26f, p)
}
