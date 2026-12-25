package app.pacinglab.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import java.time.Clock
import java.time.LocalDate

/** Shown like any notification, on the lock screen too, but without sound or vibration (the athlete's wish). */
internal fun Context.silentChannel(id: String, @StringRes name: Int, @StringRes description: Int) =
    NotificationChannel(id, getString(name), NotificationManager.IMPORTANCE_DEFAULT).apply {
        this.description = getString(description)
        setSound(null, null)
        enableVibration(false)
        setShowBadge(false)
    }

/**
 * Opens the app afresh, on Today unless [extras] ask for another page. Intents that differ only in their extras are
 * one to Android, so each kind needs its own [requestCode].
 */
internal fun Context.openApp(requestCode: Int = 0, extras: Intent.() -> Unit = {}): PendingIntent? {
    val launch = packageManager.getLaunchIntentForPackage(packageName) ?: return null
    launch.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    launch.extras()
    return PendingIntent.getActivity(this, requestCode, launch, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
}

/** From now to the end of [day], for notifications that say nothing any more the day after. */
internal fun Clock.millisUntilEndOf(day: LocalDate): Long =
    day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - instant().toEpochMilli()
