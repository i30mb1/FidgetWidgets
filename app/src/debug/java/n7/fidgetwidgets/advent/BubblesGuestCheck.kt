package n7.fidgetwidgets.advent

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.Log
import n7.fidgetwidgets.bubbles.BubbleGuestMotion
import n7.fidgetwidgets.bubbles.BubbleScene
import n7.fidgetwidgets.bubbles.Bubbles
import n7.fidgetwidgets.engine.WidgetEngine

/**
 * Glitch's visit to the bubble wrap, checked without the home screen: the documents with and without him are built
 * (their formula checks run; size and memory slots logged), and the classic picture is played across a visit into a
 * frame sheet, files/bubbles_guest.png: a visit freed by a finger at [POP_AT] s, then the end of one nobody found
 * (he strains and pops it himself at [BubbleGuestMotion.SELF] s).
 *
 *   adb shell am broadcast -n n7.fidgetwidgets/.advent.AdventCheck --es guest bubbles     (once hooked into AdventCheck)
 *   adb logcat -s AdventCheck
 */
object BubblesGuestCheck {
    private const val TAG = "AdventCheck"
    private const val POP_AT = 9f

    fun run(context: Context) {
        // (nothing here asks where Glitch is: the documents and the pictures take the visit as given, so the real
        // visit state on the phone is left alone)
        try {
            val fresh = FloatArray(Bubbles.all.size) { Bubbles.UNTOUCHED }
            val index = BubbleGuestMotion.pick(fresh, System.currentTimeMillis())
            val plain = BubbleScene.document(WidgetEngine.profile(), true, homeScreen = true)
            Log.i(TAG, "bubbles document: ${plain.size} bytes, ${BubbleScene.slots(false)} memory slots")
            val doc = BubbleScene.document(WidgetEngine.profile(), true, homeScreen = true, guest = BubbleScene.Guest(index, 0f), count = 5)
            Log.i(TAG, "bubbles guest document: ${doc.size} bytes, ${BubbleScene.slots(true)} memory slots, his bubble $index")
            BubbleScene.document(WidgetEngine.profile(), true, homeScreen = true, guest = BubbleScene.Guest(index, 30f, 20f))

            // (seconds into the visit, freed at): a finger frees him at POP_AT; the last four nobody found him
            val frames = listOf(
                0.5f to 0f, 1.3f to 0f, 1.9f to 0f, 2.2f to 0f, 2.5f to 0f, 4.3f to 0f, 6.4f to 0f,
                POP_AT + 0.05f to POP_AT, POP_AT + 0.25f to POP_AT, POP_AT + 0.7f to POP_AT, POP_AT + 1.6f to POP_AT, POP_AT + 3f to POP_AT,
                59.1f to 0f, 59.9f to 0f, 60.1f to 60f, 60.9f to 60f,
            )
            val fw = 408; val fh = 195; val cols = 4
            val sheet = Bitmap.createBitmap(fw * cols, fh * ((frames.size + cols - 1) / cols), Bitmap.Config.ARGB_8888)
            val cv = Canvas(sheet)
            val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFF00.toInt(); textSize = 18f }
            for ((i, f) in frames.withIndex()) {
                val (gt, ft) = f
                val ages = FloatArray(Bubbles.all.size) { Bubbles.UNTOUCHED }
                if (ft > 0f) ages[index] = gt - ft
                val bmp = BubbleScene.render(fw, fh, ages, if (ft > 0f) 1 else 0, BubbleScene.Visit(index, gt, ft, 100f + gt))
                val x = (i % cols * fw).toFloat(); val y = (i / cols * fh).toFloat()
                cv.drawBitmap(bmp, x, y, null)
                cv.drawText("${gt}s" + if (ft > 0f) " (+${"%.2f".format(gt - ft)})" else "", x + 12f, y + fh - 10f, label)
            }
            val out = java.io.File(context.getExternalFilesDir(null), "bubbles_guest.png")
            out.outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
            Log.i(TAG, "bubbles guest sheet: $out")
        } catch (t: Throwable) {
            Log.e(TAG, "bubbles guest check failed", t)
        }
    }
}
