package io.github.ivan3101.plain.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.ivan3101.plain.R
import io.github.ivan3101.plain.data.TvInput

/**
 * A compact tile for a TV input: an icon in the accent colour, then its name.
 * Looks and behaves like an app card when selected (grows, white outline).
 */
@Composable
fun InputCard(
    input: TvInput,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = CardDefaults.shape(shape = CardShape),
        colors = CardDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        scale = CardDefaults.scale(focusedScale = SelectedScale),
        border = CardDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(3.dp, MaterialTheme.colorScheme.border),
                shape = CardShape,
            ),
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // The icon sits in a slightly lighter rounded square.
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(
                        if (input.kind == TvInput.Kind.Hdmi) R.drawable.ic_input_hdmi else R.drawable.ic_input_tv
                    ),
                    contentDescription = null, // the name is right next to it
                    tint = MaterialTheme.colorScheme.primary, // the amber accent
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = input.label,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
