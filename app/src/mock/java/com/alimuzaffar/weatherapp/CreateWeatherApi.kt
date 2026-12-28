package com.alimuzaffar.weatherapp

import android.content.Context
import com.alimuzaffar.weatherapp.data.WeatherApi

@Suppress("UNUSED_PARAMETER")
fun createWeatherApi(context: Context): WeatherApi = SampleWeatherApi()
