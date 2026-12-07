package io.github.ivan3101.plain.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
    apps: List<AppInfo>,
    onAppClick: (AppInfo) -> Unit,
    modifier: Modifier = Modifier,
) {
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
        items(apps, key = { it.packageName }) { app ->
            AppCard(
                app = app,
                onClick = { onAppClick(app) },
            )
        }
    }
}

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun HomeScreenPreview() {
    val fakeApps = listOf("Netflix", "YouTube", "SmartTube", "Hotstar", "Prime Video", "Spotify", "Vyla TV")
        .map { name -> AppInfo(packageName = name, label = name, icon = ImageBitmap(128, 128), banner = null) }
    PlainTheme {
        HomeScreen(apps = fakeApps, onAppClick = {})
    }
}
