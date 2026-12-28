package com.alimuzaffar.weatherapp.data

import java.util.Locale
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** Finds places and loads their weather. Functions throw a [WeatherException] when they fail. */
class WeatherRepository(
    private val api: WeatherApi,
    private val database: PlacesDatabase,
    private val settings: Settings,
    private val now: () -> Long = System::currentTimeMillis,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    // The app and the widgets may ask at the same time, the second one then gets the saved answer.
    private val refreshing = Mutex()

    suspend fun recent(): List<Place> = withContext(io) { database.recent() }

    suspend fun delete(place: Place) = withContext(io) { database.setDeleted(place.id, true) }

    suspend fun undoDelete(place: Place) = withContext(io) { database.setDeleted(place.id, false) }

    suspend fun purgeDeleted() = withContext(io) { database.purge(settings.currentPlaceId) }

    /** The place chosen last, null if there is none. */
    suspend fun current(): Place? = withContext(io) { database.find(settings.currentPlaceId) }

    suspend fun choose(place: Place): Place = withContext(io) {
        database.use(place, now()).also {
            settings.currentPlaceId = it.id
            settings.hasUpdateFailed = false
        }
    }

    /** Finds places by name, zip code or "latitude, longitude". */
    suspend fun search(text: String): List<Place> {
        val query = text.trim()
        parseCoordinates(query)?.let { (latitude, longitude) ->
            return listOf(placeAt(latitude, longitude))
        }
        val places = findByZip(query) ?: api.findByName(query.replace(COMMA, ","))
        return places.map { it.toPlace() }
            .distinctBy { Triple(it.name, it.state, it.country) }
            .ifEmpty { throw WeatherException(Problem.NO_RESULTS) }
    }

    suspend fun placeAt(latitude: Double, longitude: Double): Place {
        val nearest = api.findByCoordinates(latitude, longitude).firstOrNull()?.toPlace()
            // Nobody lives in the middle of the ocean, but it has weather.
            ?: Place(String.format(Locale.ROOT, "%.3f, %.3f", latitude, longitude))
        return nearest.copy(latitude = latitude, longitude = longitude)
    }

    /** The last weather that was loaded for [place], however old. */
    suspend fun lastKnown(place: Place): Weather? = withContext(io) {
        database.weather(place.id)?.let { Json.decodeFromString<Weather>(it) }
    }

    fun isFresh(weather: Weather): Boolean = now() - weather.fetchedAt in 0..<MAX_AGE

    /** Loads the weather, unless it was already loaded within the last ten minutes. */
    suspend fun refresh(place: Place): Weather = refreshing.withLock {
        try {
            val weather = lastKnown(place)?.takeIf(::isFresh) ?: load(place)
            settings.hasUpdateFailed = false
            weather
        } catch (e: WeatherException) {
            settings.hasUpdateFailed = true
            throw e
        }
    }

    private suspend fun load(place: Place): Weather {
        val (latitude, longitude) = coordinatesOf(place)
        val weather = coroutineScope {
            val current = async { api.current(latitude, longitude) }
            val forecast = async { api.forecast(latitude, longitude) }
            weatherOf(current.await(), forecast.await(), now())
        }
        withContext(io) { database.setWeather(place.id, Json.encodeToString(weather)) }
        return weather
    }

    private suspend fun coordinatesOf(place: Place): Pair<Double, Double> {
        if (place.latitude != null && place.longitude != null) {
            return place.latitude to place.longitude
        }
        val query = listOf(place.name, place.country).filter { it.isNotEmpty() }.joinToString(",")
        val found = api.findByName(query).firstOrNull()
            ?: throw WeatherException(Problem.UNKNOWN_PLACE)
        withContext(io) { database.setCoordinates(place.id, found.latitude, found.longitude) }
        return found.latitude to found.longitude
    }

    /** Null if [text] does not look like a zip code or is not one. */
    private suspend fun findByZip(text: String): List<GeoPlace>? {
        val (zip, country) = ZIP.matchEntire(text)?.destructured ?: return null
        val query = "$zip,${country.ifEmpty { Locale.getDefault().country }}".trimEnd(',')
        return try {
            listOf(api.findByZip(query))
        } catch (e: WeatherException) {
            if (e.problem == Problem.UNKNOWN_PLACE) null else throw e
        }
    }

    private fun GeoPlace.toPlace() = Place(
        name = localNames[Locale.getDefault().language] ?: name,
        country = country,
        state = state,
        latitude = latitude,
        longitude = longitude,
    )

    private companion object {
        /** OpenWeather asks for at most one call per place in ten minutes. */
        val MAX_AGE = 10.minutes.inWholeMilliseconds

        val COMMA = Regex("""\s*,\s*""")

        /** Letters, digits, spaces and dashes with at least one digit, then maybe a country code. */
        val ZIP = Regex("""(?=[^,]*\d)([\p{Alnum} -]+?)\s*(?:,\s*(\p{Alpha}{2}))?""")
    }
}

private val COORDINATES = Regex("""([+-]?\d+(?:\.\d+)?)\s*,\s*([+-]?\d+(?:\.\d+)?)""")

/** Reads "latitude, longitude". Null if [text] is something else, an exception if out of range. */
fun parseCoordinates(text: String): Pair<Double, Double>? {
    val (latitude, longitude) =
        COORDINATES.matchEntire(text.trim())?.destructured?.toList()?.map { it.toDouble() }
            ?: return null
    if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) {
        throw WeatherException(Problem.INVALID_COORDINATES)
    }
    return latitude to longitude
}
