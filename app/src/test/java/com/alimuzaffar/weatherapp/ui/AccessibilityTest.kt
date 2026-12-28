package com.alimuzaffar.weatherapp.ui

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.os.Looper
import android.view.accessibility.AccessibilityEvent.CONTENT_CHANGE_TYPE_CONTENT_DESCRIPTION
import android.view.accessibility.AccessibilityEvent.CONTENT_CHANGE_TYPE_PANE_APPEARED
import android.view.accessibility.AccessibilityManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.alimuzaffar.weatherapp.FakeWeatherApi
import com.alimuzaffar.weatherapp.R
import com.alimuzaffar.weatherapp.data.PlacesDatabase
import com.alimuzaffar.weatherapp.data.Problem
import com.alimuzaffar.weatherapp.data.Settings
import com.alimuzaffar.weatherapp.data.WeatherRepository
import com.alimuzaffar.weatherapp.location.DeviceLocation
import java.time.Duration
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** What a screen reader gets, with the accessibility switch on and off. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w400dp-h1200dp")
class AccessibilityTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = RuntimeEnvironment.getApplication()
    private val api = FakeWeatherApi()
    private var now = 0L
    private val location = object : DeviceLocation {
        override val isAllowed = false
        override val isSwitchedOn = true
        override suspend fun find() = null
    }
    private val model by lazy {
        val settings = Settings(context)
        val repository = WeatherRepository(
            api, PlacesDatabase(context), settings, { now }, Dispatchers.Unconfined,
        )
        WeatherViewModel(repository, settings, location) {}
    }

    private fun start(isAccessible: Boolean) {
        Settings(context).isAccessible = isAccessible
        rule.setContent { WeatherApp(model) }
        rule.waitForIdle()
    }

    private fun waitUntil(condition: () -> Boolean) = rule.waitUntil(5_000) {
        // Lets the time pass for the pause before a search.
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
        condition()
    }

    private fun chooseSydney() {
        rule.runOnIdle { model.openSearch(); model.searchNow("Sydney") }
        waitUntil { model.search.value.results.isNotEmpty() }
        rule.runOnIdle { model.choose(model.search.value.results.single()) }
        waitUntil { model.weather.value.weather != null }
        rule.waitForIdle()
    }

    private fun openSearchWithRecent() {
        chooseSydney()
        rule.runOnIdle { model.openSearch() }
        waitUntil { model.search.value.recent.isNotEmpty() }
        rule.waitForIdle()
    }

    /** Everything a screen reader can stop at that has an action but no words. */
    private fun unlabelledButtons(): Int {
        fun SemanticsNode.all(): List<SemanticsNode> = listOf(this) + children.flatMap { it.all() }
        return rule.onRoot().fetchSemanticsNode().all().count {
            val hasAction = SemanticsActions.OnClick in it.config
            val words = it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
                it.config.getOrNull(SemanticsProperties.Text).orEmpty() +
                listOfNotNull(it.config.getOrNull(SemanticsProperties.EditableText))
            hasAction && words.isEmpty() && SemanticsActions.SetText !in it.config
        }
    }

    private fun accessibilitySwitch() = rule.onNode(hasText("Accessibility") and isToggleable())

    private val isLiveRegion = SemanticsMatcher.expectValue(
        SemanticsProperties.LiveRegion, LiveRegionMode.Polite,
    )

    /** What the app tells a screen reader that is running, by type of change. */
    private fun spokenChanges(action: () -> Unit): List<Pair<Int, String>> {
        val manager = context.getSystemService(AccessibilityManager::class.java)
        shadowOf(manager).setEnabled(true)
        shadowOf(manager).setEnabledAccessibilityServiceList(listOf(AccessibilityServiceInfo()))
        rule.waitForIdle()
        val before = shadowOf(manager).sentAccessibilityEvents.size
        action()
        waitUntil { shadowOf(manager).sentAccessibilityEvents.size > before }
        rule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        return shadowOf(manager).sentAccessibilityEvents.drop(before).map {
            it.contentChangeTypes to it.text.joinToString()
        }
    }

    // Weather

    @Test
    fun `an accessible screen announces its title and new weather`() {
        start(isAccessible = true)
        val title = CONTENT_CHANGE_TYPE_PANE_APPEARED to "Choose a location"
        assertTrue(title in spokenChanges { rule.runOnIdle { model.openSearch() } })

        chooseSydney()
        rule.onNode(isLiveRegion).assertExists()
        val changes = spokenChanges { rule.runOnIdle { model.setFahrenheit(true) } }
        assertTrue(changes.any { it.first == CONTENT_CHANGE_TYPE_CONTENT_DESCRIPTION })
    }

    @Test
    fun `accessible weather is spoken in sentences`() {
        start(isAccessible = true)
        chooseSydney()
        rule.onNode(isLiveRegion and isFocused()).assertExists()
        rule.onNodeWithContentDescription(
            "In Sydney, Australia, it is 21 degrees celsius, clear sky. Updated ",
            substring = true,
        ).assertExists()
        rule.onNodeWithContentDescription(
            "Thursday, light rain, with a low of 15 degrees celsius and a high of 22 degrees celsius.",
        ).assertExists()
        rule.onNodeWithText("THU").assertDoesNotExist()
        rule.onNode(isHeading() and hasText("Next days")).assertExists()
        rule.onNodeWithContentDescription("Search and select a city").assertExists()
        rule.onNode(isToggleable()).assertTextEquals("Temperature in Fahrenheit").assertIsOff()
        assertEquals(0, unlabelledButtons())
        assertEquals("Welcome to the Weathering Heights app.", rule.activity.title)
    }

    @Test
    fun `plain weather is spoken in fragments`() {
        start(isAccessible = false)
        chooseSydney()
        rule.onNodeWithText("21°C in Sydney, AU").assertIsDisplayed()
        rule.onNodeWithText("THU").assertExists()
        rule.onNode(isLiveRegion).assertDoesNotExist()
        rule.onNode(isHeading()).assertDoesNotExist()
        rule.onNodeWithText("Temperature in Fahrenheit").assertExists()
        rule.onNode(isToggleable()).assert(!hasText("Temperature in Fahrenheit"))
        // The search button and the switch.
        assertEquals(2, unlabelledButtons())
    }

    // Problems

    @Test
    fun `an accessible problem gets the focus, a plain one does not`() {
        start(isAccessible = true)
        chooseSydney()
        val message = context.getString(Problem.OFFLINE.message)
        fun fail() {
            now += 60 * 60_000
            api.problem = Problem.OFFLINE
            rule.runOnIdle { model.refresh() }
            waitUntil { model.weather.value.problem != null }
        }
        fail()
        rule.onNode(hasText(message) and isFocused()).assertExists()
        rule.onNodeWithText("Try again").assertExists()

        api.problem = null
        rule.runOnIdle { model.refresh() }
        waitUntil { model.weather.value.problem == null && !model.weather.value.isLoading }
        rule.runOnIdle { model.setAccessible(false) }
        fail()
        rule.onNodeWithText(message).assertIsDisplayed()
        rule.onNode(hasText(message) and isFocused()).assertDoesNotExist()
    }

    // Search

    @Test
    fun `an accessible recent place is one stop with actions`() {
        start(isAccessible = true)
        openSearchWithRecent()
        val row = rule.onNode(hasText("Sydney, New South Wales, AU") and hasClickAction())
        val config = row.fetchSemanticsNode().config
        assertEquals(true, config[SemanticsProperties.Selected])
        assertEquals("show the weather", config[SemanticsActions.OnClick].label)
        assertEquals(0, unlabelledButtons())
        rule.onNode(hasSetTextAction()).assertTextContains("City, zip, or lat, lon")
        rule.onNodeWithContentDescription("Back").assertExists()

        val delete = config[SemanticsActions.CustomActions].single()
        assertEquals("Delete", delete.label)
        rule.runOnIdle { delete.action() }
        waitUntil { model.search.value.deleted != null }

        // The title has the focus and the way back.
        val title = rule.onNode(isHeading() and isFocused()).assertTextEquals("Recent locations")
        val undo = title.fetchSemanticsNode().config[SemanticsActions.CustomActions].single()
        assertEquals("Undo deleting Sydney, AU", undo.label)
        rule.runOnIdle { undo.action() }
        waitUntil { model.search.value.recent.isNotEmpty() }
        row.assertExists()
    }

    @Test
    fun `a plain recent place has a second, unlabelled button`() {
        start(isAccessible = false)
        openSearchWithRecent()
        val config = rule.onNode(hasText("Sydney, New South Wales, AU") and hasClickAction())
            .fetchSemanticsNode().config
        assertNull(config.getOrNull(SemanticsActions.CustomActions))
        assertNull(config.getOrNull(SemanticsProperties.Selected))
        // Back and delete.
        assertEquals(2, unlabelledButtons())
    }

    @Test
    fun `accessible results are announced, plain ones are not`() {
        start(isAccessible = true)
        rule.runOnIdle { model.openSearch() }
        rule.onNode(isLiveRegion).assertExists()
        rule.runOnIdle { model.searchNow("Atlantis") }
        waitUntil { model.search.value.problem != null }
        rule.onNode(isLiveRegion)
            .assertTextEquals(context.getString(Problem.NO_RESULTS.message))
        rule.runOnIdle { model.searchNow("Perth") }
        waitUntil { model.search.value.results.isNotEmpty() }
        rule.onNode(isLiveRegion).assertTextEquals("1 place found")

        rule.runOnIdle { model.setAccessible(false) }
        rule.onNode(isLiveRegion).assertDoesNotExist()
        rule.onNodeWithText("1 place found").assertExists()
    }

    // The switch

    @Test
    fun `the switch is labelled in both versions and changes the open screen`() {
        start(isAccessible = true)
        rule.runOnIdle { model.openSearch() }
        rule.onNode(hasSetTextAction()).performTextInput("Perth")
        waitUntil { model.search.value.results.isNotEmpty() }

        rule.onNodeWithContentDescription("More options").performClick()
        accessibilitySwitch().assertIsOn().performClick()
        // The menu stays open, so that the way back is where the user already is.
        val off = accessibilitySwitch().assertIsOff().fetchSemanticsNode()
        assertEquals(Role.Switch, off.config[SemanticsProperties.Role])
        assertTrue(off.size.height >= 48 * rule.density.density)
        rule.onNodeWithContentDescription("Back").assertDoesNotExist()
        rule.onNode(hasSetTextAction()).assertTextContains("Perth")
        rule.onNodeWithText("Perth, Western Australia, AU").assertExists()

        accessibilitySwitch().performClick().assertIsOn()
        rule.onNodeWithContentDescription("Back").assertExists()
        rule.onNode(hasSetTextAction()).assertTextContains("Perth")
        assertTrue(Settings(context).isAccessible)
    }

    @Test
    fun `the menu is labelled when the app starts in the plain version`() {
        start(isAccessible = false)
        rule.onNodeWithContentDescription("More options").assertIsDisplayed().performClick()
        accessibilitySwitch().assertIsDisplayed().assertIsOff().performClick()
        rule.onNodeWithContentDescription("Search and select a city").assertExists()
    }

    @Test
    fun `switching keeps an open explanation and a problem`() {
        start(isAccessible = true)
        rule.runOnIdle { model.openSearch(); model.useMyLocation(shouldExplain = true) }
        for (isAccessible in listOf(false, true)) {
            rule.runOnIdle { model.setAccessible(isAccessible) }
            rule.onNodeWithText(context.getString(R.string.permission_text)).assertIsDisplayed()
        }
        rule.onNodeWithText("Not now").performClick()
        rule.onNodeWithText(context.getString(R.string.permission_text)).assertDoesNotExist()

        rule.runOnIdle { model.onPermissionAnswer(isGranted = false, shouldExplain = true) }
        for (isAccessible in listOf(false, true)) {
            rule.runOnIdle { model.setAccessible(isAccessible) }
            rule.onNodeWithText(context.getString(Problem.LOCATION_DENIED.message))
                .assertIsDisplayed()
        }
    }
}
