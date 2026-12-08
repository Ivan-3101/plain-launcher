package io.github.ivan3101.plain.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import io.github.ivan3101.plain.data.AppInfo

// Logic for the dock's row of favourites, kept apart from the screen that draws it: moving a
// favourite, and where the selection goes after one is removed.

/**
 * A favourite being moved. [order] is the temporary order shown while moving (nothing is
 * saved until OK). [okPressed]: a fresh OK press has started. [saving]: OK was released and
 * we're waiting for storage to confirm, still showing [order] so the row doesn't flicker back.
 * [startScrollIndex] and [startScrollOffset]: where the row was scrolled when the move began
 * (its first visible card, and how far that card is scrolled in), so Back can put it back.
 */
internal data class MoveSession(
    val packageName: String,
    val order: List<String>,
    val okPressed: Boolean = false,
    val saving: Boolean = false,
    val startScrollIndex: Int = 0,
    val startScrollOffset: Int = 0,
)

/**
 * While moving, the remote's keys drive the move instead of moving the selection:
 * ◀ ▶ swap the card with its neighbour, ▲ ▼ are ignored, and a full OK press (down, then up)
 * saves the order. Returns true when the key was used, so nothing else sees it.
 * [update] receives the next session; [save] receives the final order.
 */
internal fun handleMoveKey(
    event: KeyEvent,
    session: MoveSession,
    rowState: LazyListState,
    update: (MoveSession) -> Unit,
    save: (List<String>) -> Unit,
): Boolean {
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
                // and the row slides under it. All cards in the row are the same width.
                // "Fully visible" = inside the row's end padding, not just on screen: a selected
                // card grows, and that padding is the room its outline needs. (Offsets start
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
                update(session.copy(order = newOrder))
            }
            true
        }
        Key.DirectionUp, Key.DirectionDown -> true // stay in the row while moving
        Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
            when {
                // A fresh press starts: remember it, so its release can finish the move.
                isDown && event.nativeKeyEvent.repeatCount == 0 -> update(session.copy(okPressed = true))
                // Released after a fresh press: drop the card here and save the order.
                // (A release without a fresh press is the tail of the OK that chose "Move".)
                !isDown && session.okPressed -> {
                    save(session.order)
                    update(session.copy(saving = true))
                }
            }
            true
        }
        else -> false // e.g. Back: handled by the screen's BackHandler
    }
}

/** A copy of this list with [item] moved [step] places (-1 = left, +1 = right), staying in bounds. */
internal fun List<String>.moved(item: String, step: Int): List<String> {
    val from = indexOf(item)
    val to = (from + step).coerceIn(0, lastIndex)
    if (from < 0 || from == to) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}

/** After removing favourite [removed], select favourite [next], or the screen's fallback if [next] is null. */
internal data class PendingSelection(val removed: String, val next: String?)

/**
 * Which card should be selected after [app] is removed from [favourites]: the one that slides
 * into its place, or its left neighbour if it was last, or none if it was the only favourite.
 */
internal fun selectionAfterRemoving(app: AppInfo, favourites: List<AppInfo>): PendingSelection {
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
internal fun SelectOnce(focusRequester: FocusRequester, alreadyDone: Boolean, onDone: () -> Unit) {
    if (alreadyDone) return
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        onDone()
    }
}
