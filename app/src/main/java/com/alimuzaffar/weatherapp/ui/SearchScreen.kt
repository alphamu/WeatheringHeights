package com.alimuzaffar.weatherapp.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.alimuzaffar.weatherapp.R
import com.alimuzaffar.weatherapp.data.Place
import com.alimuzaffar.weatherapp.data.Remedy
import com.alimuzaffar.weatherapp.ui.accessibility.PlaceRow
import com.alimuzaffar.weatherapp.ui.accessibility.RecentPlaceRow
import com.alimuzaffar.weatherapp.ui.accessibility.SearchField
import com.alimuzaffar.weatherapp.ui.accessibility.recentTitle
import com.alimuzaffar.weatherapp.ui.accessibility.searchStatus

@Composable
fun SearchScreen(
    state: SearchState,
    currentPlaceId: Long?,
    padding: PaddingValues,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    onUseMyLocation: () -> Unit,
    onRemedy: (Remedy) -> Unit,
    onChoose: (Place) -> Unit,
    onDelete: (Place) -> Unit,
    onUndoDelete: () -> Unit,
) {
    val text = rememberTextFieldState(state.query)
    LaunchedEffect(text) { snapshotFlow { text.text.toString() }.collect(onQueryChange) }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = padding,
    ) {
        item("search") {
            Column(Modifier.padding(top = 8.dp)) {
                SearchField(text, onSearch = { onSearch(text.text.toString()) })
                FilledTonalButton(onUseMyLocation, Modifier.padding(top = 8.dp)) {
                    Icon(painterResource(R.drawable.ic_my_location), null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.use_my_location))
                }
                // Always there, even if it is empty: only then can a change be announced.
                Text(statusText(state), Modifier.padding(vertical = 8.dp).searchStatus())
                state.problem?.remedy?.let { remedy ->
                    Button({ onRemedy(remedy) }) { Text(stringResource(remedy.label)) }
                }
            }
        }
        items(state.results) { place -> PlaceRow(place, onChoose = { onChoose(place) }) }

        if (state.query.isBlank()) {
            item("recent") {
                Text(
                    stringResource(R.string.recent_locations),
                    Modifier
                        .padding(top = 8.dp, bottom = 4.dp)
                        .recentTitle(state.deleted, onUndoDelete),
                    style = MaterialTheme.typography.titleMedium,
                )
                if (state.recent.isEmpty()) Text(stringResource(R.string.no_recent))
            }
            items(state.recent, key = { it.id }) { place ->
                RecentPlaceRow(
                    place,
                    isCurrent = place.id == currentPlaceId,
                    onChoose = { onChoose(place) },
                    onDelete = { onDelete(place) },
                )
            }
        }
    }
}

@Composable
private fun statusText(state: SearchState): String = when {
    state.problem != null -> stringResource(state.problem.message)
    state.isLocating -> stringResource(R.string.locating)
    state.isSearching -> stringResource(R.string.searching)
    state.results.isNotEmpty() ->
        pluralStringResource(R.plurals.places_found, state.results.size, state.results.size)

    else -> ""
}
