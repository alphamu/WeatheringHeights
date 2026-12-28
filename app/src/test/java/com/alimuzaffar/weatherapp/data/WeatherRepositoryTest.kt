package com.alimuzaffar.weatherapp.data

import android.content.Context
import com.alimuzaffar.weatherapp.FakeWeatherApi
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class WeatherRepositoryTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val api = FakeWeatherApi()
    private val database = PlacesDatabase(context)
    private val settings = Settings(context)
    private var now = 1_000_000L
    private val repository = WeatherRepository(
        api, database, settings, { now }, Dispatchers.Unconfined,
    )
    private val defaultLocale = Locale.getDefault()

    @After
    fun restoreLocale() = Locale.setDefault(defaultLocale)

    @Test
    fun `asks for a place only once in ten minutes`() = runBlocking {
        val sydney = repository.choose(repository.search("Sydney").single())
        api.calls.clear()
        listOf(async { repository.refresh(sydney) }, async { repository.refresh(sydney) }).awaitAll()
        now += 9 * 60_000
        repository.refresh(sydney)
        assertEquals(listOf("current -33.87 151.21", "forecast -33.87 151.21"), api.calls)
        now += 60_000
        assertEquals(now, repository.refresh(sydney).fetchedAt)
        assertEquals(4, api.calls.size)
    }

    @Test
    fun `a failed refresh keeps the last weather`() = runBlocking {
        val sydney = repository.choose(repository.search("Sydney").single())
        val weather = repository.refresh(sydney)
        now += 60 * 60_000
        api.problem = Problem.OFFLINE
        val e = assertThrows(WeatherException::class.java) {
            runBlocking { repository.refresh(sydney) }
        }
        assertEquals(Problem.OFFLINE, e.problem)
        assertEquals(weather, repository.lastKnown(sydney))
        assertTrue(settings.hasUpdateFailed)
        api.problem = null
        repository.refresh(sydney)
        assertFalse(settings.hasUpdateFailed)
    }

    @Test
    fun `places of version 2 are looked up by name, once`() = runBlocking {
        val old = database.use(Place("Perth", "AU"), 1)
        repository.refresh(old)
        assertEquals("name Perth,AU", api.calls.first())
        assertEquals(-31.95, database.find(old.id)?.latitude)
        val unknown = database.use(Place("Atlantis", "XX"), 1)
        val e = assertThrows(WeatherException::class.java) {
            runBlocking { repository.refresh(unknown) }
        }
        assertEquals(Problem.UNKNOWN_PLACE, e.problem)
    }

    @Test
    fun `the search understands names, zip codes and coordinates`() = runBlocking {
        Locale.setDefault(Locale("en", "AU"))
        repository.search("sydney , AU")
        repository.search("2000")
        repository.search("2000, AU")
        repository.search("-33.9, 151.2")
        assertEquals(
            listOf("name sydney,AU", "zip 2000,AU", "zip 2000,AU", "coordinates -33.9 151.2"),
            api.calls,
        )
    }

    @Test
    fun `what is not a zip code may be a name`() {
        val e = assertThrows(WeatherException::class.java) {
            runBlocking { repository.search("100 Mile House, CA") }
        }
        assertEquals(Problem.NO_RESULTS, e.problem)
        assertEquals(listOf("zip 100 Mile House,CA", "name 100 Mile House,CA"), api.calls)
    }

    @Test
    fun `coordinates without a town are named after themselves`() = runBlocking {
        val ocean = repository.search("0.5, -140").single()
        assertEquals("0.500, -140.000", ocean.name)
        assertEquals(0.5, ocean.latitude)
    }
}
