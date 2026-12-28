package com.alimuzaffar.weatherapp.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.alimuzaffar.weatherapp.WeatherApplication
import com.alimuzaffar.weatherapp.data.Place
import com.alimuzaffar.weatherapp.data.Problem
import com.alimuzaffar.weatherapp.data.Settings
import com.alimuzaffar.weatherapp.data.Weather
import com.alimuzaffar.weatherapp.data.WeatherException
import com.alimuzaffar.weatherapp.data.WeatherRepository
import com.alimuzaffar.weatherapp.location.DeviceLocation
import com.alimuzaffar.weatherapp.location.PlatformLocation
import com.alimuzaffar.weatherapp.widget.updateWidgets
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WeatherState(
    val place: Place? = null,
    /** The last weather known for [place], which may be old if there is a [problem]. */
    val weather: Weather? = null,
    val isLoading: Boolean = true,
    val problem: Problem? = null,
    val isFahrenheit: Boolean = false,
    val isAccessible: Boolean = true,
)

data class SearchState(
    val isOpen: Boolean = false,
    val query: String = "",
    val results: List<Place> = emptyList(),
    val recent: List<Place> = emptyList(),
    /** The recent place that was deleted last, as long as this can be undone. */
    val deleted: Place? = null,
    val isSearching: Boolean = false,
    val isLocating: Boolean = false,
    val permissionStep: PermissionStep = PermissionStep.NONE,
    val problem: Problem? = null,
)

/** How far the app is with asking for the location permission. */
enum class PermissionStep {
    NONE,

    /** The app explains why it asks, because the user has said no before. */
    EXPLAIN,

    /** The dialog of the system has to be opened. */
    ASK,

    /** The dialog of the system is open. */
    WAIT,
}

