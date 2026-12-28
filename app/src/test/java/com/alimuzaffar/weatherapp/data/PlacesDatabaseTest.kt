package com.alimuzaffar.weatherapp.data

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class PlacesDatabaseTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val sydney = Place("Sydney", "AU", "New South Wales", -33.87, 151.21)
    private val perth = Place("Perth", "AU", "Western Australia", -31.95, 115.86)

    @Test
    fun `places and settings of version 2 are kept`() {
        // As WeatherAppDbHelper and AppSettings of the tag manual-final did it.
        context.openOrCreateDatabase("weather.db", Context.MODE_PRIVATE, null).use { old ->
            old.execSQL(
                "CREATE TABLE locations (location_id INTEGER PRIMARY KEY," +
                    "last_update INTEGER,location_name TEXT NOT NULL )",
            )
            old.execSQL("INSERT INTO locations VALUES (2147714, 1500000000, 'Sydney, AU')")
            old.execSQL("INSERT INTO locations VALUES (5128581, 1500000001, 'New York')")
            old.version = 2
        }
        context.getSharedPreferences("default_settings", Context.MODE_PRIVATE).edit()
            .putLong("CURRENT_LOCATION_ID", 2147714).putBoolean("IS_FAHRENHEIT", true).commit()

        val database = PlacesDatabase(context)
        val settings = Settings(context)
        assertEquals(
            listOf(Place("New York", id = 5128581), Place("Sydney", "AU", id = 2147714)),
            database.recent(),
        )
        assertEquals("Sydney", database.find(settings.currentPlaceId)?.name)
        assertTrue(settings.isFahrenheit)
        assertTrue(settings.isAccessible)
        // Searching for it again completes the old place instead of adding a second one.
        assertEquals(2147714, database.use(sydney, 1600000000000).id)
        assertEquals(2, database.recent().size)
    }

    @Test
    fun `the place used last comes first, once`() {
        val database = PlacesDatabase(context)
        database.use(sydney, 1)
        database.use(perth, 2)
        assertEquals(listOf("Perth", "Sydney"), database.recent().map { it.name })
        database.use(sydney, 3)
        assertEquals(listOf("Sydney", "Perth"), database.recent().map { it.name })
        database.use(sydney.copy(state = "Nova Scotia", country = "CA"), 4)
        assertEquals(3, database.recent().size)
    }

    @Test
    fun `deleting can be undone until the purge`() {
        val database = PlacesDatabase(context)
        val saved = database.use(sydney, 1)
        val current = database.use(perth, 2)
        database.setWeather(saved.id, "{}")
        database.setDeleted(saved.id, true)
        assertEquals(listOf(current), database.recent())
        database.setDeleted(saved.id, false)
        assertEquals(listOf(current, saved), database.recent())
        assertEquals("{}", database.weather(saved.id))

        database.setDeleted(saved.id, true)
        database.setDeleted(current.id, true)
        database.purge(current.id)
        assertNull(database.find(saved.id))
        assertNotNull(database.find(current.id))
    }
}
