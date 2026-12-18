package n7.fidgetwidgets.advent

import android.content.Context
import android.util.Log
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.ghost.GhostWideDef
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * The pictures for the launcher's list are drawn while Glitch's document is made, as after an update: the document must come
 * out whole every time, with the clock (the home screen lost it, 18.12.2026). `--ez docsim true --es part still`, logcat -s DocSim.
 */
object StillRace {
    fun run(context: Context) {
        fun doc() = GhostWideDef.document(context, WidgetEngine.profile(), homeScreen = true).size
        val whole = doc()
        val go = AtomicBoolean(true)
        val pictures = thread { while (go.get()) GhostWideDef.preview(context) }
        val short = try { (1..20).count { doc() != whole } } finally { go.set(false); pictures.join() }
        if (short == 0) Log.i("DocSim", "PASS still: 20 documents whole ($whole bytes)")
        else Log.e("DocSim", "FAIL still: $short of 20 documents not whole ($whole bytes)")
    }
}
