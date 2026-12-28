package com.alimuzaffar.weatherapp.widget

import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.work.ListenableWorker.Result
import androidx.work.testing.TestListenableWorkerBuilder
import com.alimuzaffar.weatherapp.CLEAR
import com.alimuzaffar.weatherapp.R
import com.alimuzaffar.weatherapp.data.Forecast
import com.alimuzaffar.weatherapp.data.Place
import com.alimuzaffar.weatherapp.data.weatherOf
import com.alimuzaffar.weatherapp.entry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class WidgetTest {
    private val context = RuntimeEnvironment.getApplication()
    private val state = WidgetState(
        place = Place("Sydney", "AU"),
        weather = weatherOf(
            entry(0, 21.0),
            Forecast(List(40) { entry(it * 3L, 15.0 + it % 8, CLEAR) }),
            fetchedAt = System.currentTimeMillis(),
        ),
        hasFailed = false,
        isFahrenheit = false,
        isAccessible = true,
    )

    private fun show(state: WidgetState, hasRoomForDays: Boolean = true): View =
        widgetViews(context, state, Color.BLACK, hasRoomForDays)
            .apply(context, FrameLayout(context))

    private fun View.text(id: Int) = findViewById<TextView>(id).text.toString()
    private fun View.days() = findViewById<ViewGroup>(R.id.days).childCount

    @Test
    fun `shows the weather, with days if there is room`() {
        val widget = show(state)
        assertEquals("21°C in Sydney, AU", widget.text(R.id.temp_city))
        assertTrue(widget.text(R.id.today_forecast).startsWith("Clear sky, "))
        assertEquals(5, widget.days())
        assertEquals("THU", widget.text(R.id.day))
        assertEquals(Color.BLACK, widget.findViewById<TextView>(R.id.day).currentTextColor)
        assertEquals(0, show(state, hasRoomForDays = false).days())
    }

    @Test
    fun `the accessible widget has a label, the plain one has none`() {
        val label = show(state).contentDescription.toString()
        assertTrue(label, label.startsWith("In Sydney, Australia, it is 21 degrees celsius, clear"))
        assertTrue(label, "Thursday, clear sky, with a low of 15 degrees celsius" in label)
        assertTrue("a widget must not say how long ago it was: $label", " ago" !in label)
        assertTrue("Thursday" !in show(state, hasRoomForDays = false).contentDescription)
        assertNull(show(state.copy(isAccessible = false)).contentDescription)
    }

    @Test
    fun `no place chosen`() {
        val widget = show(state.copy(place = null, weather = null))
        assertEquals("Tap to choose a location", widget.text(R.id.today_forecast))
        assertEquals("Tap to choose a location", widget.contentDescription)
    }

    @Test
    fun `failed updates show the old weather with its time, or a message`() {
        val old = show(state.copy(hasFailed = true))
        assertEquals("21°C in Sydney, AU", old.text(R.id.temp_city))
        assertTrue(old.text(R.id.today_forecast).startsWith("Update failed, this is from "))
        val none = show(state.copy(weather = null, hasFailed = true))
        assertEquals("Sydney, AU", none.text(R.id.temp_city))
        assertEquals(
            "Could not load the weather. Tap to open the app.",
            none.text(R.id.today_forecast),
        )
    }

    @Test
    fun `the worker has nothing to do without a place`() = runBlocking {
        val worker = TestListenableWorkerBuilder<WidgetWorker>(context).build()
        assertEquals(Result.success(), worker.doWork())
    }
}
