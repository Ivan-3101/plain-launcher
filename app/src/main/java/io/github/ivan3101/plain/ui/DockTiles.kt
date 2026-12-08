package io.github.ivan3101.plain.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.ivan3101.plain.data.AppInfo
import io.github.ivan3101.plain.ui.theme.InterFamily
import kotlinx.coroutines.delay

/** A dock icon's size. 84 dp = 168 px on this TV; icons are loaded at 192 px, so they stay sharp. */
internal val DockTileSize = 84.dp

/** How far a selected icon rises. Its name appears in the space this opens up below it. */
private val DockLift = 14.dp

/**
 * How far below the icon's resting bottom edge the name's bottom edge sits. The icon rests 18 dp
 * above the dock's bottom edge, so this puts the name 4 dp above it, under the lifted icon.
 */
private val NameDrop = 14.dp

/**
 * How far a name may reach past its icon on each side. Less than the dock's edge room (28 dp), so
 * on the first and last icons the name stays inside the straight part of the dock, clear of its
 * rounded corners (the name sits along the dock's bottom edge), and clear of the next icon (20 dp away).
 */
private val NameSideRoom = 16.dp

/** The widest a dock icon's name may be (116 dp). Longer names scroll left and right. */
private val LabelMaxWidth = DockTileSize + NameSideRoom * 2

/** How wide the soft fade is at a scrolling name's cut-off ends. */
private val NameFadeWidth = 8.dp

/**
 * Softens the ends of a name that's too long for its space: where text is hidden past an end, that
 * end fades out instead of slicing through a letter. At the start of the glide only the right end
 * fades (the left shows the real first letter); at the end of the glide only the left; between, both.
 * Names that fit are left alone. Needs an Offscreen layer right before it (see the name's graphicsLayer).
 */
private fun Modifier.softEnds(scroll: ScrollState): Modifier = drawWithContent {
    drawContent()
    if (scroll.maxValue == 0) return@drawWithContent // the name fits: nothing is cut off
    val fade = (NameFadeWidth.toPx() / size.width).coerceAtMost(0.5f) // as a share of the width
    val hiddenLeft = scroll.value > 0
    val hiddenRight = scroll.value < scroll.maxValue
    // DstIn keeps the name only where this gradient is solid: black = keep, transparent = fade out.
    drawRect(
        brush = Brush.horizontalGradient(
            0f to if (hiddenLeft) Color.Transparent else Color.Black,
            fade to Color.Black,
            1f - fade to Color.Black,
            1f to if (hiddenRight) Color.Transparent else Color.Black,
        ),
        blendMode = BlendMode.DstIn,
    )
}

// A long name scrolls at this speed, pausing at each end, back and forth this many times.
private val NameScrollSpeed = 30.dp // per second
private const val NameScrollPauseMillis = 1_000L
private const val NameScrollRepeats = 3

/** The small dock buttons (Inputs, All apps, Settings). */
internal val DockButtonSize = 64.dp

private val TileShape = RoundedCornerShape(22.dp)
private val ButtonShape = RoundedCornerShape(18.dp)

/**
 * The dock is a single row with nothing above or below it, so Up and Down never move the selection
 * away from a dock item. ("Cancel" = stay here.) Without this, the selected icon's lift, which
 * really moves it up, makes its neighbours look like they're "below" it, and Down hops sideways
 * between them.
 */
private fun Modifier.leftRightOnly(): Modifier = focusProperties {
    up = FocusRequester.Cancel
    down = FocusRequester.Cancel
}

/**
 * One favourite in the dock: its icon, with its name underneath while it's raised.
 * Raised = selected, menu open, or being moved: the icon lifts, grows, and gets an outline
 * (in the accent colour while moving), and its name appears in the space below it.
 * [menu] is drawn next to the icon, so a long-press menu attaches to it.
 * [modifier] goes on the outer box (list animations); [cardModifier] on the icon (focus handles).
 */
