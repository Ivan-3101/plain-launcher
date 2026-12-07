package io.github.ivan3101.plain.ui

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.ivan3101.plain.data.AppInfo
import io.github.ivan3101.plain.data.AppRepository
import io.github.ivan3101.plain.data.FavouritesStore
import io.github.ivan3101.plain.data.InputRepository
import io.github.ivan3101.plain.data.TvInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Holds the home screen's state and the logic that changes it.
 * The screen only draws [uiState]; it never loads or decides anything itself.
 */
@OptIn(FlowPreview::class) // debounce() is marked "preview": stable in practice, API may still change
class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AppRepository(application)
    private val favouritesStore = FavouritesStore(application)
    private val inputRepository = InputRepository(application)

    /** Installed apps; null until the first load finishes. */
    private val installedApps = MutableStateFlow<List<AppInfo>?>(null)

    /** The TV's inputs (HDMI ports, tuner). They don't change while the TV is on: loaded once. */
    private val inputs = MutableStateFlow<List<TvInput>>(emptyList())

    /**
     * The screen's state, rebuilt whenever the installed apps, the favourites OR the inputs change.
     * combine: watch all three sources and merge their latest values into one HomeUiState.
     */
    val uiState: StateFlow<HomeUiState> =
        combine(installedApps, favouritesStore.favourites, inputs) { apps, favouriteNames, tvInputs ->
            if (apps == null) {
                HomeUiState(isLoading = true)
            } else {
                // A lookup table: package name -> app, so each favourite name finds its app quickly.
                val appsByPackage = apps.associateBy { it.packageName }
                HomeUiState(
                    isLoading = false,
                    // mapNotNull: look each name up, dropping any that aren't installed.
                    favourites = favouriteNames.mapNotNull { appsByPackage[it] },
                    inputs = tvInputs,
                    allApps = apps,
                )
            }
        }.stateIn(
            scope = viewModelScope,
            // Keep this running while the screen watches it (plus 5 s, to ride out short gaps).
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState(),
        )

    init {
        loadApps()
        viewModelScope.launch {
            inputs.value = withContext(Dispatchers.IO) { inputRepository.loadInputs() }
        }
        // Keep the list live: reload when apps are installed, removed, updated or disabled.
        viewModelScope.launch {
            repository.packageChanges()
                // Changes come in bursts (an update is "removed" then "added" a split second
                // apart): wait until things have been quiet for half a second, then reload once.
                .debounce(500)
                .collect { loadApps() }
        }
    }

    /** Loads the app list in the background, then publishes it. */
    fun loadApps() {
        // launch: start a coroutine, a piece of work that can pause and resume.
        // viewModelScope cancels it automatically if this ViewModel is thrown away.
        viewModelScope.launch {
            // withContext(Dispatchers.IO): run this block on a background thread,
            // then come back here (the main thread) with the result.
            installedApps.value = withContext(Dispatchers.IO) { repository.loadApps() }
        }
    }

    /** Adds [app] to the end of the favourites, or removes it if it's already one. */
    fun toggleFavourite(app: AppInfo) {
        viewModelScope.launch {
            favouritesStore.update { current ->
                if (app.packageName in current) current - app.packageName
                else current + app.packageName
            }
        }
    }

    /** Saves the favourites in exactly this order (package names), e.g. after a move. */
    fun saveFavouriteOrder(packageNames: List<String>) {
        viewModelScope.launch {
            favouritesStore.update { packageNames }
        }
    }

    /** The intent that opens [app], or null if it can't be opened. */
    fun launchIntentFor(app: AppInfo): Intent? = repository.launchIntentFor(app.packageName)

    /** The request that switches the TV to [input]. */
    fun launchIntentFor(input: TvInput): Intent = inputRepository.launchIntentFor(input)
}
