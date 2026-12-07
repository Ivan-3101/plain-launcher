package io.github.ivan3101.plain.ui

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.ivan3101.plain.data.AppInfo
import io.github.ivan3101.plain.data.AppRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Holds the home screen's state and the logic that changes it.
 * The screen only draws [uiState]; it never loads or decides anything itself.
 */
class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AppRepository(application)

    // The "_" version can be changed, but only from inside this class.
    // Everyone else gets the read-only [uiState] below.
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        loadApps()
    }

    /** Loads the app list in the background, then publishes it to the screen. */
    fun loadApps() {
        // launch: start a coroutine, a piece of work that can pause and resume.
        // viewModelScope cancels it automatically if this ViewModel is thrown away.
        viewModelScope.launch {
            // withContext(Dispatchers.IO): run this block on a background thread,
            // then come back here (the main thread) with the result.
            val apps = withContext(Dispatchers.IO) { repository.loadApps() }
            _uiState.update { it.copy(isLoading = false, allApps = apps) }
        }
    }

    /** The intent that opens [app], or null if it can't be opened. */
    fun launchIntentFor(app: AppInfo): Intent? = repository.launchIntentFor(app.packageName)
}
