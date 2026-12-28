package com.alimuzaffar.weatherapp.ui

import com.alimuzaffar.weatherapp.data.Place
import com.alimuzaffar.weatherapp.ui.accessibility.spokenPlace
import com.alimuzaffar.weatherapp.ui.accessibility.spokenTemperature
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class SpokenTest {
    private val resources get() = RuntimeEnvironment.getApplication().resources

    @Test
    fun `temperatures have a unit, a plural and a word for minus`() {
        assertEquals("21 degrees celsius", resources.spokenTemperature(21.4, false))
        assertEquals("1 degree celsius", resources.spokenTemperature(0.6, false))
        assertEquals("0 degrees celsius", resources.spokenTemperature(-0.4, false))
        assertEquals("minus 1 degree celsius", resources.spokenTemperature(-1.0, false))
        assertEquals("68 degrees fahrenheit", resources.spokenTemperature(20.0, true))
        assertEquals("-1°C", resources.temperature(-1.0, false))
    }

    @Test
    fun `countries have their names`() {
        assertEquals("Sydney, Australia", spokenPlace(Place("Sydney", "AU")))
        assertEquals("0.500, -140.000", spokenPlace(Place("0.500, -140.000")))
    }

    @Test
    @Config(qualifiers = "de")
    fun `countries are named in the language of the device`() {
        assertEquals("Berlin, Deutschland", spokenPlace(Place("Berlin", "DE")))
    }
}
