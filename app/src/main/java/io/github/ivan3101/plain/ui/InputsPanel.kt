package io.github.ivan3101.plain.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.ivan3101.plain.R
import io.github.ivan3101.plain.data.TvInput
import io.github.ivan3101.plain.ui.theme.InterFamily

/** One input tile: an icon over the input's name. */
private val TileWidth = 76.dp
private val TileHeight = 68.dp
private val TileCornerRadius = 14.dp
private val TileShape = RoundedCornerShape(TileCornerRadius)

/** Space around the tiles and between them. Leaves room for the selected tile to grow. */
private val StripPadding = 8.dp

/** The strip's corners follow the tiles' corners, one padding further out. */
private val StripShape = RoundedCornerShape(TileCornerRadius + StripPadding)

/**
 * Space between the Inputs button and the strip. The button sits inside the dock, whose top edge
 * is 28 dp above the button, so this leaves the strip floating about 12 dp clear of the dock.
 */
private val GapFromButton = 40.dp

/**
 * The TV inputs (HDMI ports, Live TV) as a row of tiles that opens from the dock's Inputs button.
 * Place it next to the button (in the same parent): like the app menu, it opens above the
 * button when there's no room below. ◀ ▶ move along the row, OK switches to that input,
 * Back closes it ([onDismiss]).
 */
@Composable
fun InputsPanel(
    inputs: List<TvInput>,
    onInputClick: (TvInput) -> Unit,
    onDismiss: () -> Unit,
) {
    val density = LocalDensity.current
    val gapPx = with(density) { GapFromButton.roundToPx() }
    val edgeMarginPx = with(density) { PopupEdgeMargin.roundToPx() }
    // Shared with AppMenu: centred on the button, but kept clear of the screen's edges.
    val positioner = remember(gapPx, edgeMarginPx) { BelowOrAboveCard(gapPx, edgeMarginPx) }
    Popup(
        popupPositionProvider = positioner,
        onDismissRequest = onDismiss,
        // focusable: the strip takes the remote's selection, and Back closes it.
        properties = PopupProperties(focusable = true),
    ) {
        PopupPanel(
            shape = StripShape,
            modifier = Modifier
                .growIn { positioner.growOrigin } // grows out of the Inputs button as it opens
                .ignoreHeldOkPress(), // shared with AppMenu: a held OK can't pick the first tile
        ) {
            Row(
                modifier = Modifier.padding(StripPadding),
                horizontalArrangement = Arrangement.spacedBy(StripPadding),
            ) {
                if (inputs.isEmpty()) {
                    Text(
                        text = stringResource(R.string.inputs_none),
                        modifier = Modifier.padding(12.dp),
                    )
                }
                inputs.forEach { input ->
                    InputTile(input = input, onClick = { onInputClick(input) })
                }
            }
        }
    }
}

/**
 * One input in the strip. It's a Card, like the dock's buttons, so it gets the same selected look:
 * a lighter fill, a white outline, and a slight grow.
 */
@Composable
private fun InputTile(input: TvInput, onClick: () -> Unit) {
    val outline = Border(border = BorderStroke(3.dp, MaterialTheme.colorScheme.border), shape = TileShape)
    Card(
        onClick = onClick,
        modifier = Modifier.size(width = TileWidth, height = TileHeight),
        shape = CardDefaults.shape(shape = TileShape),
        // contentColor: the colour the name's text picks up; brighter while selected.
        colors = CardDefaults.colors(
            containerColor = Color.White.copy(alpha = 0.08f),
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            focusedContainerColor = Color.White.copy(alpha = 0.18f),
            focusedContentColor = MaterialTheme.colorScheme.onSurface,
        ),
        scale = CardDefaults.scale(focusedScale = SelectedScale, pressedScale = PressedScale),
        border = CardDefaults.border(border = Border.None, focusedBorder = outline),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                painter = painterResource(
                    if (input.kind == TvInput.Kind.Hdmi) R.drawable.ic_input_hdmi else R.drawable.ic_input_tv
                ),
                contentDescription = null, // the name is right under it
                tint = MaterialTheme.colorScheme.primary, // the accent colour
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(text = input.label, style = TileLabelStyle, maxLines = 1)
        }
    }
}

private val TileLabelStyle = TextStyle(
    fontFamily = InterFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 11.sp,
    lineHeight = 14.sp,
)
