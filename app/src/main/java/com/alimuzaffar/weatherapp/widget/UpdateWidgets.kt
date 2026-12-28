package com.alimuzaffar.weatherapp.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.ColorInt
import com.alimuzaffar.weatherapp.R
import com.alimuzaffar.weatherapp.WeatherApplication
import com.alimuzaffar.weatherapp.activity.MainActivity
import com.alimuzaffar.weatherapp.data.Day
import com.alimuzaffar.weatherapp.data.Place
import com.alimuzaffar.weatherapp.data.Weather
import com.alimuzaffar.weatherapp.ui.accessibility.widgetLabel
import com.alimuzaffar.weatherapp.ui.clockTime
import com.alimuzaffar.weatherapp.ui.degrees
import com.alimuzaffar.weatherapp.ui.label
import com.alimuzaffar.weatherapp.ui.shortName
import com.alimuzaffar.weatherapp.ui.temperature
import com.alimuzaffar.weatherapp.ui.weatherIcon

/** What all widgets show. Without a [place] nothing was chosen, without [weather] it is missing. */
data class WidgetState(
    val place: Place?,
    val weather: Weather?,
    val hasFailed: Boolean,
    val isFahrenheit: Boolean,
    val isAccessible: Boolean,
)

/** Shows the last known weather in all widgets on the home screen. */
suspend fun updateWidgets(context: Context) {
    if (!hasWidgets(context)) return
    val app = context.applicationContext as WeatherApplication
    val place = app.repository.current()
    val state = WidgetState(
        place = place,
        weather = place?.let { app.repository.lastKnown(it) },
        hasFailed = app.settings.hasUpdateFailed,
        isFahrenheit = app.settings.isFahrenheit,
        isAccessible = app.settings.isAccessible,
    )
    val manager = AppWidgetManager.getInstance(context)
    for (provider in WIDGET_PROVIDERS) {
        for (id in manager.widgetsOf(context, provider)) {
            // Launchers that do not tell the height get everything.
            val height =
                manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
            val hasRoomForDays = height == 0 || height >= MIN_HEIGHT_FOR_DAYS
            manager.updateAppWidget(
                id,
                widgetViews(context, state, provider.textColor, hasRoomForDays),
            )
        }
    }
}

fun hasWidgets(context: Context): Boolean {
    val manager = AppWidgetManager.getInstance(context)
    return WIDGET_PROVIDERS.any { manager.widgetsOf(context, it).isNotEmpty() }
}

private fun AppWidgetManager.widgetsOf(context: Context, provider: WidgetUpdateProvider) =
    getAppWidgetIds(ComponentName(context, provider.javaClass))

fun widgetViews(
    context: Context,
    state: WidgetState,
    @ColorInt textColor: Int,
    hasRoomForDays: Boolean,
): RemoteViews {
    val resources = context.resources
    val views = RemoteViews(context.packageName, R.layout.widget_weather)
    val place = state.place
    val weather = state.weather
    if (place != null && weather != null) {
        val temperature = resources.temperature(weather.celsius, state.isFahrenheit)
        views.setTextViewText(
            R.id.temp_city,
            context.getString(R.string.temp_in_city, temperature, place.label),
        )
        views.setTextViewText(R.id.today_forecast, conditionText(context, weather, state.hasFailed))
        views.setImageViewResource(R.id.temp_city_icon, weatherIcon(weather.icon))
        views.removeAllViews(R.id.days)
        if (hasRoomForDays) {
            weather.days.forEach { day ->
                views.addView(R.id.days, dayViews(context, day, state.isFahrenheit, textColor))
            }
        }
    } else {
        val message = when {
            place == null -> R.string.widget_no_place
            state.hasFailed -> R.string.widget_failed
            else -> R.string.widget_loading
        }
        views.setTextViewText(R.id.temp_city, place?.label ?: context.getString(R.string.app_name))
        views.setTextViewText(R.id.today_forecast, context.getString(message))
    }
    views.setViewVisibility(
        R.id.temp_city_icon,
        if (weather == null) View.GONE else View.VISIBLE,
    )
    views.setTextColor(R.id.temp_city, textColor)
    views.setTextColor(R.id.today_forecast, textColor)
    views.setContentDescription(
        R.id.layout_container,
        resources.widgetLabel(state, hasRoomForDays),
    )
    val openApp = Intent(context, MainActivity::class.java)
    views.setOnClickPendingIntent(
        R.id.layout_container,
        PendingIntent.getActivity(context, 0, openApp, PendingIntent.FLAG_IMMUTABLE),
    )
    return views
}

private fun dayViews(
    context: Context,
    day: Day,
    isFahrenheit: Boolean,
    @ColorInt textColor: Int,
) = RemoteViews(context.packageName, R.layout.widget_day).apply {
    val resources = context.resources
    setTextViewText(R.id.day, day.shortName)
    setImageViewResource(R.id.day_icon, weatherIcon(day.icon))
    setTextViewText(R.id.day_min, resources.degrees(day.lowCelsius, isFahrenheit))
    setTextViewText(R.id.day_max, resources.degrees(day.highCelsius, isFahrenheit))
    listOf(R.id.day, R.id.day_min, R.id.day_max).forEach { setTextColor(it, textColor) }
}

/** With the time of the weather, because a widget may show it long after that. */
private fun conditionText(context: Context, weather: Weather, hasFailed: Boolean): String {
    val time = clockTime(weather.fetchedAt)
    return if (hasFailed) {
        context.getString(R.string.widget_outdated, time)
    } else {
        val condition = weather.description.replaceFirstChar { it.titlecase() }
        context.getString(R.string.widget_condition, condition, time)
    }
}

private const val MIN_HEIGHT_FOR_DAYS = 150
