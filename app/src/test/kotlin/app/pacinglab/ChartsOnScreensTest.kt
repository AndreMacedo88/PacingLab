package app.pacinglab

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * A theme can set the charts into dark screens (DataScreen), which works only for charts that stand in one. The shared
 * charts are extensions of DataScreenScope, so the compiler sees to them; this looks after what a screen draws by hand.
 */
class ChartsOnScreensTest {
    /** Bars within a line of text, and parts of controls: they stand on the card, like the score's bar. */
    private val onTheCard = setOf("RangeTrack", "RangeBar", "EffectBar", "DomainRow", "LoadBar", "DayCell")

    private val function = Regex("""^(?:\w+ )*fun (?:<[^>]*> )?([\w.]+)\(""")
    private val drawing = Regex("""\bCanvas\(""")

    @Test
    fun `every chart drawn by hand stands on a data screen`() {
        val root = File("..").canonicalFile
        val elsewhere = listOf("feature", "core/ui", "core/maps").flatMap { folder ->
            root.resolve(folder).walkTopDown()
                .onEnter { it.name != "build" }
                .filter { it.extension == "kt" && it.path.contains("/src/main/") }
                .flatMap { file -> drawers(file).map { "${file.name}: $it" } }
        }
        assertEquals(emptyList<String>(), elsewhere)
    }

    /** The functions of [file] that draw on a canvas although they are neither part of a data screen nor [onTheCard]. */
    private fun drawers(file: File): Set<String> {
        var current = ""
        val found = mutableSetOf<String>()
        file.forEachLine { line ->
            function.find(line)?.let { current = it.groupValues[1] }
            if (drawing.containsMatchIn(line) && !current.startsWith("DataScreenScope.") && current !in onTheCard) found += current
        }
        return found
    }
}
