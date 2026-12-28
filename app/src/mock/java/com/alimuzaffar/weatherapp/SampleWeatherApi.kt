package com.alimuzaffar.weatherapp

import com.alimuzaffar.weatherapp.data.City
import com.alimuzaffar.weatherapp.data.Condition
import com.alimuzaffar.weatherapp.data.Entry
import com.alimuzaffar.weatherapp.data.Forecast
import com.alimuzaffar.weatherapp.data.GeoPlace
import com.alimuzaffar.weatherapp.data.Main
import com.alimuzaffar.weatherapp.data.Problem
import com.alimuzaffar.weatherapp.data.WeatherApi
import com.alimuzaffar.weatherapp.data.WeatherException
import kotlin.math.abs
import kotlinx.coroutines.delay

/** Made-up weather for a few cities, so that the app can be tried without a key or a network. */
class SampleWeatherApi(
    private val now: () -> Long = System::currentTimeMillis,
) : WeatherApi {
    /** @property conditions one for each day, the first one is also the current one */
    private class Sample(
        val place: GeoPlace,
        val zip: String,
        val utcOffsetHours: Double,
        val celsius: Double,
        val conditions: List<Condition>,
    )

    private val clear = Condition(800, "clear sky", "01d")
    private val fewClouds = Condition(801, "few clouds", "02d")
    private val overcast = Condition(804, "overcast clouds", "04d")
    private val rain = Condition(501, "moderate rain", "10d")
    private val showers = Condition(521, "shower rain", "09d")
    private val storm = Condition(211, "thunderstorm", "11d")
    private val snow = Condition(601, "snow", "13d")
    private val mist = Condition(701, "mist", "50d")

    private val samples = listOf(
        Sample(
            GeoPlace("Sydney", -33.8698, 151.2083, "AU", "New South Wales"), "2000,AU", 10.0, 21.0,
            listOf(clear, fewClouds, rain, storm, clear, clear),
        ),
        Sample(
            GeoPlace("Melbourne", -37.8142, 144.9632, "AU", "Victoria"), "3000,AU", 10.0, 16.0,
            listOf(showers, overcast, fewClouds, clear, rain, rain),
        ),
        Sample(
            GeoPlace("London", 51.5073, -0.1276, "GB", "England"), "E14,GB", 0.0, 11.0,
            listOf(overcast, rain, mist, showers, fewClouds, rain),
        ),
        Sample(
            GeoPlace("New York", 40.7127, -74.0060, "US", "New York"), "10001,US", -5.0, 1.0,
            listOf(snow, snow, overcast, clear, fewClouds, clear),
        ),
        Sample(
            GeoPlace("Mumbai", 19.0785, 72.8782, "IN", "Maharashtra"), "400001,IN", 5.5, 31.0,
            listOf(mist, clear, clear, fewClouds, storm, rain),
        ),
    )

    override suspend fun current(latitude: Double, longitude: Double): Entry {
        delay(ANSWER_DELAY)
        val sample = nearest(latitude, longitude)
        return Entry(now() / 1000, Main(sample.celsius), listOf(sample.conditions.first()))
    }

    override suspend fun forecast(latitude: Double, longitude: Double): Forecast {
        delay(ANSWER_DELAY)
        val sample = nearest(latitude, longitude)
        val firstStep = (now() / 1000 / STEP + 1) * STEP
        val offset = (sample.utcOffsetHours * 60 * 60).toInt()
        val today = (now() / 1000 + offset) / DAY
        val entries = List(40) { step ->
            val time = firstStep + step * STEP
            val dayIndex = ((time + offset) / DAY - today).toInt()
            val hour = (time + offset) % DAY / 3600.0
            // Warmest at three in the afternoon, eight degrees colder twelve hours from that.
            val fromWarmest = abs(hour - 15).let { minOf(it, 24 - it) }
            Entry(
                time,
                Main(sample.celsius + dayIndex % 3 - fromWarmest * 8 / 12),
                listOf(sample.conditions[dayIndex]),
            )
        }
        return Forecast(entries, City(offset))
    }

    override suspend fun findByName(name: String): List<GeoPlace> {
        delay(ANSWER_DELAY)
        val wanted = name.substringBefore(',')
        return samples.map { it.place }.filter { it.name.startsWith(wanted, ignoreCase = true) }
    }

    override suspend fun findByZip(zip: String): GeoPlace {
        delay(ANSWER_DELAY)
        return samples.find { it.zip.equals(zip, ignoreCase = true) }?.place
            ?: throw WeatherException(Problem.UNKNOWN_PLACE)
    }

    override suspend fun findByCoordinates(latitude: Double, longitude: Double): List<GeoPlace> {
        delay(ANSWER_DELAY)
        return listOf(nearest(latitude, longitude).place)
    }

    private fun nearest(latitude: Double, longitude: Double): Sample = samples.minBy {
        abs(it.place.latitude - latitude) + abs(it.place.longitude - longitude)
    }

    private companion object {
        const val STEP = 3 * 60 * 60L
        const val DAY = 24 * 60 * 60L

        /** Long enough to see that something is loading. */
        const val ANSWER_DELAY = 400L
    }
}
