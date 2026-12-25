package app.pacinglab.notification

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import app.pacinglab.MainActivity
import app.pacinglab.core.analytics.recovery.NightlyMetric
import app.pacinglab.core.analytics.recovery.NightlyRange
import app.pacinglab.core.analytics.recovery.VitalSign
import app.pacinglab.core.analytics.recovery.Vitals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = Application::class)
class PlatformIllnessNotifierTest {
    private val context = RuntimeEnvironment.getApplication()
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val notifier = PlatformIllnessNotifier(context, Clock.fixed(Instant.parse("2026-11-21T07:00:00Z"), ZoneOffset.UTC))
    private val vitals = Vitals(
        LocalDate.of(2026, 11, 21),
        listOf(
            VitalSign(NightlyMetric.HRV, 34.0, NightlyRange(50.0, 65.0, 30, NightlyMetric.HRV)),
            VitalSign(NightlyMetric.RESTING_HR, 51.0, NightlyRange(48.0, 53.0, 30, NightlyMetric.RESTING_HR)),
            VitalSign(NightlyMetric.BREATHING_RATE, 17.2, NightlyRange(13.5, 14.8, 30, NightlyMetric.BREATHING_RATE)),
        ),
    )

    @Test
    fun `names the vitals that are out and opens them`() {
        notifier.show(vitals)

        val posted = manager.activeNotifications.single().notification
        val text = posted.extras.getCharSequence(Notification.EXTRA_BIG_TEXT).toString()
        assertTrue(text, "HRV low, breathing rate high" in text)
        assertFalse(text, "resting" in text)
        assertEquals(Notification.VISIBILITY_PRIVATE, posted.visibility)
        assertEquals(Duration.ofHours(17).toMillis(), posted.timeoutAfter)
        val opens = shadowOf(posted.contentIntent).savedIntent
        assertTrue(opens.getBooleanExtra(MainActivity.EXTRA_VITALS, false))
    }

    @Test
    fun `is silent and can be withdrawn`() {
        notifier.show(vitals)
        assertNull(manager.getNotificationChannel(PlatformIllnessNotifier.CHANNEL).sound)

        notifier.withdraw()
        assertEquals(0, manager.activeNotifications.size)
    }
}
