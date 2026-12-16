package app.pacinglab.core.analytics.recovery

import app.pacinglab.core.model.RangeStanding
import java.time.LocalDate

/** One overnight measure of [Vitals]: its value and where it stands in the athlete's usual range. */
data class VitalSign(val metric: NightlyMetric, val value: Double?, val range: NightlyRange?) {
    val standing: RangeStanding? get() = value?.let { range?.standing(it) }
    val outside: Boolean get() = standing == RangeStanding.ABOVE || standing == RangeStanding.BELOW

    /** Outside its range the way an infection moves it ([Vitals.ILLNESS_DIRECTION]). */
    val towardIllness: Boolean get() = standing != null && standing == Vitals.ILLNESS_DIRECTION[metric]
}

/**
 * The overnight measures side by side, as Apple's Vitals shows them: HRV, resting heart rate, breathing
 * rate, SpO2 and skin temperature, each against its own usual range ([NightlyRange]). Any single measure
 * leaves its range now and then; two or more at once is Apple's signal that something is affecting the
 * body, such as an illness starting, alcohol, travel or a hard block of training.
 */
data class Vitals(val date: LocalDate, val signs: List<VitalSign>) {
    val outside: List<VitalSign> get() = signs.filter { it.outside }

    /** Two or more measures outside their range. */
    val alert: Boolean get() = outside.size >= ALERT_FROM

    /** Measures with a value and a range to judge it by. */
    val judged: Int get() = signs.count { it.standing != null }

    /**
     * Two or more measures outside their range the way an infection moves them. Narrower than [alert], which
     * also counts a high HRV or a low breathing rate. Still not a diagnosis: each measure leaves its range on
     * a fifth of nights or more by chance, and a hard day can move two at once.
     */
    val illness: Boolean get() = signs.count { it.towardIllness } >= ALERT_FROM

    companion object {
        const val ALERT_FROM = 2

        /**
         * Where each measure goes when the body fights an infection: HRV down, resting heart rate and breathing
         * rate up (Natarajan, Su and Heneghan 2020), skin temperature up with a fever (Smarr 2020), SpO2 down
         * with a respiratory infection.
         */
        val ILLNESS_DIRECTION: Map<NightlyMetric, RangeStanding> = mapOf(
            NightlyMetric.HRV to RangeStanding.BELOW,
            NightlyMetric.RESTING_HR to RangeStanding.ABOVE,
            NightlyMetric.BREATHING_RATE to RangeStanding.ABOVE,
            NightlyMetric.OXYGEN_SATURATION to RangeStanding.BELOW,
            NightlyMetric.SKIN_TEMPERATURE to RangeStanding.ABOVE,
        )

        val METRICS = listOf(
            NightlyMetric.HRV,
            NightlyMetric.RESTING_HR,
            NightlyMetric.BREATHING_RATE,
            NightlyMetric.OXYGEN_SATURATION,
            NightlyMetric.SKIN_TEMPERATURE,
        )

        /** The vitals of the night of [date]; null without a night that morning. */
        fun of(nights: List<Night>, date: LocalDate): Vitals? {
            val night = nights.lastOrNull { it.date == date } ?: return null
            return Vitals(date, METRICS.map { VitalSign(it, it.value(night), NightlyRange.of(nights, it, date)) })
        }
    }
}
