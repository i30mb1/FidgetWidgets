package n7.fidgetwidgets.excuse

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.remote.creation.RemoteComposeContextAndroid
import androidx.compose.remote.creation.Rc
import androidx.compose.remote.creation.actions.HostAction
import androidx.compose.remote.creation.clamp
import androidx.compose.remote.creation.min
import androidx.compose.remote.creation.modifiers.RecordingModifier
import androidx.compose.remote.creation.modifiers.RoundedRectShape
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.engine.DotFont

/**
 * The excuse board, drawn twice from the same numbers: into a bitmap (classic variant) and as a
 * Remote Compose document (launcher animates it). All sizes are in design units of a
 * [W] x [H] card and are scaled to the real widget.
 *
 * A new phrase wipes in row by row, left to right; the old phrase is still visible to the right
 * of the wipe, with a bright cursor column on the boundary.
 */
object ExcuseScene {
    const val W = 544f
    const val H = 260f

    const val COLOR_BG = 0xFF141416.toInt()
    const val COLOR_DIM = 0xFF232327.toInt()
    const val COLOR_LABEL = 0xFF8A8A93.toInt()
    const val COLOR_HINT = 0xFF6E6E78.toInt()
    const val COLOR_RED = n7.fidgetwidgets.ui.Ds.ACCENT // brand accent (was red)

    private const val PAD_X = 26f
    private const val PITCH = 6f
    private const val DOT_R = 2.3f
    private const val COLS = 82
    private const val ROW_GAP = 9f
    private const val ROW_H = DotFont.ROWS * PITCH
    private const val BOARD_W = COLS * PITCH
    private const val BOARD_TOP = (H - (3 * ROW_H + 2 * ROW_GAP)) / 2f
    private const val LABEL_SIZE = 18f
    private const val TOP_BASELINE = 37f
    private const val BOTTOM_BASELINE = H - 18f

    private const val HINT = "НАЖМИ — НОВАЯ ОТМАЗКА"

    /** Seconds: a row starts wiping [ROW_DELAY] after the previous one and takes [ROW_TIME]. */
    private const val ROW_DELAY = 0.35f
    private const val ROW_TIME = 0.65f
    const val TOTAL_TIME = 2 * ROW_DELAY + ROW_TIME

    /** Id the document reports to the host when the card is tapped. */
    const val CLICK_ID = 4201

    private fun rowTop(row: Int) = BOARD_TOP + row * (ROW_H + ROW_GAP)
    private fun cx(col: Int) = col * PITCH + PITCH / 2f
    private fun cy(row: Int) = row * PITCH + PITCH / 2f

    /** Wipe progress 0..1 of [row] at [seconds] since the tap. */
    fun progress(row: Int, seconds: Float): Float =
        if (seconds >= TOTAL_TIME) 1f else ((seconds - row * ROW_DELAY) / ROW_TIME).coerceIn(0f, 1f)

