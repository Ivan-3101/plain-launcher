package io.github.ivan3101.plain.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import io.github.ivan3101.plain.R
import io.github.ivan3101.plain.ui.theme.InterFamily

/** Space between the card and its menu. Includes room for the card's 10% grow effect. */
private val GapFromCard = 14.dp

/** The menu's round buttons. The selected one widens to fit its name. */
private val MenuButtonSize = 44.dp

/** Space around the buttons and between them. Leaves room for the selected button to grow. */
private val MenuPadding = 8.dp

/** Fully rounded ends: a circle while a button is as wide as it is tall, a pill when wider. */
private val PillShape = RoundedCornerShape(percent = 50)

/** The selected button grows a little less than dock items do, so a wide pill doesn't bump its neighbours. */
private const val MenuSelectedScale = 1.05f

/**
 * The menu shown when OK is held on an app card: a capsule of round icon buttons. Place it next
 * to the card (in the same parent): it drops down just below the card, or opens above it near the
 * bottom of the screen. ◀ ▶ move between the buttons; the selected one shows its name. It only
 * reports which one was picked; Back closes it.
 */
@Composable
fun AppMenu(
    isFavourite: Boolean,
    onToggleFavourite: () -> Unit,
    onAppInfo: () -> Unit,
    onDismiss: () -> Unit,
    /** If given, the menu offers "Move" (only favourites in the row can be moved). */
    onMove: (() -> Unit)? = null,
) {
    val density = LocalDensity.current
    val gapPx = with(density) { GapFromCard.roundToPx() }
    val edgeMarginPx = with(density) { PopupEdgeMargin.roundToPx() }
    Popup(
        popupPositionProvider = remember(gapPx, edgeMarginPx) { BelowOrAboveCard(gapPx, edgeMarginPx) },
        onDismissRequest = onDismiss,
        // focusable: the menu takes the remote's selection, and Back closes it.
        properties = PopupProperties(focusable = true),
    ) {
        PopupPanel(shape = PillShape, modifier = Modifier.ignoreHeldOkPress()) {
            Row(
                modifier = Modifier.padding(MenuPadding),
                horizontalArrangement = Arrangement.spacedBy(MenuPadding),
            ) {
                if (onMove != null) {
                    MenuButton(R.drawable.ic_move, stringResource(R.string.menu_move), onMove)
                }
                if (isFavourite) {
                    MenuButton(R.drawable.ic_star_off, stringResource(R.string.menu_remove_favourite), onToggleFavourite)
                } else {
                    MenuButton(R.drawable.ic_star, stringResource(R.string.menu_add_favourite), onToggleFavourite)
                }
                MenuButton(R.drawable.ic_info, stringResource(R.string.menu_app_info), onAppInfo)
            }
        }
    }
}

/** Popups keep at least this much space from the screen's left and right edges (the dock's side margin). */
internal val PopupEdgeMargin = 48.dp

/**
 * Decides where the menu goes. Android passes in the card's rectangle on screen
 * ([anchorBounds]), the screen size and the menu's size; we return the menu's top-left corner.
 * [edgeMarginPx] is the space to keep from the screen's left and right edges.
 */
internal class BelowOrAboveCard(private val gapPx: Int, private val edgeMarginPx: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        // Centred under the card, but never closer than the margin to the left or right edge.
        // (If the menu is too wide for that, it starts at the left margin.)
        val minX = edgeMarginPx
        val maxX = (windowSize.width - popupContentSize.width - edgeMarginPx).coerceAtLeast(minX)
        val x = (anchorBounds.center.x - popupContentSize.width / 2).coerceIn(minX, maxX)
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

/** The popup panels' thin outline. */
private val PopupBorderColor = Color.White.copy(alpha = 0.12f)

/**
 * The panel behind a popup (the Inputs strip, the app menu): the dock's colour, but solid,
 * so the app cards behind it don't show through; a thin outline; and a shadow to lift it off
 * whatever is behind. [content] goes inside, with no padding added.
 */
@Composable
internal fun PopupPanel(
    shape: Shape,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    // compositeOver = "this see-through colour laid on top of that one", giving one solid colour.
    val fill = Color.White.copy(alpha = 0.06f).compositeOver(MaterialTheme.colorScheme.background)
    Surface(
        modifier = modifier.shadow(elevation = 12.dp, shape = shape),
        shape = shape,
        // contentColor: the colour text inside picks up unless it sets its own.
        colors = SurfaceDefaults.colors(containerColor = fill, contentColor = MaterialTheme.colorScheme.onSurface),
        border = Border(border = BorderStroke(1.dp, PopupBorderColor), shape = shape),
        content = content,
    )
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

/**
 * One round icon button in the menu. While it's selected it widens into a pill and shows [label]
 * next to the icon. It's a Card, like the dock's buttons, so it gets the same selected look.
 */
@Composable
private fun MenuButton(@DrawableRes icon: Int, label: String, onClick: () -> Unit) {
    // Is the remote's selection on this button? onFocusChanged keeps it up to date.
    var selected by remember { mutableStateOf(false) }
    val outline = Border(border = BorderStroke(3.dp, MaterialTheme.colorScheme.border), shape = PillShape)
    Card(
        onClick = onClick,
        modifier = Modifier
            .height(MenuButtonSize)
            .widthIn(min = MenuButtonSize)
            .onFocusChanged { selected = it.hasFocus },
        shape = CardDefaults.shape(shape = PillShape),
        colors = CardDefaults.colors(
            containerColor = Color.White.copy(alpha = 0.08f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            focusedContainerColor = Color.White.copy(alpha = 0.18f),
            focusedContentColor = MaterialTheme.colorScheme.onSurface,
        ),
        scale = CardDefaults.scale(focusedScale = MenuSelectedScale),
        border = CardDefaults.border(border = Border.None, focusedBorder = outline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                // Selected: room for the name, padded at both ends. Otherwise: a square, icon centred.
                .then(if (selected) Modifier.padding(start = 14.dp, end = 16.dp) else Modifier.width(MenuButtonSize)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                painter = painterResource(icon),
                // With the name hidden, the icon carries it for screen readers.
                contentDescription = if (selected) null else label,
                modifier = Modifier.size(18.dp),
            )
            if (selected) {
                Spacer(Modifier.width(6.dp))
                Text(text = label, style = MenuLabelStyle, maxLines = 1)
            }
        }
    }
}

private val MenuLabelStyle = TextStyle(
    fontFamily = InterFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 12.sp,
    lineHeight = 16.sp,
)
