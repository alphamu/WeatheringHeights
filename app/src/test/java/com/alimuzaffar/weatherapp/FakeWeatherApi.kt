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
import kotlinx.coroutines.delay

val SYDNEY = GeoPlace("Sydney", -33.87, 151.21, "AU", "New South Wales")
val PERTH = GeoPlace("Perth", -31.95, 115.86, "AU", "Western Australia")

/** Knows two cities, fails with [problem] if there is one, and records the calls. */
class FakeWeatherApi : WeatherApi {
    var problem: Problem? = null
    var answerDelay = 0L
    val calls = mutableListOf<String>()

    private suspend fun <T> answer(call: String, value: T): T {
        calls += call
        delay(answerDelay)
        problem?.let { throw WeatherException(it) }
        return value
    }

    override suspend fun current(latitude: Double, longitude: Double) =
        answer("current $latitude $longitude", entry(0, 21.0))

    override suspend fun forecast(latitude: Double, longitude: Double) = answer(
        "forecast $latitude $longitude",
        Forecast(List(40) { entry(it * 3L, 15.0 + it % 8, RAIN) }, City(0)),
    )

    override suspend fun findByName(name: String) = answer(
        "name $name",
        listOf(SYDNEY, PERTH).filter { it.name.startsWith(name.substringBefore(','), true) },
    )

    override suspend fun findByZip(zip: String): GeoPlace {
        answer("zip $zip", Unit)
        return if (zip == "2000,AU") SYDNEY else throw WeatherException(Problem.UNKNOWN_PLACE)
    }

    override suspend fun findByCoordinates(latitude: Double, longitude: Double) =
        answer("coordinates $latitude $longitude", if (latitude < -30) listOf(SYDNEY) else listOf())
}

val CLEAR = Condition(800, "clear sky", "01d")
val RAIN = Condition(500, "light rain", "10n")

/** @param hour hours after 1 January 1970, UTC */
fun entry(hour: Long, celsius: Double, condition: Condition = CLEAR) =
    Entry(hour * 3600, Main(celsius), listOf(condition))
