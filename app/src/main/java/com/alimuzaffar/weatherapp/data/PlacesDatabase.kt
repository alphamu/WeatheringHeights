package com.alimuzaffar.weatherapp.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.core.content.contentValuesOf

/** The recent places, each with the last weather that was loaded for it. */
class PlacesDatabase(context: Context) : SQLiteOpenHelper(context, "weather.db", null, 3) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE places (
                id INTEGER PRIMARY KEY,
                name TEXT NOT NULL,
                country TEXT NOT NULL,
                state TEXT NOT NULL DEFAULT '',
                latitude REAL,
                longitude REAL,
                used_at INTEGER NOT NULL,
                deleted INTEGER NOT NULL DEFAULT 0,
                weather TEXT
            )
            """.trimIndent(),
        )
    }

    /** Version 2 had an OpenWeather city id and a name like "Sydney, AU" for each place. */
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        onCreate(db)
        if (oldVersion == 2) {
            db.execSQL(
                """
                INSERT INTO places (id, name, country, used_at)
                SELECT location_id,
                    CASE WHEN location_name LIKE '%, __'
                        THEN substr(location_name, 1, length(location_name) - 4)
                        ELSE location_name END,
                    CASE WHEN location_name LIKE '%, __' THEN substr(location_name, -2) ELSE '' END,
                    IFNULL(last_update, 0) * 1000
                FROM locations
                """.trimIndent(),
            )
        }
        db.execSQL("DROP TABLE IF EXISTS locations")
    }

    fun recent(): List<Place> =
        query("deleted = 0 ORDER BY used_at DESC, id DESC") { it.toPlace() }

    fun find(id: Long): Place? = query("id = $id") { it.toPlace() }.firstOrNull()

    /** Puts [place] on top of the recent places and returns it with its id. */
    fun use(place: Place, now: Long): Place {
        val id = place.id.takeIf { it != 0L } ?: query(
            // Places from version 2 have neither a state nor coordinates.
            "name = ? AND country = ? AND (state = ? OR latitude IS NULL)",
            place.name, place.country, place.state,
        ) { it.toPlace().id }.firstOrNull()

        val values = contentValuesOf(
            "name" to place.name,
            "country" to place.country,
            "state" to place.state,
            "latitude" to place.latitude,
            "longitude" to place.longitude,
            "used_at" to now,
            "deleted" to 0,
        )
        if (id != null && update(id, values)) return place.copy(id = id)
        return place.copy(id = writableDatabase.insertOrThrow("places", null, values))
    }

    /** Only marks the place, so that this can be undone. [purge] deletes it for good. */
    fun setDeleted(id: Long, isDeleted: Boolean) {
        update(id, contentValuesOf("deleted" to isDeleted))
    }

    /** Deletes marked places, except the one still shown in the app and the widgets. */
    fun purge(currentPlaceId: Long) {
        writableDatabase.delete("places", "deleted = 1 AND id != $currentPlaceId", null)
    }

    fun setCoordinates(id: Long, latitude: Double, longitude: Double) {
        update(id, contentValuesOf("latitude" to latitude, "longitude" to longitude))
    }

    fun weather(placeId: Long): String? =
        query("id = $placeId") { it.getString(it.getColumnIndexOrThrow("weather")) }.firstOrNull()

    fun setWeather(placeId: Long, weather: String) {
        update(placeId, contentValuesOf("weather" to weather))
    }

    private fun update(id: Long, values: ContentValues): Boolean =
        writableDatabase.update("places", values, "id = $id", null) > 0

    private fun <T : Any> query(
        where: String,
        vararg args: String,
        read: (Cursor) -> T?,
    ): List<T> =
        writableDatabase.rawQuery("SELECT * FROM places WHERE $where", args).use { cursor ->
            buildList { while (cursor.moveToNext()) read(cursor)?.let(::add) }
        }

    private fun Cursor.toPlace(): Place {
        fun text(column: String) = getString(getColumnIndexOrThrow(column))
        fun number(column: String) =
            getColumnIndexOrThrow(column).let { if (isNull(it)) null else getDouble(it) }
        return Place(
            name = text("name"),
            country = text("country"),
            state = text("state"),
            latitude = number("latitude"),
            longitude = number("longitude"),
            id = getLong(getColumnIndexOrThrow("id")),
        )
    }
}
