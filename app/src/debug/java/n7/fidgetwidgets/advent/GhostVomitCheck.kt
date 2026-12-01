package n7.fidgetwidgets.advent

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.util.Log
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.ghost.GhostDef
import n7.fidgetwidgets.ghost.GhostVomit
import n7.fidgetwidgets.ghost.GhostWideDef
import n7.fidgetwidgets.ghost.Ghosts
import n7.fidgetwidgets.ghost.Visits
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkWidgets
import java.io.File

/**
 * Debug self-check of Glitch's digital sick (`AdventCheck --es guest ghostvomit2`): builds both ghost documents with it
 * (size and memory in logcat), draws the wide widget across it and the full-screen splash into files/ghost_vomit.png.
 */
object GhostVomitCheck {
    fun run(context: Context) {
        val was = Visits.away(context)
        Visits.pretend(context, ""); Visits.anywhere = true
        GhostVomit.pretend(context, true)
        try {
            val doc = GhostWideDef.document(context, WidgetEngine.profile(), homeScreen = true)
            GhostDef.document(context, WidgetEngine.profile(), homeScreen = true)
            Log.i("AdventCheck", "ghost vomit: wide document ${doc.size} bytes, memory ${InkDoc.memoryLoad["Glitch"]?.joinToString("/")}")
            val ink = GhostWideDef.ink(context)
            val base = GhostWideDef.samples(context).first().second
            val times = listOf(0.3f, 0.6f, 1.1f, 1.5f, 2.2f, 2.9f, 3.2f, 3.6f)
            val fw = 520; val fh = 260; val gap = 8; val lh = 22
            val dm = context.resources.displayMetrics
            val pw = dm.widthPixels / 3; val ph = dm.heightPixels / 3
            val sheet = Bitmap.createBitmap(4 * (fw + gap), 2 * (fh + lh + gap) + ph + lh + gap, Bitmap.Config.ARGB_8888)
            val cv = Canvas(sheet)
            cv.drawColor(0xFF2A2A2E.toInt())
            val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE0E0E6.toInt(); textSize = 16f }
            times.forEachIndexed { i, st ->
                val e = base.copyOf(); e[15] = st; e[0] = 10f + st
                val b = InkWidgets.picture(ink, e, fw.toFloat(), fh.toFloat(), 1f)
                val x = (i % 4) * (fw + gap); val y = (i / 4) * (fh + lh + gap)
                cv.drawBitmap(b, x.toFloat(), (y + lh).toFloat(), null)
                cv.drawText("виджет %.1f с".format(st), x + 4f, y + 16f, text)
            }
            // the splash over a phone screen (a third of its size), out of a wide widget in the middle
            val spot = Rect(dm.widthPixels / 12, dm.heightPixels * 2 / 5, dm.widthPixels * 11 / 12, dm.heightPixels * 2 / 5 + dm.widthPixels * 5 / 12)
            val splash = GhostVomit.Splash(spot, true, n7.fidgetwidgets.ghost.GhostArt.look(Ghosts.style(context)).bars[0].map { it.bmp }, 777)
            listOf(1.0f, 1.6f, 2.8f, 3.4f).forEachIndexed { i, t ->
                val full = Bitmap.createBitmap(dm.widthPixels, dm.heightPixels, Bitmap.Config.ARGB_8888)
                val fc = Canvas(full); fc.drawColor(0xFF1E2433.toInt())
                fc.drawRect(spot, Paint().apply { color = 0xFF0B0C10.toInt() })
                splash.draw(fc, t, dm.widthPixels, dm.heightPixels)
                val x = i * (fw + gap); val y = 2 * (fh + lh + gap)
                cv.drawBitmap(Bitmap.createScaledBitmap(full, pw, ph, true), x.toFloat(), (y + lh).toFloat(), null)
                cv.drawText("на весь экран %.1f с".format(t), x + 4f, y + 16f, text)
            }
            val out = File(context.getExternalFilesDir(null), "ghost_vomit.png")
            out.outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
            Log.i("AdventCheck", "ghost vomit: frames in ${out.absolutePath}")
        } finally {
            GhostVomit.pretend(context, false)
            Visits.pretend(context, was); Visits.anywhere = false
        }
    }
}
