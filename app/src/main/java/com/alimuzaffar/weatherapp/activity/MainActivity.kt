package com.alimuzaffar.weatherapp.activity

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.alimuzaffar.weatherapp.ui.WeatherApp
import com.alimuzaffar.weatherapp.ui.WeatherViewModel

class MainActivity : ComponentActivity() {
    private val model: WeatherViewModel by viewModels { WeatherViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The bar behind the status icons is dark in both themes.
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        setContent { WeatherApp(model) }
    }
}
