package com.alimuzaffar.weatherapp.ui

import android.content.Context
import com.alimuzaffar.weatherapp.FakeWeatherApi
import com.alimuzaffar.weatherapp.data.PlacesDatabase
import com.alimuzaffar.weatherapp.data.Problem
import com.alimuzaffar.weatherapp.data.Settings
import com.alimuzaffar.weatherapp.data.WeatherRepository
import com.alimuzaffar.weatherapp.location.DeviceLocation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class WeatherViewModelTest {
    private class FakeLocation : DeviceLocation {
        override var isAllowed = false
        override var isSwitchedOn = true
        var position: Pair<Double, Double>? = -33.9 to 151.2
        override suspend fun find(): Pair<Double, Double>? {
            delay(1000)
            return position
        }
    }

    private val context: Context = RuntimeEnvironment.getApplication()
    private val dispatcher = StandardTestDispatcher()
    private val api = FakeWeatherApi()
    private val location = FakeLocation()
    private var now = 1_000_000L
    private var widgetUpdates = 0
    private lateinit var model: WeatherViewModel

    private val search get() = model.search.value
    private val weather get() = model.weather.value

    @Before
    fun start() = Dispatchers.setMain(dispatcher)

    @After
    fun stop() = Dispatchers.resetMain()

    private fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) {
        createModel()
        advanceUntilIdle()
        body()
    }

    /** Like starting the app, with what is already saved. */
    private fun createModel() {
        val settings = Settings(context)
        val repository =
            WeatherRepository(api, PlacesDatabase(context), settings, { now }, dispatcher)
        model = WeatherViewModel(repository, settings, location) { widgetUpdates++ }
    }

    private fun TestScope.chooseSydney() {
        model.openSearch()
        model.searchNow("Sydney")
        advanceUntilIdle()
        model.choose(search.results.single())
        advanceUntilIdle()
    }

    // Weather

    @Test
    fun `the place chosen last is loaded at start`() = test {
        assertNull(weather.place)
        assertFalse(weather.isLoading)
        chooseSydney()
        assertFalse(search.isOpen)
        assertEquals("Sydney", weather.place?.name)
        assertEquals(1, widgetUpdates)

        createModel()
        assertTrue(weather.isLoading)
        advanceUntilIdle()
        assertEquals("Sydney", weather.place?.name)
        assertEquals(21.0, weather.weather!!.celsius, 0.0)
    }

    @Test
    fun `old weather stays when a refresh fails, and trying again helps`() = test {
        chooseSydney()
        now += 60 * 60_000
        api.problem = Problem.OFFLINE
        model.onResume()
        advanceUntilIdle()
        assertEquals(Problem.OFFLINE, weather.problem)
        assertEquals(1_000_000L, weather.weather?.fetchedAt)

        api.problem = null
        model.refresh()
        advanceUntilIdle()
        assertNull(weather.problem)
        assertEquals(now, weather.weather?.fetchedAt)
    }

    @Test
    fun `units and accessibility are saved and need no new weather`() = test {
        chooseSydney()
        api.calls.clear()
        model.setFahrenheit(true)
        model.setAccessible(false)
        advanceUntilIdle()
        assertEquals(3, widgetUpdates)
        createModel()
        assertTrue(weather.isFahrenheit)
        assertFalse(weather.isAccessible)
        advanceUntilIdle()
        assertEquals(emptyList<String>(), api.calls)
    }

    // Search

    @Test
    fun `typing is searched after a pause`() = test {
        model.openSearch()
        for (text in listOf("S", "Sy", "Syd", "Sydn")) {
            model.onQueryChange(text)
            advanceTimeBy(100)
        }
        assertEquals(emptyList<String>(), api.calls)
        advanceUntilIdle()
        assertEquals(listOf("name Sydn"), api.calls)
        assertEquals("Sydney", search.results.single().name)
        assertFalse(search.isSearching)
    }

    @Test
    fun `the answer to an outdated search is dropped`() = test {
        api.answerDelay = 1000
        model.openSearch()
        model.onQueryChange("Sydney")
        advanceTimeBy(1000)
        assertEquals(listOf("name Sydney"), api.calls)
        model.onQueryChange("Perth")
        advanceTimeBy(1000)
        runCurrent()
        assertTrue(search.results.isEmpty())
        advanceUntilIdle()
        assertEquals("Perth", search.results.single().name)
        model.onQueryChange("")
        assertTrue(search.results.isEmpty())
    }

    @Test
    fun `problems of a search are shown until the next one`() = test {
        model.openSearch()
        val problems = mapOf(
            "Atlantis" to Problem.NO_RESULTS,
            "95, 200" to Problem.INVALID_COORDINATES,
        )
        for ((text, problem) in problems) {
            model.onQueryChange(text)
            advanceUntilIdle()
            assertEquals(problem, search.problem)
        }
        api.problem = Problem.TIMEOUT
        model.onQueryChange("Perth")
        advanceUntilIdle()
        assertEquals(Problem.TIMEOUT, search.problem)
        api.problem = null
        model.retrySearch()
        assertNull(search.problem)
        advanceUntilIdle()
        assertEquals("Perth", search.results.single().name)
    }

    @Test
    fun `a deleted place can be brought back`() = test {
        chooseSydney()
        model.openSearch()
        advanceUntilIdle()
        val sydney = search.recent.single()
        model.delete(sydney)
        advanceUntilIdle()
        assertTrue(search.recent.isEmpty())
        assertEquals(sydney, search.deleted)
        model.undoDelete()
        advanceUntilIdle()
        assertEquals(listOf(sydney), search.recent)
        assertNull(search.deleted)
    }

    // Location

    @Test
    fun `the permission is asked for once, however often the button is tapped`() = test {
        model.openSearch()
        model.useMyLocation(shouldExplain = false)
        assertEquals(PermissionStep.ASK, search.permissionStep)
        model.onPermissionDialogOpened()
        model.useMyLocation(shouldExplain = false)
        assertEquals(PermissionStep.WAIT, search.permissionStep)
        location.isAllowed = true
        model.onPermissionAnswer(isGranted = true, shouldExplain = false)
        assertTrue(search.isLocating)
        model.useMyLocation(shouldExplain = false)
        advanceUntilIdle()
        assertEquals("Sydney", weather.place?.name)
        assertEquals(1, api.calls.count { it.startsWith("coordinates") })
        assertFalse(search.isOpen)
    }

    @Test
    fun `after a refusal the app explains first, after two it is blocked`() = test {
        model.openSearch()
        model.useMyLocation(shouldExplain = false)
        model.onPermissionAnswer(isGranted = false, shouldExplain = true)
        assertEquals(Problem.LOCATION_DENIED, search.problem)

        model.useMyLocation(shouldExplain = true)
        assertEquals(PermissionStep.EXPLAIN, search.permissionStep)
        model.doNotAskForPermission()
        assertEquals(PermissionStep.NONE, search.permissionStep)

        model.useMyLocation(shouldExplain = true)
        model.askForPermission()
        model.onPermissionAnswer(isGranted = false, shouldExplain = false)
        assertEquals(Problem.LOCATION_BLOCKED, search.problem)

        // Still so after a restart, and the search still works.
        createModel()
        model.openSearch()
        model.useMyLocation(shouldExplain = false)
        model.onPermissionAnswer(isGranted = false, shouldExplain = false)
        assertEquals(Problem.LOCATION_BLOCKED, search.problem)
        model.searchNow("Perth")
        advanceUntilIdle()
        assertEquals("Perth", search.results.single().name)
    }

    @Test
    fun `a dismissed dialog is not a refusal for good`() = test {
        model.openSearch()
        repeat(2) {
            model.useMyLocation(shouldExplain = false)
            model.onPermissionAnswer(isGranted = false, shouldExplain = false)
            assertEquals(Problem.LOCATION_DENIED, search.problem)
        }
    }

    @Test
    fun `a permission that was taken back in the settings is blocked`() = test {
        model.onPermissionAnswer(isGranted = true, shouldExplain = false)
        advanceUntilIdle()
        model.openSearch()
        model.useMyLocation(shouldExplain = false)
        model.onPermissionAnswer(isGranted = false, shouldExplain = false)
        assertEquals(Problem.LOCATION_BLOCKED, search.problem)
    }

    @Test
    fun `coming back from the settings with the permission continues`() = test {
        Settings(context).isLocationAnswered = true
        model.openSearch()
        model.useMyLocation(shouldExplain = false)
        model.onPermissionAnswer(isGranted = false, shouldExplain = false)
        model.onResume()
        assertEquals(Problem.LOCATION_BLOCKED, search.problem)
        location.isAllowed = true
        model.onResume()
        assertTrue(search.isLocating)
        advanceUntilIdle()
        assertNotNull(weather.weather)
    }

    @Test
    fun `location switched off, then on`() = test {
        location.isAllowed = true
        location.isSwitchedOn = false
        model.openSearch()
        model.useMyLocation(shouldExplain = false)
        assertEquals(Problem.LOCATION_OFF, search.problem)
        location.isSwitchedOn = true
        model.onResume()
        advanceUntilIdle()
        assertEquals("Sydney", weather.place?.name)
    }

    @Test
    fun `no position found, then found`() = test {
        location.isAllowed = true
        location.position = null
        model.openSearch()
        model.useMyLocation(shouldExplain = false)
        advanceUntilIdle()
        assertEquals(Problem.LOCATION_NOT_FOUND, search.problem)
        assertFalse(search.isLocating)
        location.position = -33.9 to 151.2
        model.retrySearch()
        advanceUntilIdle()
        assertEquals("Sydney", weather.place?.name)
    }

    @Test
    fun `an answer after the process was restarted is not lost`() = test {
        model.onPermissionAnswer(isGranted = false, shouldExplain = true)
        assertTrue(search.isOpen)
        assertEquals(Problem.LOCATION_DENIED, search.problem)
    }
}
