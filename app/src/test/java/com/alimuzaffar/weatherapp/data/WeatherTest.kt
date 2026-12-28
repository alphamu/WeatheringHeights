package com.alimuzaffar.weatherapp.data

import com.alimuzaffar.weatherapp.CLEAR
import com.alimuzaffar.weatherapp.RAIN
import com.alimuzaffar.weatherapp.entry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class WeatherTest {
    @Test
    fun `days have the lowest and highest temperature of their steps`() {
        val days = daysOf(listOf(entry(0, 4.0), entry(12, 9.5), entry(23, -2.0), entry(24, 7.0)), 0)
        assertEquals(listOf(-2.0, 7.0), days.map { it.lowCelsius })
        assertEquals(listOf(9.5, 7.0), days.map { it.highCelsius })
    }

    @Test
    fun `days begin at midnight where the place is`() {
        val steps = listOf(entry(12, 1.0), entry(15, 2.0), entry(18, 3.0))
        assertEquals(listOf(0L), daysOf(steps, 0).map { it.epochDay })
        assertEquals(listOf(0L, 1L), daysOf(steps, 10 * 3600).map { it.epochDay })
        assertEquals(listOf(-1L, 0L), daysOf(steps, -15 * 3600).map { it.epochDay })
        // 18:00 is 23:30 in Mumbai, and exactly midnight half an hour further east.
        assertEquals(listOf(0L), daysOf(steps, 5 * 3600 + 1800).map { it.epochDay })
        assertEquals(listOf(0L, 1L), daysOf(steps, 6 * 3600).map { it.epochDay })
    }

    @Test
    fun `the first day may be partial and there are five days at most`() {
        val days = daysOf(List(40) { entry(21 + it * 3L, it.toDouble()) }, 0)
        assertEquals(listOf(0L, 1L, 2L, 3L, 4L), days.map { it.epochDay })
        assertEquals(0.0, days.first().highCelsius, 0.0)
    }

    @Test
    fun `late in the evening today is the current weather`() {
        val weather = weatherOf(entry(23, 12.0), Forecast(listOf(entry(24, 8.0))), 5)
        assertEquals(listOf(12.0, 8.0), weather.days.map { it.highCelsius })
        assertEquals(5, weather.fetchedAt)
    }

    @Test
    fun `the most frequent condition stands for the day, with its icon for daytime`() {
        val day = daysOf(listOf(entry(0, 1.0), entry(3, 1.0, RAIN), entry(6, 1.0, RAIN)), 0).single()
        assertEquals("light rain", day.description)
        assertEquals("10d", day.icon)
        val tie = daysOf(listOf(entry(0, 1.0, CLEAR), entry(3, 1.0, RAIN)), 0).single()
        assertEquals("light rain", tie.description)
    }

    @Test
    fun `an answer without weather is a problem`() {
        val empty = entry(0, 1.0).copy(conditions = emptyList())
        for ((current, list) in listOf(empty to listOf(entry(0, 1.0)), entry(0, 1.0) to listOf())) {
            val e = assertThrows(WeatherException::class.java) {
                weatherOf(current, Forecast(list), 0)
            }
            assertEquals(Problem.BAD_ANSWER, e.problem)
        }
    }

    @Test
    fun `coordinates are recognized`() {
        assertEquals(-33.867 to 151.207, parseCoordinates("-33.867, 151.207"))
        assertEquals(5.0 to -3.0, parseCoordinates(" 5,-3 "))
        for (text in listOf("Sydney", "Sydney, AU", "2000, AU", "2000", "1,2,3", "NaN, 5", "")) {
            assertNull(text, parseCoordinates(text))
        }
    }

    @Test
    fun `coordinates outside of the world are a problem`() {
        for (text in listOf("95, 200", "95, 0", "0, -181")) {
            val e = assertThrows(WeatherException::class.java) { parseCoordinates(text) }
            assertEquals(Problem.INVALID_COORDINATES, e.problem)
        }
    }
}
