package n7.fidgetwidgets.lab.e

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkWidgets

/**
 * «Одна линия»: the drawing board. The launcher pages on any sideways drag over a widget before the widget can object
 * (docs/remote-compose-state.md, item 10), so a tap on the widget opens this see-through window exactly over it, with the
 * same board drawn in the same place; here the finger may slide in any direction. The game runs in the app (same rules as
 * the document); when the finger has been up for [IDLE_MS], or on a tap outside the board, or Back, the window closes
 * without an animation and the widget gets a document that starts from the line drawn here.
 *
 * The tap that opened it only arms the board (nothing shows: the board looks exactly like the widget); a touch that was already
 * down when the window appeared is ignored (no ACTION_DOWN reaches us for it).
 */
class LineDrawActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private val close = Runnable { if (!isFinishing) finish() }
    private lateinit var board: Board

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 34) overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0) else @Suppress("DEPRECATION") overridePendingTransition(0, 0)
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.setDecorFitsSystemWindows(false)
        @Suppress("DEPRECATION") run { window.statusBarColor = Color.TRANSPARENT; window.navigationBarColor = Color.TRANSPARENT }
        window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
        // what the document had when it was tapped ("x;y;solved;dead ends;each dot's place")
        val meta = intent.getStringExtra("remotecompose_metadata").orEmpty()
        val parts = meta.split(';').mapNotNull { it.trim().replace(',', '.').toFloatOrNull() }
        if (parts.size > 2) LineDef.sync(this, parts.drop(2).toFloatArray())
        board = Board(this, intent.sourceBounds)
        setContentView(board)
        // the opening tap may have changed the line in the widget: apply it here too (a no-op if the numbers already have it)
        // ("x;y" are screen pixels from the widget's top-left corner, border included: minus the border, then the document's fit scale)
        val b = intent.sourceBounds
        if (parts.size >= 2 && b != null && LineDef.live(this)) {
            val inset = 14f * resources.displayMetrics.density
            val iw = b.width() - 2f * inset; val ih = b.height() - 2f * inset
            val s = minOf(iw / 260f, ih / 260f)
            if (s > 0f) board.opening((parts[0] - inset - (iw - s * 260f) / 2f) / s, (parts[1] - inset - (ih - s * 260f) / 2f) / s)
        }
        handler.postDelayed(close, ARMED_MS)
        handler.postDelayed(reveal, REVEAL_MS)
    }

    /**
     * The launcher plays its own launch transition on a widget's click (QuickstepLaunch), during which the window is drawn
     * moved: the board stays invisible until that is over (plus a frame), so it never shows anywhere but in place.
     */
    @Volatile private var shown = false
    private val reveal = Runnable { shown = true }
    override fun onEnterAnimationComplete() {
        super.onEnterAnimationComplete()
        handler.removeCallbacks(reveal); handler.postDelayed(reveal, 34)
    }

    override fun onPause() {
        super.onPause()
        if (!isFinishing) finish()
    }

    private var closing = false

    override fun finish() {
        if (closing) return
        closing = true
        handler.removeCallbacksAndMessages(null)
        board.save()
        LineDef.push(applicationContext)
        super.finish()
        if (Build.VERSION.SDK_INT >= 34) overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0) else @Suppress("DEPRECATION") overridePendingTransition(0, 0)
    }

    private inner class Board(context: Context, private val bounds: Rect?) : View(context) {
        private var pz = LineDef.puzzle(context)
        private var ink: Ink = LineDef.draw(pz, LineDef.levelOf(context), false, true)
        private var path = LineDef.path(context, pz)
        private var shownAt = -100f
        private var headAt = -100f
        private var deadAt = -100f
        private var solvedAt = -100f
        private var stepped = false
        private var downCell = -1
        private var lastCell = -2
        private val card = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Pal.CARD }
        /** The document plays (Android 16+): it sits in widget_gesture's 14dp border (card colour, 28dp corners); otherwise the picture fills the widget. */
        private val live = LineDef.live(context)
        private val dp = resources.displayMetrics.density
        private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF141416.toInt() }
        private val inner = RectF()
        private val rect = RectF()
        private val loc = IntArray(2)

        private fun now() = SystemClock.elapsedRealtime() / 1000f

        /** Where the widget is, in this view's pixels (the window is edge to edge, so screen pixels map 1:1). */
        private fun frame(): RectF {
            getLocationOnScreen(loc)
            val b = bounds
            if (b != null && b.width() > 0) rect.set((b.left - loc[0]).toFloat(), (b.top - loc[1]).toFloat(), (b.right - loc[0]).toFloat(), (b.bottom - loc[1]).toFloat())
            else { val s = minOf(width, height) * 0.8f; rect.set((width - s) / 2f, (height - s) / 2f, (width + s) / 2f, (height + s) / 2f) }
            return rect
        }
        /** Where the drawing's units go: the document's own box inside the border, and (x, y, sx, sy) of its transform. */
        private fun place(r: RectF): FloatArray {
            if (!live) { inner.set(r); return floatArrayOf(r.left, r.top, r.width() / 260f, r.height() / 260f) }   // the picture is stretched (fitXY)
            inner.set(r.left + 14f * dp, r.top + 14f * dp, r.right - 14f * dp, r.bottom - 14f * dp)
            val s = minOf(inner.width() / 260f, inner.height() / 260f)
            return floatArrayOf(inner.left + (inner.width() - s * 260f) / 2f, inner.top + (inner.height() - s * 260f) / 2f, s, s)
        }

        override fun onDraw(cv: Canvas) {
            if (!shown) { postInvalidateOnAnimation(); return }
            val r = frame()
            val m = place(r)
            if (live) { cv.drawRoundRect(r, 28f * dp, 28f * dp, border); cv.drawRoundRect(inner, 44f, 44f, card) } else cv.drawRect(r, card)
            val t = now()
            cv.save()
            cv.translate(m[0], m[1])
            cv.scale(m[2], m[3])
            val dead = t - deadAt < DEAD_S
            val env = LineDef.boardEnv(t, path, t - shownAt, t - solvedAt, t - deadAt, t - headAt, t - solvedAt < SOLVE_S, dead)
            ink.toCanvas(cv, env, InkWidgets.regular, InkWidgets.light)
            cv.restore()
            postInvalidateOnAnimation()
        }

        /** The dot under ([px], [py]) pixels, or -1 (near enough: 0.42 of the grid's pitch). */
        private fun cellAt(px: Float, py: Float): Int {
            val m = place(frame())
            val x = (px - m[0]) / m[2]
            val y = (py - m[1]) / m[3]
            val i = (0 until pz.n * pz.n).minByOrNull { (pz.x(it) - x) * (pz.x(it) - x) + (pz.y(it) - y) * (pz.y(it) - y) } ?: return -1
            val d = kotlin.math.hypot(pz.x(i) - x, pz.y(i) - y)
            return if (d < pz.pitch * 0.42f && !pz.blk[i]) i else -1
        }

        private fun busy(t: Float) = t - deadAt < DEAD_S || t - solvedAt < SOLVE_S

        private fun click(amp: Int = 120) { if (LineDef.haptics(context)) InkWidgets.click(context, amp) }

        private fun enter(cell: Int) {
            val t = now()
            if (busy(t) || cell == lastCell) return
            lastCell = cell
            if (cell < 0) return
            val head = path.last()
            if (cell == head) return
            if (path.size > 1 && cell == path[path.size - 2]) {
                path.removeAt(path.size - 1); headAt = -100f; stepped = true; click(90)
                return
            }
            if (cell !in pz.nb(head) || cell in path) return
            path += cell; headAt = t; stepped = true; click()
            if (path.size == pz.free) {
                solvedAt = t
                if (LineDef.haptics(context)) InkWidgets.buzz(context, listOf(Triple(0f, 25L, 200)))
                handler.postDelayed({ next() }, (SOLVE_S * 1000).toLong())
            } else if (pz.nb(cell).none { !pz.blk[it] && it !in path }) {
                deadAt = t
                LineDef.addReset(context)
                if (LineDef.haptics(context)) InkWidgets.buzz(context, listOf(Triple(0f, 50L, 220), Triple(0.1f, 50L, 140)))
                handler.postDelayed({ path = mutableListOf(pz.start); lastCell = -2; LineDef.setPath(context, path) }, (DEAD_S * 1000).toLong())
            }
            LineDef.setPath(context, path)
        }

        /** Solved: the next puzzle slides in here; the egg plays in the widget itself, so the board closes for it. */
        private fun next() {
            val egg = LineDef.advance(context)
            if (egg) {
                if (LineDef.haptics(context)) InkWidgets.buzz(context, listOf(Triple(1.9f, 45L, 250)))
                finish(); return
            }
            pz = LineDef.puzzle(context)
            ink = LineDef.draw(pz, LineDef.levelOf(context), false, true)
            path = mutableListOf(pz.start); lastCell = -2
            shownAt = now()
        }

        /** The opening tap at ([x], [y]) drawing units: the dot under it (as near as the document asks: 0.40 of the pitch) is entered as a touch would. */
        fun opening(x: Float, y: Float) {
            val i = (0 until pz.n * pz.n).minByOrNull { (pz.x(it) - x) * (pz.x(it) - x) + (pz.y(it) - y) * (pz.y(it) - y) } ?: return
            if (pz.blk[i] || kotlin.math.hypot(pz.x(i) - x, pz.y(i) - y) >= pz.pitch * 0.40f) return
            enter(i); lastCell = -2
        }

        fun save() { if (!busy(now())) LineDef.setPath(context, path) }


        override fun onTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    handler.removeCallbacks(close)
                    if (!frame().contains(e.x, e.y)) { finish(); return true }
                    stepped = false; lastCell = -2
                    downCell = cellAt(e.x, e.y)
                    enter(downCell)
                    downDone = true
                }
                MotionEvent.ACTION_MOVE -> if (downDone) for (h in 0..e.historySize) {
                    val x = if (h < e.historySize) e.getHistoricalX(h) else e.x
                    val y = if (h < e.historySize) e.getHistoricalY(h) else e.y
                    enter(cellAt(x, y))
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (!downDone) return true
                    downDone = false
                    // a plain tap on the head: one step back
                    val up = cellAt(e.x, e.y)
                    if (e.actionMasked == MotionEvent.ACTION_UP && !stepped && up >= 0 && up == downCell && up == path.last() && path.size > 1 && !busy(now())) {
                        path.removeAt(path.size - 1); headAt = -100f; click(90); LineDef.setPath(context, path)
                    }
                    handler.postDelayed(close, IDLE_MS)
                }
            }
            return true
        }
        private var downDone = false
    }

    companion object {
        private const val IDLE_MS = 1500L
        /** No touch at all after it opened: it closes by itself. */
        private const val ARMED_MS = 4000L
        /** If the launcher's transition never reports its end: show the board anyway. */
        private const val REVEAL_MS = 450L
        private const val DEAD_S = 0.8f
        private const val SOLVE_S = 0.65f
    }
}
