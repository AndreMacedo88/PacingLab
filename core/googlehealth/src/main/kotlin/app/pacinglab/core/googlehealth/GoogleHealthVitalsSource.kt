package app.pacinglab.core.googlehealth

import app.pacinglab.core.model.DailyVitals
import app.pacinglab.core.model.source.SourceAuthorizationException
import app.pacinglab.core.model.source.VitalsSource
import java.io.IOException
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/**
 * Daily values from the Google Health API: Fitbit's own nightly HRV, SpO2, skin temperature, breathing
 * rate and resting heart rate, its daily VO2max and that of single runs, and the brief awakenings of each night
 * from its sleep records. Each type is read newest first, page by page, until the pages reach back past the date
 * asked for. VO2max needs a scope of its own; an athlete who left it out of the consent still gets the nightly
 * values.
 */
class GoogleHealthVitalsSource @Inject constructor(
    private val authorization: GoogleHealthAuthorization,
    private val api: GoogleHealthApi,
    private val clock: Clock,
) : VitalsSource {
    override suspend fun readDailyVitals(
        since: LocalDate,
        vo2maxSince: LocalDate,
        sleepSince: LocalDate,
        runVo2maxSince: LocalDate,
    ): List<DailyVitals> = read(tokenOf(authorization.authorize()), since, vo2maxSince, sleepSince, runVo2maxSince)

    internal suspend fun read(
        token: String,
        since: LocalDate,
        vo2maxSince: LocalDate = since,
        sleepSince: LocalDate = since,
        runVo2maxSince: LocalDate = vo2maxSince,
    ): List<DailyVitals> {
        val days = DailyType.entries.flatMap { type ->
            if (type == DailyType.VO2MAX) withoutScope { readType(token, type, vo2maxSince) } else readType(token, type, since)
        } + withoutScope { readRunVo2Max(token, runVo2maxSince) } + readSleep(token, sleepSince)
        return days.groupBy { it.date }.map { (_, values) -> values.reduce { kept, other -> kept.orElse(other) } }.sortedBy { it.date }
    }

    private suspend fun readType(token: String, type: DailyType, since: LocalDate) = readPages(token, type.id, since) {
        DailyPage.parse(it, type)
    }

    /** VO2max needs the activity and fitness scope; without it there is none. */
    private inline fun withoutScope(read: () -> List<DailyVitals>): List<DailyVitals> = try {
        read()
    } catch (_: SourceAuthorizationException) {
        emptyList()
    }

    /** Two pages may split one day's runs, so the days are combined after reading. */
    private suspend fun readRunVo2Max(token: String, since: LocalDate) =
        readPages(token, RunVo2MaxRecords.TYPE, since) { RunVo2MaxRecords.parse(it) }
            .groupBy { it.date }
            .map { (date, parts) -> DailyVitals(date, runVo2max = parts.mapNotNull { it.runVo2max }.average()) }

    private suspend fun readSleep(token: String, since: LocalDate) =
        readPages(token, SleepRecords.TYPE, since) { SleepRecords.parse(it, clock.zone) }

    /** [dataType]'s days from [since] on, page by page, newest first, until the pages reach back past it. */
    private suspend fun readPages(token: String, dataType: String, since: LocalDate, parse: (String) -> DailyPage): List<DailyVitals> {
        val found = mutableListOf<DailyVitals>()
        var pageToken: String? = null
        for (page in 0 until MAX_PAGES) {
            val result = parse(api.dataPoints(dataType, token, pageToken))
            found += result.days.filter { it.date >= since }
            pageToken = result.next
            if (pageToken == null || result.days.any { it.date < since }) break
        }
        return found
    }

    internal companion object {
        /** A safety stop; a year of one type fits in four pages. */
        private const val MAX_PAGES = 20

        /**
         * The token of [access]; a refusal needs the athlete to sign in again, while Google out of reach (an
         * [IOException]) only means trying again at the next sync.
         */
        fun tokenOf(access: GoogleHealthAccess): String = when (access) {
            is GoogleHealthAccess.Granted -> access.token

            is GoogleHealthAccess.NeedsConsent -> throw SourceAuthorizationException("Sign-in needed")

            is GoogleHealthAccess.Failed -> if (access.transient) {
                throw IOException(
                    access.reason,
                )
            } else {
                throw SourceAuthorizationException(access.reason)
            }
        }
    }
}
