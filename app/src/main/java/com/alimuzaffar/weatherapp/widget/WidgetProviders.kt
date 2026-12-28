package com.alimuzaffar.weatherapp.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.annotation.ColorInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/*
 * The four widgets show the same thing in two sizes and with two text colors. Their class names
 * must stay as they are: widgets that are already on a home screen are tied to them.
 */

/** Small, white text. */
open class WidgetUpdateProvider : AppWidgetProvider() {
    @get:ColorInt
    open val textColor = Color.WHITE

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        WidgetWorker.schedule(context)
        update(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
        options: Bundle,
    ) = update(context)

    override fun onDisabled(context: Context) {
        if (!hasWidgets(context)) WidgetWorker.cancel(context)
    }

    /** Shows what is already known, the [WidgetWorker] loads what is new. */
    private fun update(context: Context) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                updateWidgets(context)
            } finally {
                pending.finish()
            }
        }
    }
}

/** Small, black text. */
class WidgetDarkUpdateProvider : WidgetUpdateProvider() {
    override val textColor = Color.BLACK
}

/** Big, white text. */
class WidgetFullUpdateProvider : WidgetUpdateProvider()

/** Big, black text. */
class WidgetFullDarkUpdateProvider : WidgetUpdateProvider() {
    override val textColor = Color.BLACK
}

val WIDGET_PROVIDERS = listOf(
    WidgetUpdateProvider(),
    WidgetDarkUpdateProvider(),
    WidgetFullUpdateProvider(),
    WidgetFullDarkUpdateProvider(),
)
