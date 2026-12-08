package app.pacinglab.core.model

import java.time.Instant
import java.time.LocalDate

/**
 * A night's values as the watch's own app computed them, by the date of the morning after. They come
 * from a secondary source (the Google Health API) and fill in what Health Connect lacks.
 *
 * @property hrvMs the app's nightly HRV (RMSSD), the figure its own HRV screen shows.
 * @property oxygenSaturation average SpO2 over the night in per cent, with its [oxygenSaturationLow]
 *   and [oxygenSaturationHigh] bounds.
 * @property skinTemperature nightly skin temperature in degrees Celsius, with the app's own
 *   [skinTemperatureBaseline].
 * @property vo2max the app's cardio fitness estimate of the day in ml/kg/min, with the variance it
 *   reports for it ([vo2maxVariance]); the app keeps it for every day, nights or not.
 * @property runVo2max the app's estimate from a single run on this date (not the morning after), before its
 *   filter smooths it into [vo2max]; the mean when there were several.
 * @property briefAwakenings the main sleep's brief awakenings, a few minutes or less, which the app keeps
 *   apart from its awake stage; empty when there were none, null when the source had no staged sleep.
 */
data class DailyVitals(
    val date: LocalDate,
    val hrvMs: Double? = null,
    val restingHr: Double? = null,
    val breathingRate: Double? = null,
    val oxygenSaturation: Double? = null,
    val oxygenSaturationLow: Double? = null,
    val oxygenSaturationHigh: Double? = null,
    val skinTemperature: Double? = null,
    val skinTemperatureBaseline: Double? = null,
    val vo2max: Double? = null,
    val vo2maxVariance: Double? = null,
    val runVo2max: Double? = null,
    val briefAwakenings: List<BriefAwakening>? = null,
) {
    /** Whether any of the night's measures is there (VO2max is not one). */
    val hasNightValues: Boolean
        get() = hrvMs != null || restingHr != null || breathingRate != null || oxygenSaturation != null || skinTemperature != null

    /** How far the night's skin temperature was from the app's baseline, in degrees Celsius. */
    val skinTemperatureDeviation: Double?
        get() = if (skinTemperature != null && skinTemperatureBaseline != null) skinTemperature - skinTemperatureBaseline else null

    /** These values, with those of [older] where these have none. */
    fun orElse(older: DailyVitals): DailyVitals = DailyVitals(
        date = date,
        hrvMs = hrvMs ?: older.hrvMs,
        restingHr = restingHr ?: older.restingHr,
        breathingRate = breathingRate ?: older.breathingRate,
        oxygenSaturation = oxygenSaturation ?: older.oxygenSaturation,
        oxygenSaturationLow = oxygenSaturationLow ?: older.oxygenSaturationLow,
        oxygenSaturationHigh = oxygenSaturationHigh ?: older.oxygenSaturationHigh,
        skinTemperature = skinTemperature ?: older.skinTemperature,
        skinTemperatureBaseline = skinTemperatureBaseline ?: older.skinTemperatureBaseline,
        vo2max = vo2max ?: older.vo2max,
        vo2maxVariance = vo2maxVariance ?: older.vo2maxVariance,
        runVo2max = runVo2max ?: older.runVo2max,
        briefAwakenings = briefAwakenings ?: older.briefAwakenings,
    )
}

/** A moment of wakefulness during sleep, one to a few minutes, too short for the awake stage. */
data class BriefAwakening(val start: Instant, val end: Instant)
