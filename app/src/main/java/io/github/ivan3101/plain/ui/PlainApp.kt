package io.github.ivan3101.plain.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import io.github.ivan3101.plain.data.AppInfo
import io.github.ivan3101.plain.data.TvInput

/** The screens Plain can show. */
enum class Screen { Home, AllApps }

/**
 * The top of Plain's UI: decides which screen is showing. With two screens, one piece of state
 * is all the "navigation" needed: change [screen] and the other screen appears.
 *
 * rememberSaveable (instead of remember) keeps these values even if Android recreates the
 * screen, e.g. after Plain was killed in the background to free memory.
 *
 * [homePresses] goes up each time Home is pressed while Plain is already open: Plain then
 * returns to the dock and starts it fresh, the way every launcher's Home button behaves.
 */
@Composable
fun PlainApp(
    state: HomeUiState,
    onAppClick: (AppInfo) -> Unit,
    onToggleFavourite: (AppInfo) -> Unit,
    onSaveFavouriteOrder: (List<String>) -> Unit,
    onAppInfo: (AppInfo) -> Unit,
    onUninstall: (AppInfo) -> Unit,
    onInputClick: (TvInput) -> Unit,
    onOpenSettings: () -> Unit,
    homePresses: Int = 0,
) {
    var screen by rememberSaveable { mutableStateOf(Screen.Home) }
    // Where the dock's selection starts next time it appears.
    var homeFocus by rememberSaveable { mutableStateOf(DockFocus.FirstFavourite) }

    // Home pressed: back to the dock, selection on the first favourite.
    LaunchedEffect(homePresses) {
        if (homePresses > 0) {
            screen = Screen.Home
            homeFocus = DockFocus.FirstFavourite
        }
    }

    // key: when homePresses changes, everything remembered inside is thrown away and built
    // fresh, so open menus and panels close, a half-finished Move is cancelled, and the dock
    // scrolls back to its start, without resetting each of those by hand.
    key(homePresses) {
        when (screen) {
            Screen.Home -> DockHome(
                state = state,
                onAppClick = onAppClick,
                onToggleFavourite = onToggleFavourite,
                onSaveFavouriteOrder = onSaveFavouriteOrder,
                onAppInfo = onAppInfo,
                onInputClick = onInputClick,
                onOpenAllApps = { screen = Screen.AllApps },
                onOpenSettings = onOpenSettings,
                startFocus = homeFocus,
            )
            Screen.AllApps -> {
                // Back returns to the dock, with the selection back on the All apps button.
                BackHandler {
                    homeFocus = DockFocus.AllAppsButton
                    screen = Screen.Home
                }
                AllAppsScreen(
                    state = state,
                    onAppClick = onAppClick,
                    onToggleFavourite = onToggleFavourite,
                    onAppInfo = onAppInfo,
                    onUninstall = onUninstall,
                )
            }
        }
    }
}
