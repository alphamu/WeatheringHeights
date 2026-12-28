package com.alimuzaffar.weatherapp.ui.accessibility

import android.content.res.Resources
import com.alimuzaffar.weatherapp.R
import com.alimuzaffar.weatherapp.data.Day
import com.alimuzaffar.weatherapp.data.Place
import com.alimuzaffar.weatherapp.data.Weather
import com.alimuzaffar.weatherapp.ui.WeatherState
import com.alimuzaffar.weatherapp.ui.clockTime
import com.alimuzaffar.weatherapp.ui.name
import com.alimuzaffar.weatherapp.ui.toDegrees
import com.alimuzaffar.weatherapp.ui.updatedText
import com.alimuzaffar.weatherapp.widget.WidgetState
import java.util.Locale
import kotlin.math.abs

/*
 * The sentences a screen reader says in the accessible version, in the app and in the widgets.
 * The words are in strings_accessibility.xml.
 */

fun Resources.spokenWeather(state: WeatherState): String {
    val weather = state.weather
    return when {
        weather != null && state.place != null ->
            spokenWeather(state.place, weather, state.isFahrenheit) + " " +
                updatedText(weather.fetchedAt)

        state.place != null && state.isLoading ->
            getString(R.string.spoken_loading, spokenPlace(state.place))

        state.place != null -> spokenPlace(state.place)
        state.isLoading -> getString(R.string.loading_please_wait)
        else -> getString(R.string.help_text)
    }
}

private fun Resources.spokenWeather(place: Place, weather: Weather, isFahrenheit: Boolean) =
    getString(
        R.string.spoken_weather,
        spokenPlace(place),
        spokenTemperature(weather.celsius, isFahrenheit),
        weather.description,
    )

fun Resources.spokenDay(day: Day, isFahrenheit: Boolean): String = getString(
    R.string.spoken_day,
    day.name("EEEE"),
    day.description,
    spokenTemperature(day.lowCelsius, isFahrenheit),
    spokenTemperature(day.highCelsius, isFahrenheit),
)

/** "21 degrees celsius" instead of "21°C". */
fun Resources.spokenTemperature(celsius: Double, isFahrenheit: Boolean): String {
    val degrees = toDegrees(celsius, isFahrenheit)
    val unit = if (isFahrenheit) R.plurals.spoken_fahrenheit else R.plurals.spoken_celsius
    val amount = getQuantityString(unit, abs(degrees), abs(degrees))
    return if (degrees < 0) getString(R.string.spoken_minus, amount) else amount
}

/** "Sydney, Australia" instead of "Sydney, AU". */
fun spokenPlace(place: Place): String =
    if (place.country.isEmpty()) {
        place.name
    } else {
        "${place.name}, ${Locale("", place.country).displayCountry}"
    }

/**
 * What a widget on the home screen says. Null in the plain version: the screen reader then puts
 * together what the texts in the widget show, "21°C in Sydney, AU, Clear sky, MON, 12°, 21°, …".
 */
fun Resources.widgetLabel(state: WidgetState, hasDays: Boolean): String? {
    if (!state.isAccessible) return null
    val place = state.place ?: return getString(R.string.widget_no_place)
    if (state.weather == null) {
        val message = if (state.hasFailed) R.string.widget_failed else R.string.widget_loading
        return "${spokenPlace(place)}. ${getString(message)}"
    }
    val time = getString(
        if (state.hasFailed) R.string.widget_outdated else R.string.updated,
        clockTime(state.weather.fetchedAt),
    )
    val days = if (hasDays) state.weather.days else emptyList()
    return listOf(spokenWeather(place, state.weather, state.isFahrenheit), time)
        .plus(days.map { spokenDay(it, state.isFahrenheit) })
        .joinToString(" ")
}
