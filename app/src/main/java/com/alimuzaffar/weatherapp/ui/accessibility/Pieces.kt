package com.alimuzaffar.weatherapp.ui.accessibility

import androidx.activity.compose.LocalActivity
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.alimuzaffar.weatherapp.R
import com.alimuzaffar.weatherapp.data.Day
import com.alimuzaffar.weatherapp.data.Place
import com.alimuzaffar.weatherapp.data.Problem
import com.alimuzaffar.weatherapp.ui.WeatherState
import com.alimuzaffar.weatherapp.ui.fullLabel
import com.alimuzaffar.weatherapp.ui.label

/*
 * This file is what the demo is about. Each piece of the user interface that has to do with
 * accessibility is here, in two versions next to each other:
 *
 *     if (LocalAccessible.current) { the accessible one } else { the plain one }
 *
 * The plain one is what is easily written by somebody who only looks at the screen. Both look
 * almost the same and do the same. The screens use the pieces and know nothing of the difference.
 */

/** Which version of the pieces is shown. The user changes it with [AccessibilityMenu]. */
val LocalAccessible = staticCompositionLocalOf { true }

// ---- Finding your way around ----

/** The title of the window is the first thing a screen reader says when the app opens. */
@Composable
fun WindowTitle() {
    val title = if (LocalAccessible.current) {
        R.string.accessibility_app_name_welcome
    } else {
        R.string.app_name
    }
    val activity = LocalActivity.current
    LaunchedEffect(title) { activity?.setTitle(title) }
}

/** Marks a whole screen. The accessible one says its [title] when it replaces the one before. */
@Composable
fun Modifier.screen(title: String): Modifier =
    if (LocalAccessible.current) semantics { paneTitle = title } else this

/** A title. Screen reader users jump from heading to heading, if there are any. */
@Composable
fun Modifier.title(): Modifier =
    if (LocalAccessible.current) semantics { heading() } else this

// ---- Buttons ----

/** An icon that can be tapped. */
@Composable
fun ActionIcon(@DrawableRes icon: Int, @StringRes label: Int, onClick: () -> Unit) {
    if (LocalAccessible.current) {
        // Says what it does.
        IconButton(onClick) { Icon(painterResource(icon), stringResource(label)) }
    } else {
        // An "unlabelled button". Compose at least widens the area that reacts to 48dp.
        Icon(
            painterResource(icon),
            contentDescription = null,
            Modifier.padding(horizontal = 12.dp).clickable(onClick = onClick),
        )
    }
}

@Composable
fun SearchButton(onClick: () -> Unit) {
    val label = if (LocalAccessible.current) stringResource(R.string.spoken_search) else null
    FloatingActionButton(onClick, containerColor = MaterialTheme.colorScheme.secondary) {
        Icon(painterResource(R.drawable.ic_search), label)
    }
}

@Composable
fun Link(text: String, onClick: () -> Unit) {
    if (LocalAccessible.current) {
        TextButton(onClick) { Text(text) }
    } else {
        // Neither looks nor sounds like something that can be tapped.
        Text(
            text,
            Modifier.clickable(onClick = onClick),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/** A text with a switch at the end. */
@Composable
fun SwitchRow(text: String, isOn: Boolean, onChange: (Boolean) -> Unit) {
    if (LocalAccessible.current) {
        // The row is the switch: one stop with text and state, and it can be tapped anywhere.
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(isOn, role = Role.Switch, onValueChange = onChange)
                .heightIn(min = 48.dp),
            Arrangement.SpaceBetween,
            Alignment.CenterVertically,
        ) {
            Text(text, Modifier.weight(1f))
            Switch(isOn, onCheckedChange = null)
        }
    } else {
        // Two stops: a text that does nothing, and a switch that does not say what it is for.
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp),
            Arrangement.SpaceBetween,
            Alignment.CenterVertically,
        ) {
            Text(text, Modifier.weight(1f))
            Switch(isOn, onChange)
        }
    }
}

// ---- Weather ----

/**
 * The current weather, or that it is loading.
 *
 * The accessible one is a single stop that reads as a sentence, and it is a live region: when the
 * weather has arrived, that is announced without the user having to look for it. With [takeFocus]
 * the screen reader starts here, which is where somebody who has just picked a place wants to be.
 */
