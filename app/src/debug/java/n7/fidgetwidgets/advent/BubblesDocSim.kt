package n7.fidgetwidgets.advent

import n7.fidgetwidgets.bubbles.BubbleGuestMotion
import n7.fidgetwidgets.bubbles.BubbleScene
import n7.fidgetwidgets.bubbles.Bubbles
import n7.fidgetwidgets.engine.WidgetEngine
import kotlin.math.abs

/**
 * DocSim's part for Glitch in the bubble wrap: the real formulas of the document with him, played frame by frame.
 * Only a pop of his bubble while he is inside frees him; nobody finds him and he pops it himself at
 * [BubbleGuestMotion.SELF] s (and it counts); a document made again mid-visit carries on.
 *
 * Hooked into DocSim.runAll as part "bubbles": `if (part == null || part == "bubbles") guard("bubbles") { BubblesDocSim.run(::check) }`.
 */
object BubblesDocSim {
    fun run(check: (String, Boolean, String) -> Unit) {
        val S = BubbleScene
        val fresh = FloatArray(Bubbles.all.size) { Bubbles.UNTOUCHED }
        val index = BubbleGuestMotion.pick(fresh, 0L)
        val b = Bubbles.all[index]
        val other = Bubbles.all.indices.first { it != index }.let { Bubbles.all[it] }
        fun doc(at: Float = 0f, freed: Float = 0f, count: Int = 0) =
            DocSim.of { S.document(WidgetEngine.profile(), false, guest = BubbleScene.Guest(index, at, freed), count = count) }
        // a tap with the finger a little off the last one, so the document sees it as new
        var wiggle = 0f
        fun tap(s: DocSim, x: Float, y: Float) { wiggle = if (wiggle == 0f) 0.5f else 0f; s.tap(x + wiggle, y); s.run(0.3f) }

        run {
            val s = doc(count = 7)
            s.run(0.5f)
            check("bubbles: the counter starts from the app's count", s[S.COUNT] == 7f, "count ${s[S.COUNT]}")
            tap(s, b.x, b.y)      // at ~0.8 s: he is still flying in
            check("bubbles: his bubble popped before he is in does not free him", s[S.FT] == 0f && s[S.COUNT] == 8f, "ft ${s[S.FT]} count ${s[S.COUNT]}")
            s.run(4f)
            tap(s, other.x, other.y)
            check("bubbles: another bubble does not free him", s[S.FT] == 0f && s[S.COUNT] == 9f, "ft ${s[S.FT]} count ${s[S.COUNT]}")
            s.run(8f)             // his bubble has grown back by now (~13.5 s)
            tap(s, b.x, b.y)
            val ft = s[S.FT]
            check("bubbles: popping his bubble frees him", ft in 13f..14.5f && s[S.COUNT] == 10f, "ft $ft count ${s[S.COUNT]}")
            s.run(BubbleGuestMotion.SELF)
            check("bubbles: once free he does not pop it himself", s[S.FT] == ft && s[S.COUNT] == 10f && s[S.SELF] == 0f, "ft ${s[S.FT]} count ${s[S.COUNT]} self ${s[S.SELF]}")
        }
        run {
            val s = doc()
            s.run(BubbleGuestMotion.SELF - 1f)
            check("bubbles: not found yet", s[S.FT] == 0f, "ft ${s[S.FT]}")
            s.run(1.5f)
            val size = s[S.PER_BUBBLE + S.EACH * index + S.SIZE]
            check("bubbles: not found within a minute, he pops it himself", abs(s[S.FT] - BubbleGuestMotion.SELF) < 0.3f && s[S.COUNT] == 1f && s[S.SELF] == 0f,
                "ft ${s[S.FT]} count ${s[S.COUNT]} self ${s[S.SELF]}")
            check("bubbles: and it is flat", size < 0.05f, "size $size")
        }
        run {
            val s = doc(at = 50f)
            s.run(9f)
            check("bubbles: a document made mid-visit carries on (not yet)", s[S.FT] == 0f, "ft ${s[S.FT]}")
            s.run(1.5f)
            check("bubbles: a document made mid-visit carries on (pops at a minute)", abs(s[S.FT] - BubbleGuestMotion.SELF) < 0.3f, "ft ${s[S.FT]}")
        }
        run {
            val s = doc(at = 30f, freed = 20f)
            s.run(35f)
            check("bubbles: freed before the document was made, he stays freed", s[S.FT] == 20f && s[S.COUNT] == 0f, "ft ${s[S.FT]} count ${s[S.COUNT]}")
        }
        run {
            // the egg must keep working with him there: pop all 24 (his last, so he is freed first)
            val s = doc()
            s.run(3f)
            for (k in Bubbles.all.indices) { val q = Bubbles.all[k]; tap(s, q.x, q.y) }
            s.run(0.3f)
            check("bubbles: all popped with him there, the egg plays", s[S.COUNT] == 24f && s[S.FT] > 0f && s[S.EGG_ON] == 1f, "count ${s[S.COUNT]} ft ${s[S.FT]} egg ${s[S.EGG_ON]}")
        }
    }
}
