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
import io.github.ivan3101.plain.ui.theme.ClockFamily
import io.github.ivan3101.plain.ui.theme.InterFamily
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * The time ("8:42 PM") with the date underneath ("Monday, 8 December").
 * Follows the TV's 12/24-hour setting and updates exactly on the minute.
 */
@Composable
fun ClockHeader(modifier: Modifier = Modifier) {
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
    val date = now.format(DATE)

    Column(modifier = modifier) {
        Row {
            Text(
                text = time,
                style = TimeStyle,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.alignByBaseline(), // line the text bottoms up
            )
            if (!is24Hour) {
                Text(
                    text = now.format(AM_PM),
                    style = SmallStyle.copy(fontSize = 22.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .alignByBaseline()
                        .padding(start = 8.dp),
                )
            }
        }
        Text(
            text = date,
            style = SmallStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Large and light: the clock is the one "statement" on screen. lineHeight = fontSize trims the
 *  invisible space above and below the digits, so the date can sit right underneath. */
private val TimeStyle = TextStyle(
    fontFamily = ClockFamily,
    fontWeight = FontWeight.Light,
    fontSize = 64.sp,
    lineHeight = 64.sp,
    letterSpacing = (-1).sp,
)

/** The date (and AM/PM): quieter, in the secondary text colour. */
private val SmallStyle = TextStyle(
    fontFamily = InterFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 18.sp,
    lineHeight = 22.sp,
)

// Patterns: h = hour 1-12, HH = hour 00-23, mm = minutes, a = AM/PM,
// EEEE = weekday name, d = day of month, MMMM = month name. Names use the TV's language.
private val TIME_12H: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm")
private val TIME_24H: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val AM_PM: DateTimeFormatter = DateTimeFormatter.ofPattern("a")
private val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, d MMMM")
