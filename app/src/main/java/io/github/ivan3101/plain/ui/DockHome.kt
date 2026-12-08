package io.github.ivan3101.plain.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.ivan3101.plain.R
import io.github.ivan3101.plain.data.AppInfo
import io.github.ivan3101.plain.data.TvInput
import io.github.ivan3101.plain.ui.theme.InterFamily
import io.github.ivan3101.plain.ui.theme.PlainTheme

/** The frosted dock's height; icons sit in its vertical middle. */
private val DockHeight = 120.dp

/**
 * Total height of the dock area: the dock plus room above it for the selected icon's lift and
 * grow (it can rise slightly past the dock's top edge). The name now sits inside the dock, below
 * the icon; this room is kept so the clock and the menus above the dock stay where they were.
 */
private val DockAreaHeight = DockHeight + 24.dp

/** The dock's corner rounding. */
private val DockCornerRadius = 30.dp
private val DockShape = RoundedCornerShape(DockCornerRadius)

/** The dock's outline, drawn just inside its edge. */
private val DockBorderWidth = 1.dp

/** The dock's see-through fill, drawn over the plain background. */
private val DockFill = Color.White.copy(alpha = 0.06f)

/** The dock's outline colour. */
private val DockBorderColor = Color.White.copy(alpha = 0.09f)

/** Where the selection starts when the dock home screen appears. */
enum class DockFocus {
    /** On the first favourite: when Plain opens. */
    FirstFavourite,
    /** On the All apps button: when coming back from the All apps screen. */
    AllAppsButton,
}

/**
 * Space between the dock's ends and its first/last icon. Also the width of the edge fades, and
 * (in DockTiles) how far a selected icon's name may extend past the icon on each side.
 */
internal val RowEdgeRoom = 28.dp

/**
 * Softly fades the dock's icon row at its left and/or right end, so icons scrolling out dissolve
 * into the dock instead of being cut off.
 *
 * Drawn the cheap way: the dock is painted back over the icons with a gradient, solid at the edge
 * and clear [RowEdgeRoom] further in. On a plain background, [dockColor] (the dock's see-through
 * fill as it actually looks) matches the dock exactly, so the icons appear to fade out. (The first
 * version erased the icons through a separate off-screen layer instead; measured on this TV, that
 * made every frame about 12 ms slower.)
 *
 * Only the dock itself is covered: the bottom part of this row, not the name labels above it.
 * [fadeStart]/[fadeEnd] are read while drawing ("is there more to scroll to on this side?"), so a
 * fade appears and disappears as the row scrolls without recomposing anything.
 */
private fun Modifier.fadeEdges(
    dockColor: Color,
    backgroundColor: Color,
    fadeStart: () -> Boolean,
    fadeEnd: () -> Boolean,
): Modifier =
    // drawWithCache: work out the shapes and gradients once (per size), then reuse them every frame.
    drawWithCache {
        val fade = RowEdgeRoom.toPx()
        val border = DockBorderWidth.toPx()
        val top = size.height - DockHeight.toPx() // the dock is the bottom part of the row
        val height = DockHeight.toPx()
        val radius = DockCornerRadius.toPx()

        // LEFT END. The row's left edge is the dock's left edge, where the dock has rounded corners.
        // The fade shape is the dock's own outline, made extra wide so its right-hand corners fall
        // where the gradient is already clear (beyond its end point a gradient stays clear).
        val leftWidth = fade + 2 * radius
        val startFade = Brush.horizontalGradient(listOf(dockColor, dockColor.copy(alpha = 0f)), startX = 0f, endX = fade)
        val startOutline = Brush.horizontalGradient(listOf(DockBorderColor, DockBorderColor.copy(alpha = 0f)), startX = 0f, endX = fade)
        // An icon scrolling out is a rectangle, so its corners also poke into the pockets just
        // outside the dock's rounded corners. Those should always look like plain background:
        // a fixed shape, "the end of the dock's box, minus the dock's rounded shape".
        val cornerPockets = Path.combine(
            operation = PathOperation.Difference,
            path1 = Path().apply { addRect(Rect(0f, top, radius, top + height)) },
            path2 = Path().apply { addRoundRect(RoundRect(0f, top, leftWidth, top + height, CornerRadius(radius))) },
        )

        // RIGHT END. The dock carries on past the row's right end (divider, buttons): no corners,
        // and the icons never reach its top and bottom outline, so a plain rectangle inside it.
        val endFade = Brush.horizontalGradient(listOf(dockColor.copy(alpha = 0f), dockColor), startX = size.width - fade, endX = size.width)

        onDrawWithContent {
            drawContent()
            if (fadeStart()) {
                drawPath(cornerPockets, color = backgroundColor)
                drawRoundRect(
                    brush = startFade,
                    topLeft = Offset(0f, top),
                    size = Size(leftWidth, height),
                    cornerRadius = CornerRadius(radius),
                )
                // Put the dock's outline back on top, just as the dock draws it: a 1 dp line, half a
                // line-width in from the edge, so it sits inside the shape.
                drawRoundRect(
                    brush = startOutline,
                    topLeft = Offset(border / 2, top + border / 2),
                    size = Size(leftWidth - border, height - border),
                    cornerRadius = CornerRadius(radius - border / 2),
                    style = Stroke(width = border),
                )
            }
            if (fadeEnd()) {
                drawRect(
                    brush = endFade,
                    topLeft = Offset(size.width - fade, top + border),
                    size = Size(fade, height - 2 * border),
                )
            }
        }
    }

