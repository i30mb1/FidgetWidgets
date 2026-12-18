package n7.fidgetwidgets.ink

import android.content.Context
import n7.fidgetwidgets.toys.*
import n7.fidgetwidgets.real.*
import n7.fidgetwidgets.runner.RunnerDef
import n7.fidgetwidgets.fluff.FluffDef
import n7.fidgetwidgets.aquarium.AquariumDef
import n7.fidgetwidgets.aquarium.AquariumSqDef
import n7.fidgetwidgets.tictac.TicTacDef
import n7.fidgetwidgets.tower.TowerDef
import n7.fidgetwidgets.tower.TowerSqDef
import n7.fidgetwidgets.mines.MinesDef
import n7.fidgetwidgets.mines.MinesSqDef
import n7.fidgetwidgets.route.RouteDef
import n7.fidgetwidgets.route.RouteSqDef
import n7.fidgetwidgets.tictac.TicTacSqDef
import n7.fidgetwidgets.catch67.Catch67Def
import n7.fidgetwidgets.catch67.Catch67SqDef
import n7.fidgetwidgets.shift.ShiftDef

/** Every widget drawn with [Ink], by key: home-screen taps reach them through here. */
object InkRegistry {
    val all: List<InkDef> by lazy { listOf(n7.fidgetwidgets.toys.BruleeDef, RouteDef, RouteSqDef, MinesDef, MinesSqDef, TowerDef, TowerSqDef, TicTacDef, TicTacSqDef, Catch67Def, Catch67SqDef, ShiftDef, AquariumDef, AquariumSqDef, FluffDef, RunnerDef, IslandDef, FarmDef, FarmWideDef, CoinDef, DominoDef, PlasmaDef, FerroDef, NewtonDef, JellyDef, TrapDef, n7.fidgetwidgets.ghost.GhostDef, n7.fidgetwidgets.ghost.GhostWideDef, n7.fidgetwidgets.water.WaterDef, n7.fidgetwidgets.water.WaterSqDef) + n7.fidgetwidgets.LabHook.defs }

    fun touch(context: Context, key: String, x: Float, y: Float, extra: FloatArray? = null) {
        all.firstOrNull { it.key == key }?.touched(context, x, y, extra)
    }

    fun refreshAll(context: Context) = all.forEach { it.refresh(context) }
}
