package io.github.ivan3101.plain.ui

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.ivan3101.plain.ui.theme.ClockFamily
import io.github.ivan3101.plain.ui.theme.InterFamily
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** How big the clock is drawn. */
enum class ClockSize {
    /** The home screen's statement clock: huge thin time, with the date underneath. */
    Large,
    /** A quiet corner clock (e.g. on the All apps screen): just the time, in grey. */
    Small,
}

/**
 * The time ("8:42") and, at [ClockSize.Large], the date ("Monday, 8 December").
 * Follows the TV's 12/24-hour setting and updates exactly on the minute.
 */
@Composable
fun Clock(size: ClockSize, modifier: Modifier = Modifier) {
    // produceState: run this coroutine, and treat each value it sets as state to draw.
    val now by produceState(initialValue = LocalDateTime.now()) {
        while (true) {
            value = LocalDateTime.now()
            // Sleep until the next minute starts, instead of checking every second.
            val millisIntoMinute = value.second * 1_000L + value.nano / 1_000_000L
            delay(60_000L - millisIntoMinute)
        }
    }

    // The TV's own 12/24-hour setting (Settings > System > Date & time).
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    val time = now.format(if (is24Hour) TIME_24H else TIME_12H)
    val large = size == ClockSize.Large
    val timeColor = if (large) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier = modifier) {
        Row {
            Text(
                text = time,
                style = if (large) LargeTimeStyle else SmallTimeStyle,
                color = timeColor,
                modifier = Modifier.alignByBaseline(), // line the text bottoms up
            )
            if (!is24Hour) {
                Text(
                    text = now.format(AM_PM),
                    style = DetailStyle.copy(fontSize = if (large) 26.sp else 16.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .alignByBaseline()
                        .padding(start = 8.dp),
                )
            }
        }
        if (large) {
            Text(
                text = now.format(DATE),
                style = DetailStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp), // optical alignment with the big digits
            )
        }
    }
}

/** Huge and thin: on the Dock home screen, the clock is the one "statement" on screen. */
private val LargeTimeStyle = TextStyle(
    fontFamily = ClockFamily,
    fontWeight = FontWeight.Light,
    fontSize = 96.sp,
    lineHeight = 96.sp,
    letterSpacing = (-3).sp,
)

private val SmallTimeStyle = TextStyle(
    fontFamily = ClockFamily,
    fontWeight = FontWeight.Light,
    fontSize = 28.sp,
    lineHeight = 32.sp,
)

/** The date (and AM/PM): quieter, in the secondary text colour. */
private val DetailStyle = TextStyle(
    fontFamily = InterFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 22.sp,
    lineHeight = 28.sp,
)

// Patterns: h = hour 1-12, HH = hour 00-23, mm = minutes, a = AM/PM,
// EEEE = weekday name, d = day of month, MMMM = month name. Names use the TV's language.
private val TIME_12H: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm")
private val TIME_24H: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val AM_PM: DateTimeFormatter = DateTimeFormatter.ofPattern("a")
private val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, d MMMM")
