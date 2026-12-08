package app.pacinglab.core.analytics.performance

import kotlin.math.exp
import kotlin.math.sqrt

/**
 * The Daniels and Gilbert (1979) equations behind Daniels' VDOT tables, shared by race predictions, training
 * paces and the Daniels VO2max method.
 *
 * VDOT is an effective VO2max: the value that, with Daniels' oxygen cost of running, reproduces a performance. It
 * takes running economy in with it, so it is what race times and training paces follow, and it can sit some way
 * from a VO2max measured in a lab.
 */
object DanielsGilbert {
    private const val A = 0.000104
    private const val B = 0.182258
    private const val C = -4.60

    /** Oxygen cost of running at [metersPerMinute] on the flat, ml/kg/min. */
    fun cost(metersPerMinute: Double): Double = C + B * metersPerMinute + A * metersPerMinute * metersPerMinute

    /** The running speed in metres a minute whose oxygen cost is [vo2] ml/kg/min: the positive root of [cost]. */
    fun speedAt(vo2: Double): Double = (-B + sqrt(B * B - 4 * A * (C - vo2))) / (2 * A)

    /** The share of VO2max that can be held for [minutes] of racing. */
    fun shareHeld(minutes: Double): Double = 0.8 + 0.1894393 * exp(-0.012778 * minutes) + 0.2989558 * exp(-0.1932605 * minutes)

    /** VDOT of running [meters] all out in [seconds]; null outside 1500 m to the marathon or a value of 20 to 90. */
    fun vdot(meters: Double, seconds: Double): Double? {
        if (meters !in RACE_METERS || seconds <= 0) return null
        val minutes = seconds / 60
        return (cost(meters / minutes) / shareHeld(minutes)).takeIf { it in VALUE_RANGE }
    }

    /**
     * The share of VO2max that a steady heart rate at [heartRateShare] of maximum stands for, from Runalyze's
     * regression on Daniels' tables (its LegacyEffectiveVO2max): e^((x - 1.00466) / 0.68725).
     */
    fun shareAtHeartRate(heartRateShare: Double): Double = exp((heartRateShare - HR_OFFSET) / HR_SCALE)

    /**
     * VDOT from running steadily at [metersPerMinute] with heart rate at [heartRateShare] of maximum: the speed
     * that heart rate stands for at 100 % of VO2max, through the Daniels-Gilbert cost.
     */
    fun vdotAtHeartRate(metersPerMinute: Double, heartRateShare: Double): Double = cost(metersPerMinute / shareAtHeartRate(heartRateShare))

    /** Distances Daniels' tables cover, metres, the marathon taken as 42.2 km as runners write it. */
    val RACE_METERS = 1_500.0..42_200.0

    /** Values the equations are used for, as in [RacePredictions]. */
    val VALUE_RANGE = 20.0..90.0

    private const val HR_OFFSET = 1.00466
    private const val HR_SCALE = 0.68725
}
