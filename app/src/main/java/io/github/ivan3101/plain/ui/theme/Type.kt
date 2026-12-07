package io.github.ivan3101.plain.ui.theme

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.tv.material3.Typography
import io.github.ivan3101.plain.R

// Both fonts are bundled in res/font (no internet needed) and are "variable" fonts: one file
// holds every weight. Each Font() below picks a weight from that file. Licences: /licenses.

@OptIn(ExperimentalTextApi::class)
private fun variableFont(resId: Int, weight: FontWeight) = Font(
    resId = resId,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

/** Inter: a clean, very legible typeface for all regular text. */
val InterFamily = FontFamily(
    variableFont(R.font.inter, FontWeight.Normal),
    variableFont(R.font.inter, FontWeight.Medium),
    variableFont(R.font.inter, FontWeight.SemiBold),
    variableFont(R.font.inter, FontWeight.Bold),
)

/** Space Grotesk, light: the clock's face, the one "statement" text on screen. */
val ClockFamily = FontFamily(
    variableFont(R.font.space_grotesk, FontWeight.Light),
)

/** The TV library's default text styles (sizes, line heights), switched to Inter. */
private val Defaults = Typography()
private fun TextStyle.inInter() = copy(fontFamily = InterFamily)

val Typography = Typography(
    displayLarge = Defaults.displayLarge.inInter(),
    displayMedium = Defaults.displayMedium.inInter(),
    displaySmall = Defaults.displaySmall.inInter(),
    headlineLarge = Defaults.headlineLarge.inInter(),
    headlineMedium = Defaults.headlineMedium.inInter(),
    headlineSmall = Defaults.headlineSmall.inInter(),
    titleLarge = Defaults.titleLarge.inInter(),
    titleMedium = Defaults.titleMedium.inInter(),
    titleSmall = Defaults.titleSmall.inInter(),
    bodyLarge = Defaults.bodyLarge.inInter(),
    bodyMedium = Defaults.bodyMedium.inInter(),
    bodySmall = Defaults.bodySmall.inInter(),
    labelLarge = Defaults.labelLarge.inInter(),
    labelMedium = Defaults.labelMedium.inInter(),
    labelSmall = Defaults.labelSmall.inInter(),
)
