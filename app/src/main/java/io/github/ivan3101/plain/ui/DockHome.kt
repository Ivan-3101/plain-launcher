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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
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

/** Total height of the dock area: the dock plus room above it for the selected icon's name. */
private val DockAreaHeight = DockHeight + 24.dp

private val DockShape = RoundedCornerShape(30.dp)

/** Where the selection starts when the dock home screen appears. */
enum class DockFocus {
    /** On the first favourite: when Plain opens. */
    FirstFavourite,
    /** On the All apps button: when coming back from the All apps screen. */
    AllAppsButton,
}

/** Space between the dock's ends and its first/last icon. Also the width of the edge fades. */
private val RowEdgeRoom = 28.dp

/**
 * Softly fades this row's left and/or right end, so icons scrolling out dissolve instead of being
 * cut off. [fadeStart]/[fadeEnd] are read while drawing (e.g. "is there more to scroll to on this
 * side?"), so a fade appears and disappears as the row scrolls, without recomposing anything.
 */
private fun Modifier.fadeEdges(fadeStart: () -> Boolean, fadeEnd: () -> Boolean): Modifier = this
    // Draw the row into its own layer first, so the fade only erases the row, not what's behind it.
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val fade = RowEdgeRoom.toPx()
        // DstIn: keep what's already drawn only where the gradient is solid; erase where it's clear.
        if (fadeStart()) {
            drawRect(
                brush = Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), startX = 0f, endX = fade),
                size = Size(fade, size.height),
                blendMode = BlendMode.DstIn,
            )
        }
        if (fadeEnd()) {
            drawRect(
                brush = Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = size.width - fade, endX = size.width),
                topLeft = Offset(size.width - fade, 0f),
                size = Size(fade, size.height),
                blendMode = BlendMode.DstIn,
            )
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

    fun startMoving(app: AppInfo) {
        moving = MoveSession(packageName = app.packageName, order = state.favourites.map { it.packageName })
        menuFor = null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .plainBackground()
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
            Box(modifier = Modifier.fillMaxWidth().height(DockAreaHeight)) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(DockHeight)
                        .background(Color.White.copy(alpha = 0.06f), DockShape)
                        .border(1.dp, Color.White.copy(alpha = 0.09f), DockShape),
                )
                Row(
                    modifier = Modifier.fillMaxSize().padding(end = 20.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    // The favourites. Taller than the dock: the name of the selected icon sits above it.
                    LazyRow(
                        state = rowState,
                        modifier = Modifier
                            .weight(1f)
                            .fadeEdges(
                                fadeStart = { rowState.canScrollBackward },
                                fadeEnd = { rowState.canScrollForward },
                            ),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        // Sides: the dock's margin lives inside the row, so a selected icon's name can
                        // spill past the end icons without being clipped. Bottom: centres the icons.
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
    BackHandler(enabled = isMoving) { moving = null }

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

/** The background glow's colour: a touch lighter than the background. */
private val GlowColor = Color(0xFF1A1D24)

/** Plain's backdrop for every screen: a soft glow, lighter towards the top left, behind everything. */
internal fun Modifier.plainBackground(): Modifier = drawBehind {
    drawRect(
        Brush.radialGradient(
            colors = listOf(GlowColor, Color.Transparent),
            center = Offset(size.width * 0.2f, size.height * 0.1f),
            radius = size.width * 0.75f,
        )
    )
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
