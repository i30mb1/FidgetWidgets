package n7.fidgetwidgets.lab.core

import n7.fidgetwidgets.CatalogEntry
import n7.fidgetwidgets.ink.InkDef

/**
 * One group of trial widgets (src/lab/<part>): `object PartA : LabPart` in package n7.fidgetwidgets.lab.a.
 * Its catalog entries use group = "Новые"; its [InkDef]s get home-screen taps through InkRegistry.
 */
interface LabPart {
    fun entries(): List<CatalogEntry>
    fun defs(): List<InkDef>
}

/** Collects the parts that are compiled in (see -PlabParts); reached from the main code through LabHook. */
object Lab {
    private val parts: List<LabPart> by lazy {
        listOf("a", "b", "c", "d", "e").mapNotNull { p ->
            try {
                Class.forName("n7.fidgetwidgets.lab.$p.Part${p.uppercase()}").getField("INSTANCE").get(null) as LabPart
            } catch (_: Throwable) { null }
        }
    }

    /** Tried and set aside by the owner (29.11.2026), see docs/TODO.md «Проба Fidget Lab». */
    private val HIDDEN = setOf("lab_roll", "lab_knock", "lab_duo")

    fun entries(): List<CatalogEntry> = parts.flatMap { it.entries() }.filter { it.id !in HIDDEN }
    fun defs(): List<InkDef> = parts.flatMap { it.defs() }
}
