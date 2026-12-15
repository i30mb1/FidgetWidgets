package n7.fidgetwidgets.advent

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.Log
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.ghost.Visits
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkRegistry
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.toys.ToyHost
import java.io.File

/**
 * Debug self-check of Glitch's visits to the toys (`AdventCheck --es guest <jelly|plasma|newton|domino|ferro>`): builds the
 * toy's document with him in it (size and memory in logcat, tag AdventCheck) and draws the named moments of his visit into
 * files/<toy>_guest.png. Nothing is sent to the home screen.
 */
object ToyGuestCheck {
    private const val TAG = "AdventCheck"

    fun run(context: Context, game: String) {
        val def = InkRegistry.all.first { it.key == game }
        val was = Visits.away(context)
        Visits.anywhere = true
        Visits.pretend(context, game)
        try {
            val doc = def.document(context, WidgetEngine.profile(), homeScreen = true)
            val load = InkDoc.memoryLoad.entries.firstOrNull { it.key.equals(game, true) }?.value
            Log.i(TAG, "$game guest: document ${doc.size} bytes, memory ${load?.joinToString("/")}" + if (load != null && (load[0] > InkDoc.MAX_SLOTS || load[2] > InkDoc.MAX_LOAD)) " TOO HEAVY" else "")
            val ink = def.ink(context)
            val moments = (def as ToyHost).guestSamples()
            val cols = if (def.w > 300f) 3 else 6
            val fw = def.w.toInt() * 5 / 4; val fh = def.h.toInt() * 5 / 4; val gap = 8; val lh = 24
            val sheet = Bitmap.createBitmap(cols * (fw + gap), (moments.size + cols - 1) / cols * (fh + lh + gap), Bitmap.Config.ARGB_8888)
            val cv = Canvas(sheet)
            cv.drawColor(0xFF2A2A2E.toInt())
            val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE0E0E6.toInt(); textSize = 17f }
            moments.forEachIndexed { i, (label, env) ->
                val x = i % cols * (fw + gap); val y = i / cols * (fh + lh + gap)
                cv.drawBitmap(Bitmap.createScaledBitmap(InkWidgets.picture(ink, env, def.w, def.h, 1.25f), fw, fh, true), x.toFloat(), (y + lh).toFloat(), null)
                cv.drawText(label, x + 4f, y + 18f, text)
            }
            val file = File(context.getExternalFilesDir(null), "${game}_guest.png")
            file.outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
            Log.i(TAG, "$game guest sheet $file")
        } finally {
            Visits.pretend(context, was)
            Visits.anywhere = false
        }
    }
}
