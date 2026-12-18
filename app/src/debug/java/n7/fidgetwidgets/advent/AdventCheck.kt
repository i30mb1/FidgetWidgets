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
        // --ez sandguest true: Glitch's sand visit played by the real code, a frame sheet (rows: the three styles) in files/sand_guest.png
        if (intent.getBooleanExtra("sandguest", false)) {
            thread(name = "sand-guest") {
                // seven frames of the visit (the treasure buried, he digs it out and flies off with it), then three of the
                // new treasure falling in SandTreasure.AGAIN_MS after he left
                val visit = floatArrayOf(0.5f, 2f, 4f, 6f, 8f, 10f, 12f)
                val after = floatArrayOf(0.1f, 0.35f, 1.5f)
                val n = visit.size + after.size
                val fw = 420; val fh = 200
                val sheet = android.graphics.Bitmap.createBitmap(fw * n, fh * 3, android.graphics.Bitmap.Config.ARGB_8888)
                val cv = android.graphics.Canvas(sheet)
                val tr = n7.fidgetwidgets.sand.SandTreasure
                for ((si, style) in n7.fidgetwidgets.liquid.MatterStyle.entries.withIndex()) {
                    val look = n7.fidgetwidgets.sand.SandScene.Look(style, n7.fidgetwidgets.sand.SandScene.FILLS[0].base)
                    val grid = n7.fidgetwidgets.sand.SandScene.newGrid(style.columns(n7.fidgetwidgets.liquid.LiquidWidget.ASPECT_WIDE), look)
                    repeat(80) { grid.step(0f, 1f) }
                    // bury it three grains deep at 60 % of the width
                    tr.find(grid).let { if (it >= 0) grid.cells[it] = 1 }
                    val bc = (grid.cols * 0.6f).toInt()
                    val top = (0 until grid.rows).first { grid.cells[it * grid.cols + bc] != 0 }
                    grid.cells[(top + 3) * grid.cols + bc] = n7.fidgetwidgets.sand.SandGrid.MARK
                    var guest: n7.fidgetwidgets.sand.SandGuest? = n7.fidgetwidgets.sand.SandGuest(kotlin.random.Random(7))
                    var t = 0f; var debt = 0f; var fi = 0; var leftAt = -1f; var dropAt = -1f
                    while (fi < n && t < 90f) {
                        val dt = 0.04f; t += dt
                        debt += dt * 40f * style.fine
                        while (debt >= 1f) { grid.step(0f, 1f); debt -= 1f }
                        guest?.step(grid, style.pitch, 0f, 1f, dt)
                        if (guest?.done == true) { guest = null; leftAt = t; Log.i(TAG, "sandguest ${style.name}: home at ${t}s, treasure ${tr.find(grid)}") }
                        if (leftAt >= 0f && dropAt < 0f && t - leftAt > tr.AGAIN_MS / 1000f && tr.drop(grid, kotlin.random.Random(3))) dropAt = t
                        val due = if (fi < visit.size) t >= visit[fi] else dropAt >= 0f && t >= dropAt + after[fi - visit.size]
                        if (due) {
                            val f = n7.fidgetwidgets.sand.SandScene.render(fw, fh, grid, look, 0f, 1f, guest = guest)
                            cv.drawBitmap(f, (fi * fw).toFloat(), (si * fh).toFloat(), null); fi++
                        }
                    }
                    Log.i(TAG, "sandguest ${style.name}: ${fi} frames, left at ${leftAt}s, new one at ${dropAt}s, buried now=${tr.buried(grid, 0f, 1f)}")
                }
                val out = java.io.File(context.getExternalFilesDir(null), "sand_guest.png")
                out.outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                Log.i(TAG, "sandguest sheet: $out")
            }
            return
        }
        // --ez uselessguest true: Glitch's visit to the useless machine (the classic picture, the same keys as the document),
        // a frame sheet in files/useless_guest.png; the document with him is built too (its formula checks run)
        if (intent.getBooleanExtra("uselessguest", false)) {
            thread(name = "useless-guest") {
                val doc = n7.fidgetwidgets.useless.UselessScene.document(WidgetEngine.profile(), true, homeScreen = true, guest = 0f)
                Log.i(TAG, "uselessguest document: ${doc.size} bytes")
                val times = floatArrayOf(0.5f, 1.8f, 3.05f, 3.8f, 4.85f, 5.45f, 7.9f, 8.95f, 9.2f, 9.7f, 10.8f, 11.9f, 13.3f, 14.0f, 15.6f, 16.9f)
                val cols = 8; val fs = 300
                val sheet = android.graphics.Bitmap.createBitmap(fs * cols, fs * 2, android.graphics.Bitmap.Config.ARGB_8888)
                val cv = android.graphics.Canvas(sheet)
                val p = android.graphics.Paint().apply { color = 0xFFFFFF00.toInt(); textSize = 22f }
                for ((i, t) in times.withIndex()) {
                    val f = n7.fidgetwidgets.useless.UselessPicture.render(fs, n7.fidgetwidgets.useless.UselessMotion.Model(), 100f + t, t, n7.fidgetwidgets.useless.Useless.skin(context))
                    cv.drawBitmap(f, (i % cols * fs).toFloat(), (i / cols * fs).toFloat(), null)
                    cv.drawText("${t}s", (i % cols * fs + 10).toFloat(), (i / cols * fs + fs - 10).toFloat(), p)
                }
                // two frames large, to see his material
                val big = android.graphics.Bitmap.createBitmap(1800, 900, android.graphics.Bitmap.Config.ARGB_8888)
                val bc = android.graphics.Canvas(big)
                for ((i, t) in floatArrayOf(2.3f, 8.95f).withIndex()) {
                    val f = n7.fidgetwidgets.useless.UselessPicture.render(1800, n7.fidgetwidgets.useless.UselessMotion.Model(), 100f + t, t, n7.fidgetwidgets.useless.Useless.skin(context))
                    bc.save(); bc.translate(i * 900f - 1800f * 0.25f, -1800f * 0.18f); bc.drawBitmap(f, 0f, 0f, null); bc.restore()
                }
                java.io.File(context.getExternalFilesDir(null), "useless_guest_big.png").outputStream().use { big.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                val out = java.io.File(context.getExternalFilesDir(null), "useless_guest.png")
                out.outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                Log.i(TAG, "uselessguest sheet: $out")
            }
            return
        }
        // --es screenfx farm|sick: the over-the-screen moment now, at the widget's remembered place (or the middle of the screen)
        // --ez widgetids true: every widget id the system holds for this app, with what the launcher told about its size
        if (intent.getBooleanExtra("widgetids", false)) {
            val m = android.appwidget.AppWidgetManager.getInstance(context)
            for (info in m.getInstalledProvidersForPackage(context.packageName, null)) for (id in m.getAppWidgetIds(info.provider)) {
                val o = m.getAppWidgetOptions(id)
                val sizes = if (android.os.Build.VERSION.SDK_INT >= 31) o.getParcelableArrayList(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_SIZES, android.util.SizeF::class.java) else null
                Log.i(TAG, "widget ${info.provider.shortClassName} id=$id minW=${o.getInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)} sizes=$sizes keys=${o.keySet()}")
            }
            return
        }
        // --el doomlimit <ms>: «Против залипания» on, with this short limit until the app dies (0: the real one again)
        if (intent.hasExtra("doomlimit")) {
            n7.fidgetwidgets.sick.Doomscroll.testLimitMs = intent.getLongExtra("doomlimit", 0L)
            n7.fidgetwidgets.sick.Doomscroll.setEnabled(context, true)
            Log.i(TAG, "doomscroll limit ${n7.fidgetwidgets.sick.Doomscroll.testLimitMs} ms")
            return
        }
        // --ez farmend true: the farm timer really runs with 12 s left (its alarms, the herd's pre-alarm, the widget's finale)
        if (intent.getBooleanExtra("farmend", false)) {
            n7.fidgetwidgets.real.Farm.setLeft(context, 12f)
            n7.fidgetwidgets.real.Farm.start(context)
            n7.fidgetwidgets.real.FarmDef.refresh(context); n7.fidgetwidgets.real.FarmWideDef.refresh(context)
            Log.i(TAG, "farm: 12 s left")
            return
        }
        intent.getStringExtra("screenfx")?.let { what ->
            // broken scenes for the safety nets: "crash" throws while drawing, "long" claims 1000 s (both must go by themselves)
            if (what == "crash" || what == "long") {
                val bad = object : n7.fidgetwidgets.engine.ScreenFx.Scene {
                    override val duration = if (what == "long") 1000f else 5f
                    override fun draw(c: android.graphics.Canvas, t: Float, width: Int, height: Int) {
                        if (what == "crash" && t > 0.5f) throw IllegalStateException("test crash")
                        c.drawColor(0x55FF3DBE)
                    }
                }
                Log.i(TAG, "screenfx $what shown=${n7.fidgetwidgets.engine.ScreenFx.show(context) { bad }}")
                return
            }
            val dm = context.resources.displayMetrics
            val fallback = android.graphics.Rect(dm.widthPixels / 10, dm.heightPixels / 2, dm.widthPixels * 9 / 10, dm.heightPixels / 2 + dm.widthPixels * 2 / 5)
            val spot: android.graphics.Rect
            // doom [--ei min 60] [--ei times 0]: the seasick face over another app (sick/Doomscroll.kt)
            val scene = if (what == "doom") {
                spot = android.graphics.Rect()
                n7.fidgetwidgets.sick.Doomscroll.scene(context, intent.getIntExtra("min", 60), intent.getIntExtra("times", 0))
            } else if (what == "farm") {
                val (key, s) = n7.fidgetwidgets.engine.WidgetSpot.latest(context, "farm", "farm_wide") ?: ("farm_wide" to fallback)
                spot = s
                (if (key == "farm") n7.fidgetwidgets.real.FarmDef else n7.fidgetwidgets.real.FarmWideDef).rush(context, s)
            } else {
                val ids = n7.fidgetwidgets.sick.SickWidget.ids(context)
                spot = ids.toList().firstNotNullOfOrNull { n7.fidgetwidgets.engine.WidgetSpot.of(context, "sick$it") }
                    ?: android.graphics.Rect(dm.widthPixels / 4, dm.heightPixels / 2, dm.widthPixels * 3 / 4, dm.heightPixels / 2 + dm.widthPixels / 2)
                n7.fidgetwidgets.sick.SickSplash(spot, 130f, 155f, 7)
            }
            // --ez sheet true: no window, a sheet of frames in files/screenfx_<what>.png (the widget's place outlined)
            if (intent.getBooleanExtra("sheet", false)) {
                val n = 10; val cols = 5; val sw = dm.widthPixels / 4; val sh = dm.heightPixels / 4
                val sheet = android.graphics.Bitmap.createBitmap(sw * cols, sh * (n / cols), android.graphics.Bitmap.Config.ARGB_8888)
                val c = android.graphics.Canvas(sheet)
                val frame = android.graphics.Bitmap.createBitmap(dm.widthPixels, dm.heightPixels, android.graphics.Bitmap.Config.ARGB_8888)
                val outline = android.graphics.Paint().apply { style = android.graphics.Paint.Style.STROKE; strokeWidth = 6f; color = 0xFFFF3DBE.toInt() }
                val label = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textSize = 22f; color = 0xFFFFFFFF.toInt() }
                for (i in 0 until n) {
                    val t = scene.duration * i / (n - 1).toFloat() * 0.98f
                    // --ez poke true: a finger plays along (sick: a wipe across the middle at 2 s; farm: taps all over at the 3rd frame)
                    if (intent.getBooleanExtra("poke", false)) {
                        if (what == "sick" && i == 4) for (k in 0..20) scene.touch(dm.widthPixels * (0.1f + k * 0.04f), dm.heightPixels * (0.35f + k * 0.01f), if (k == 0) 0 else 2, t - 0.3f + k * 0.01f)
                        if (what == "farm" && i == 3) for (gx in 0..6) for (gy in 0..12) scene.touch(dm.widthPixels * gx / 6f, dm.heightPixels * gy / 12f, 0, t)
                    }
                    frame.eraseColor(0xFF3A4A5C.toInt())
                    val fc = android.graphics.Canvas(frame)
                    fc.drawRect(spot, outline)
                    scene.draw(fc, t, dm.widthPixels, dm.heightPixels)
                    val x = (i % cols) * sw; val y = (i / cols) * sh
                    c.drawBitmap(frame, null, android.graphics.Rect(x, y, x + sw, y + sh), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
                    c.drawText(String.format(java.util.Locale.US, "%.2f s", t), x + 8f, y + 26f, label)
                }
                val file = java.io.File(context.getExternalFilesDir(null), "screenfx_$what.png")
                file.outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                Log.i(TAG, "screenfx sheet $file spot=$spot")
                return
            }
            val shown = n7.fidgetwidgets.engine.ScreenFx.show(context, over = what == "doom") { scene }
            Log.i(TAG, "screenfx $what shown=$shown permitted=${n7.fidgetwidgets.engine.ScreenFx.permitted(context)}")
            return
        }
        // --es guest <bubbles|...>: Glitch's visit to that widget, its document built and a sheet of frames in files/<game>_guest.png
        intent.getStringExtra("guest")?.let { game ->
            thread(name = "guest") {
                try {
                    when (game) {
                        "bubbles" -> BubblesGuestCheck.run(context)
                        "bottle" -> BottleGuestCheck.run(context)
                        "route" -> RouteGuestCheck.run(context)
                        "spinner" -> SpinnerGuestCheck.run(context)
                        "crack" -> CrackGuestCheck.run(context)
                        "island" -> IslandGuestCheck.run(context)
                        "jelly", "plasma", "newton", "domino", "ferro", "trap", "brulee" -> ToyGuestCheck.run(context, game)
                        "sickmock" -> SickGuestMock.run(context)
                        "ghostvomit" -> GhostVomitMock.run(context)
                        "ghostvomit2" -> GhostVomitCheck.run(context)
                        "ghostvomit3" -> GhostVomitMock2.run(context)
                        "ghostvomitlive" -> n7.fidgetwidgets.ghost.GhostVomit.start(context)
                        else -> Log.w(TAG, "guest $game: no check")
                    }
                } catch (t: Throwable) { Log.e(TAG, "guest $game FAILED", t) }
                Log.i(TAG, "guest $game done")
            }
            return
        }
        // --es tilt jelly|ferro --ez on true|false: the toy's "moves with the phone" switch, as in its settings
        intent.getStringExtra("tilt")?.let { key ->
            n7.fidgetwidgets.toys.Tilt.set(context, n7.fidgetwidgets.ink.InkRegistry.all.first { it.key == key }, intent.getBooleanExtra("on", true))
            return
        }
        // --es page route: that widget's page in the app, its document playing (with the app open: from the background Android refuses)
        intent.getStringExtra("page")?.let { id ->
            context.startActivity(Intent(context, n7.fidgetwidgets.WidgetActivity::class.java).putExtra(n7.fidgetwidgets.WidgetActivity.EXTRA_ID, id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        // --es blank jelly,domino: those widgets show a plain card until --es wake <keys>: what each costs the home screen (top, gfxinfo)
        intent.getStringExtra("blank")?.let { keys ->
            val card = android.graphics.Bitmap.createBitmap(8, 8, android.graphics.Bitmap.Config.ARGB_8888)
            for (d in n7.fidgetwidgets.ink.InkRegistry.all) if (d.key in keys.split(",")) n7.fidgetwidgets.ink.InkWidgets.pushPicture(context, d.provider, card, 90_000, card = true)
            return
        }
        intent.getStringExtra("wake")?.let { keys ->
            for (d in n7.fidgetwidgets.ink.InkRegistry.all) if (d.key in keys.split(",")) d.refresh(context)
            return
        }
        // --es visit <game>|home: Glitch really goes there now (documents are sent), or comes home
        intent.getStringExtra("visit")?.let {
            if (it == "home") n7.fidgetwidgets.ghost.Visits.comeHome(context) else n7.fidgetwidgets.ghost.Visits.goTo(context, it)
            Log.i(TAG, "visit $it: away=${n7.fidgetwidgets.ghost.Visits.away(context)}")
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
                        val sq = intent.getBooleanExtra("sq", false)   // --ez sq true: the 2×2 calendar
                        PaperAdvent.load(context, day, sq)
                        val bytes = AdventScene.document(WidgetEngine.profile(), Spec(day, true, 30, sq), haptics = true, homeScreen = true)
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
                        val written = WrittenCheck()
                        val bytes = written.during { def.document(context, WidgetEngine.profile(), homeScreen = true) }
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
                        written.compare(samples).let { (n, bad) -> if (bad == null) Log.i(TAG, "${def.key}: $n formulas written right") else Log.e(TAG, "${def.key}: BAD WRITTEN: $bad") }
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
                val sq = intent.getBooleanExtra("sq", false)   // --ez sq true: the 2×2 calendar; its first frame is the shut door
                val fw = if (sq) 195 else 390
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
                        PaperAdvent.load(context, day, sq)
                        val spec = Spec(day, true, 31 - day, sq)
                        val ink = Ink().also { AdventArt.draw(it, spec) }
                        for (c in 0 until cols) {
                            val et = if (c == 0) -1f else gift.len * c / cols.toFloat()
                            val env = FloatArray(Env.SIZE)
                            env[Env.ET] = if (et < 0) 100f else et
                            env[Env.T] = 10f + et
                            env[Env.DAYS] = if (sq) 31f - day else 30f; env[Env.HH] = 4f; env[Env.MM] = 12f; env[Env.SS] = 9f
                            env[Env.OT] = if (sq && c == 0 && day % 2 == 0) -1f else 50f; env[Env.HT] = 50f
                            cv.save()
                            cv.translate(c * (fw + 4f), row * (fh + 4f))
                            cv.clipRect(0, 0, fw, fh)
                            cv.scale(fw / spec.w, fh / AdventArt.H)
                            ink.toCanvas(cv, env, face, face)
                            cv.restore()
                            cv.drawText(if (c == 0) "$day ${gift.name}" else "%.1f".format(et), c * (fw + 4f) + 6f, row * (fh + 4f) + fh - 6f, label)
                        }
                    }
                    File(dir, "sheet_${if (sq) "sq_" else ""}${sheet + 1}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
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
