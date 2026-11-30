package n7.fidgetwidgets.advent

import n7.fidgetwidgets.ink.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.util.Log
import n7.fidgetwidgets.engine.WidgetEngine
import java.io.File
import kotlin.concurrent.thread

/**
 * Debug only: `adb shell am broadcast -n n7.fidgetwidgets/.advent.AdventCheck`. Builds the
 * document of every day (formula limits, crashes) and draws contact sheets of all 31 eggs into
 * the app's external files folder (sheet_1.png .. sheet_4.png), for checking by eye.
 */
class AdventCheck : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // --ez classic true: every Ink widget is sent as the picture older phones get (with its tap zones); false puts the documents back
        if (intent.hasExtra("classic")) {
            WidgetEngine.setForceClassic(context, intent.getBooleanExtra("classic", false))
            // off the main thread: building every document takes longer than a broadcast may (an ANR on the owner's screen, 30.11)
            thread(name = "classic") {
                for (def in n7.fidgetwidgets.ink.InkRegistry.all) try { def.refresh(context) } catch (t: Throwable) { Log.e(TAG, "refresh ${def.key}", t) }
                Log.i(TAG, "classic ${WidgetEngine.forceClassic(context)}")
            }
            return
        }
        // --ef hour 20: every document's clock starts again every 20 s (to watch the hourly jump); --ef hour 0 puts it back
        if (intent.hasExtra("hour")) {
            n7.fidgetwidgets.engine.DocClock.testHour = intent.getFloatExtra("hour", 0f)
            // the documents are built off the main thread (all of them take longer than a broadcast may: an ANR, 30.11)
            thread(name = "hour") { for (def in n7.fidgetwidgets.ink.InkRegistry.all) try { def.refresh(context) } catch (t: Throwable) { Log.e(TAG, "refresh ${def.key}", t) } }
            for ((name, go) in listOf<Pair<String, () -> Unit>>(
                "advent" to { AdventWidget.refresh(context) }, "bottle" to { n7.fidgetwidgets.bottle.BottleWidget.refresh(context) },
                "bubbles" to { n7.fidgetwidgets.bubbles.BubbleWidget.refresh(context) }, "crack" to { n7.fidgetwidgets.crack.CrackWidget.refresh(context) },
                "yard" to { n7.fidgetwidgets.pet.YardWidget.refresh(context) }, "spinner" to { n7.fidgetwidgets.spinner.SpinnerWidget.refresh(context) },
                "useless" to { n7.fidgetwidgets.useless.UselessWidget.refresh(context) }, "liquid" to { n7.fidgetwidgets.liquid.LiquidWidget.refresh(context, false) },
            )) try { go(); Log.i(TAG, "refreshed $name") } catch (t: Throwable) { Log.e(TAG, "refresh $name FAILED", t) }
            Log.i(TAG, "test hour ${n7.fidgetwidgets.engine.DocClock.testHour}")
            return
        }
        // --ez widgets true: every placed copy of our widgets, with the size the home screen gave it (logcat -s AdventCheck)
        if (intent.getBooleanExtra("widgets", false)) {
            val m = android.appwidget.AppWidgetManager.getInstance(context)
            for (info in m.getInstalledProvidersForPackage(context.packageName, null)) for (id in m.getAppWidgetIds(info.provider)) {
                val o = m.getAppWidgetOptions(id)
                Log.i(TAG, "widget $id ${info.provider.shortClassName}: ${o.keySet().joinToString { k -> "$k=${o.get(k)}" }}")
            }
            return
        }
        // --ez docsim true: the games' formulas played without the home screen (see DocSim); logcat -s DocSim
        if (intent.getBooleanExtra("docsim", false)) {
            // a job, not this broadcast: a broadcast held open past a minute is an ANR on the owner's screen, and a cached app
            // is frozen mid-run (30.11). --es part tictac|guest|ghost|mines|route runs one part; none runs all
            DocSimJob.start(context, intent.getStringExtra("part"))
            return
        }
        // --ez previews true: the picker pictures of every widget (the gallery's pictures) as WebP files, for res/drawable-nodpi
        if (intent.getBooleanExtra("previews", false)) {
            thread(name = "previews") {
                val dir = context.getExternalFilesDir(null)
                for (entry in n7.fidgetwidgets.Catalog.everything) for (size in entry.sizes) try {
                    val bmp = entry.picture(context, size)
                    val name = "preview_" + size.provider.simpleName.lowercase()
                    java.io.File(dir, "$name.webp").outputStream().use { bmp.compress(Bitmap.CompressFormat.WEBP_LOSSY, 82, it) }
                    Log.i(TAG, "preview $name ${bmp.width}x${bmp.height}")
                } catch (t: Throwable) { Log.e(TAG, "preview ${entry.id} FAILED", t) }
                Log.i(TAG, "previews done")
            }
            return
        }
        val only = intent.getIntExtra("day", 0)
        if (intent.getBooleanExtra("docs", false)) {
            thread(name = "advent-docs") {
                for (day in if (only > 0) listOf(only) else (1..31).toList()) {
                    val t0 = System.nanoTime()
                    try {
                        PaperAdvent.load(context, day)
                        val bytes = AdventScene.document(WidgetEngine.profile(), Spec(day, true, 30), haptics = true, homeScreen = true)
                        Log.i(TAG, "day $day ${Gifts.all[day - 1].name}: document ${bytes.size} bytes in ${(System.nanoTime() - t0) / 1_000_000} ms")
                    } catch (t: Throwable) {
                        Log.e(TAG, "day $day ${Gifts.all[day - 1].name}: FAILED ${t.message}")
                    }
                }
                Log.i(TAG, "docs done")
            }
            return
        }
        if (intent.getBooleanExtra("ink", false)) {
            thread(name = "ink-check") {
                val dir = context.getExternalFilesDir(null) ?: context.filesDir
                val face = Typeface.create("sans-serif-light", Typeface.NORMAL)
                val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 14f }
                // --es only <key>: just that widget; --ei ghoststyle N: the ghost's look first (its file gets the number)
                val only = intent.getStringExtra("only")
                val gs = intent.getIntExtra("ghoststyle", -1)
                if (gs >= 0) n7.fidgetwidgets.ghost.Ghosts.setStyle(context, gs)
                // --ei ghostclock N: the clock look behind the ghost
                val gc = intent.getIntExtra("ghostclock", -1)
                if (gc >= 0) n7.fidgetwidgets.ghost.Ghosts.setClock(context, gc)
                // --es ghostaway tictac|none: where Glitch is (no documents are sent)
                intent.getStringExtra("ghostaway")?.let { n7.fidgetwidgets.ghost.Visits.pretend(context, if (it == "none") "" else it) }
                for (def in n7.fidgetwidgets.ink.InkRegistry.all.filter { only == null || it.key == only }) {
                    try {
                        val t0 = System.nanoTime()
                        val bytes = def.document(context, WidgetEngine.profile(), homeScreen = true)
                        Log.i(TAG, "${def.key}: document ${bytes.size} bytes in ${(System.nanoTime() - t0) / 1_000_000} ms")
                        val samples = def.samples(context)
                        val fw = (def.w * 0.8f).toInt()
                        val fh = (def.h * 0.8f).toInt()
                        val cols = 5
                        val rows = (samples.size + cols - 1) / cols
                        val bmp = Bitmap.createBitmap(cols * (fw + 4), rows * (fh + 4), Bitmap.Config.ARGB_8888)
                        val cv = Canvas(bmp)
                        cv.drawColor(0xFF444444.toInt())
                        val ink = def.ink(context)
                        // the hour turning over: no formula may give infinity or "not a number" whatever the times are
                        Strict.on = true
                        try {
                            val probe = android.graphics.Canvas(android.graphics.Bitmap.createBitmap(8, 8, android.graphics.Bitmap.Config.ARGB_8888))
                            for (e in floatArrayOf(-3700f, -100f, -0.5f, 0f, 3599f, 40000f)) for ((_, env) in samples) {
                                ink.toCanvas(probe, FloatArray(env.size) { e }, face, face)
                                ink.toCanvas(probe, FloatArray(env.size) { if (it == 0) env[0] else e }, face, face)
                            }
                            Log.i(TAG, "${def.key}: formulas hold at any time")
                        } catch (t: Throwable) {
                            Log.e(TAG, "${def.key}: BAD FORMULA: ${t.message}")
                        } finally { Strict.on = false }
                        samples.forEachIndexed { i, (name, env) ->
                            cv.save()
                            cv.translate((i % cols) * (fw + 4f), (i / cols) * (fh + 4f))
                            cv.clipRect(0, 0, fw, fh)
                            cv.scale(fw / def.w, fh / def.h)
                            ink.toCanvas(cv, env, face, face)
                            cv.restore()
                            cv.drawText(name, (i % cols) * (fw + 4f) + 6f, (i / cols) * (fh + 4f) + fh - 6f, label)
                        }
                        File(dir, "ink_${def.key}${if (gs >= 0) gs.toString() else ""}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    } catch (t: Throwable) {
                        Log.e(TAG, "${def.key}: FAILED", t)
                    }
                }
                // clean pictures for the store: --es shots "tower:3,mines:1" (a widget's key and which of its samples)
                // the store's pictures show him wherever asked, whatever stands on this phone's home screen
                n7.fidgetwidgets.ghost.Visits.anywhere = true
                for (item in (intent.getStringExtra("shots") ?: "").split(",").filter { it.contains(":") }) try {
                    val def = n7.fidgetwidgets.ink.InkRegistry.all.first { it.key == item.substringBefore(":") }
                    val env = def.samples(context)[item.substringAfter(":").toInt()].second
                    val bmp = Bitmap.createBitmap((def.w * 3f).toInt(), (def.h * 3f).toInt(), Bitmap.Config.ARGB_8888)
                    val cv = Canvas(bmp)
                    cv.scale(3f, 3f)
                    def.ink(context).toCanvas(cv, env, face, face)
                    File(dir, "shot_${def.key}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                } catch (t: Throwable) { Log.e(TAG, "shot $item", t) }
                n7.fidgetwidgets.ghost.Visits.anywhere = false
                // the memory's cost of every document built above (CLAUDE.md: as few slots as possible)
                for ((name, m) in n7.fidgetwidgets.ink.InkDoc.memoryLoad.entries.sortedByDescending { it.value[2] }) {
                    val heavy = m[0] > n7.fidgetwidgets.ink.InkDoc.MAX_SLOTS || m[2] > n7.fidgetwidgets.ink.InkDoc.MAX_LOAD
                    if (heavy) Log.e(TAG, "TOO HEAVY $name: ${m[0]} memory slots, load ${m[2] / 1000}k (at most ${n7.fidgetwidgets.ink.InkDoc.MAX_SLOTS} and ${n7.fidgetwidgets.ink.InkDoc.MAX_LOAD / 1000}k)")
                    else Log.i(TAG, "memory ok $name: ${m[0]} slots, load ${m[2] / 1000}k")
                }
                Log.i(TAG, "ink done")
            }
            return
        }
        val pending = goAsync()
        thread(name = "advent-check") {
            try {
                val dir = context.getExternalFilesDir(null) ?: context.filesDir
                val cols = 6
                val fw = 390
                val fh = 195
                val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 14f }
                val face = Typeface.create("sans-serif-light", Typeface.NORMAL)
                for (sheet in 0 until 4) {
                    val days = (sheet * 8 + 1..minOf(31, sheet * 8 + 8)).toList()
                    val bmp = Bitmap.createBitmap(cols * (fw + 4), days.size * (fh + 4), Bitmap.Config.ARGB_8888)
                    val cv = Canvas(bmp)
                    cv.drawColor(0xFF444444.toInt())
                    days.forEachIndexed { row, day ->
                        val gift = Gifts.all[day - 1]
                        PaperAdvent.load(context, day)
                        val ink = Ink().also { AdventArt.draw(it, Spec(day, true, 30)) }
                        for (c in 0 until cols) {
                            val et = if (c == 0) -1f else gift.len * c / cols.toFloat()
                            val env = FloatArray(Env.SIZE)
                            env[Env.ET] = if (et < 0) 100f else et
                            env[Env.T] = 10f + et
                            env[Env.DAYS] = 30f; env[Env.HH] = 4f; env[Env.MM] = 12f; env[Env.SS] = 9f
                            env[Env.OT] = 50f; env[Env.HT] = 50f
                            cv.save()
                            cv.translate(c * (fw + 4f), row * (fh + 4f))
                            cv.clipRect(0, 0, fw, fh)
                            cv.scale(fw / AdventArt.W, fh / AdventArt.H)
                            ink.toCanvas(cv, env, face, face)
                            cv.restore()
                            cv.drawText(if (c == 0) "$day ${gift.name}" else "%.1f".format(et), c * (fw + 4f) + 6f, row * (fh + 4f) + fh - 6f, label)
                        }
                    }
                    File(dir, "sheet_${sheet + 1}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }
                Log.i(TAG, "sheets written to $dir")
            } catch (t: Throwable) {
                Log.e(TAG, "check failed", t)
            } finally {
                pending.finish()
            }
        }
    }

    companion object { private const val TAG = "AdventCheck" }
}
