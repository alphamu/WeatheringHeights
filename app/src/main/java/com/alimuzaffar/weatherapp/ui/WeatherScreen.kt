package com.alimuzaffar.weatherapp.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.alimuzaffar.weatherapp.R
import com.alimuzaffar.weatherapp.data.Day
import com.alimuzaffar.weatherapp.data.Problem
import com.alimuzaffar.weatherapp.data.Remedy
import com.alimuzaffar.weatherapp.ui.accessibility.Link
import com.alimuzaffar.weatherapp.ui.accessibility.SwitchRow
import com.alimuzaffar.weatherapp.ui.accessibility.currentWeather
import com.alimuzaffar.weatherapp.ui.accessibility.forecastDay
import com.alimuzaffar.weatherapp.ui.accessibility.problemMessage
import com.alimuzaffar.weatherapp.ui.accessibility.title

/** @param isAfterSearch whether the user comes from the search screen */
@Composable
fun WeatherScreen(
    state: WeatherState,
    isAfterSearch: Boolean,
    padding: PaddingValues,
    onRemedy: (Remedy) -> Unit,
    onFahrenheit: (Boolean) -> Unit,
    onOpenAttribution: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(padding)
            // The search button covers the end of the page otherwise.
            .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 88.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterHorizontally,
    ) {
        if (state.problem != null) ProblemCard(state.problem, onRemedy)
        Card(Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
            CurrentWeather(state, Modifier.currentWeather(state, takeFocus = isAfterSearch))
            if (state.weather != null) {
                HorizontalDivider()
                Text(
                    stringResource(R.string.next_days),
                    Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp).title(),
                    style = MaterialTheme.typography.titleMedium,
                )
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    state.weather.days.forEach { DayRow(it, state.isFahrenheit) }
                }
            }
        }
        Column(Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
            SwitchRow(stringResource(R.string.action_units), state.isFahrenheit, onFahrenheit)
            Link(stringResource(R.string.attribution), onOpenAttribution)
        }
    }
}

@Composable
private fun CurrentWeather(state: WeatherState, modifier: Modifier) {
    val resources = LocalResources.current
    val weather = state.weather
    Column(modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(8.dp)) {
        when {
            weather != null && state.place != null -> {
                Row(Modifier, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    WeatherIcon(weather.icon, Modifier.size(48.dp))
                    Text(
                        stringResource(
                            R.string.temp_in_city,
                            resources.temperature(weather.celsius, state.isFahrenheit),
                            state.place.label,
                        ),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                }
                Text(weather.description.replaceFirstChar { it.titlecase() })
                Text(
                    resources.updatedText(weather.fetchedAt),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            state.isLoading -> Text(stringResource(R.string.loading_please_wait))
            state.place != null ->
                Text(state.place.label, style = MaterialTheme.typography.headlineSmall)

            else -> Text(stringResource(R.string.help_text))
        }
        if (state.isLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}

@Composable
private fun DayRow(day: Day, isFahrenheit: Boolean) {
    val resources = LocalResources.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp).forecastDay(day, isFahrenheit),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(day.shortName, Modifier.weight(1.2f), fontWeight = FontWeight.Bold)
        WeatherIcon(day.icon, Modifier.size(32.dp))
        Text(
            resources.degrees(day.lowCelsius, isFahrenheit),
            Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
        )
        Text(
            resources.degrees(day.highCelsius, isFahrenheit),
            Modifier.weight(1f),
            textAlign = TextAlign.End,
        )
    }
}

/** The icon has no description of its own, see [forecastDay] for how it gets into words. */
@Composable
private fun WeatherIcon(icon: String, modifier: Modifier) =
    Image(painterResource(weatherIcon(icon)), contentDescription = null, modifier)

@Composable
private fun ProblemCard(problem: Problem, onRemedy: (Remedy) -> Unit) {
    Card(
        Modifier.widthIn(max = 480.dp).fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
            Text(stringResource(problem.message), Modifier.problemMessage(problem))
            if (problem.remedy != null) {
                Button({ onRemedy(problem.remedy) }) { Text(stringResource(problem.remedy.label)) }
            }
        }
    }
}
