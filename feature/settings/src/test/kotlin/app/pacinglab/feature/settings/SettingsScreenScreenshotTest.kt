package app.pacinglab.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import app.pacinglab.core.data.repository.BackupState
import app.pacinglab.core.data.repository.DarkMode
import app.pacinglab.core.data.repository.DesignChoice
import app.pacinglab.core.data.repository.PaletteChoice
import app.pacinglab.core.data.repository.PlacedCard
import app.pacinglab.core.data.repository.UserPreferences
import app.pacinglab.core.data.repository.WeeklyBackupProblem
import app.pacinglab.core.data.repository.WeeklyBackupState
import app.pacinglab.core.data.repository.WidgetChart
import app.pacinglab.core.designsystem.theme.PacingLabTheme
import app.pacinglab.core.designsystem.theme.ThemePalette
import app.pacinglab.core.ui.WidgetMeasure
import assertk.assertThat
import assertk.assertions.isEqualTo
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = TALL_PHONE)
class SettingsScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val preferences = UserPreferences(sleepNeed = Duration.ofMinutes(480))

    private val widget = WidgetMeasure.entries.map { PlacedCard(it.id, !it.hiddenByDefault) }

    @Test
    @Config(qualifiers = PHONE)
    fun settings() {
        compose.setContent { PacingLabTheme { SettingsScreen(onOpenSection = {}, onOpenAbout = {}, onBack = {}) } }
        compose.onRoot().captureRoboImage()
    }

    @Test
    @Config(qualifiers = PHONE)
    fun profile() = capture(SettingsSection.PROFILE)

    @Test
    @Config(qualifiers = PHONE)
    fun training() = capture(SettingsSection.TRAINING)

    @Test
    fun trainingWithWorkingHours() = capture(SettingsSection.TRAINING, preferences.copy(skipWork = true))

    @Test
    @Config(qualifiers = PHONE)
    fun sleep() = capture(SettingsSection.SLEEP)

    @Test
    @Config(qualifiers = PHONE)
    fun sleepAutomatic() = capture(SettingsSection.SLEEP, preferences.copy(sleepNeed = null))

    @Test
    fun sleepWithNotifications() = capture(SettingsSection.SLEEP, preferences.copy(morningReminder = true, illnessNotice = true))

    @Test
    @Config(qualifiers = PHONE)
    fun trainingChanged() = capture(
        SettingsSection.TRAINING,
        preferences.copy(sessionMergeGap = Duration.ofMinutes(12)),
    )

    @Test
    @Config(qualifiers = PHONE)
    fun appearance() = capture(SettingsSection.APPEARANCE)

    @Test
    @Config(qualifiers = PHONE)
    fun appearanceAmberDark() = capture(
        SettingsSection.APPEARANCE,
        preferences.copy(palettes = mapOf(DesignChoice.TACTILE to PaletteChoice.AMBER), darkMode = DarkMode.DARK),
        ThemePalette.AMBER,
        dark = true,
    )

    @Test
    @Config(qualifiers = PHONE)
    fun appearanceGreenDark() = capture(
        SettingsSection.APPEARANCE,
        preferences.copy(palettes = mapOf(DesignChoice.TACTILE to PaletteChoice.GREEN), darkMode = DarkMode.DARK),
        ThemePalette.GREEN,
        dark = true,
    )

    @Test
    @Config(qualifiers = PHONE)
    fun appearanceBlueLight() = capture(
        SettingsSection.APPEARANCE,
        preferences.copy(palettes = mapOf(DesignChoice.TACTILE to PaletteChoice.BLUE), darkMode = DarkMode.LIGHT),
        ThemePalette.BLUE,
        dark = false,
    )

    @Test
    @Config(qualifiers = "w360dp-h832dp-xxhdpi")
    fun appearanceSwiss() = capture(
        SettingsSection.APPEARANCE,
        preferences.copy(design = DesignChoice.SWISS, palettes = mapOf(DesignChoice.SWISS to PaletteChoice.SWISS_COBALT)),
        ThemePalette.SWISS_COBALT,
        dark = false,
    )

    @Test
    @Config(qualifiers = "w360dp-h832dp-xxhdpi")
    fun appearanceRisoDark() = capture(
        SettingsSection.APPEARANCE,
        preferences.copy(design = DesignChoice.RISO, darkMode = DarkMode.DARK),
        ThemePalette.RISO_BLUE_PINK,
        dark = true,
    )

    @Test
    fun widgetMeasures() = capture(SettingsSection.WIDGET)

    @Test
    @Config(qualifiers = PHONE)
    fun data() = capture(SettingsSection.DATA)

    @Test
    @Config(qualifiers = PHONE)
    fun weeklyBackup() = capture(
        SettingsSection.DATA,
        weekly = WeeklyBackupState("pacinglab-weekly-backup.json", Instant.parse("2026-11-03T12:00:00Z")),
    )

    @Test
    @Config(qualifiers = PHONE)
    fun weeklyBackupStopped() = capture(
        SettingsSection.DATA,
        dark = true,
        weekly = WeeklyBackupState(
            "pacinglab-weekly-backup.json",
            Instant.parse("2026-11-03T12:00:00Z"),
            WeeklyBackupProblem.FEWER_ENTRIES,
        ),
    )

    @Test
    @Config(qualifiers = PHONE)
    fun about() {
        compose.setContent { PacingLabTheme { AboutScreen(onBack = {}, version = "1.0") } }
        compose.onRoot().captureRoboImage()
    }

    @Test
    fun openingAGroupReportsIt() {
        var opened: SettingsSection? = null
        compose.setContent { PacingLabTheme { SettingsScreen(onOpenSection = { opened = it }, onOpenAbout = {}, onBack = {}) } }

        compose.onNodeWithText("Sleep").performClick()

        assertThat(opened).isEqualTo(SettingsSection.SLEEP)
    }

    @Test
    fun choosingAColourReportsIt() {
        var chosen: PaletteChoice? = null
        compose.setContent {
            PacingLabTheme {
                SettingsSectionScreen(SettingsSection.APPEARANCE, preferences, SettingsActions(onPalette = { chosen = it }), onBack = {})
            }
        }

        compose.onNodeWithText("Green").performClick()

        assertThat(chosen).isEqualTo(PaletteChoice.GREEN)
    }

    @Test
    fun choosingAThemeReportsIt() {
        var chosen: DesignChoice? = null
        compose.setContent {
            PacingLabTheme {
                SettingsSectionScreen(SettingsSection.APPEARANCE, preferences, SettingsActions(onDesign = { chosen = it }), onBack = {})
            }
        }

        // The picture is the target as much as the name under it.
        compose.onNodeWithText("Glass").performTouchInput { click(Offset(centerX, height * 0.25f)) }

        assertThat(chosen).isEqualTo(DesignChoice.GLASS)
    }

    @Test
    fun depthBelongsToTactile() {
        var shown by mutableStateOf(preferences)
        compose.setContent {
            PacingLabTheme { SettingsSectionScreen(SettingsSection.APPEARANCE, shown, SettingsActions(), onBack = {}) }
        }
        compose.onNodeWithText("Depth").assertExists()

        shown = preferences.copy(design = DesignChoice.SWISS)

        compose.onNodeWithText("Depth").assertDoesNotExist()
        compose.onNodeWithText("Cobalt").assertExists()
    }

    @Test
    fun aFreeDayIsAddedAndRemoved() {
        var days: Set<DayOfWeek>? = null
        compose.setContent {
            PacingLabTheme {
                SettingsSectionScreen(SettingsSection.SLEEP, preferences, SettingsActions(onFreeDays = { days = it }), onBack = {})
            }
        }

        compose.onNodeWithText("Fri").performClick()
        assertThat(days).isEqualTo(setOf(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY))
        compose.onNodeWithText("Sun").performClick()
        assertThat(days).isEqualTo(setOf(DayOfWeek.SATURDAY))
    }

    @Test
    fun aFixedSleepNeedStartsFromTheAutomaticOneToTheQuarterHour() {
        var need: Duration? = Duration.ZERO
        compose.setContent {
            PacingLabTheme {
                SettingsSectionScreen(
                    SettingsSection.SLEEP,
                    preferences.copy(sleepNeed = null),
                    SettingsActions(onSleepNeed = { need = it }),
                    onBack = {},
                    automaticSleepNeed = AUTOMATIC_NEED,
                )
            }
        }

        compose.onNodeWithText("Fixed").performClick()

        assertThat(need).isEqualTo(Duration.ofMinutes(7 * 60 + 45))
    }

    @Test
    fun theMergeGapIsSavedWhenTheSliderIsLetGo() {
        var gap: Duration? = null
        compose.setContent {
            PacingLabTheme {
                SettingsSectionScreen(SettingsSection.TRAINING, preferences, SettingsActions(onMergeGap = { gap = it }), onBack = {})
            }
        }

        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress)).onFirst()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(12f) }

        assertThat(gap).isEqualTo(Duration.ofMinutes(12))
    }

    @Test
    fun theDefaultIsOneTapAway() {
        var gap: Duration? = null
        compose.setContent {
            PacingLabTheme {
                SettingsSectionScreen(
                    SettingsSection.TRAINING,
                    preferences.copy(sessionMergeGap = Duration.ofMinutes(12)),
                    SettingsActions(onMergeGap = { gap = it }),
                    onBack = {},
                )
            }
        }

        compose.onNodeWithText("Default: 5 min").performScrollTo().performClick()

        assertThat(gap).isEqualTo(Duration.ofMinutes(5))
    }

    @Test
    fun choosingWhatTheWidgetChartsReportsIt() {
        var chart: WidgetChart? = null
        compose.setContent {
            PacingLabTheme {
                SettingsSectionScreen(
                    SettingsSection.WIDGET,
                    preferences,
                    SettingsActions(onWidgetChart = { chart = it }),
                    onBack = {},
                    widget = widget,
                )
            }
        }

        compose.onAllNodesWithText("Sleep").onFirst().performClick()

        assertThat(chart).isEqualTo(WidgetChart.SLEEP_SCORE)
    }

    @Test
    fun aRestoreReportsWhatCameBack() {
        compose.setContent {
            PacingLabTheme {
                SettingsSectionScreen(
                    SettingsSection.DATA,
                    preferences,
                    SettingsActions(),
                    onBack = {},
                    backupMessage = BackupMessage.Restored(entries = 12),
                )
            }
        }

        compose.onNodeWithText("Restored 12 entries and the settings").assertExists()
    }

    private fun capture(
        section: SettingsSection,
        preferences: UserPreferences = this.preferences,
        palette: ThemePalette = ThemePalette.Default,
        dark: Boolean = false,
        weekly: WeeklyBackupState? = null,
    ) {
        compose.setContent {
            PacingLabTheme(darkTheme = dark, palette = palette) {
                SettingsSectionScreen(
                    section,
                    preferences,
                    SettingsActions(),
                    onBack = {},
                    widget = widget,
                    automaticSleepNeed = AUTOMATIC_NEED,
                    backupState = BackupState(entries = 84, last = Instant.parse("2026-11-03T12:00:00Z"), changed = true, weekly = weekly),
                )
            }
        }
        compose.onRoot().captureRoboImage()
    }

    private companion object {
        /** A made-up need worked out from the nights: 7:47. */
        val AUTOMATIC_NEED: Duration = Duration.ofMinutes(7 * 60 + 47)
    }
}
