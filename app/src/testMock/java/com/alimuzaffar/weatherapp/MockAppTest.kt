package com.alimuzaffar.weatherapp

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.alimuzaffar.weatherapp.activity.MainActivity
import com.alimuzaffar.weatherapp.data.weatherOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The whole app with its sample data. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w400dp-h1200dp")
class MockAppTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `from the first start to the weather, and through a rotation`() {
        rule.onNodeWithContentDescription(rule.activity.getString(R.string.help_text))
            .assertIsDisplayed()
        rule.onNodeWithContentDescription("Search and select a city").performClick()
        rule.onNodeWithText("No recent locations").assertIsDisplayed()

        rule.onNode(hasSetTextAction()).performTextInput("melb")
        rule.onNodeWithContentDescription("Clear the search text").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("melb")
        rule.waitUntilExactlyOneExists(hasText("Melbourne, Victoria, AU"), 5_000)

        rule.activityRule.scenario.recreate()
        rule.onNodeWithText("melb").assertIsDisplayed()
        rule.onNodeWithText("Melbourne, Victoria, AU").performClick()
        rule.waitUntil(5_000) {
            rule.onAllNodes(hasText("Next days")).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithContentDescription("In Melbourne, Australia, it is", substring = true)
            .assertIsDisplayed()
    }

    @Test
    fun `sample weather has five days at any time of the day`() = runBlocking {
        for (hour in 0L..23L) {
            val api = SampleWeatherApi { hour * 3_600_000 + 1_700_000_000_000 }
            val weather = weatherOf(api.current(19.0, 72.8), api.forecast(19.0, 72.8), 0)
            assertEquals(5, weather.days.size)
            assertEquals("mist", weather.description)
        }
    }
}
