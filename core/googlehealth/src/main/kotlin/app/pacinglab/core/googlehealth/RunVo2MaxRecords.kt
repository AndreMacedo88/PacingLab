package app.pacinglab.core.googlehealth

import app.pacinglab.core.model.DailyVitals
import org.json.JSONObject
import java.time.LocalDate

/**
 * The API's VO2max of single runs (`run-vo2-max`), which Fitbit's own app never shows: each run's estimate before
 * its filter smooths it into the daily cardio fitness score. Dated by the run's own civil date; two runs on one day
 * give their mean.
 */
internal object RunVo2MaxRecords {
    const val TYPE = "run-vo2-max"

    /** Reads [text]; throws [org.json.JSONException] when it is not a page of data points. */
    fun parse(text: String): DailyPage {
        val json = JSONObject(text)
        val points = json.optJSONArray("dataPoints")
        val runs = if (points == null) emptyList() else (0 until points.length()).mapNotNull { read(points.getJSONObject(it)) }
        val days = runs.groupBy({ it.first }, { it.second }).map { (date, values) -> DailyVitals(date, runVo2max = values.average()) }
        return DailyPage(days, json.optString("nextPageToken").takeIf { it.isNotEmpty() })
    }

    private fun read(point: JSONObject): Pair<LocalDate, Double>? {
        val run = point.optJSONObject("runVo2Max") ?: return null
        val date = run.optJSONObject("sampleTime")?.optJSONObject("civilTime")?.optJSONObject("date") ?: return null
        val value = (run.opt("runVo2Max") as? Number)?.toDouble()?.takeIf { it.isFinite() } ?: return null
        return LocalDate.of(date.getInt("year"), date.getInt("month"), date.getInt("day")) to value
    }
}
