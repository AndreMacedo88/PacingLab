package app.pacinglab.notification

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.annotation.StringRes
import app.pacinglab.MainActivity
import app.pacinglab.R
import app.pacinglab.core.analytics.recovery.NightlyMetric
import app.pacinglab.core.analytics.recovery.Vitals
import app.pacinglab.core.data.reminder.IllnessNotifier
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Posts the illness notice: which vitals are out, and that other things than an illness do the same. A tap opens
 * the vitals on Body. Unlike the questions it holds health data, so the lock screen follows the phone's own
 * setting for private content. It leaves at the end of the day.
 */
@Singleton
class PlatformIllnessNotifier @Inject constructor(@param:ApplicationContext private val context: Context, private val clock: Clock) :
    IllnessNotifier {
    private val manager: NotificationManager? get() = context.getSystemService(NotificationManager::class.java)

    override fun show(vitals: Vitals) {
        val manager = manager?.takeIf { it.areNotificationsEnabled() } ?: return
        manager.createNotificationChannel(
            context.silentChannel(CHANNEL, R.string.notification_illness_channel, R.string.notification_illness_channel_description),
        )
        val signs = vitals.signs.filter { it.towardIllness }.mapNotNull { it.metric.sign() }.joinToString(", ") { context.getString(it) }
        val text = context.getString(R.string.notification_illness_text, signs)
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notification_illness_title))
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setCategory(Notification.CATEGORY_STATUS)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setContentIntent(context.openApp(ILLNESS_ID) { putExtra(MainActivity.EXTRA_VITALS, true) })
            .setTimeoutAfter(clock.millisUntilEndOf(vitals.date).coerceAtLeast(1))
            .build()
        manager.notify(ILLNESS_ID, notification)
    }

    override fun withdraw() {
        manager?.cancel(ILLNESS_ID)
    }

    /** How an infection moves the measure, in words; null for one that is not among the vitals. */
    @StringRes
    private fun NightlyMetric.sign(): Int? = when (this) {
        NightlyMetric.HRV -> R.string.notification_illness_hrv
        NightlyMetric.RESTING_HR -> R.string.notification_illness_resting_hr
        NightlyMetric.BREATHING_RATE -> R.string.notification_illness_breathing
        NightlyMetric.OXYGEN_SATURATION -> R.string.notification_illness_oxygen
        NightlyMetric.SKIN_TEMPERATURE -> R.string.notification_illness_skin
        NightlyMetric.SLEEPING_HR -> null
    }

    internal companion object {
        const val CHANNEL = "illness_notice"
        const val ILLNESS_ID = 3
    }
}