class WeatherViewModel(
    private val repository: WeatherRepository,
    private val settings: Settings,
    private val location: DeviceLocation,
    /** Called when the widgets on the home screen have to show something else. */
    private val onWidgetsOutdated: suspend () -> Unit,
) : ViewModel() {
    private val _weather = MutableStateFlow(
        WeatherState(
            isFahrenheit = settings.isFahrenheit,
            isAccessible = settings.isAccessible,
        ),
    )
    val weather: StateFlow<WeatherState> = _weather.asStateFlow()

    private val _search = MutableStateFlow(SearchState())
    val search: StateFlow<SearchState> = _search.asStateFlow()

    private var loading: Job? = null

    /** Looking for a place by text or by the location of the device, whichever was started last. */
    private var finding: Job? = null
    private var findAgain: () -> Unit = {}

    init {
        loading = viewModelScope.launch {
            repository.purgeDeleted()
            val place = repository.current()
            if (place == null) _weather.update { it.copy(isLoading = false) } else load(place)
        }
    }

    // Weather

    fun refresh() {
        val state = _weather.value
        if (state.place != null && !state.isLoading) show(state.place)
    }

    fun setFahrenheit(isFahrenheit: Boolean) {
        settings.isFahrenheit = isFahrenheit
        _weather.update { it.copy(isFahrenheit = isFahrenheit) }
        viewModelScope.launch { onWidgetsOutdated() }
    }

    fun setAccessible(isAccessible: Boolean) {
        settings.isAccessible = isAccessible
        _weather.update { it.copy(isAccessible = isAccessible) }
        viewModelScope.launch { onWidgetsOutdated() }
    }

    private fun show(place: Place) {
        loading?.cancel()
        loading = viewModelScope.launch { load(place) }
    }

    private suspend fun load(place: Place) {
        val lastKnown = repository.lastKnown(place)
        _weather.update {
            it.copy(place = place, weather = lastKnown, isLoading = true, problem = null)
        }
        try {
            val weather = repository.refresh(place)
            _weather.update { it.copy(weather = weather, isLoading = false) }
        } catch (e: WeatherException) {
            _weather.update { it.copy(isLoading = false, problem = e.problem) }
        }
        onWidgetsOutdated()
    }

    // Search

    fun openSearch() {
        _search.value = SearchState(isOpen = true)
        viewModelScope.launch { showRecent() }
    }

    fun closeSearch() {
        finding?.cancel()
        _search.value = SearchState()
    }

    /** Called for every change of the text, so it waits for a pause before it searches. */
    fun onQueryChange(query: String) {
        if (query == _search.value.query) return
        find(query, wait = SEARCH_DELAY, isLongEnough = query.trim().length >= MIN_LENGTH)
    }

    fun searchNow(query: String) = find(query, wait = 0, isLongEnough = query.isNotBlank())

    private fun find(query: String, wait: Long, isLongEnough: Boolean) {
        finding?.cancel()
        findAgain = { searchNow(query) }
        _search.update {
            it.copy(
                query = query,
                results = emptyList(),
                isSearching = isLongEnough,
                isLocating = false,
                problem = null,
            )
        }
        if (!isLongEnough) return
        finding = viewModelScope.launch {
            delay(wait)
            try {
                val results = repository.search(query)
                _search.update { it.copy(results = results, isSearching = false) }
            } catch (e: WeatherException) {
                _search.update { it.copy(isSearching = false, problem = e.problem) }
            }
        }
    }

    fun retrySearch() = findAgain()

    fun choose(place: Place) {
        closeSearch()
        _weather.update { WeatherState(place, null, true, null, it.isFahrenheit, it.isAccessible) }
        loading?.cancel()
        loading = viewModelScope.launch { load(repository.choose(place)) }
    }

    fun delete(place: Place) {
        viewModelScope.launch {
            repository.delete(place)
            showRecent()
            _search.update { it.copy(deleted = place) }
        }
    }

    fun undoDelete() {
        val place = _search.value.deleted ?: return
        _search.update { it.copy(deleted = null) }
        viewModelScope.launch {
            repository.undoDelete(place)
            showRecent()
        }
    }

    /** It is too late to undo deleting [place]. */
    fun forgetDeleted(place: Place) =
        _search.update { if (it.deleted == place) it.copy(deleted = null) else it }

    private suspend fun showRecent() {
        val recent = repository.recent()
        _search.update { it.copy(recent = recent) }
    }

    // Location of the device

    /** @param shouldExplain what Android says about explaining the permission before asking */
    fun useMyLocation(shouldExplain: Boolean) {
        val state = _search.value
        when {
            state.isLocating || state.permissionStep != PermissionStep.NONE -> return
            location.isAllowed -> locate()
            shouldExplain -> _search.update { it.copy(permissionStep = PermissionStep.EXPLAIN) }
            else -> askForPermission()
        }
    }

    fun askForPermission() {
        finding?.cancel()
        _search.update {
            it.copy(isSearching = false, permissionStep = PermissionStep.ASK, problem = null)
        }
    }

    fun doNotAskForPermission() =
        _search.update { it.copy(permissionStep = PermissionStep.NONE) }

    fun onPermissionDialogOpened() =
        _search.update { it.copy(permissionStep = PermissionStep.WAIT) }

    /** @param shouldExplain as in [useMyLocation], but after the answer */
    fun onPermissionAnswer(isGranted: Boolean, shouldExplain: Boolean) {
        // The process may have been restarted while the dialog was open.
        _search.update { it.copy(isOpen = true, permissionStep = PermissionStep.NONE) }
        // Android does not tell a dialog that was dismissed from one that it no longer shows. The
        // latter only happens after an answer: two refusals, or one in the settings of the device.
        val isBlocked = !isGranted && !shouldExplain && settings.isLocationAnswered
        if (isGranted || shouldExplain) settings.isLocationAnswered = true
        if (isGranted) {
            locate()
            return
        }
        _search.update {
            it.copy(
                problem = if (isBlocked) Problem.LOCATION_BLOCKED else Problem.LOCATION_DENIED,
            )
        }
    }

    /** The user may come back from the settings, where the reason of a problem was removed. */
    fun onResume() {
        when (_search.value.problem) {
            Problem.LOCATION_DENIED, Problem.LOCATION_BLOCKED -> if (location.isAllowed) locate()
            Problem.LOCATION_OFF -> if (location.isSwitchedOn) locate()
            else -> Unit
        }
        val weather = _weather.value.weather
        if (weather == null || !repository.isFresh(weather)) refresh()
    }

    private fun locate() {
        finding?.cancel()
        findAgain = { if (location.isAllowed) locate() else askForPermission() }
        if (!location.isSwitchedOn) {
            _search.update {
                it.copy(isSearching = false, isLocating = false, problem = Problem.LOCATION_OFF)
            }
            return
        }
        _search.update { it.copy(isSearching = false, isLocating = true, problem = null) }
        finding = viewModelScope.launch {
            try {
                val (latitude, longitude) = location.find()
                    ?: throw WeatherException(Problem.LOCATION_NOT_FOUND)
                choose(repository.placeAt(latitude, longitude))
            } catch (e: WeatherException) {
                _search.update { it.copy(isLocating = false, problem = e.problem) }
            }
        }
    }

    companion object {
        const val SEARCH_DELAY = 400L
        const val MIN_LENGTH = 3

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as WeatherApplication
                WeatherViewModel(app.repository, app.settings, PlatformLocation(app)) {
                    updateWidgets(app)
                }
            }
        }
    }
}