/**
 * Plain's home screen (the "Dock" design): mostly empty space, a large clock on the left,
 * and a frosted dock of favourite icons at the bottom, followed by Inputs, All apps and
 * Settings buttons. Long-press an icon for its menu (Move, Remove, App info).
 */
@Composable
fun DockHome(
    state: HomeUiState,
    onAppClick: (AppInfo) -> Unit,
    onToggleFavourite: (AppInfo) -> Unit,
    onSaveFavouriteOrder: (List<String>) -> Unit,
    onAppInfo: (AppInfo) -> Unit,
    onInputClick: (TvInput) -> Unit,
    onOpenAllApps: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    /** Where the selection starts when this screen appears. */
    startFocus: DockFocus = DockFocus.FirstFavourite,
) {
    // Loading takes a fraction of a second: show just the background rather than a flickering spinner.
    if (state.isLoading) return

    // Which icon's menu is open (its package name); null if none.
    var menuFor by remember { mutableStateOf<String?>(null) }
    // Whether the Inputs panel (above the Inputs button) is open.
    var inputsOpen by remember { mutableStateOf(false) }

    // One focus handle per favourite icon, so code can select any of them (e.g. after a removal).
    val favouriteFocus = remember { mutableMapOf<String, FocusRequester>() }
    var pendingSelection by remember { mutableStateOf<PendingSelection?>(null) }

    // MOVE MODE: the move in progress, or null. While moving (and saving), the dock shows
    // the move's temporary order instead of the saved one.
    var moving by remember { mutableStateOf<MoveSession?>(null) }
    val isMoving = moving?.saving == false
    val shownFavourites = moving?.let { session ->
        val byPackage = state.favourites.associateBy { it.packageName }
        session.order.mapNotNull { byPackage[it] }
    } ?: state.favourites
    val rowState = rememberLazyListState()

    // Where the selection starts: the first favourite, or the All apps button when coming back
    // from All apps (or when there are no favourites).
    val startFocusRequester = remember { FocusRequester() }
    var initialFocusDone by remember { mutableStateOf(false) }
    val hasFavourites = state.favourites.isNotEmpty()
    val startOnAllApps = startFocus == DockFocus.AllAppsButton || !hasFavourites

    fun removeFavourite(app: AppInfo) {
        // Its icon vanishes, so pick where the selection goes BEFORE it disappears.
        pendingSelection = selectionAfterRemoving(app, state.favourites)
        onToggleFavourite(app)
        menuFor = null
    }

    // After a cancelled move: the favourite to select again once it's back in its place.
    var reselectAfterCancel by remember { mutableStateOf<String?>(null) }

    fun startMoving(app: AppInfo) {
        moving = MoveSession(
            packageName = app.packageName,
            order = state.favourites.map { it.packageName },
            // Where the row is scrolled now, so Back can return it here.
            startScrollIndex = rowState.firstVisibleItemIndex,
            startScrollOffset = rowState.firstVisibleItemScrollOffset,
        )
        menuFor = null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            // While moving, the remote drives the move (shared logic in FavouritesLogic.kt).
            .onPreviewKeyEvent { event ->
                val session = moving ?: return@onPreviewKeyEvent false
                handleMoveKey(event, session, rowState, update = { moving = it }, save = onSaveFavouriteOrder)
            },
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                // Keep away from the screen edges: TVs can crop the outer few percent.
                .padding(horizontal = 48.dp, vertical = 27.dp),
        ) {
            Clock(size = ClockSize.Large)
            // A reserved line for the Move hint, so nothing jumps when it appears.
            Box(modifier = Modifier.height(28.dp).padding(top = 6.dp)) {
                if (isMoving) {
                    Text(
                        text = stringResource(R.string.dock_move_hint),
                        style = HintStyle,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Spacer(Modifier.height(20.dp))

            // THE DOCK: the frosted surface, with the icons and buttons on top of it.
            // The dock's see-through fill, as it looks over the plain background: a solid colour.
            // compositeOver = "this translucent colour on top of that one". The edge fades use it.
            val dockColor = DockFill.compositeOver(MaterialTheme.colorScheme.background)
            Box(modifier = Modifier.fillMaxWidth().height(DockAreaHeight)) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(DockHeight)
                        .background(DockFill, DockShape)
                        .border(DockBorderWidth, DockBorderColor, DockShape),
                )
                Row(
                    modifier = Modifier.fillMaxSize().padding(end = 20.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    // The favourites. Taller than the dock: the selected icon can rise past its top edge.
                    LazyRow(
                        state = rowState,
                        // Icons sit on the bottom padding below, which centres them in the dock.
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier
                            .weight(1f)
                            .fadeEdges(
                                dockColor = dockColor,
                                backgroundColor = MaterialTheme.colorScheme.background,
                                fadeStart = { rowState.canScrollBackward },
                                fadeEnd = { rowState.canScrollForward },
                            ),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        // Sides: the dock's margin lives inside the row, so a selected icon's name can
                        // spill past the end icons without being clipped. Bottom: centres the icons,
                        // and is where the selected icon's name is drawn.
                        contentPadding = PaddingValues(
                            start = RowEdgeRoom,
                            end = RowEdgeRoom,
                            bottom = (DockHeight - DockTileSize) / 2,
                        ),
                    ) {
                        itemsIndexed(shownFavourites, key = { _, app -> app.packageName }) { index, app ->
                            val isStartingIcon = index == 0 && !startOnAllApps
                            // This icon's focus handle: made once (remember) and kept in the shared map,
                            // so code elsewhere (e.g. after a removal) can select it by package name.
                            val focusHandle = remember(app.packageName) {
                                favouriteFocus.getOrPut(app.packageName) { FocusRequester() }
                            }
                            DockAppTile(
                                app = app,
                                look = when {
                                    isMoving && moving?.packageName == app.packageName -> CardLook.Moving
                                    menuFor == app.packageName -> CardLook.Highlighted
                                    else -> CardLook.Normal
                                },
                                onClick = { onAppClick(app) },
                                onLongClick = { menuFor = app.packageName },
                                // Slide smoothly when the order changes. Must go on the item's outermost layout.
                                modifier = Modifier.animateItem(),
                                cardModifier = Modifier
                                    .focusRequester(focusHandle)
                                    .then(if (isStartingIcon) Modifier.focusRequester(startFocusRequester) else Modifier),
                                menu = {
                                    if (menuFor == app.packageName) {
                                        AppMenu(
                                            isFavourite = true,
                                            onToggleFavourite = { removeFavourite(app) },
                                            onAppInfo = { onAppInfo(app); menuFor = null },
                                            onDismiss = { menuFor = null },
                                            onMove = { startMoving(app) },
                                        )
                                    }
                                },
                            )
                            if (isStartingIcon) {
                                SelectOnce(startFocusRequester, initialFocusDone) { initialFocusDone = true }
                            }
                        }
                    }

                    // A thin divider between the apps and the buttons.
                    Box(
                        modifier = Modifier
                            .padding(end = 20.dp, bottom = (DockHeight - 48.dp) / 2)
                            .width(1.dp)
                            .height(48.dp)
                            .background(Color.White.copy(alpha = 0.14f)),
                    )

                    Row(
                        modifier = Modifier.padding(bottom = (DockHeight - DockButtonSize) / 2),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        // A Box holds the button and its panel, so the panel (a Popup) opens by the button.
                        Box {
                            DockButton(
                                icon = R.drawable.ic_input_hdmi,
                                label = stringResource(R.string.dock_inputs),
                                onClick = { inputsOpen = true },
                                highlighted = inputsOpen,
                            )
                            if (inputsOpen) {
                                InputsPanel(
                                    inputs = state.inputs,
                                    onInputClick = { input ->
                                        inputsOpen = false
                                        onInputClick(input)
                                    },
                                    onDismiss = { inputsOpen = false },
                                )
                            }
                        }
                        DockButton(
                            icon = R.drawable.ic_all_apps,
                            label = stringResource(R.string.dock_all_apps),
                            onClick = onOpenAllApps,
                            // Coming back from All apps (or with no favourites), the selection starts here.
                            modifier = if (startOnAllApps) Modifier.focusRequester(startFocusRequester) else Modifier,
                        )
                        DockButton(R.drawable.ic_settings, stringResource(R.string.dock_settings), onOpenSettings)
                    }
                    if (startOnAllApps) {
                        SelectOnce(startFocusRequester, initialFocusDone) { initialFocusDone = true }
                    }
                }
            }
        }
    }

    // MOVE MODE: Back cancels. Dropping the session shows the saved (original) order again.
    // The row is scrolled back to where it was when the move began (otherwise it stays where the
    // card was slid to, and the card's real spot can be off-screen), then the card is selected again.
    BackHandler(enabled = isMoving) {
        val session = moving ?: return@BackHandler
        // Applied at the next layout, which also shows the original order: both happen together.
        rowState.requestScrollToItem(session.startScrollIndex, session.startScrollOffset)
        moving = null
        reselectAfterCancel = session.packageName
    }
    reselectAfterCancel?.let { packageName ->
        LaunchedEffect(packageName) {
            withFrameNanos { } // wait one frame, so the row has scrolled back and the card is on screen
            favouriteFocus[packageName]?.requestFocus()
            reselectAfterCancel = null
        }
    }

    moving?.let { session ->
        // When a move starts, make sure the selection is on the icon being moved.
        LaunchedEffect(session.packageName) {
            withFrameNanos { } // wait for the menu to close
            favouriteFocus[session.packageName]?.requestFocus()
        }
        // After OK: once storage has the new order, the move is over.
        if (session.saving) {
            LaunchedEffect(session, state.favourites) {
                if (state.favourites.map { it.packageName } == session.order) moving = null
            }
        }
    }

    // After a removal: once the icon is really gone, select the one that took its place
    // (or the All apps button if no favourites are left).
    pendingSelection?.let { pending ->
        LaunchedEffect(pending, state.favourites) {
            if (state.favourites.any { it.packageName == pending.removed }) return@LaunchedEffect
            withFrameNanos { } // wait one frame, so the dock has redrawn without the icon
            val handle = pending.next?.let { favouriteFocus[it] } ?: startFocusRequester
            handle.requestFocus()
            pendingSelection = null
        }
    }
}

private val HintStyle = TextStyle(
    fontFamily = InterFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 16.sp,
    lineHeight = 20.sp,
)

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun DockHomePreview() {
    val fakeApps = listOf("Netflix", "YouTube", "SmartTube", "Hotstar", "Prime Video", "Spotify")
        .map { name -> AppInfo(packageName = name, label = name, icon = ImageBitmap(192, 192), banner = null) }
    PlainTheme {
        DockHome(
            state = HomeUiState(isLoading = false, favourites = fakeApps, allApps = fakeApps),
            onAppClick = {},
            onToggleFavourite = {},
            onSaveFavouriteOrder = {},
            onAppInfo = {},
            onInputClick = {},
            onOpenAllApps = {},
            onOpenSettings = {},
        )
    }
}
