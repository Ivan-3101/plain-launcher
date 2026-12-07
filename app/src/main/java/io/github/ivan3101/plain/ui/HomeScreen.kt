package io.github.ivan3101.plain.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.ivan3101.plain.data.AppInfo
import io.github.ivan3101.plain.ui.theme.PlainTheme

/** How many cards fit across the screen. */
private const val COLUMNS = 5

/** Plain's home screen. For now: a grid of every app. [onAppClick] runs when one is chosen. */
@Composable
fun HomeScreen(
    state: HomeUiState,
    onAppClick: (AppInfo) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Loading takes a fraction of a second: show just the background rather than a flickering spinner.
    if (state.isLoading) return

    // A handle we attach to the first card, so we can put the selection there.
    val firstCardFocus = remember { FocusRequester() }
    // State: Compose keeps this value between redraws. Stops us re-selecting the
    // first card every time it scrolls back into view.
    var initialFocusDone by remember { mutableStateOf(false) }

    LazyVerticalGrid(
        columns = GridCells.Fixed(COLUMNS),
        modifier = modifier.fillMaxSize(),
        // Keep content away from the screen edges: TVs can crop the outer few percent.
        contentPadding = PaddingValues(horizontal = 48.dp, vertical = 27.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // A title that spans the full width of the grid instead of sitting in one cell.
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
                text = "All apps",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // key: lets Compose track each card by app, not by position, when the list changes.
        itemsIndexed(state.allApps, key = { _, app -> app.packageName }) { index, app ->
            val isFirst = index == 0
            AppCard(
                app = app,
                onClick = { onAppClick(app) },
                modifier = if (isFirst) Modifier.focusRequester(firstCardFocus) else Modifier,
            )
            // Runs once, when the first card actually exists (not earlier: that would crash).
            if (isFirst && !initialFocusDone) {
                LaunchedEffect(Unit) {
                    firstCardFocus.requestFocus()
                    initialFocusDone = true
                }
            }
        }
    }
}

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun HomeScreenPreview() {
    val fakeApps = listOf("Netflix", "YouTube", "SmartTube", "Hotstar", "Prime Video", "Spotify", "Vyla TV")
        .map { name -> AppInfo(packageName = name, label = name, icon = ImageBitmap(128, 128), banner = null) }
    PlainTheme {
        HomeScreen(state = HomeUiState(isLoading = false, allApps = fakeApps), onAppClick = {})
    }
}
