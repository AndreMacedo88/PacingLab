package app.pacinglab.core.model.source

import app.pacinglab.core.model.DailyVitals
import java.time.LocalDate

/** A secondary source of the watch app's nightly values, such as the Google Health API. */
interface VitalsSource {
    /**
     * Every day's values from [since] on, one per date, the daily VO2max from [vo2maxSince] on, brief awakenings
     * from [sleepSince] on and single runs' VO2max from [runVo2maxSince] on. Throws [SourceAuthorizationException]
     * when the athlete has to sign in again and an IOException without a connection.
     */
    suspend fun readDailyVitals(
        since: LocalDate,
        vo2maxSince: LocalDate = since,
        sleepSince: LocalDate = since,
        runVo2maxSince: LocalDate = vo2maxSince,
    ): List<DailyVitals>
}

/** The source needs the athlete to sign in or grant access again. */
class SourceAuthorizationException(message: String, cause: Throwable? = null) : Exception(message, cause)
