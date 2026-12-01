package n7.fidgetwidgets.advent

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.Log
import n7.fidgetwidgets.crack.CrackGuest
import n7.fidgetwidgets.crack.CrackGuestArt
import n7.fidgetwidgets.crack.CrackModel
import n7.fidgetwidgets.crack.CrackPicture
import n7.fidgetwidgets.crack.CrackScene
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.ink.InkDoc
import java.io.File

/**
 * Self-check of Glitch's visit to «Трещины» (crack/CrackGuest.kt), without touching the home screen:
 *  - builds the visit's document for each material (at the start, and sent again mid-visit after a tap called him out)
 *    with a few kept cracks, and logs its size and memory weight (slots, items, load; the formulas' length check throws
 *    if one is too long);
 *  - draws a sheet of the classic picture across the visit: rows glass (he takes the newest of three cracks), ice (a
 *    clean sheet: he knocks his own), kintsugi (he takes a gold vein); columns are moments of the visit.
 * Output: logcat tag AdventCheck, and getExternalFilesDir(null)/crack_guest.png.
 */
object CrackGuestCheck {
    private const val TAG = "AdventCheck"
    private const val CELL = 240
    /** The visit's seconds drawn; he is called out by a tap at [OUT]. */
    private const val OUT = 5f
    private val MOMENTS = floatArrayOf(0.3f, 0.7f, 1.3f, 2.2f, 4f, OUT + 0.6f, OUT + 1.2f, OUT + 2.2f, OUT + 3f, OUT + 3.9f, OUT + 4.95f, OUT + 5.75f, OUT + 6.8f)

    private fun model(material: Int): CrackModel = CrackModel(material).apply {
        val pts = when (material) {
            CrackModel.GLASS -> listOf(60f to 80f, 190f to 200f, 150f to 140f)
            CrackModel.ICE -> emptyList()
            else -> listOf(90f to 170f, 160f to 120f)
        }
        pts.forEachIndexed { i, (x, y) -> tap(x, y, i.toFloat()) }
    }

    fun run(context: Context) {
        for (material in 0..2) {
            val m = model(material)
            val spot = CrackGuest.pick(m, 10f, 3L)
            val kept = m.hits.map { floatArrayOf(it.x, it.y) }
            for ((name, guest) in listOf("start" to CrackScene.Guest(spot, 0f, null), "mid-visit" to CrackScene.Guest(spot, OUT + 2f, OUT))) {
                var weight = ""
                InkDoc.capture = { cap ->
                    val items = cap.f.sumOf { it?.size ?: 1 }
                    weight = "${cap.state.size} slots, $items items, load ${cap.state.size * items / 1000}k" +
                        if (cap.state.size > InkDoc.MAX_SLOTS || cap.state.size * items > InkDoc.MAX_LOAD) " TOO HEAVY" else ""
                }
                try {
                    val bytes = CrackScene.document(WidgetEngine.profile(), material, true, homeScreen = true, start = CrackScene.Start(kept, guest))
                    Log.i(TAG, "crack guest ${CrackScene.MATERIALS[material]} $name: ${bytes.size} bytes, $weight; sews ${if (spot.own) "his own crack" else "crack ${spot.pattern}"} at ${spot.x},${spot.y}, ${kept.size} kept")
                } catch (t: Throwable) {
                    Log.e(TAG, "crack guest ${CrackScene.MATERIALS[material]} $name: FAILED ${t.message}", t)
                } finally {
                    InkDoc.capture = null
                }
            }
        }
        sheet(context)
    }

    private fun sheet(context: Context) {
        val label = 28
        val sheet = Bitmap.createBitmap(CELL * MOMENTS.size, (CELL + label) * 3, Bitmap.Config.ARGB_8888)
        val c = Canvas(sheet)
        c.drawColor(Color.rgb(8, 8, 10))
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(200, 200, 210); textSize = 18f }
        for (material in 0..2) {
            val m = model(material)
            val spot = CrackGuest.pick(m, 10f, 3L)
            MOMENTS.forEachIndexed { col, gt ->
                val outAt = if (gt >= OUT) OUT else null
                val t = 50f + gt
                val frame = CrackPicture.render(CELL, m, t) { cv -> CrackGuestArt.draw(cv, material, spot, gt, outAt, t, gone = false) }
                val y = material * (CELL + label)
                c.drawText("${CrackScene.MATERIALS[material]} ${"%.2f".format(gt)} s", col * CELL + 8f, y + 20f, text)
                c.drawBitmap(frame, col * CELL.toFloat(), (y + label).toFloat(), null)
                frame.recycle()
            }
        }
        val file = File(context.getExternalFilesDir(null), "crack_guest.png")
        file.outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Log.i(TAG, "crack guest frames: ${file.absolutePath} (${MOMENTS.size} moments x 3 materials)")
    }
}
