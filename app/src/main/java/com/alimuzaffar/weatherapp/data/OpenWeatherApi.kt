package com.alimuzaffar.weatherapp.data

import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.coroutines.executeAsync

/**
 * @param language language of the weather descriptions, one of
 *   https://openweathermap.org/current#multi
 */
class OpenWeatherApi(
    private val key: String,
    private val language: String,
    private val baseUrl: HttpUrl = "https://api.openweathermap.org/".toHttpUrl(),
    private val client: OkHttpClient =
        OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).build(),
) : WeatherApi {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    override suspend fun current(latitude: Double, longitude: Double): Entry =
        get("data/2.5/weather", *weatherAt(latitude, longitude))

    override suspend fun forecast(latitude: Double, longitude: Double): Forecast =
        get("data/2.5/forecast", *weatherAt(latitude, longitude))

    override suspend fun findByName(name: String): List<GeoPlace> =
        get("geo/1.0/direct", "q" to name, "limit" to "5")

    override suspend fun findByZip(zip: String): GeoPlace = get("geo/1.0/zip", "zip" to zip)

    override suspend fun findByCoordinates(latitude: Double, longitude: Double): List<GeoPlace> =
        get("geo/1.0/reverse", "lat" to "$latitude", "lon" to "$longitude", "limit" to "1")

    private fun weatherAt(latitude: Double, longitude: Double) = arrayOf(
        "lat" to "$latitude",
        "lon" to "$longitude",
        "units" to "metric",
        "lang" to language,
    )

    private suspend inline fun <reified T> get(path: String, vararg query: Pair<String, String>): T {
        val body = download(path, query)
        return try {
            json.decodeFromString<T>(body)
        } catch (e: SerializationException) {
            throw WeatherException(Problem.BAD_ANSWER, e)
        }
    }

    private suspend fun download(path: String, query: Array<out Pair<String, String>>): String {
        if (key.isBlank()) throw WeatherException(Problem.NO_KEY)
        val url = baseUrl.newBuilder().addPathSegments(path)
        query.forEach { (name, value) -> url.addQueryParameter(name, value) }
        url.addQueryParameter("appid", key)

        try {
            client.newCall(Request(url.build())).executeAsync().use { response ->
                when (response.code) {
                    in 200..299 -> return withContext(Dispatchers.IO) { response.body.string() }
                    401 -> throw WeatherException(Problem.INVALID_KEY)
                    // 400 is the answer to a zip code that cannot be one.
                    400, 404 -> throw WeatherException(Problem.UNKNOWN_PLACE)
                    429 -> throw WeatherException(Problem.TOO_MANY_REQUESTS)
                    else -> throw WeatherException(Problem.SERVER)
                }
            }
        } catch (e: InterruptedIOException) {
            throw WeatherException(Problem.TIMEOUT, e)
        } catch (e: IOException) {
            throw WeatherException(Problem.OFFLINE, e)
        }
    }
}
