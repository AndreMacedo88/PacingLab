package app.pacinglab.core.data.weather

import app.pacinglab.core.model.Coordinates
import app.pacinglab.core.model.SunTimes
import app.pacinglab.core.model.WeatherCondition
import app.pacinglab.core.model.WeatherForecast
import app.pacinglab.core.model.WeatherReading
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale

/**
 * Open-Meteo's forecast API (open-meteo.com): free, no key and no account. It blends the national
 * weather services' models; in Denmark that includes DMI's HARMONIE at 2 km.
 *
 * Its precipitation, the chance of it and the rain codes of an hour are those of the hour before the time stamp, while
 * temperature and wind are those of the moment. [parse] moves the former, so that a reading describes the hour that
 * starts at its time.
 */
internal object OpenMeteo {
    private const val HOURLY = "temperature_2m,apparent_temperature,dew_point_2m,precipitation,precipitation_probability," +
        "weather_code,wind_speed_10m,wind_gusts_10m,is_day,soil_temperature_0cm,snow_depth"
    private const val CURRENT = "temperature_2m,apparent_temperature,dew_point_2m,precipitation," +
        "weather_code,wind_speed_10m,wind_gusts_10m,is_day"

    /** Hours of forecast asked for: today and tomorrow for whoever looks at midnight, with a forecast half a day old. */
    private const val HOURS = 60

    /** Hours before the current one: the day so far, and rain that can have left the ground wet. */
    private const val EARLIER_HOURS = 24

    fun url(place: Coordinates): String = String.format(
        Locale.ROOT,
        "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f&current=%s&hourly=%s" +
            "&daily=temperature_2m_max,temperature_2m_min,sunrise,sunset&wind_speed_unit=ms&timezone=auto&timeformat=unixtime" +
            "&forecast_days=3&past_hours=%d&forecast_hours=%d",
        place.latitude,
        place.longitude,
        CURRENT,
        HOURLY,
        EARLIER_HOURS,
        HOURS,
    )

    /** The forecast in Open-Meteo's response [text]; throws [org.json.JSONException] when it is not one. */
    fun parse(text: String, place: Coordinates, fetched: Instant): WeatherForecast {
        val json = JSONObject(text)
        val offset = ZoneOffset.ofTotalSeconds(json.getInt("utc_offset_seconds"))
        val current = json.getJSONObject("current")
        val now = reading(Instant.ofEpochSecond(current.getLong("time"))) { name -> current.opt(name) }

        val hourly = json.getJSONObject("hourly")
        val times = hourly.getJSONArray("time")
        val currentHour = now.time.epochSecond / 3600 * 3600
        val stamped = (0 until times.length())
            .map { i -> reading(Instant.ofEpochSecond(times.getLong(i))) { name -> hourly.optJSONArray(name)?.opt(i) } }
        // The last hour has nothing after it to take its rain from, so it is left out.
        val (earlier, hours) = stamped.zipWithNext(::startingWith).partition { it.time.epochSecond < currentHour }

        val daily = json.optJSONObject("daily")
        return WeatherForecast(
            place = place,
            offset = offset,
            fetched = fetched,
            now = now,
            hours = hours,
            todayLow = daily?.optJSONArray("temperature_2m_min").first(),
            todayHigh = daily?.optJSONArray("temperature_2m_max").first(),
            earlier = earlier,
            sun = sun(daily),
        )
    }

    /**
     * [hour] with what falls until [next], which the response gives with [next]. The sky is that of the moment, unless
     * its code tells of rain that has passed.
     */
    private fun startingWith(hour: WeatherReading, next: WeatherReading): WeatherReading = hour.copy(
        condition = if (next.condition.wet || hour.condition.wet) next.condition else hour.condition,
        precipitation = next.precipitation,
        precipitationChance = next.precipitationChance,
    )

    /** Sunrise and sunset by day. In the polar night and the midnight sun the two do not make a day, and it is left out. */
    private fun sun(daily: JSONObject?): List<SunTimes> {
        val rises = daily?.optJSONArray("sunrise") ?: return emptyList()
        val sets = daily.optJSONArray("sunset") ?: return emptyList()
        return (0 until minOf(rises.length(), sets.length())).mapNotNull { i ->
            val sunrise = (rises.opt(i) as? Number)?.toLong() ?: return@mapNotNull null
            val sunset = (sets.opt(i) as? Number)?.toLong() ?: return@mapNotNull null
            if (sunset > sunrise) SunTimes(Instant.ofEpochSecond(sunrise), Instant.ofEpochSecond(sunset)) else null
        }
    }

    private fun reading(time: Instant, value: (String) -> Any?): WeatherReading {
        fun number(name: String): Double? = (value(name) as? Number)?.toDouble()
        val temperature = number("temperature_2m") ?: throw org.json.JSONException("No temperature at $time")
        return WeatherReading(
            time = time,
            condition = number("weather_code")?.toInt()?.let(WeatherCondition::ofWmo) ?: WeatherCondition.CLOUDY,
            temperature = temperature,
            apparentTemperature = number("apparent_temperature") ?: temperature,
            dewPoint = number("dew_point_2m") ?: temperature,
            windSpeed = number("wind_speed_10m") ?: 0.0,
            windGusts = number("wind_gusts_10m"),
            precipitation = number("precipitation") ?: 0.0,
            precipitationChance = number("precipitation_probability")?.toInt(),
            daylight = number("is_day")?.toInt() != 0,
            groundTemperature = number("soil_temperature_0cm"),
            snowDepth = number("snow_depth"),
        )
    }

    private fun JSONArray?.first(): Double? = (this?.opt(0) as? Number)?.toDouble()
}
