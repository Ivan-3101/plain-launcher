package io.github.ivan3101.plain.ui

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.ivan3101.plain.data.AppInfo
import io.github.ivan3101.plain.ui.theme.PlainTheme

/** How many cards fit across the screen in "All apps". */
private const val COLUMNS = 5

/** Favourite cards are bigger than "All apps" cards: they're what you open most. */
private val FavouriteCardWidth = 196.dp

/**
 * Plain's home screen: favourites on top, then every app.
 * [onAppClick] runs when one is chosen; the others run from the long-press menu.
 */
@Composable
fun HomeScreen(
    state: HomeUiState,
    onAppClick: (AppInfo) -> Unit,
    onToggleFavourite: (AppInfo) -> Unit,
    onAppInfo: (AppInfo) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Loading takes a fraction of a second: show just the background rather than a flickering spinner.
    if (state.isLoading) return

    // NEW: which card's menu is open (app + section, since an app can be in both); null if none.
    var menuFor by remember { mutableStateOf<MenuTarget?>(null) }

    // One focus handle per favourite card, looked up by package name, so code can select any
    // of them. A plain map, not state: adding a handle doesn't need the screen to redraw.
    val favouriteFocus = remember { mutableMapOf<String, FocusRequester>() }
    // Set when a favourite is removed: what was removed, and what to select once it's gone.
    var pendingSelection by remember { mutableStateOf<PendingSelection?>(null) }

    // A handle for whichever card should be selected when Plain opens:
    // the first favourite, or the first app if there are no favourites.
    val firstCardFocus = remember { FocusRequester() }
    // State: Compose keeps this value between redraws. Stops us re-selecting the
    // first card every time it scrolls back into view.
    var initialFocusDone by remember { mutableStateOf(false) }
    val startOnFavourites = state.favourites.isNotEmpty()
    // Attach the handle only to the starting card; every other card gets a plain Modifier.
    fun Modifier.startingCard(isStartingCard: Boolean): Modifier =
        if (isStartingCard) this.focusRequester(firstCardFocus) else this

    fun isFavourite(app: AppInfo) = state.favourites.any { it.packageName == app.packageName }

    // What the menu's "Add/Remove from favourites" does for a card.
    fun toggleFavourite(target: MenuTarget, app: AppInfo) {
        // Removing from the favourites row: its card vanishes, so pick where the selection goes
        // BEFORE it disappears. (From All apps the card stays, and so does the selection.)
        if (target.inFavourites) pendingSelection = selectionAfterRemoving(app, state.favourites)
        onToggleFavourite(app)
        menuFor = null
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(COLUMNS),
        modifier = modifier.fillMaxSize(),
        // Keep content away from the screen edges: TVs can crop the outer few percent.
        contentPadding = PaddingValues(horizontal = 48.dp, vertical = 27.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        if (startOnFavourites) {
            sectionTitle("Favourites")
            // The whole row is one full-width item of the grid.
            item(span = { GridItemSpan(maxLineSpan) }) {
                LazyRow(
                    // A fence: at either end of the row, Left/Right stay put instead of the
                    // selection jumping to whatever card in "All apps" is nearest that way.
                    modifier = Modifier
                        .focusProperties {
                            onExit = {
                                if (requestedFocusDirection == FocusDirection.Left ||
                                    requestedFocusDirection == FocusDirection.Right
                                ) {
                                    cancelFocusChange()
                                }
                            }
                        }
                        .focusGroup(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    // Room for a selected card to grow without its outline being cut off.
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                ) {
                    itemsIndexed(state.favourites, key = { _, app -> app.packageName }) { index, app ->
                        val isStartingCard = index == 0
                        val target = MenuTarget(app.packageName, inFavourites = true)
                        AppCardWithMenu(
                            app = app,
                            menuOpen = menuFor == target,
                            isFavourite = true,
                            onClick = { onAppClick(app) },
                            onLongClick = { menuFor = target },
                            onToggleFavourite = { toggleFavourite(target, app) },
                            onAppInfo = { onAppInfo(app); menuFor = null },
                            onDismissMenu = { menuFor = null },
                            modifier = Modifier
                                .width(FavouriteCardWidth)
                                .focusRequester(favouriteFocus.getOrPut(app.packageName) { FocusRequester() })
                                .startingCard(isStartingCard),
                        )
                        if (isStartingCard) {
                            SelectOnce(firstCardFocus, initialFocusDone) { initialFocusDone = true }
                        }
                    }
                }
            }
        }

        sectionTitle("All apps", modifier = Modifier.padding(top = 8.dp))
        itemsIndexed(state.allApps, key = { _, app -> app.packageName }) { index, app ->
            val isStartingCard = !startOnFavourites && index == 0
            val target = MenuTarget(app.packageName, inFavourites = false)
            AppCardWithMenu(
                app = app,
                menuOpen = menuFor == target,
                isFavourite = isFavourite(app),
                onClick = { onAppClick(app) },
                onLongClick = { menuFor = target },
                onToggleFavourite = { toggleFavourite(target, app) },
                onAppInfo = { onAppInfo(app); menuFor = null },
                onDismissMenu = { menuFor = null },
                modifier = Modifier.startingCard(isStartingCard),
            )
            if (isStartingCard) {
                SelectOnce(firstCardFocus, initialFocusDone) { initialFocusDone = true }
            }
        }
    }

    // After a removal: once the card is really gone, select the one that took its place.
    pendingSelection?.let { pending ->
        // Re-runs whenever the favourites change; saving takes a moment, so wait for it.
        LaunchedEffect(pending, state.favourites) {
            if (state.favourites.any { it.packageName == pending.removed }) return@LaunchedEffect
            withFrameNanos { } // wait one frame, so the row has redrawn without the card
            // No favourites left: the row is gone, so go to the first card in All apps.
            val handle = pending.next?.let { favouriteFocus[it] } ?: firstCardFocus
            handle.requestFocus()
            pendingSelection = null
        }
    }
}

/**
 * NEW: a card with its long-press menu. The Box stacks them in the same slot, so the menu
 * (a Popup) positions itself relative to this card. While the menu is open the card stays
 * highlighted, even though the selection has moved into the menu.
 */
@Composable
private fun AppCardWithMenu(
    app: AppInfo,
    menuOpen: Boolean,
    isFavourite: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavourite: () -> Unit,
    onAppInfo: () -> Unit,
    onDismissMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box {
        AppCard(
            app = app,
            onClick = onClick,
            onLongClick = onLongClick,
            highlighted = menuOpen,
            modifier = modifier,
        )
        if (menuOpen) {
            AppMenu(
                isFavourite = isFavourite,
                onToggleFavourite = onToggleFavourite,
                onAppInfo = onAppInfo,
                onDismiss = onDismissMenu,
            )
        }
    }
}

/** NEW: identifies one card on screen: which app, and whether it's the one in the favourites row. */
private data class MenuTarget(val packageName: String, val inFavourites: Boolean)

/** After removing favourite [removed], select favourite [next], or the first app if [next] is null. */
private data class PendingSelection(val removed: String, val next: String?)

/**
 * Which card should be selected after [app] is removed from [favourites]: the one that slides
 * into its place, or its left neighbour if it was last, or none if it was the only favourite.
 */
private fun selectionAfterRemoving(app: AppInfo, favourites: List<AppInfo>): PendingSelection {
    val index = favourites.indexOfFirst { it.packageName == app.packageName }
    val remaining = favourites.filter { it.packageName != app.packageName }
    // e.g. removing index 2 of 5 -> select index 2 of the remaining 4 (the card that slid left);
    // removing the last -> select the new last; removing the only one -> lastIndex is -1 -> null.
    val next = remaining.getOrNull(minOf(index, remaining.lastIndex))?.packageName
    return PendingSelection(removed = app.packageName, next = next)
}

/**
 * Puts the selection on the card holding [focusRequester], once, when that card first exists
 * (earlier would crash). [alreadyDone] stops it re-selecting the card each time it scrolls
 * back into view; [onDone] records that it has happened.
 */
@Composable
private fun SelectOnce(focusRequester: FocusRequester, alreadyDone: Boolean, onDone: () -> Unit) {
    if (alreadyDone) return
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        onDone()
    }
}

/** A section heading that spans the full width of the grid instead of sitting in one cell. */
private fun LazyGridScope.sectionTitle(text: String, modifier: Modifier = Modifier) {
    item(span = { GridItemSpan(maxLineSpan) }) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier,
        )
    }
}

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun HomeScreenPreview() {
    val fakeApps = listOf("Netflix", "YouTube", "SmartTube", "Hotstar", "Prime Video", "Spotify", "Vyla TV")
        .map { name -> AppInfo(packageName = name, label = name, icon = ImageBitmap(128, 128), banner = null) }
    PlainTheme {
        HomeScreen(
            state = HomeUiState(isLoading = false, favourites = fakeApps.take(4), allApps = fakeApps),
            onAppClick = {},
            onToggleFavourite = {},
            onAppInfo = {},
        )
    }
}
