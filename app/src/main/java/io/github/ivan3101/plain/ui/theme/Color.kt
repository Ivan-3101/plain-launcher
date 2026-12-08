package io.github.ivan3101.plain.ui.theme

import androidx.compose.ui.graphics.Color

// Plain's palette. Colors are written as 0xAARRGGBB:
// AA = opacity (FF = solid), then red, green and blue, each 00-FF.

/**
 * The screen behind everything: pure black, so only the clock and the dock show. Chosen on the TV
 * over a near-black (#0E0F11). On this LCD-type (QLED) screen black pixels block the backlight
 * rather than switch off, but it still looks deepest; on OLED screens they'd be truly off.
 */
val Background = Color(0xFF000000)

/** Cards and panels, one step lighter than the background. */
val Card = Color(0xFF1A1B1F)

/** Slightly lighter again: icon wells and pressed states. */
val CardRaised = Color(0xFF26272C)

/** Main text. Not pure white, which glares on a TV. */
val TextPrimary = Color(0xFFECECEE)

/** Secondary text: dates, hints, section titles. */
val TextSecondary = Color(0xFFA1A1A8)

/** The outline around whatever the remote has selected. */
val FocusRing = Color(0xFFF4F4F5)

/**
 * The one accent colour, used sparingly: input icons, the outline and hint while moving an app,
 * and the favourite stars in All apps. Sky blue; amber (#F2A65A) until v0.2.0.
 */
val Accent = Color(0xFF7DD3FC)

/** Warning red for actions that remove something (Uninstall): the selected button's outline. */
val Danger = Color(0xFFF87171)

/** Text and icon on a selected warning button: a light red, easy to read on its dark red fill. */
val DangerText = Color(0xFFFECACA)
