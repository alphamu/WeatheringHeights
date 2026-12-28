package com.alimuzaffar.weatherapp

import android.content.Context
import com.alimuzaffar.weatherapp.data.OpenWeatherApi
import com.alimuzaffar.weatherapp.data.WeatherApi

fun createWeatherApi(context: Context): WeatherApi = OpenWeatherApi(
    key = BuildConfig.OPENWEATHER_API_KEY,
    language = context.getString(R.string.openweather_language),
)
