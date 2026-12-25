package app.pacinglab.core.data.repository

import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import app.pacinglab.core.data.testPreferences
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Duration

class UserPreferencesRepositoryTest {
    @Test
    fun `every preference starts at its default`() = runTest {
        assertThat(testPreferences().preferences.first()).isEqualTo(UserPreferences())
    }

    @Test
    fun `changed preferences are read back`() = runTest {
        val repository = testPreferences()

        repository.setPalette(PaletteChoice.GREEN)
        repository.setDarkMode(DarkMode.DARK)
        repository.setSpeedByDefault(true)
        repository.setSleepNeed(Duration.ofMinutes(510))
        repository.setStrengthInLoad(false)
        repository.setSessionMergeGap(Duration.ofMinutes(10))

        assertThat(repository.preferences.first()).isEqualTo(
            UserPreferences(
                sessionMergeGap = Duration.ofMinutes(10),
                palettes = mapOf(DesignChoice.TACTILE to PaletteChoice.GREEN),
                darkMode = DarkMode.DARK,
                speedByDefault = true,
                sleepNeed = Duration.ofMinutes(510),
                strengthInLoad = false,
            ),
        )
    }

    @Test
    fun `each design theme keeps its own colour`() = runTest {
        val repository = testPreferences()
        repository.setPalette(PaletteChoice.AMBER)

        repository.setDesign(DesignChoice.GLASS)
        assertThat(repository.preferences.first().palette).isEqualTo(PaletteChoice.GLASS_AURORA)
        repository.setPalette(PaletteChoice.GLASS_FJORD)
        assertThat(repository.preferences.first().palette).isEqualTo(PaletteChoice.GLASS_FJORD)

        repository.setDesign(DesignChoice.TACTILE)
        assertThat(repository.preferences.first().palette).isEqualTo(PaletteChoice.AMBER)
        assertThat(repository.preferences.first().paletteOf(DesignChoice.GLASS)).isEqualTo(PaletteChoice.GLASS_FJORD)
    }

    @Test
    fun `a colour stored before there were design themes stays Tactile's`() {
        val stored = preferencesOf(stringPreferencesKey("theme") to "AMBER")

        val read = UserPreferencesRepository.read(stored)

        assertThat(read.design).isEqualTo(DesignChoice.TACTILE)
        assertThat(read.palette).isEqualTo(PaletteChoice.AMBER)
    }

    @Test
    fun `a design theme never takes another one's colour`() {
        val stored = preferencesOf(stringPreferencesKey("design") to "SWISS", stringPreferencesKey("theme_swiss") to "AMBER")

        assertThat(UserPreferencesRepository.read(stored).palette).isEqualTo(PaletteChoice.SWISS_RED)
    }

    @Test
    fun `the sleep need goes back to automatic and refuses implausible values`() = runTest {
        val repository = testPreferences()
        repository.setSleepNeed(Duration.ofHours(8))

        repository.setSleepNeed(null)

        assertThat(repository.preferences.first().sleepNeed).isEqualTo(null)
        assertFailure { repository.setSleepNeed(Duration.ofHours(4)) }.isInstanceOf(IllegalArgumentException::class)
    }
}