@Composable
fun DockAppTile(
    app: AppInfo,
    look: CardLook,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardModifier: Modifier = Modifier,
    menu: @Composable () -> Unit = {},
) {
    // The card reports its own focus here, as state we can read below.
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val raised = focused || look != CardLook.Normal
    // The name shows whenever the icon is raised, menu open included: it sits below the icon,
    // and the menu opens above it, so the name tells you which app the menu is for.
    val showName = raised
    // Animate the lift and the label, so they glide instead of jumping. The lift is a spring that
    // overshoots a little (dampingRatio below 1 = bouncy; 1 = no bounce), so it feels alive.
    // stiffness: how fast it moves; 600 settles in about a third of a second.
    val lift by animateDpAsState(
        targetValue = if (raised) DockLift else 0.dp,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 600f),
        label = "lift",
    )
    val labelAlpha by animateFloatAsState(if (showName) 1f else 0f, label = "labelAlpha")

    val outlineColor = if (look == CardLook.Moving) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.border
    val outline = Border(border = BorderStroke(3.dp, outlineColor), shape = TileShape)

    // A name too long for its space scrolls left and right so it can be read in full. The scroll
    // position lives in nameScroll; this coroutine moves it, only while the name shows (a moving
    // name redraws the screen every frame, so hidden names must stay still).
    val nameScroll = rememberScrollState()
    val scrollPxPerSecond = with(LocalDensity.current) { NameScrollSpeed.toPx() }
    LaunchedEffect(showName) {
        nameScroll.scrollTo(0)
        if (!showName) return@LaunchedEffect
        repeat(NameScrollRepeats) {
            delay(NameScrollPauseMillis)
            val distance = nameScroll.maxValue // how much wider the name is than its space
            if (distance == 0) return@LaunchedEffect // it fits: nothing to scroll
            val millis = (distance / scrollPxPerSecond * 1000).toInt()
            nameScroll.animateScrollTo(distance, tween(millis, easing = LinearEasing)) // to the end
            delay(NameScrollPauseMillis)
            nameScroll.animateScrollTo(0, tween(millis, easing = LinearEasing)) // and back
        }
    }

    // Exactly one icon wide and tall, whatever the name's length. The name is drawn below the icon,
    // in the dock's bottom margin, without taking up space, so showing it never moves the icons.
    Box(
        modifier = modifier.width(DockTileSize),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // offset moves the icon's position (not just its picture), so an attached menu moves too.
        // The lambda form reads the animated lift while positioning, not while composing, so each
        // animation frame just re-positions the icon instead of rebuilding it.
        Box(modifier = Modifier.offset { IntOffset(x = 0, y = -lift.roundToPx()) }) {
            Card(
                onClick = onClick,
                onLongClick = onLongClick,
                interactionSource = interactions,
                modifier = cardModifier.leftRightOnly().size(DockTileSize),
                shape = CardDefaults.shape(shape = TileShape),
                // The tile behind the icon: a dark tint of a small logo's own colour, or plain grey.
                // (Icons that fill their square cover it completely, so it only shows behind logos.)
                colors = CardDefaults.colors(containerColor = app.tileColor ?: MaterialTheme.colorScheme.surfaceVariant),
                scale = CardDefaults.scale(
                    scale = if (look != CardLook.Normal) SelectedScale else 1f,
                    focusedScale = SelectedScale,
                    pressedScale = PressedScale, // a slight dip while OK is held
                ),
                border = CardDefaults.border(
                    border = if (look != CardLook.Normal) outline else Border.None,
                    focusedBorder = outline,
                ),
            ) {
                Image(
                    bitmap = app.icon,
                    contentDescription = app.label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            menu()
        }
        Text(
            text = app.label,
            style = DockLabelStyle,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                // Bottom-aligned with the resting icon, then moved down into the dock's margin.
                .offset(y = NameDrop)
                // Let the name draw wider than the icon (centred) without widening the box...
                .wrapContentWidth(unbounded = true)
                // ...but never wider than LabelMaxWidth, so even on the first and last icons it
                // stays clear of the dock's rounded corners. Longer names scroll (see above).
                .widthIn(max = LabelMaxWidth)
                .graphicsLayer {
                    alpha = labelAlpha // the name fades in and out with the lift
                    // A long name gets its own small drawing buffer, so the fade below can cut its
                    // ends out of the name alone (not out of the dock behind it). Short names don't need it.
                    compositingStrategy =
                        if (nameScroll.maxValue > 0) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                }
                .softEnds(nameScroll)
                // A scrollable space: the text inside may be wider; only the visible part shows.
                // enabled = false: the remote can't scroll it, only the coroutine above does.
                .horizontalScroll(nameScroll, enabled = false),
        )
    }
}

/**
 * A small square dock button: an icon over a one-word label (Inputs, All apps, Settings).
 * [highlighted] keeps the selected look without the selection, e.g. while its panel is open.
 */
@Composable
fun DockButton(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
) {
    val outline = Border(border = BorderStroke(3.dp, MaterialTheme.colorScheme.border), shape = ButtonShape)
    val selectedColor = Color.White.copy(alpha = 0.18f)
    Card(
        onClick = onClick,
        modifier = modifier.leftRightOnly().size(DockButtonSize),
        shape = CardDefaults.shape(shape = ButtonShape),
        colors = CardDefaults.colors(
            containerColor = if (highlighted) selectedColor else Color.White.copy(alpha = 0.08f),
            focusedContainerColor = selectedColor,
        ),
        scale = CardDefaults.scale(
            scale = if (highlighted) SelectedScale else 1f,
            focusedScale = SelectedScale,
            pressedScale = PressedScale, // a slight dip while OK is held
        ),
        border = CardDefaults.border(
            border = if (highlighted) outline else Border.None,
            focusedBorder = outline,
        ),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null, // the label says it
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(text = label, style = DockButtonLabelStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private val DockLabelStyle = TextStyle(
    fontFamily = InterFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 14.sp,
    lineHeight = 18.sp,
)

private val DockButtonLabelStyle = TextStyle(
    fontFamily = InterFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 11.sp,
    lineHeight = 14.sp,
)
