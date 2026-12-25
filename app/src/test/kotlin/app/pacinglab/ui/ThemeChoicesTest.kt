package app.pacinglab.ui

import app.pacinglab.core.data.repository.DesignChoice
import app.pacinglab.core.data.repository.PaletteChoice
import app.pacinglab.core.designsystem.theme.DesignTheme
import app.pacinglab.core.designsystem.theme.ThemePalette
import org.junit.Assert.assertEquals
import org.junit.Test

/** The stored choices and the design system name the same themes and colours, which the app matches by name. */
class ThemeChoicesTest {
    @Test
    fun `every design theme can be chosen`() {
        assertEquals(DesignTheme.entries.map { it.name }, DesignChoice.entries.map { it.name })
    }

    @Test
    fun `every design theme has the same colours in the same order`() {
        for (design in DesignChoice.entries) {
            assertEquals(ThemePalette.of(DesignTheme.valueOf(design.name)).map { it.name }, design.palettes.map { it.name })
        }
        assertEquals(ThemePalette.entries.size, PaletteChoice.entries.size)
    }
}
