package n7.fidgetwidgets.excuse

import android.content.Context
import kotlin.random.Random

/** What the excuse board shows: the phrase before the last tap, the phrase now, and how many were made. */
data class ExcuseState(
    val old: List<Int>,
    val now: List<Int>,
    val count: Int,
    val header: String = ExcuseSettings.HEADERS[0],
    val lit: Int = ExcuseSettings.COLORS[0],
) {
    val oldWords: List<String> get() = words(old)
    val nowWords: List<String> get() = words(now)

    private fun words(index: List<Int>) = REELS.indices.map { REELS[it][index[it]] }

    companion object {
        /** Who, did what, to what. The first seven of each are from the original widget. */
        val REELS: List<List<String>> = listOf(
            listOf(
                "КОТ", "СОСЕД", "КУРЬЕР", "ГОЛУБЬ", "НАЧАЛЬНИК", "ДЕД", "РОБОТ-ПЫЛЕСОС",
                "ЕНОТ", "ТАКСИСТ", "ДОМОФОН",
            ),
            listOf(
                "СЪЕЛ", "УКРАЛ", "СПРЯТАЛ", "СЛОМАЛ", "ПРОДАЛ", "ЗАТОПИЛ", "ПОТЕРЯЛ",
                "ЗАПЕР", "УРОНИЛ", "ОТКЛЮЧИЛ",
            ),
            listOf(
                "МОЙ БУДИЛЬНИК", "МОИ КЛЮЧИ", "МОЙ ЛИФТ", "МОЙ САМОКАТ", "МОИ ШТАНЫ", "МОЙ ИНТЕРНЕТ",
                "МОЙ АВТОБУС", "МОЙ ПРОПУСК", "МОЮ СОВЕСТЬ", "ВСЕ НОСКИ",
            ),
        )

        private const val PREFS = "excuse"

        fun load(context: Context): ExcuseState {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val now = REELS.indices.map { p.getInt("now$it", 0).coerceIn(0, REELS[it].lastIndex) }
            val old = REELS.indices.map { p.getInt("old$it", now[it]).coerceIn(0, REELS[it].lastIndex) }
            return ExcuseState(
                old, now, p.getInt("count", 1),
                ExcuseSettings.HEADERS[ExcuseSettings.header(context)],
                ExcuseSettings.COLORS[ExcuseSettings.color(context)],
            )
        }

        /** Picks a new phrase (every reel changes), remembers the previous one, saves and returns it. */
        fun spin(context: Context): ExcuseState {
            val cur = load(context)
            val next = REELS.indices.map { reel ->
                val pick = Random.nextInt(REELS[reel].size - 1)
                if (pick >= cur.now[reel]) pick + 1 else pick
            }
            val state = cur.copy(old = cur.now, now = next, count = cur.count + 1)
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply {
                REELS.indices.forEach { putInt("old$it", state.old[it]); putInt("now$it", state.now[it]) }
                putInt("count", state.count)
            }.apply()
            return state
        }
    }
}
