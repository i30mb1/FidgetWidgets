package n7.fidgetwidgets.advent

import android.content.Context
import android.util.Log
import n7.fidgetwidgets.crack.CrackGuest
import n7.fidgetwidgets.crack.CrackScene
import n7.fidgetwidgets.engine.WidgetEngine

/**
 * DocSim part for Glitch's visit to «Трещины»: plays the real document's memory (built as the widget builds it, with
 * kept cracks and the visit) and checks that the cracks come back, that a tap near him calls him out without cracking,
 * and that taps elsewhere crack. The same checks run without a phone as the unit test CrackDocMemoryTest.
 * Hook: in DocSim.runAll, `if (part == null || part == "crack") guard("crack guest") { CrackDocSim.run(context, ::check) }`.
 */
object CrackDocSim {
    fun run(context: Context, check: (String, Boolean, String) -> Unit) {
        for (material in 0..2) {
            val name = "crack ${CrackScene.MATERIALS[material]}"
            val gs = CrackScene.guestSlots(material)
            val start = CrackScene.Start(
                listOf(floatArrayOf(70f, 90f), floatArrayOf(190f, 170f)),
                CrackScene.Guest(CrackGuest.Spot(150f, 150f, CrackGuest.OWN), 0f, null),
            )
            val sim = DocSim.of { CrackScene.document(WidgetEngine.profile(), material, true, homeScreen = true, start = start) }
            sim.run(3f)
            check("$name: kept cracks are back", sim[CrackScene.SLOT_N] == 2f && sim[CrackScene.hitSlot(1)] == 190f, "n ${sim[CrackScene.SLOT_N]}, x ${sim[CrackScene.hitSlot(1)]}")
            check("$name: he peeks", sim[gs.peek] == 1f, "peek ${sim[gs.peek]}")
            sim.tap(160f, 145f); sim.run(0.5f)
            val out = CrackGuest.PEEK_MAX - sim[gs.outK]
            check("$name: a tap near him calls him out", out in 2.9f..4f && sim[CrackScene.SLOT_N] == 2f, "out at $out, n ${sim[CrackScene.SLOT_N]}")
            sim.tap(70f, 200f); sim.run(0.5f)
            check("$name: a tap elsewhere cracks", sim[CrackScene.SLOT_N] == 3f, "n ${sim[CrackScene.SLOT_N]}")
            Log.i("DocSim", "$name: visit out at $out s")
        }
    }
}
