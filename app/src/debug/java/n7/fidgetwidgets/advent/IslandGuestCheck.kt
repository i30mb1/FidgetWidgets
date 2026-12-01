package n7.fidgetwidgets.advent

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.Log
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.ghost.Visits
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.real.IslandCare
import n7.fidgetwidgets.real.IslandDef
import java.io.File

/**
 * Debug self-check of Glitch's caring visit to a bare island (`AdventCheck --es guest island`): builds the island's
 * document with him in it (size and memory in logcat, tag AdventCheck), and draws the classic picture into
 * files/island_guest.png: two rows of him watering on a bare island (the can tips, the drops fall, his two lines), one row
 * of a few cards grown, one row of the cheer and his flight off.
 */
object IslandGuestCheck {
    private const val TAG = "AdventCheck"

    fun run(context: Context) {
        val wasAway = Visits.away(context)
        Visits.anywhere = true
        Visits.pretend(context, Visits.ISLAND)
        try {
            IslandCare.pretendCheer(context, false)
            val doc = IslandDef.document(context, WidgetEngine.profile(), homeScreen = true)
            val load = InkDoc.memoryLoad["Island"]
            Log.i(TAG, "island guest: document ${doc.size} bytes, memory ${load?.joinToString("/")}")
            val care = IslandDef.ink(context)
            IslandCare.pretendCheer(context, true)
            val cheer = IslandDef.ink(context)
            IslandCare.pretendCheer(context, false)

            // (ink, level shown, clock t, seconds since shown, label)
            val frames = listOf(
                listOf(Triple(0f, 0.3f, "голый, 0.3 с"), Triple(0f, 1.6f, "наклоняет лейку"), Triple(0f, 2.6f, "льёт"), Triple(0f, 4.4f, "выпрямляет")),
                listOf(Triple(1f, 5.5f, "1 карточка, «положи телефон»"), Triple(1f, 7.2f, "льёт"), Triple(2f, 9.4f, "2 карточки"), Triple(3f, 11.6f, "3 карточки")),
            )
            val cheerFrames = listOf(Triple(4f, 0.2f, "растёт! 0.2 с"), Triple(4f, 1.0f, "прыгает 1.0"), Triple(4f, 2.8f, "улетает 2.8"), Triple(4f, 3.4f, "улетает 3.4"))
            val fw = 520; val fh = 260; val gap = 8; val lh = 22
            val sheet = Bitmap.createBitmap(4 * (fw + gap), 3 * (fh + lh + gap), Bitmap.Config.ARGB_8888)
            val cv = Canvas(sheet)
            cv.drawColor(0xFF2A2A2E.toInt())
            val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE0E0E6.toInt(); textSize = 16f }
            fun env(level: Float, t: Float, shown: Float): FloatArray {
                val e = IslandDef.env(context, t)
                e[4] = shown; e[e.size - 1] = level
                return e
            }
            fun put(ink: n7.fidgetwidgets.ink.Ink, e: FloatArray, row: Int, col: Int, label: String) {
                val bmp = InkWidgets.picture(ink, e, IslandDef.w, IslandDef.h, 1f)
                val x = col * (fw + gap); val y = row * (fh + lh + gap)
                cv.drawBitmap(Bitmap.createScaledBitmap(bmp, fw, fh, true), x.toFloat(), (y + lh).toFloat(), null)
                cv.drawText(label, x + 4f, y + 16f, text)
            }
            for ((ri, row) in frames.withIndex()) for ((ci, f) in row.withIndex()) put(care, env(f.first, f.second, 100f), ri, ci, f.third)
            for ((ci, f) in cheerFrames.withIndex()) put(cheer, env(f.first, 3f + f.second, f.second), 2, ci, f.third)
            val out = File(context.getExternalFilesDir(null), "island_guest.png")
            out.outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
            Log.i(TAG, "island guest: frames in ${out.absolutePath}")
        } finally {
            Visits.pretend(context, wasAway)
            Visits.anywhere = false
            IslandCare.pretendCheer(context, false)
        }
    }
}
