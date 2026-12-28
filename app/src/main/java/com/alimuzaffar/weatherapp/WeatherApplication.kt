package com.alimuzaffar.weatherapp

import android.app.Application
import com.alimuzaffar.weatherapp.data.PlacesDatabase
import com.alimuzaffar.weatherapp.data.Settings
import com.alimuzaffar.weatherapp.data.WeatherRepository

/** Holds what the app and the home screen widgets share. */
class WeatherApplication : Application() {
    val settings by lazy { Settings(this) }
    val repository by lazy {
        WeatherRepository(createWeatherApi(this), PlacesDatabase(this), settings)
    }
}
