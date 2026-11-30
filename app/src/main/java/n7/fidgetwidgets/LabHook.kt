package n7.fidgetwidgets

import n7.fidgetwidgets.ink.InkDef

/**
 * Trial widgets (src/lab) exist only in the `-Plab` debug copy. This reaches them by name, so the
 * release and the plain debug build compile without them and simply get empty lists.
 */
object LabHook {
    private val lab: Any? by lazy {
        try { Class.forName("n7.fidgetwidgets.lab.core.Lab").getField("INSTANCE").get(null) } catch (_: Throwable) { null }
    }

    @Suppress("UNCHECKED_CAST")
    val entries: List<CatalogEntry> by lazy {
        try { lab?.javaClass?.getMethod("entries")?.invoke(lab) as? List<CatalogEntry> ?: emptyList() } catch (_: Throwable) { emptyList() }
    }

    @Suppress("UNCHECKED_CAST")
    val defs: List<InkDef> by lazy {
        try { lab?.javaClass?.getMethod("defs")?.invoke(lab) as? List<InkDef> ?: emptyList() } catch (_: Throwable) { emptyList() }
    }
}
