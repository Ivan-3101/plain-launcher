package io.github.ivan3101.plain.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.ListItem
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import io.github.ivan3101.plain.R
import io.github.ivan3101.plain.data.AppInfo

/**
 * The menu shown when OK is held on an app card. It only shows the choices and reports
 * which one was picked; the caller decides what each one does. Back closes it ([onDismiss]).
 */
@Composable
fun AppMenu(
    app: AppInfo,
    isFavourite: Boolean,
    onToggleFavourite: () -> Unit,
    onAppInfo: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            colors = SurfaceDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .width(360.dp)
                .ignoreHeldOkPress(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // Which app this menu is for.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(bottom = 12.dp),
                ) {
                    Image(bitmap = app.icon, contentDescription = null, modifier = Modifier.size(40.dp))
                    Text(text = app.label, style = MaterialTheme.typography.titleMedium)
                }

                val favouriteText = if (isFavourite) R.string.menu_remove_favourite else R.string.menu_add_favourite
                MenuItem(text = stringResource(favouriteText), onClick = onToggleFavourite)
                MenuItem(text = stringResource(R.string.menu_app_info), onClick = onAppInfo)
            }
        }
    }
}

/**
 * The menu opens while OK is still held down (that's what a long press is). Without this,
 * the rest of that press, its repeats and the final release, would reach the menu's first
 * item and "click" it. So until that press is over, OK is swallowed; other keys pass through.
 */
@Composable
private fun Modifier.ignoreHeldOkPress(): Modifier {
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
