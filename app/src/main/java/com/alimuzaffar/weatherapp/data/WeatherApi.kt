package com.alimuzaffar.weatherapp.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The OpenWeather calls the app needs. Every function throws a [WeatherException] when it fails. */
interface WeatherApi {
    suspend fun current(latitude: Double, longitude: Double): Entry

    /** Five days in steps of three hours. */
    suspend fun forecast(latitude: Double, longitude: Double): Forecast

    suspend fun findByName(name: String): List<GeoPlace>
    suspend fun findByZip(zip: String): GeoPlace
    suspend fun findByCoordinates(latitude: Double, longitude: Double): List<GeoPlace>
}

// Only the fields the app shows are declared, so a missing "rain" or "visibility" cannot matter.

@Serializable
data class Forecast(val list: List<Entry>, val city: City = City())

/** The weather at one moment, used by both the current weather and the forecast. */
@Serializable
data class Entry(
    @SerialName("dt") val time: Long,
    val main: Main,
    @SerialName("weather") val conditions: List<Condition> = emptyList(),
)

@Serializable
data class Main(@SerialName("temp") val celsius: Double)

@Serializable
data class Condition(val id: Int, val description: String, val icon: String)

@Serializable
data class City(@SerialName("timezone") val utcOffsetSeconds: Int = 0)

@Serializable
data class GeoPlace(
    val name: String,
    @SerialName("lat") val latitude: Double,
    @SerialName("lon") val longitude: Double,
    val country: String = "",
    val state: String = "",
    @SerialName("local_names") val localNames: Map<String, String> = emptyMap(),
)
