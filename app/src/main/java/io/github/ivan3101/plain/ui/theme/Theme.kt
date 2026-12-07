package io.github.ivan3101.plain.ui.theme

import androidx.compose.runtime.Composable
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

/** Plain is always dark: a bright home screen glares in a dark room. */
private val PlainColors = darkColorScheme(
    primary = Accent,
    background = Background,
    onBackground = TextPrimary,
    surface = Card,
    onSurface = TextPrimary,
    surfaceVariant = CardRaised,
    onSurfaceVariant = TextSecondary,
    border = FocusRing,
)

/** Wrap any screen in this so it uses Plain's colours and text styles. */
@Composable
fun PlainTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PlainColors,
        typography = Typography,
        content = content,
    )
}
