package app.pacinglab.di

import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/**
 * The phone's time in the phone's current time zone. `Clock.systemDefaultZone()` keeps the zone it was created in, and
 * the app's repositories live as long as its process, so after a flight "today" would follow the old zone until a restart.
 */
internal object PhoneClock : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()

    override fun withZone(zone: ZoneId): Clock = system(zone)

    override fun instant(): Instant = Instant.now()

    override fun millis(): Long = System.currentTimeMillis()
}
