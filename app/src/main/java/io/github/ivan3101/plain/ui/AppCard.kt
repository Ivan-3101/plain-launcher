package io.github.ivan3101.plain.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.ivan3101.plain.data.AppInfo

/** Corner rounding for every card. internal: shared with InputCard, hidden outside the app. */
internal val CardShape = RoundedCornerShape(10.dp)

/** How much a selected card grows: 1.1 = 10% bigger. */
internal const val SelectedScale = 1.1f

/** How a card looks, beyond the usual "grows with a white outline when selected". */
enum class CardLook {
    /** Plain card; selected look only when the remote's selection is on it. */
    Normal,
    /** Looks selected even without the selection, e.g. while its menu is open. */
    Highlighted,
    /** Being moved: amber outline, so it's clearly different from a normal selection. */
    Moving,
}

/**
 * One app as a 16:9 card. When the remote's selection lands on it, it grows
 * slightly and gets a white outline, so you always know where you are.
 */
@Composable
fun AppCard(
    app: AppInfo,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    look: CardLook = CardLook.Normal,
) {
    val outlineColor = if (look == CardLook.Moving) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.border
    val outline = Border(border = BorderStroke(3.dp, outlineColor), shape = CardShape)
    val alwaysSelectedLook = look != CardLook.Normal
    Card(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.aspectRatio(16f / 9f),
        shape = CardDefaults.shape(shape = CardShape),
        colors = CardDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        // scale/border = how it looks normally; focusedScale/focusedBorder = when selected.
        scale = CardDefaults.scale(
            scale = if (alwaysSelectedLook) SelectedScale else 1f,
            focusedScale = SelectedScale,
        ),
        border = CardDefaults.border(
            border = if (alwaysSelectedLook) outline else Border.None,
            focusedBorder = outline,
        ),
    ) {
        if (app.banner != null) {
            // The banner usually contains the app's name, so no extra label.
            Image(
                bitmap = app.banner,
                contentDescription = app.label,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            // No banner: show the icon with the name underneath.
            Column(
                modifier = Modifier.fillMaxSize().padding(8.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(bitmap = app.icon, contentDescription = null, modifier = Modifier.size(36.dp))
                Spacer(Modifier.height(6.dp))
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
