package io.github.ivan3101.plain.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.tv.material3.ListItem
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import io.github.ivan3101.plain.R

private val MenuShape = RoundedCornerShape(12.dp)

/** Space between the card and its menu. Includes room for the card's 10% grow effect. */
private val GapFromCard = 14.dp

/**
 * The menu shown when OK is held on an app card. Place it next to the card (in the same
 * parent): it drops down just below the card, or opens above it near the bottom of the
 * screen. It only shows the choices and reports which one was picked; Back closes it.
 */
@Composable
fun AppMenu(
    isFavourite: Boolean,
    onToggleFavourite: () -> Unit,
    onAppInfo: () -> Unit,
    onDismiss: () -> Unit,
    /** If given, the menu offers "Move" (only favourites in the row can be moved). */
    onMove: (() -> Unit)? = null,
    /** Space between the card and the menu. */
    gap: Dp = GapFromCard,
) {
    val gapPx = with(LocalDensity.current) { gap.roundToPx() }
    Popup(
        popupPositionProvider = remember(gapPx) { BelowOrAboveCard(gapPx) },
        onDismissRequest = onDismiss,
        // focusable: the menu takes the remote's selection, and Back closes it.
        properties = PopupProperties(focusable = true),
    ) {
        Surface(
            shape = MenuShape,
            colors = SurfaceDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .width(240.dp)
                .shadow(elevation = 12.dp, shape = MenuShape)
                .ignoreHeldOkPress(),
        ) {
            Column(
                modifier = Modifier.padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (onMove != null) {
                    MenuItem(text = stringResource(R.string.menu_move), onClick = onMove)
                }
                val favouriteText = if (isFavourite) R.string.menu_remove_favourite else R.string.menu_add_favourite
                MenuItem(text = stringResource(favouriteText), onClick = onToggleFavourite)
                MenuItem(text = stringResource(R.string.menu_app_info), onClick = onAppInfo)
            }
        }
    }
}

/**
 * Decides where the menu goes. Android passes in the card's rectangle on screen
 * ([anchorBounds]), the screen size and the menu's size; we return the menu's top-left corner.
 */
internal class BelowOrAboveCard(private val gapPx: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        // Centred under the card, but never past the left or right edge of the screen.
        val x = (anchorBounds.center.x - popupContentSize.width / 2)
            .coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
        // Below the card if it fits; otherwise above it.
        val below = anchorBounds.bottom + gapPx
        val y = if (below + popupContentSize.height <= windowSize.height) {
            below
        } else {
            (anchorBounds.top - gapPx - popupContentSize.height).coerceAtLeast(0)
        }
        return IntOffset(x, y)
    }
}

/**
 * The menu opens while OK is still held down (that's what a long press is). Without this,
 * the rest of that press, its repeats and the final release, would reach the menu's first
 * item and "click" it. So until that press is over, OK is swallowed; other keys pass through.
 */
@Composable
internal fun Modifier.ignoreHeldOkPress(): Modifier {
    var waitingForRelease by remember { mutableStateOf(true) }
    return onPreviewKeyEvent { event ->
        val isOk = event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter
        when {
            !isOk || !waitingForRelease -> false // not ours to handle: let it through
            event.type == KeyEventType.KeyUp -> {
                waitingForRelease = false // the long press is over
                true // swallow the release so it doesn't count as a click
            }
            event.nativeKeyEvent.repeatCount > 0 -> true // still held: swallow the repeat
            else -> {
                waitingForRelease = false // a fresh press: OK was already released
                false // let this one through as a normal click
            }
        }
    }
}

/** One selectable line in the menu. */
@Composable
private fun MenuItem(text: String, onClick: () -> Unit) {
    ListItem(
        selected = false,
        onClick = onClick,
        headlineContent = { Text(text) },
    )
}