@Composable
fun Modifier.currentWeather(state: WeatherState, takeFocus: Boolean): Modifier {
    val isAccessible = LocalAccessible.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (isAccessible && takeFocus) focus.requestFocus() }

    if (!isAccessible) return this
    val sentence = LocalResources.current.spokenWeather(state)
    return focusRequester(focus)
        .focusable()
        .clearAndSetSemantics {
            contentDescription = sentence
            liveRegion = LiveRegionMode.Polite
        }
}

/**
 * One day of the forecast. The accessible one is a single stop with a full sentence, the plain one
 * is read as "MON", "12°", "21°", and never says what the icon shows.
 */
@Composable
fun Modifier.forecastDay(day: Day, isFahrenheit: Boolean): Modifier {
    if (!LocalAccessible.current) return this
    val sentence = LocalResources.current.spokenDay(day, isFahrenheit)
    return clearAndSetSemantics { contentDescription = sentence }
}

/** The message of a [problem]. The accessible one gets the focus, so that it is not missed. */
@Composable
fun Modifier.problemMessage(problem: Problem): Modifier {
    val isAccessible = LocalAccessible.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(problem) { if (isAccessible) focus.requestFocus() }
    return if (isAccessible) focusRequester(focus).focusable() else this
}

// ---- Search ----

@Composable
fun SearchField(text: TextFieldState, onSearch: () -> Unit) {
    val isAccessible = LocalAccessible.current
    val hint = @Composable { Text(stringResource(R.string.search_hint)) }
    OutlinedTextField(
        text,
        Modifier.fillMaxWidth(),
        // A label stays when there is text in the field, a placeholder is gone.
        label = if (isAccessible) ({ hint() }) else null,
        placeholder = if (isAccessible) null else hint,
        trailingIcon = if (text.text.isEmpty()) null else {
            { ActionIcon(R.drawable.ic_close, R.string.spoken_clear) { text.clearText() } }
        },
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onKeyboardAction = { onSearch() },
    )
}

/** The line that says "Searching…", "3 places found" or what went wrong. */
@Composable
fun Modifier.searchStatus(): Modifier =
    // Announced when it changes, while the focus stays in the search field.
    if (LocalAccessible.current) semantics { liveRegion = LiveRegionMode.Polite } else this

/** A place that was found. */
@Composable
fun PlaceRow(place: Place, onChoose: () -> Unit) {
    val hint = if (LocalAccessible.current) stringResource(R.string.spoken_show_weather) else null
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = hint, onClick = onChoose)
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(place.fullLabel)
    }
}

/** A recent place, with a button to delete it. The one that [isCurrent] is in bold. */
@Composable
fun RecentPlaceRow(
    place: Place,
    isCurrent: Boolean,
    onChoose: () -> Unit,
    onDelete: () -> Unit,
) {
    val weight = if (isCurrent) FontWeight.Bold else null
    if (LocalAccessible.current) {
        // One stop for each place. Deleting is in the actions menu of the screen reader, instead
        // of a second stop after each place. Bold type is also expressed as "selected".
        val deleteLabel = stringResource(R.string.spoken_delete)
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(
                    onClickLabel = stringResource(R.string.spoken_show_weather),
                    onClick = onChoose,
                )
                .semantics {
                    selected = isCurrent
                    customActions =
                        listOf(CustomAccessibilityAction(deleteLabel) { onDelete(); true })
                }
                .heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(place.fullLabel, Modifier.weight(1f), fontWeight = weight)
            Box(Modifier.clearAndSetSemantics {}) {
                ActionIcon(R.drawable.ic_close, R.string.spoken_delete, onDelete)
            }
        }
    } else {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onChoose).heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(place.fullLabel, Modifier.weight(1f), fontWeight = weight)
            ActionIcon(R.drawable.ic_close, R.string.spoken_delete, onDelete)
        }
    }
}

/**
 * The title above the recent places. When one is deleted, the focus of the screen reader is left
 * without a place to be. The accessible title takes it, and offers to undo.
 */
@Composable
fun Modifier.recentTitle(deleted: Place?, onUndo: () -> Unit): Modifier {
    val isAccessible = LocalAccessible.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(deleted) { if (isAccessible && deleted != null) focus.requestFocus() }

    if (!isAccessible) return this
    val undo = deleted?.let { stringResource(R.string.spoken_undo, it.label) }
    return focusRequester(focus)
        .focusable()
        .semantics {
            heading()
            if (undo != null) {
                customActions = listOf(CustomAccessibilityAction(undo) { onUndo(); true })
            }
        }
}
