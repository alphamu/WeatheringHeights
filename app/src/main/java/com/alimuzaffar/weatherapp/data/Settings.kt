package com.alimuzaffar.weatherapp.data

import android.content.Context
import androidx.core.content.edit

/** The file name and the first two keys are those of version 2, so its settings carry over. */
class Settings(context: Context) {
    private val preferences =
        context.getSharedPreferences("default_settings", Context.MODE_PRIVATE)

    var isFahrenheit: Boolean
        get() = preferences.getBoolean("IS_FAHRENHEIT", false)
        set(value) = preferences.edit { putBoolean("IS_FAHRENHEIT", value) }

    /** [Place.id], or 0 if none was chosen yet. */
    var currentPlaceId: Long
        get() = preferences.getLong("CURRENT_LOCATION_ID", 0)
        set(value) = preferences.edit { putLong("CURRENT_LOCATION_ID", value) }

    /** Whether the last try to load the weather failed. The widgets show it until one works. */
    var hasUpdateFailed: Boolean
        get() = preferences.getBoolean("HAS_UPDATE_FAILED", false)
        set(value) = preferences.edit { putBoolean("HAS_UPDATE_FAILED", value) }

    /** The switch this demo is about. */
    var isAccessible: Boolean
        get() = preferences.getBoolean("IS_ACCESSIBLE", true)
        set(value) = preferences.edit { putBoolean("IS_ACCESSIBLE", value) }

    /** Whether the user has ever allowed or refused the location permission. */
    var isLocationAnswered: Boolean
        get() = preferences.getBoolean("IS_LOCATION_ANSWERED", false)
        set(value) = preferences.edit { putBoolean("IS_LOCATION_ANSWERED", value) }
}
