package com.alimuzaffar.weatherapp.ui

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alimuzaffar.weatherapp.R
import com.alimuzaffar.weatherapp.data.Place
import com.alimuzaffar.weatherapp.data.Remedy
import com.alimuzaffar.weatherapp.ui.accessibility.AccessibilityMenu
import com.alimuzaffar.weatherapp.ui.accessibility.ActionIcon
import com.alimuzaffar.weatherapp.ui.accessibility.AppTheme
import com.alimuzaffar.weatherapp.ui.accessibility.SearchButton
import com.alimuzaffar.weatherapp.ui.accessibility.WindowTitle
import com.alimuzaffar.weatherapp.ui.accessibility.screen
import com.alimuzaffar.weatherapp.ui.accessibility.title

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherApp(model: WeatherViewModel) {
    val weather by model.weather.collectAsStateWithLifecycle()
    val search by model.search.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = LocalActivity.current
    val snackbar = remember { SnackbarHostState() }
    var wasSearchOpen by rememberSaveable { mutableStateOf(false) }

    LifecycleResumeEffect(model) {
        model.onResume()
        onPauseOrDispose {}
    }
    BackHandler(search.isOpen, model::closeSearch)
    LaunchedEffect(search.isOpen) { if (search.isOpen) wasSearchOpen = true }
    LaunchedEffect(search.deleted) {
        search.deleted?.let { snackbar.offerUndo(context, it, model) }
    }

    val onRemedy = { remedy: Remedy ->
        when (remedy) {
            Remedy.RETRY -> if (search.isOpen) model.retrySearch() else model.refresh()
            Remedy.SEARCH -> model.openSearch()
            Remedy.APP_SETTINGS -> context.open(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    "package:${context.packageName}".toUri(),
                ),
            )
            Remedy.LOCATION_SETTINGS ->
                context.open(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        }
    }

    AppTheme(weather.isAccessible) {
        WindowTitle()
        PermissionDialogs(search.permissionStep, model)
        val title = stringResource(if (search.isOpen) R.string.search_title else R.string.app_name)
        Scaffold(
            Modifier.screen(title),
            topBar = {
                TopAppBar(
                    title = { Text(title, Modifier.title()) },
                    navigationIcon = {
                        if (search.isOpen) {
                            ActionIcon(R.drawable.ic_back, R.string.spoken_back, model::closeSearch)
                        }
                    },
                    // Room for two lines when the user has chosen a large font.
                    expandedHeight = maxOf(
                        TopAppBarDefaults.TopAppBarExpandedHeight,
                        with(LocalDensity.current) {
                            MaterialTheme.typography.titleLarge.lineHeight.toDp() * 2 + 16.dp
                        },
                    ),
                    actions = { AccessibilityMenu(weather.isAccessible, model::setAccessible) },
                    colors = with(MaterialTheme.colorScheme) {
                        TopAppBarDefaults.topAppBarColors(
                            containerColor = primaryContainer,
                            titleContentColor = onPrimaryContainer,
                            navigationIconContentColor = onPrimaryContainer,
                            actionIconContentColor = onPrimaryContainer,
                        )
                    },
                )
            },
            snackbarHost = { SnackbarHost(snackbar) },
            floatingActionButton = { if (!search.isOpen) SearchButton(model::openSearch) },
            contentWindowInsets = WindowInsets.safeDrawing,
        ) { padding ->
            if (search.isOpen) {
                SearchScreen(
                    search,
                    currentPlaceId = weather.place?.id,
                    padding,
                    onQueryChange = model::onQueryChange,
                    onSearch = model::searchNow,
                    onUseMyLocation = { model.useMyLocation(activity.shouldExplain()) },
                    onRemedy,
                    onChoose = model::choose,
                    onDelete = model::delete,
                    onUndoDelete = model::undoDelete,
                )
            } else {
                WeatherScreen(
                    weather,
                    isAfterSearch = wasSearchOpen,
                    padding,
                    onRemedy,
                    onFahrenheit = model::setFahrenheit,
                    onOpenAttribution = {
                        context.open(Intent(Intent.ACTION_VIEW, "https://openweathermap.org".toUri()))
                    },
                )
            }
        }
    }
}

/** Asks for the approximate location, after an explanation if the user has refused it before. */
@Composable
private fun PermissionDialogs(step: PermissionStep, model: WeatherViewModel) {
    val activity = LocalActivity.current
    // Registered here and not in the search screen, so that an answer after a rotation arrives.
    val launcher = rememberLauncherForActivityResult(RequestPermission()) { isGranted ->
        model.onPermissionAnswer(isGranted, activity.shouldExplain())
    }
    LaunchedEffect(step) {
        if (step == PermissionStep.ASK) {
            model.onPermissionDialogOpened()
            launcher.launch(ACCESS_COARSE_LOCATION)
        }
    }
    if (step == PermissionStep.EXPLAIN) {
        AlertDialog(
            onDismissRequest = model::doNotAskForPermission,
            title = { Text(stringResource(R.string.permission_title)) },
            text = { Text(stringResource(R.string.permission_text)) },
            confirmButton = {
                TextButton(model::askForPermission) {
                    Text(stringResource(R.string.permission_continue))
                }
            },
            dismissButton = {
                TextButton(model::doNotAskForPermission) {
                    Text(stringResource(R.string.permission_not_now))
                }
            },
        )
    }
}

private fun Activity?.shouldExplain(): Boolean =
    this != null &&
        ActivityCompat.shouldShowRequestPermissionRationale(this, ACCESS_COARSE_LOCATION)

private suspend fun SnackbarHostState.offerUndo(
    context: Context,
    place: Place,
    model: WeatherViewModel,
) {
    val result = showSnackbar(
        context.getString(R.string.undo_long, place.label),
        context.getString(R.string.undo),
        duration = SnackbarDuration.Long,
    )
    if (result == SnackbarResult.ActionPerformed) model.undoDelete() else model.forgetDeleted(place)
}

private fun Context.open(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.no_app_for_this, Toast.LENGTH_LONG).show()
    }
}
