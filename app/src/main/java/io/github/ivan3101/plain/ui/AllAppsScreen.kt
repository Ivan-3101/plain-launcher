package io.github.ivan3101.plain.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.ivan3101.plain.R
import io.github.ivan3101.plain.data.AppInfo
import io.github.ivan3101.plain.ui.theme.InterFamily
import io.github.ivan3101.plain.ui.theme.PlainTheme
import kotlinx.coroutines.launch

/** How many app cards fit across the screen. */
private const val COLUMNS = 5

/**
 * Every app, as big banner cards in a grid, with a header ("All apps", the count, a small clock).
 * OK opens an app; holding OK opens its menu (Add/Remove favourite, App info, and Uninstall for
 * apps that can be uninstalled). Back is handled by whoever shows this screen (it returns to the dock).
 */
@Composable
fun AllAppsScreen(
    state: HomeUiState,
    onAppClick: (AppInfo) -> Unit,
    onToggleFavourite: (AppInfo) -> Unit,
    onAppInfo: (AppInfo) -> Unit,
    onUninstall: (AppInfo) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Which app's menu is open (its package name); null if none.
    var menuFor by remember { mutableStateOf<String?>(null) }
    // The first card is selected when the screen opens.
    val firstCard = remember { FocusRequester() }
    var initialFocusDone by remember { mutableStateOf(false) }
    // The grid's scroll position, so selecting the top row can scroll the header back into view.
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()

    fun isFavourite(app: AppInfo) = state.favourites.any { it.packageName == app.packageName }

    LazyVerticalGrid(
        columns = GridCells.Fixed(COLUMNS),
        state = gridState,
        modifier = modifier.fillMaxSize(),
        // Keep content away from the screen edges: TVs can crop the outer few percent.
        contentPadding = PaddingValues(horizontal = 48.dp, vertical = 27.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // The header spans the whole width instead of sitting in one cell.
        item(span = { GridItemSpan(maxLineSpan) }) {
            Header(appCount = state.allApps.size, modifier = Modifier.padding(bottom = 8.dp))
        }

        itemsIndexed(state.allApps, key = { _, app -> app.packageName }) { index, app ->
            val isFirstCard = index == 0
            // A Box holds the card and its menu, so the menu (a Popup) positions itself by the card.
            Box {
                AppCard(
                    app = app,
                    onClick = { onAppClick(app) },
                    onLongClick = { menuFor = app.packageName },
                    look = if (menuFor == app.packageName) CardLook.Highlighted else CardLook.Normal,
                    isFavourite = isFavourite(app), // the star badge, in the accent colour

                    modifier = Modifier
                        .then(if (isFirstCard) Modifier.focusRequester(firstCard) else Modifier)
                        // Selecting a card in the top row scrolls fully up, so the header stays visible.
                        .then(
                            if (index < COLUMNS) {
                                Modifier.onFocusChanged { if (it.isFocused) scope.launch { gridState.animateScrollToItem(0) } }
                            } else {
                                Modifier
                            }
                        ),
                )
                if (menuFor == app.packageName) {
                    AppMenu(
                        isFavourite = isFavourite(app),
                        onToggleFavourite = { onToggleFavourite(app); menuFor = null },
                        onAppInfo = { onAppInfo(app); menuFor = null },
                        onDismiss = { menuFor = null },
                        // Only apps you installed; built-in apps get no Uninstall button (null).
                        onUninstall = if (app.canUninstall) {
                            { onUninstall(app); menuFor = null }
                        } else {
                            null
                        },
                    )
                }
            }
            if (isFirstCard) {
                SelectOnce(firstCard, initialFocusDone) { initialFocusDone = true }
            }
        }
    }
}

/** "All apps · 21 apps" on the left, a small clock on the right. */
@Composable
private fun Header(appCount: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                text = stringResource(R.string.dock_all_apps),
                style = TitleStyle,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.alignByBaseline(),
            )
            Text(
                // pluralStringResource: "1 app" / "21 apps", the right form for the number.
                text = pluralStringResource(R.plurals.all_apps_count, appCount, appCount),
                style = CountStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.alignByBaseline(),
            )
        }
        Clock(size = ClockSize.Small)
    }
}

private val TitleStyle = TextStyle(
    fontFamily = InterFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 32.sp,
    lineHeight = 38.sp,
    letterSpacing = (-0.3).sp,
)

private val CountStyle = TextStyle(
    fontFamily = InterFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 18.sp,
    lineHeight = 22.sp,
)

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun AllAppsScreenPreview() {
    val fakeApps = listOf("Netflix", "YouTube", "SmartTube", "Hotstar", "Prime Video", "Spotify", "Vyla TV")
        .map { name -> AppInfo(packageName = name, label = name, icon = ImageBitmap(192, 192), banner = null) }
    PlainTheme {
        AllAppsScreen(
            state = HomeUiState(isLoading = false, favourites = fakeApps.take(2), allApps = fakeApps),
            onAppClick = {},
            onToggleFavourite = {},
            onAppInfo = {},
            onUninstall = {},
        )
    }
}
