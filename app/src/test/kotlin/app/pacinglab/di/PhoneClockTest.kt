package app.pacinglab.di

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.util.TimeZone

class PhoneClockTest {
    private val before = TimeZone.getDefault()

    @After
    fun restoreZone() = TimeZone.setDefault(before)

    @Test
    fun `the clock follows the phone to another time zone`() {
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Copenhagen"))
        assertEquals(ZoneId.of("Europe/Copenhagen"), PhoneClock.zone)

        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))

        assertEquals(ZoneId.of("America/New_York"), PhoneClock.zone)
    }
}
