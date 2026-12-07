package io.github.ivan3101.plain.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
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
import io.github.ivan3101.plain.data.TvInput
import io.github.ivan3101.plain.ui.theme.InterFamily
import io.github.ivan3101.plain.ui.theme.PlainTheme
import kotlinx.coroutines.launch

/** How many cards fit across the screen in "All apps". */
private const val COLUMNS = 5

/** Favourite cards are bigger than "All apps" cards: they're what you open most. */
private val FavouriteCardWidth = 196.dp

/** Input tiles are compact: an icon and a short name. */
private val InputCardWidth = 150.dp
private val InputCardHeight = 56.dp

/**
 * A fence for a horizontal row: at either end, Left/Right stay put instead of the selection
 * jumping to whatever card in another section is nearest that way. Up/Down still leave.
 */
private fun Modifier.rowFocusFence(): Modifier = this
    .focusProperties {
        onExit = {
            if (requestedFocusDirection == FocusDirection.Left ||
                requestedFocusDirection == FocusDirection.Right
            ) {
                cancelFocusChange()
            }
        }
    }
    .focusGroup()

/**
 * Plain's home screen: favourites on top, then every app.
 * [onAppClick] runs when one is chosen; the others run from the long-press menu.
 */
@Composable
fun HomeScreen(
    state: HomeUiState,
    onAppClick: (AppInfo) -> Unit,
    onToggleFavourite: (AppInfo) -> Unit,
    onSaveFavouriteOrder: (List<String>) -> Unit,
    onAppInfo: (AppInfo) -> Unit,
    onInputClick: (TvInput) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Loading takes a fraction of a second: show just the background rather than a flickering spinner.
    if (state.isLoading) return

    // Which card's menu is open (app + section, since an app can be in both); null if none.
    var menuFor by remember { mutableStateOf<MenuTarget?>(null) }

    // One focus handle per favourite card, looked up by package name, so code can select any
    // of them. A plain map, not state: adding a handle doesn't need the screen to redraw.
    val favouriteFocus = remember { mutableMapOf<String, FocusRequester>() }
    // Set when a favourite is removed: what was removed, and what to select once it's gone.
    var pendingSelection by remember { mutableStateOf<PendingSelection?>(null) }

    // MOVE MODE: the move in progress, or null when not moving.
    var moving by remember { mutableStateOf<MoveSession?>(null) }
    val isMoving = moving?.saving == false // moving and not yet dropped
    // While moving (and saving), the row shows the move's temporary order, not the saved one.
    val shownFavourites = moving?.let { session ->
        val byPackage = state.favourites.associateBy { it.packageName }
        session.order.mapNotNull { byPackage[it] }
    } ?: state.favourites
    // The row's scroll position, so the row can follow a card being moved.
    val rowState = rememberLazyListState()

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

    // What the menu's "Move" does: start a move with the current order.
    fun startMoving(app: AppInfo) {
        moving = MoveSession(packageName = app.packageName, order = state.favourites.map { it.packageName })
        menuFor = null
    }

    // While moving, the remote's keys drive the move instead of moving the selection.
    // Returns true when the key was used (so nothing else sees it).
    fun handleMoveKey(event: KeyEvent): Boolean {
        val session = moving ?: return false
        if (session.saving) return false
        val isDown = event.type == KeyEventType.KeyDown
        return when (event.key) {
            Key.DirectionLeft, Key.DirectionRight -> {
                if (isDown) {
                    val step = if (event.key == Key.DirectionLeft) -1 else 1
                    val newOrder = session.order.moved(session.packageName, step)
                    val newIndex = newOrder.indexOf(session.packageName)

                    // One scroll decision per press, made now (not later, where it fought the swap):
                    // if the card's next spot is fully on screen, hold the row still; if it's past
                    // an edge, shift the row by exactly one card, so the card stays put on screen
                    // and the row slides under it. All favourite cards are the same width.
                    // "Fully visible" = inside the row's end padding, not just on screen: a selected
                    // card grows 10%, and that padding is the room its outline needs. (Offsets start
                    // at 0 after the left padding; the right padding is afterContentPadding.)
                    val info = rowState.layoutInfo
                    val fullyVisible = info.visibleItemsInfo
                        .filter { it.offset >= 0 && it.offset + it.size <= info.viewportEndOffset - info.afterContentPadding }
                        .map { it.index }
                    val shift = when {
                        fullyVisible.isEmpty() -> 0
                        newIndex > fullyVisible.max() -> 1  // past the right edge
                        newIndex < fullyVisible.min() -> -1 // past the left edge
                        else -> 0
                    }
                    // requestScrollToItem: hold (or shift) the row by POSITION during the swap.
                    // Without it, the row tries to keep the moving card fixed and hides the swap.
                    val firstIndex = rowState.firstVisibleItemIndex + shift
                    if (firstIndex < 0) {
                        rowState.requestScrollToItem(0, 0) // back at the very start
                    } else {
                        rowState.requestScrollToItem(firstIndex, rowState.firstVisibleItemScrollOffset)
                    }
                    moving = session.copy(order = newOrder)
                }
                true
            }
            Key.DirectionUp, Key.DirectionDown -> true // stay in the row while moving
            Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                when {
                    // A fresh press starts: remember it, so its release can finish the move.
                    isDown && event.nativeKeyEvent.repeatCount == 0 -> moving = session.copy(okPressed = true)
                    // Released after a fresh press: drop the card here and save the order.
                    // (A release without a fresh press is the tail of the OK that chose "Move".)
                    !isDown && session.okPressed -> {
                        onSaveFavouriteOrder(session.order)
                        moving = session.copy(saving = true)
                    }
                }
                true
            }
            else -> false // e.g. Back: handled by BackHandler below
        }
    }

    val favouritesTitle = stringResource(if (isMoving) R.string.move_hint else R.string.section_favourites)
    val inputsTitle = stringResource(R.string.section_inputs)
    val allAppsTitle = stringResource(R.string.section_all_apps)

    // The whole screen's scroll position, so code can scroll it (back to the top, below).
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    // For the top row: whenever the selection enters it (including at startup), scroll the
    // screen all the way up, so the clock keeps its margin instead of being nudged to the edge.
    fun Modifier.scrollToTopWhenSelected(isTopRow: Boolean): Modifier =
        if (!isTopRow) this else onFocusChanged { focus ->
            if (focus.hasFocus) scope.launch { gridState.animateScrollToItem(0) }
        }

    LazyVerticalGrid(
        columns = GridCells.Fixed(COLUMNS),
        state = gridState,
        modifier = modifier
            .fillMaxSize()
            .onPreviewKeyEvent { handleMoveKey(it) },
        // Keep content away from the screen edges: TVs can crop the outer few percent.
        contentPadding = PaddingValues(horizontal = 48.dp, vertical = 27.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // The time and date, full width, at the very top.
        item(span = { GridItemSpan(maxLineSpan) }) {
            ClockHeader()
        }

        if (startOnFavourites) {
            // Title + row as one full-width item, so the title sits right above its row.
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SectionTitle(favouritesTitle)
                    LazyRow(
                        state = rowState,
                        modifier = Modifier
                            .scrollToTopWhenSelected(isTopRow = true)
                            .rowFocusFence(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        // Room for a selected card to grow without its outline being cut off.
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        itemsIndexed(shownFavourites, key = { _, app -> app.packageName }) { index, app ->
                            val isStartingCard = index == 0
                            val target = MenuTarget(app.packageName, inFavourites = true)
                            AppCardWithMenu(
                                app = app,
                                look = when {
                                    isMoving && moving?.packageName == app.packageName -> CardLook.Moving
                                    menuFor == target -> CardLook.Highlighted
                                    else -> CardLook.Normal
                                },
                                menuOpen = menuFor == target,
                                isFavourite = true,
                                onClick = { onAppClick(app) },
                                onLongClick = { menuFor = target },
                                onToggleFavourite = { toggleFavourite(target, app) },
                                onAppInfo = { onAppInfo(app); menuFor = null },
                                onMove = { startMoving(app) },
                                onDismissMenu = { menuFor = null },
                                // Slide smoothly to a new spot when the order changes (moves, adds,
                                // removes) instead of jumping. Must go on the item's outermost layout.
                                modifier = Modifier.animateItem(),
                                cardModifier = Modifier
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
        }

        if (state.inputs.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SectionTitle(inputsTitle)
                    LazyRow(
                        modifier = Modifier
                            // Top row only if there are no favourites above it.
                            .scrollToTopWhenSelected(isTopRow = !startOnFavourites)
                            .rowFocusFence(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        // Room for a selected tile to grow without its outline being cut off.
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        items(state.inputs, key = { it.id }) { input ->
                            InputCard(
                                input = input,
                                onClick = { onInputClick(input) },
                                modifier = Modifier.size(width = InputCardWidth, height = InputCardHeight),
                            )
                        }
                    }
                }
            }
        }

        sectionTitle(allAppsTitle, modifier = Modifier.padding(top = 12.dp))
        itemsIndexed(state.allApps, key = { _, app -> app.packageName }) { index, app ->
            val isStartingCard = !startOnFavourites && index == 0
            val target = MenuTarget(app.packageName, inFavourites = false)
            AppCardWithMenu(
                app = app,
                look = if (menuFor == target) CardLook.Highlighted else CardLook.Normal,
                menuOpen = menuFor == target,
                isFavourite = isFavourite(app),
                onClick = { onAppClick(app) },
                onLongClick = { menuFor = target },
                onToggleFavourite = { toggleFavourite(target, app) },
                onAppInfo = { onAppInfo(app); menuFor = null },
                onMove = null, // only favourites in the row can be moved
                onDismissMenu = { menuFor = null },
                cardModifier = Modifier.startingCard(isStartingCard),
            )
            if (isStartingCard) {
                SelectOnce(firstCardFocus, initialFocusDone) { initialFocusDone = true }
            }
        }
    }

    // MOVE MODE: Back cancels. Dropping the session shows the saved (original) order again.
    BackHandler(enabled = isMoving) { moving = null }

    moving?.let { session ->
        // When a move starts, make sure the selection is on the card being moved.
        LaunchedEffect(session.packageName) {
            withFrameNanos { } // wait for the menu to close
            favouriteFocus[session.packageName]?.requestFocus()
        }
        // After OK: once storage has the new order, the move is over.
        if (session.saving) {
            LaunchedEffect(session, state.favourites) {
                if (state.favourites.map { it.packageName } == session.order) moving = null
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
 * A card with its long-press menu. The Box stacks them in the same slot, so the menu
 * (a Popup) positions itself relative to this card. [modifier] goes on the outer Box
 * (e.g. list animations); [cardModifier] goes on the card (size, focus handles).
 */
@Composable
private fun AppCardWithMenu(
    app: AppInfo,
    look: CardLook,
    menuOpen: Boolean,
    isFavourite: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavourite: () -> Unit,
    onAppInfo: () -> Unit,
    onMove: (() -> Unit)?,
    onDismissMenu: () -> Unit,
    modifier: Modifier = Modifier,
    cardModifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        AppCard(
            app = app,
            onClick = onClick,
            onLongClick = onLongClick,
            look = look,
            modifier = cardModifier,
        )
        if (menuOpen) {
            AppMenu(
                isFavourite = isFavourite,
                onToggleFavourite = onToggleFavourite,
                onAppInfo = onAppInfo,
                onDismiss = onDismissMenu,
                onMove = onMove,
            )
        }
    }
}

/** Identifies one card on screen: which app, and whether it's the one in the favourites row. */
private data class MenuTarget(val packageName: String, val inFavourites: Boolean)

/**
 * A favourite being moved. [order] is the temporary order shown while moving (nothing is
 * saved until OK). [okPressed]: a fresh OK press has started. [saving]: OK was released and
 * we're waiting for storage to confirm, still showing [order] so the row doesn't flicker back.
 */
private data class MoveSession(
    val packageName: String,
    val order: List<String>,
    val okPressed: Boolean = false,
    val saving: Boolean = false,
)

/** A copy of this list with [item] moved [step] places (-1 = left, +1 = right), staying in bounds. */
private fun List<String>.moved(item: String, step: Int): List<String> {
    val from = indexOf(item)
    val to = (from + step).coerceIn(0, lastIndex)
    if (from < 0 || from == to) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}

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
        SectionTitle(text, modifier)
    }
}

/** A section heading ("Favourites", "Inputs", "All apps"): quiet, so it labels without competing. */
@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = SectionTitleStyle,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

private val SectionTitleStyle = TextStyle(
    fontFamily = InterFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 16.sp,
    lineHeight = 20.sp,
    letterSpacing = 0.4.sp,
)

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
            onSaveFavouriteOrder = {},
            onAppInfo = {},
            onInputClick = {},
        )
    }
}
