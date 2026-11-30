package n7.fidgetwidgets

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The rules every widget must follow (see CLAUDE.md), checked for every widget the manifest
 * declares: it cannot be resized, it has an "Edit" button that opens its page in the app, and
 * its page can find it.
 */
class WidgetRulesTest {
    private val main = listOf(File("src/main"), File("app/src/main")).first { it.isDirectory }
    private val manifest = File(main, "AndroidManifest.xml").readText()
    private val catalog = File(main, "java/n7/fidgetwidgets/Catalog.kt").readText()

    private class Widget(val receiver: String, val info: String)

    /** Every receiver that is an app widget provider, with the name of its widget-info file. */
    private val widgets: List<Widget> = Regex("""<receiver(.*?)</receiver>""", RegexOption.DOT_MATCHES_ALL)
        .findAll(manifest)
        .mapNotNull { block ->
            val text = block.groupValues[1]
            val info = Regex("""android:name="android.appwidget.provider"\s+android:resource="@xml/(\w+)"""").find(text)
                ?: return@mapNotNull null
            val name = Regex("""android:name="([.\w]+)"""").find(text)!!.groupValues[1]
            Widget(name.removePrefix(".").substringAfterLast('.'), info.groupValues[1])
        }
        .toList()

    private fun info(widget: Widget) = File(main, "res/xml/${widget.info}.xml").readText()

    @Test fun thereAreWidgets() {
        assertTrue("no widgets found in the manifest", widgets.size >= 5)
    }

    @Test fun noWidgetCanBeResized() {
        for (w in widgets) {
            assertTrue("${w.receiver} (${w.info}.xml) must have resizeMode=\"none\"", info(w).contains("""android:resizeMode="none""""))
            assertTrue("${w.receiver} (${w.info}.xml) must give targetCellWidth", info(w).contains("android:targetCellWidth"))
        }
    }

    @Test fun everyWidgetHasAnEditButton() {
        for (w in widgets) {
            val text = info(w)
            assertTrue(
                "${w.receiver} (${w.info}.xml) must open WidgetSettingsActivity",
                text.contains("""android:configure="n7.fidgetwidgets.WidgetSettingsActivity""""),
            )
            assertTrue(
                "${w.receiver} (${w.info}.xml) must be reconfigurable|configuration_optional",
                // more flags may follow (hide_from_picker: a size no longer offered, still on some home screens)
                text.contains("""android:widgetFeatures="reconfigurable|configuration_optional"""),
            )
        }
        assertTrue("WidgetSettingsActivity must be in the manifest", manifest.contains("""android:name=".WidgetSettingsActivity""""))
    }

    @Test fun everyWidgetIsInTheCatalog() {
        // The settings screen finds a placed widget's page by its provider class in Catalog.sizes.
        val missing = widgets.filter { !catalog.contains("${it.receiver}::class.java") }.map { it.receiver }
        assertEquals("widgets missing from Catalog sizes", emptyList<String>(), missing)
    }
}
