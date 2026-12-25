package app.pacinglab.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Density
import assertk.assertThat
import assertk.assertions.isEmpty
import org.junit.Test

/** Words must stay readable in every colour of every design theme, light and dark: 4.5 to 1, as WCAG asks of text. */
class LookContrastTest {
    private val density = Density(3f)

    private fun looks(): List<Pair<String, Look>> = ThemePalette.entries.flatMap { palette ->
        listOf(false, true).flatMap { dark ->
            val depths = if (palette.design == DesignTheme.TACTILE) Physicality.entries else listOf(Physicality.CARDS)
            depths.flatMap { depth ->
                val name = "$palette ${if (dark) "dark" else "light"} $depth"
                val look = palette.look(LookSetting(dark, depth, density))
                // A theme with dark screens for its charts is readable on those as well.
                listOfNotNull(name to look, look.screen?.let { "$name, on a chart's screen" to it })
            }
        }
    }

    @Test
    fun `words are readable on every surface`() {
        val faint = looks().flatMap { (name, look) ->
            val colors = look.colors
            val card = colors.surfaceContainerLow.compositeOver(colors.background)
            val inks = mapOf(
                "onSurface" to colors.onSurface,
                "onSurfaceVariant" to colors.onSurfaceVariant,
                "primary" to colors.primary,
                "tertiary" to colors.tertiary,
                "error" to colors.error,
            )
            val onCards = inks.map { (ink, color) -> "$ink on a card" to contrast(color, card) }
            val pairs = listOf(
                "the page's title" to contrast(look.titleInk, colors.background),
                "a card's title" to contrast(look.cardTitleInk(CardKind.PLAIN), card),
                "the accent" to contrast(look.onAccent, look.accent),
                "primary" to contrast(colors.onPrimary, colors.primary),
                "primaryContainer" to contrast(colors.onPrimaryContainer, colors.primaryContainer.compositeOver(card)),
                "secondaryContainer" to contrast(colors.onSecondaryContainer, colors.secondaryContainer.compositeOver(card)),
                "errorContainer" to contrast(colors.onErrorContainer, colors.errorContainer.compositeOver(card)),
            )
            (onCards + pairs).filter { it.second < READABLE }.map { "$name: ${it.first} ${"%.2f".format(it.second)}" }
        }
        assertThat(faint).isEmpty()
    }

    @Test
    fun `keys are readable standing up and held down`() {
        val faint = looks().flatMap { (name, look) ->
            val card = look.colors.surfaceContainerLow.compositeOver(look.colors.background)
            KeyRole.entries.flatMap { role ->
                listOf(false, true).flatMap { chosen ->
                    listOf(false, true).map { pressed -> KeyState(role, chosen = chosen, pressed = pressed) }
                }
            }.mapNotNull { key ->
                val ratio = contrast(look.keyInk(key), look.keyFace(key).compositeOver(card))
                // The quiet second line counts at rest; held down, it lies under the finger for a moment.
                val detail = if (key.role == KeyRole.PART && !key.pressed) {
                    contrast(look.partDetailInk(key.chosen), look.keyFace(key).compositeOver(card))
                } else {
                    ratio
                }
                val state = listOfNotNull("chosen".takeIf { key.chosen }, "pressed".takeIf { key.pressed }).joinToString(" ")
                "$name: ${key.role} $state ${"%.2f".format(minOf(ratio, detail))}".takeIf { minOf(ratio, detail) < READABLE }
            }
        }
        assertThat(faint).isEmpty()
    }

    private fun contrast(ink: Color, paper: Color): Float {
        val (a, b) = listOf(ink.compositeOver(paper).luminance(), paper.luminance()).sortedDescending()
        return (a + 0.05f) / (b + 0.05f)
    }

    private companion object {
        const val READABLE = 4.5f
    }
}
