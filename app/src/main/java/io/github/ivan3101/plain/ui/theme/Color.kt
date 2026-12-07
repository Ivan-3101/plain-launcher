package io.github.ivan3101.plain.ui.theme

import androidx.compose.ui.graphics.Color

// Plain's palette (from the v1 design). Colors are written as 0xAARRGGBB:
// AA = opacity (FF = solid), then red, green and blue, each 00-FF.

/** The screen behind everything: near-black, easy on the eyes in a dark room. */
val Background = Color(0xFF0E0F11)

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

/** The one accent colour, used sparingly (e.g. input icons). */
val Accent = Color(0xFFF2A65A)
