package com.alimuzaffar.weatherapp.ui.accessibility

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

// primaryContainer is the bar at the top, onSurfaceVariant is secondary text, and both have to be
// readable: WCAG asks for a contrast of 4.5:1.

private val AccessibleLight = lightColorScheme(
    primary = Color(0xFF3F51B5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3F51B5),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFD81B60),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDEE0FF),
    onSecondaryContainer = Color(0xFF1A2678),
    surface = Color(0xFFFBF8FF),
    background = Color(0xFFFBF8FF),
    onSurfaceVariant = Color(0xFF46464F),
)

private val AccessibleDark = darkColorScheme(
    primary = Color(0xFFBAC3FF),
    onPrimary = Color(0xFF14227A),
    primaryContainer = Color(0xFF303F9F),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFF48FB1),
    onSecondary = Color(0xFF4A0A24),
    secondaryContainer = Color(0xFF3A4285),
    onSecondaryContainer = Color(0xFFDEE0FF),
    surface = Color(0xFF121318),
    background = Color(0xFF121318),
    onSurfaceVariant = Color(0xFFC7C5D0),
)

// The red of the original app without accessibility, so that it is obvious which one is shown.
// White on this red is 4.0:1, and the secondary text on the cards about 2:1.

private val PlainLight = lightColorScheme(
    primary = Color(0xFFDA505D),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDA505D),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFF3F51B5),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDADB),
    onSecondaryContainer = Color(0xFFDA505D),
    surface = Color(0xFFFFFBFB),
    background = Color(0xFFFFFBFB),
    onSurfaceVariant = Color(0xFFA0A0A0),
)

private val PlainDark = darkColorScheme(
    primary = Color(0xFFDA505D),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFBA4651),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFF3F51B5),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF5C2A2F),
    onSecondaryContainer = Color(0xFFDA505D),
    surface = Color(0xFF181212),
    background = Color(0xFF181212),
    onSurfaceVariant = Color(0xFF6E6666),
)

/** Sets which version the [content] is shown in. */
@Composable
fun AppTheme(isAccessible: Boolean, content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) {
        if (isAccessible) AccessibleDark else PlainDark
    } else {
        if (isAccessible) AccessibleLight else PlainLight
    }
    CompositionLocalProvider(LocalAccessible provides isAccessible) {
        MaterialTheme(colors, content = content)
    }
}
