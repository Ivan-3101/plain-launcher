package io.github.ivan3101.plain.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.tv.material3.Icon
import androidx.tv.material3.ListItem
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import io.github.ivan3101.plain.R
import io.github.ivan3101.plain.data.TvInput
import io.github.ivan3101.plain.ui.theme.InterFamily

private val PanelShape = RoundedCornerShape(16.dp)

/**
 * The list of TV inputs (HDMI ports, Live TV) that opens from the dock's Inputs button.
 * Place it next to the button (in the same parent): like the app menu, it opens above the
 * button when there's no room below. OK picks an input; Back closes it ([onDismiss]).
 */
@Composable
fun InputsPanel(
    inputs: List<TvInput>,
    onInputClick: (TvInput) -> Unit,
    onDismiss: () -> Unit,
) {
    val gapPx = with(LocalDensity.current) { 14.dp.roundToPx() }
    Popup(
        popupPositionProvider = remember(gapPx) { BelowOrAboveCard(gapPx) }, // shared with AppMenu
        onDismissRequest = onDismiss,
        // focusable: the panel takes the remote's selection, and Back closes it.
        properties = PopupProperties(focusable = true),
    ) {
        Surface(
            shape = PanelShape,
            colors = SurfaceDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .width(260.dp)
                .shadow(elevation = 12.dp, shape = PanelShape)
                .ignoreHeldOkPress(), // shared with AppMenu: a held OK can't pick the first entry
        ) {
            Column(
                modifier = Modifier.padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.dock_inputs),
                    style = PanelTitleStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp),
                )
                if (inputs.isEmpty()) {
                    Text(
                        text = stringResource(R.string.inputs_none),
                        modifier = Modifier.padding(12.dp),
                    )
                }
                inputs.forEach { input ->
                    ListItem(
                        selected = false,
                        onClick = { onInputClick(input) },
                        headlineContent = { Text(input.label) },
                        // leadingContent: the list row's slot for an icon at the start.
                        leadingContent = {
                            Icon(
                                painter = painterResource(
                                    if (input.kind == TvInput.Kind.Hdmi) R.drawable.ic_input_hdmi else R.drawable.ic_input_tv
                                ),
                                contentDescription = null, // the name is right next to it
                                tint = MaterialTheme.colorScheme.primary, // the amber accent
                                modifier = Modifier.size(20.dp),
                            )
                        },
                    )
                }
            }
        }
    }
}

private val PanelTitleStyle = TextStyle(
    fontFamily = InterFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 14.sp,
    lineHeight = 18.sp,
    letterSpacing = 0.4.sp,
)