    // ---------------------------------------------------------------- classic: bitmap

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val labelFace: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    fun render(width: Int, height: Int, state: ExcuseState, seconds: Float): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val clip = Path().apply {
            val r = minOf(width, height) * 0.17f
            addRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), r, r, Path.Direction.CW)
        }
        c.clipPath(clip)
        c.drawColor(COLOR_BG)
        val s = minOf(width / W, height / H)
        c.translate((width - s * W) / 2f, (height - s * H) / 2f)
        c.scale(s, s)

        paint.style = Paint.Style.FILL
        paint.typeface = labelFace
        paint.textSize = LABEL_SIZE
        paint.textAlign = Paint.Align.LEFT
        paint.color = COLOR_LABEL
        c.drawText(state.header, PAD_X, TOP_BASELINE, paint)
        paint.color = COLOR_HINT
        c.drawText(HINT, PAD_X, BOTTOM_BASELINE, paint)
        paint.textAlign = Paint.Align.RIGHT
        paint.color = COLOR_LABEL
        c.drawText("№ ${state.count}", W - PAD_X, BOTTOM_BASELINE, paint)
        paint.color = COLOR_RED
        c.drawCircle(W - PAD_X - 4f, TOP_BASELINE - 4f, 4f, paint)

        val old = state.oldWords
        val now = state.nowWords
        for (row in 0 until 3) {
            val p = progress(row, seconds)
            val edge = p * BOARD_W
            c.save()
            c.translate(PAD_X, rowTop(row))
            paint.color = COLOR_DIM
            for (ry in 0 until DotFont.ROWS) for (col in 0 until COLS) c.drawCircle(cx(col), cy(ry), DOT_R, paint)
            paint.color = state.lit
            DotFont.forEachDot(now[row]) { col, ry -> if (cx(col) < edge) c.drawCircle(cx(col), cy(ry), DOT_R, paint) }
            DotFont.forEachDot(old[row]) { col, ry -> if (cx(col) >= edge) c.drawCircle(cx(col), cy(ry), DOT_R, paint) }
            if (p > 0f && p < 1f) {
                val col = (edge / PITCH).toInt().coerceIn(0, COLS - 1)
                for (ry in 0 until DotFont.ROWS) c.drawCircle(cx(col), cy(ry), DOT_R, paint)
            }
            c.restore()
        }
        return bmp
    }

    // ---------------------------------------------------------------- Android 16+: document

    /**
     * The same board as a document. When [animate] is true the launcher plays the wipe from
     * [ExcuseState.old] to [ExcuseState.now] by itself, once, and then stops repainting.
     */
    fun document(profile: Profile, state: ExcuseState, animate: Boolean): ByteArray {
        val old = state.oldWords
        val now = state.nowWords
        val doc = RemoteComposeContextAndroid(W.toInt(), H.toInt(), "Excuse board", profile) {
            root {
                box(
                    RecordingModifier()
                        .fillMaxSize()
                        .clip(RoundedRectShape(44f, 44f, 44f, 44f))
                        .background(COLOR_BG)
                        .onClick(HostAction(CLICK_ID))
                ) {
                    canvas(RecordingModifier().fillMaxSize()) {
                        val w = ComponentWidth()
                        val h = ComponentHeight()
                        val s = min(w / W, h / H)
                        translate(((w - s * W) / 2f).toFloat(), ((h - s * H) / 2f).toFloat())
                        scale(s.toFloat(), s.toFloat())

                        // Seconds since the document arrived; runs 0 -> TOTAL_TIME once, then rests.
                        val time = if (animate) {
                            rf(floatExpression(floatArrayOf(TOTAL_TIME), anim(TOTAL_TIME, Rc.Animate.CUBIC_LINEAR, null, 0f)))
                        } else null

                        painter.setColor(COLOR_LABEL).setTextSize(LABEL_SIZE).commit()
                        drawTextAnchored(state.header, PAD_X, TOP_BASELINE, -1f, 0f, 0)
                        drawTextAnchored("№ ${state.count}", W - PAD_X, BOTTOM_BASELINE, 1f, 0f, 0)
                        painter.setColor(COLOR_HINT).setTextSize(LABEL_SIZE).commit()
                        drawTextAnchored(HINT, PAD_X, BOTTOM_BASELINE, -1f, 0f, 0)
                        painter.setColor(COLOR_RED).commit()
                        drawCircle(W - PAD_X - 4f, TOP_BASELINE - 4f, 4f)

                        for (row in 0 until 3) {
                            save()
                            translate(PAD_X, rowTop(row))
                            painter.setColor(COLOR_DIM).commit()
                            for (ry in 0 until DotFont.ROWS) for (col in 0 until COLS) drawCircle(cx(col), cy(ry), DOT_R)
                            painter.setColor(state.lit).commit()
                            if (time == null) {
                                DotFont.forEachDot(now[row]) { col, ry -> drawCircle(cx(col), cy(ry), DOT_R) }
                            } else {
                                val edge = (clamp(0f, 1f, (time - row * ROW_DELAY) / ROW_TIME) * BOARD_W).toFloat()
                                save()
                                clipRect(0f, 0f, edge, ROW_H)
                                DotFont.forEachDot(now[row]) { col, ry -> drawCircle(cx(col), cy(ry), DOT_R) }
                                restore()
                                save()
                                clipRect(edge, 0f, BOARD_W, ROW_H)
                                DotFont.forEachDot(old[row]) { col, ry -> drawCircle(cx(col), cy(ry), DOT_R) }
                                restore()
                                // Cursor column rides the edge; the clip hides it before the start and after the end.
                                save()
                                clipRect(DOT_R + 1f, 0f, BOARD_W - DOT_R - 1f, ROW_H)
                                translate(edge, 0f)
                                for (ry in 0 until DotFont.ROWS) drawCircle(0f, cy(ry), DOT_R)
                                restore()
                            }
                            restore()
                        }
                    }
                }
            }
        }
        return doc.buffer().copyOf(doc.bufferSize())
    }
}
