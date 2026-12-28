package com.alimuzaffar.weatherapp.ui

import android.content.res.Resources
import android.text.format.DateUtils
import androidx.annotation.DrawableRes
import com.alimuzaffar.weatherapp.R
import com.alimuzaffar.weatherapp.data.Day
import com.alimuzaffar.weatherapp.data.Place
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

/** "Sydney, AU" */
val Place.label: String
    get() = listOf(name, country).filter { it.isNotEmpty() }.joinToString()

/** "Sydney, New South Wales, AU" */
val Place.fullLabel: String
    get() = listOf(name, state, country).filter { it.isNotEmpty() }.joinToString()

fun toDegrees(celsius: Double, isFahrenheit: Boolean): Int =
    (if (isFahrenheit) celsius * 9 / 5 + 32 else celsius).roundToInt()

/** "21°C" */
fun Resources.temperature(celsius: Double, isFahrenheit: Boolean): String = getString(
    if (isFahrenheit) R.string.fahrenheit else R.string.celsius,
    toDegrees(celsius, isFahrenheit),
)

/** "21°" */
fun Resources.degrees(celsius: Double, isFahrenheit: Boolean): String =
    getString(R.string.degrees, toDegrees(celsius, isFahrenheit))

/** @param pattern EEE for "Mon", EEEE for "Monday" */
fun Day.name(pattern: String): String {
    val format = SimpleDateFormat(pattern, Locale.getDefault())
    // The day is already in the time zone of the place.
    format.timeZone = TimeZone.getTimeZone("UTC")
    return format.format(Date(epochDay * DateUtils.DAY_IN_MILLIS))
}

val Day.shortName: String
    get() = name("EEE").uppercase(Locale.getDefault())

/** "Updated 5 minutes ago." */
fun Resources.updatedText(time: Long, now: Long = System.currentTimeMillis()): String =
    if (now - time < DateUtils.MINUTE_IN_MILLIS) {
        getString(R.string.updated_now)
    } else {
        getString(
            R.string.updated,
            DateUtils.getRelativeTimeSpanString(time, now, DateUtils.MINUTE_IN_MILLIS),
        )
    }

/** "14:05" if it was today, the date otherwise. For widgets, where "5 minutes ago" gets old. */
fun clockTime(time: Long): String = DateUtils.formatSameDayTime(
    time, System.currentTimeMillis(), DateFormat.MEDIUM, DateFormat.SHORT,
).toString()

/** @param icon a code like 10d, see https://openweathermap.org/weather-conditions */
@DrawableRes
fun weatherIcon(icon: String): Int = when (icon) {
    "01d" -> R.drawable.weather_clear_day
    "01n" -> R.drawable.weather_clear_night
    "02d" -> R.drawable.weather_few_clouds_day
    "02n" -> R.drawable.weather_few_clouds_night
    else -> when (icon.dropLast(1)) {
        "09" -> R.drawable.weather_showers
        "10" -> R.drawable.weather_rain
        "11" -> R.drawable.weather_thunderstorm
        "13" -> R.drawable.weather_snow
        "50" -> R.drawable.weather_mist
        else -> R.drawable.weather_clouds
    }
}
