package com.alimuzaffar.weatherapp.data

import kotlinx.serialization.Serializable

/**
 * @property country two letter code, empty if unknown
 * @property latitude null for places saved by version 2 of the app, which only knew their names
 */
data class Place(
    val name: String,
    val country: String = "",
    val state: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val id: Long = 0,
)

/** The weather in one place. Temperatures are always in celsius, the UI converts them. */
@Serializable
data class Weather(
    val celsius: Double,
    val description: String,
    val icon: String,
    val days: List<Day>,
    val fetchedAt: Long,
)

/** @property epochDay days since 1 January 1970 in the time zone of the place */
@Serializable
data class Day(
    val epochDay: Long,
    val lowCelsius: Double,
    val highCelsius: Double,
    val description: String,
    val icon: String,
)

private const val DAY_SECONDS = 24 * 60 * 60L

fun weatherOf(current: Entry, forecast: Forecast, fetchedAt: Long): Weather {
    val now = current.conditions.firstOrNull() ?: throw WeatherException(Problem.BAD_ANSWER)
    if (forecast.list.isEmpty()) throw WeatherException(Problem.BAD_ANSWER)
    // The current weather counts too: late in the evening the forecast has nothing left for today.
    val days = daysOf(listOf(current) + forecast.list, forecast.city.utcOffsetSeconds)
    return Weather(current.main.celsius, now.description, now.icon, days, fetchedAt)
}

/** Sums up three-hour steps as the next [count] days, as the days are where the place is. */
fun daysOf(entries: List<Entry>, utcOffsetSeconds: Int, count: Int = 5): List<Day> =
    entries.filter { it.conditions.isNotEmpty() }
        .groupBy { Math.floorDiv(it.time + utcOffsetSeconds, DAY_SECONDS) }
        .toSortedMap()
        .map { (epochDay, steps) ->
            val condition = mostFrequent(steps.map { it.conditions.first() })
            Day(
                epochDay = epochDay,
                lowCelsius = steps.minOf { it.main.celsius },
                highCelsius = steps.maxOf { it.main.celsius },
                description = condition.description,
                // Icons are named like 10d and 10n for day and night.
                icon = condition.icon.replace('n', 'd'),
            )
        }
        .take(count)

/** If two are equally frequent, the lower id wins: thunderstorms are 2xx, rain 5xx, clouds 80x. */
private fun mostFrequent(conditions: List<Condition>): Condition =
    conditions.groupBy { it.id }.values
        .sortedBy { it.first().id }
        .maxBy { it.size }
        .first()
