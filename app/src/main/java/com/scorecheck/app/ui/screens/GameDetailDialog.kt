package com.scorecheck.app.ui.screens

import com.scorecheck.app.ui.components.TeamLogo
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.util.VelocityTracker
import com.scorecheck.app.data.RefreshInterval
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.scorecheck.app.ui.components.TeamColors
import com.scorecheck.app.ui.components.FootballFieldCast
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import androidx.compose.foundation.background
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.scorecheck.app.ui.DetailUiState
import com.scorecheck.app.ui.LocalActivityWindow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SportsFootball
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import com.scorecheck.app.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil3.compose.AsyncImage
import com.scorecheck.app.data.Game
import com.scorecheck.app.data.GameDetail
import com.scorecheck.app.data.GameState
import com.scorecheck.app.data.Leader
import com.scorecheck.app.data.LeaderCategory
import com.scorecheck.app.data.ScoringPlay
import com.scorecheck.app.data.StatLine
import com.scorecheck.app.data.TeamScore
import com.scorecheck.app.ui.components.EmptyState
import com.scorecheck.app.ui.components.LiveDot
import kotlinx.coroutines.delay
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val kickoffFormat = DateTimeFormatter.ofPattern("EEEE, MMM d · h:mm a")

/**
 * Game details in a pop-up card over the score list. Shows the list's copy of the game right away,
 * fills in the rest when the summary loads, and refreshes every [refreshMillis] while the game is live.
 *
 * Close it with the X, the back gesture, a tap outside, or by flinging the card away in any
 * direction. Drags start anywhere outside the scrolling content, sideways anywhere, or by pulling
 * past the top/bottom of the scrolled content.
 *
 * [onVisibility] reports 0..1 as the card appears, is dragged away, or closes, so the screen
 * behind can blur in step with it.
 */
@Composable
fun GameDetailDialog(
    state: DetailUiState,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    refreshMillis: Long? = RefreshInterval.DEFAULT.millis,
    favoriteIds: Set<String> = emptySet(),
    onToggleFavorite: (TeamScore) -> Unit = {},
    onVisibility: (Float) -> Unit = {},
    periods: Periods = Periods.FOOTBALL,
    /** Tapping a team's logo: open its schedule. */
    onTeamClick: ((TeamScore) -> Unit)? = null,
    /** Reloads just the live field position (the scoreboard); polled quickly while the gamecast shows. */
    onFieldRefresh: () -> Unit = {},
    /** The heartbeat, upset and matchup label, shown under the score. */
    badges: DetailBadges = DetailBadges(),
) {
    val isLive = state.currentGame.state == GameState.LIVE
    val lifecycleOwner = LocalLifecycleOwner.current
    // Always call the latest refresh callback, even if it changes while the loop runs.
    val latestRefresh by rememberUpdatedState(onRefresh)
    LaunchedEffect(lifecycleOwner, isLive, refreshMillis) {
        if (!isLive || refreshMillis == null) return@LaunchedEffect
        var first = true
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            // Back from the background with a live game open: refresh at once, then on the timer.
            if (!first) latestRefresh()
            first = false
            while (true) {
                delay(refreshMillis)
                latestRefresh()
            }
        }
    }

    // The gamecast follows every snap: refresh field position every few seconds, whatever the
    // detail refresh setting is (it's one small scoreboard request).
    val hasField = state.currentGame.field != null
    val latestFieldRefresh by rememberUpdatedState(onFieldRefresh)
    LaunchedEffect(lifecycleOwner, isLive, hasField) {
        if (!isLive || !hasField) return@LaunchedEffect
        var first = true
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (!first) latestFieldRefresh()
            first = false
            while (true) {
                delay(GAMECAST_REFRESH_MS)
                latestFieldRefresh()
            }
        }
    }

    SwipeAwayCardDialog(onDismiss = onDismiss, onVisibility = onVisibility) { dismiss, modifier ->
        androidx.compose.runtime.CompositionLocalProvider(LocalTeamClick provides onTeamClick, LocalDetailBadges provides badges) { GameDetailCard(
            state = state,
            onDismiss = dismiss,
            onRefresh = onRefresh,
            favoriteIds = favoriteIds,
            onToggleFavorite = onToggleFavorite,
            modifier = modifier,
            periods = periods,
        ) }
    }
}

/** What the game card's header shows under the score besides the status: the heartbeat (with why), upset and matchup. */
data class DetailBadges(
    val excitement: com.scorecheck.app.data.Excitement? = null,
    val matchupLabel: String? = null,
    /** How the upset is going (sets the tag's colour); null for none. */
    val upsetLevel: com.scorecheck.app.data.UpsetLevel? = null,
    val finished: Boolean = false,
)

internal val LocalDetailBadges = androidx.compose.runtime.staticCompositionLocalOf { DetailBadges() }

/** Set by [GameDetailDialog] so the header's team logos can open a schedule without threading it through every layer. */
internal val LocalTeamClick = androidx.compose.runtime.staticCompositionLocalOf<((TeamScore) -> Unit)?> { null }

/**
 * A pop-up card over the current screen: full-screen dialog window with its own fading scrim, a
 * pop-in animation, and fling-away-in-any-direction dismissal. [card] receives the animated
 * dismiss action and the modifier that sizes, moves and fades the card; apply it to the card root.
 * [onVisibility] reports 0..1 so the screen behind can blur in step.
 */
@Composable
internal fun SwipeAwayCardDialog(
    onDismiss: () -> Unit,
    onVisibility: (Float) -> Unit = {},
    /**
     * When set, only drags that start within this distance of the card's top (its header) can swipe
     * it away, and scrolling past the end of its list never moves it. For cards that are mostly a
     * long list, like standings, so scrolling can't throw the card away by accident.
     */
    dragZone: Dp? = null,
    /** The card's widest and tallest (as a share of the screen). */
    maxCardWidth: Dp = 600.dp,
    maxHeightFraction: Float = 0.9f,
    /** Blur whatever is behind the card (Android 12+; older phones just dim it). */
    blurBehind: Boolean = false,
    card: @Composable (dismiss: () -> Unit, modifier: Modifier) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val swipe = remember { SwipeToDismissState() }
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(220)) }

    // Animate out, then actually remove the dialog.
    val dismiss: () -> Unit = {
        if (!swipe.dismissing) {
            swipe.dismissing = true
            scope.launch {
                appear.animateTo(0f, tween(160))
                onDismiss()
            }
        }
    }

    val visibility = { appear.value * (1f - swipe.progress) }
    LaunchedEffect(Unit) { snapshotFlow { visibility() }.collect(onVisibility) }

    Dialog(
        onDismissRequest = dismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        // Full-screen dialog window: we draw our own scrim so it can fade as the card is swiped away.
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        val activityWindow = LocalActivityWindow.current
        LaunchedEffect(dialogWindow, activityWindow) {
            dialogWindow ?: return@LaunchedEffect
            dialogWindow.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            dialogWindow.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            if (blurBehind && android.os.Build.VERSION.SDK_INT >= 31) {
                dialogWindow.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                dialogWindow.attributes = dialogWindow.attributes.apply { blurBehindRadius = BLUR_BEHIND_RADIUS }
            }
            // Dialogs get their own window, so ask it for the high refresh rate too.
            activityWindow?.let { aw ->
                dialogWindow.attributes = dialogWindow.attributes.apply {
                    preferredDisplayModeId = aw.attributes.preferredDisplayModeId
                }
            }
        }

        val density = LocalDensity.current
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .onSizeChanged {
                    swipe.dismissDistance = min(it.width, it.height) * 0.4f   // card travel to close (finger ~73% of the card, with resistance)
                    swipe.flyDistance = max(it.width, it.height) * 1.2f
                }
                .drawBehind { drawRect(Color.Black, alpha = SCRIM_ALPHA * visibility()) }
                .pointerInput(Unit) { detectTapGestures { dismiss() } }
                .systemBarsPadding(),
            contentAlignment = Alignment.Center,
        ) {
            card(
                dismiss,
                Modifier
                    // Narrow side margins so the card uses nearly the full width of a phone.
                    .padding(horizontal = 8.dp, vertical = 16.dp)
                    .widthIn(max = maxCardWidth)
                    .fillMaxWidth()
                    // Shrink to fit short content (e.g. upcoming games), up to 90% of the screen.
                    .heightIn(max = maxHeight * maxHeightFraction)
                    // Drag handling sits outside graphicsLayer so it measures finger movement in screen
                    // space; inside, positions would shift as the card moves with the finger.
                    .pointerInput(swipe) {
                        // Note each touch-down point first (Initial pass), before children react.
                        awaitEachGesture {
                            swipe.downY = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).position.y
                        }
                    }
                    .pointerInput(swipe, dragZone) { detectFreeDrag(swipe, scope, density, onDismiss, dragZone?.toPx()) }
                    .graphicsLayer {
                        translationX = swipe.offset.x
                        translationY = swipe.offset.y
                        // A slight tilt when thrown sideways makes the motion feel physical.
                        rotationZ = if (size.width > 0f) swipe.offset.x / size.width * 8f else 0f
                        val scale = (0.92f + 0.08f * appear.value) * (1f - 0.06f * swipe.progress)
                        scaleX = scale
                        scaleY = scale
                        alpha = appear.value * (1f - 0.5f * swipe.progress)
                    }
                    // Swallow taps on the card so they don't count as "tap outside".
                    .pointerInput(Unit) { detectTapGestures { } }
                    .then(
                        if (dragZone != null) Modifier
                        else Modifier.nestedScroll(remember(swipe) { swipe.nestedScrollConnection(scope, density, onDismiss) })
                    ),
            )
        }
    }
}

private const val SCRIM_ALPHA = 0.32f

/** Pop-up cards follow a pull away from centre at this fraction of the finger's travel. */
private const val DRAG_RESISTANCE = 0.55f

/** Overscroll from a list must add up to this before it starts moving the card. */
private val OVERSCROLL_SLOP = 32.dp

/** How often the open gamecast re-reads the ball's position during a live game. */
internal const val GAMECAST_REFRESH_MS = 8_000L

/** How a sport splits a game: 4 quarters, 2 halves or 9 innings. */
data class Periods(val regulation: Int, val name: String, val soccer: Boolean = false) {
    private val innings get() = name == "Inning"

    /** Heading over a period's scoring plays ("Quarter 2", "1st Half", "7th Inning", "Overtime"). */
    fun label(n: Int): String = when {
        innings -> "${ordinal(n)} Inning"
        n > regulation -> if (soccer) "Extra time" else "Overtime"
        name == "Half" -> "${ordinal(n)} Half"
        else -> "$name $n"
    }

    /** Line-score column [i] (0-based) of [count]: 1–4 then OT, 2OT…; innings just count on. */
    fun column(i: Int, count: Int): String = when {
        innings || i < regulation -> "${i + 1}"
        soccer -> if (count == regulation + 1) "ET" else "ET${i - regulation + 1}"
        count == regulation + 1 -> "OT"
        else -> "${i - regulation + 1}OT"
    }

    private fun ordinal(n: Int) = "$n" + when {
        n % 100 in 11..13 -> "th"
        n % 10 == 1 -> "st"
        n % 10 == 2 -> "nd"
        n % 10 == 3 -> "rd"
        else -> "th"
    }

    companion object {
        val FOOTBALL = Periods(4, "Quarter")
        fun of(league: com.scorecheck.app.data.League) =
            Periods(league.regulationPeriods, league.periodName, soccer = league.sportPath.startsWith("soccer"))
    }
}

/** Free 2D drag with velocity tracking; scrolling content claims vertical drags first. */
private suspend fun PointerInputScope.detectFreeDrag(
    swipe: SwipeToDismissState,
    scope: CoroutineScope,
    density: Density,
    onDismiss: () -> Unit,
    /** Only drags starting this close to the top count; null = anywhere on the card. */
    zonePx: Float? = null,
) {
    val tracker = VelocityTracker()
    var total = Offset.Zero
    var active = true
    detectDragGestures(
        onDragStart = { _ ->
            // Judge by where the finger first touched down, not where the drag was recognised.
            active = zonePx == null || swipe.downY <= zonePx
            tracker.resetTracking()
            total = Offset.Zero
        },
        onDragEnd = {
            if (!active) return@detectDragGestures
            val v = tracker.calculateVelocity()
            scope.launch { swipe.settle(Offset(v.x, v.y), density, onDismiss) }
        },
        onDragCancel = { if (active) scope.launch { swipe.settle(Offset.Zero, density, onDismiss) } },
    ) { change, dragAmount ->
        if (!active) return@detectDragGestures
        change.consume()
        total += dragAmount
        tracker.addPosition(change.uptimeMillis, total)
        swipe.dragBy(dragAmount)
    }
}

/**
 * Swipe-to-dismiss in any direction. The offset is plain state read only in the draw phase
 * (graphicsLayer), so dragging doesn't recompose the card's content.
 */
private class SwipeToDismissState {
    var offset by mutableStateOf(Offset.Zero)
    var dismissDistance by mutableFloatStateOf(300f)
    var flyDistance by mutableFloatStateOf(2000f)
    var dismissing by mutableStateOf(false)

    val progress: Float get() = (offset.getDistance() / (dismissDistance * 1.6f)).coerceIn(0f, 1f)

    /** Pulling away from the centre meets resistance; moving back toward it doesn't. */
    fun dragBy(delta: Offset) {
        if (dismissing) return
        val outward = delta.x * offset.x + delta.y * offset.y >= 0f
        offset += if (outward) delta * DRAG_RESISTANCE else delta
    }

    /** Where the current touch went down, in the card's coordinates (for the drag zone). */
    var downY = 0f

    /** Scroll left over at the top or bottom of a list, held back until it passes the slop. */
    private var pendingOverscroll = 0f

    /**
     * Release: fly off along the fling direction if flung away from center, or along the drag
     * direction if dragged far enough; otherwise spring back to center.
     */
    suspend fun settle(velocity: Offset, density: Density, onDismiss: () -> Unit) {
        if (dismissing) return
        // Deliberately firm: a fling must be fast AND travel a bit, so casual scrolls or taps
        // that drift don't throw the card away.
        val flingThreshold = with(density) { 3200.dp.toPx() }
        val speed = velocity.getDistance()
        val distance = offset.getDistance()
        val outward = velocity.x * offset.x + velocity.y * offset.y > 0f
        val flungAway = speed > flingThreshold && distance > dismissDistance * 0.45f && outward
        if (distance > dismissDistance || flungAway) {
            dismissing = true
            val direction = if (flungAway) velocity / speed else offset / distance
            animate(
                typeConverter = Offset.VectorConverter,
                initialValue = offset,
                targetValue = offset + direction * flyDistance,
                initialVelocity = velocity,
                animationSpec = tween(220),
            ) { v, _ -> offset = v }
            onDismiss()
        } else {
            animate(
                typeConverter = Offset.VectorConverter,
                initialValue = offset,
                targetValue = Offset.Zero,
                initialVelocity = velocity,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
            ) { v, _ -> offset = v }
        }
    }

    /**
     * Lets the scrolling content hand off to the swipe: pulling down past the top (or up past the
     * bottom) moves the card; scrolling back toward center first undoes that offset.
     */
    fun nestedScrollConnection(scope: CoroutineScope, density: Density, onDismiss: () -> Unit) = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            val y = offset.y
            if (source != NestedScrollSource.UserInput || y == 0f) return Offset.Zero
            val towardCenter = (y > 0f && available.y < 0f) || (y < 0f && available.y > 0f)
            if (!towardCenter) return Offset.Zero
            val consumed = if (y > 0f) max(available.y, -y) else min(available.y, -y)
            dragBy(Offset(0f, consumed))
            return Offset(0f, consumed)
        }

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (source != NestedScrollSource.UserInput || available.y == 0f) return Offset.Zero
            // A list that just hit its end only starts pulling the card after a deliberate extra pull,
            // so scrolling quickly to the top of standings or details doesn't drag the card along.
            if (offset == Offset.Zero) {
                pendingOverscroll += available.y
                val slop = with(density) { OVERSCROLL_SLOP.toPx() }
                if (kotlin.math.abs(pendingOverscroll) < slop) return Offset(0f, available.y)
                pendingOverscroll = 0f
            }
            dragBy(Offset(0f, available.y))
            return Offset(0f, available.y)
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            pendingOverscroll = 0f
            if (offset == Offset.Zero) return Velocity.Zero
            scope.launch { settle(Offset(available.x, available.y), density, onDismiss) }
            return available
        }
    }
}

/** The pop-up card itself, separate from the dialog window so it can be previewed and screenshotted. */
@Composable
internal fun GameDetailCard(
    state: DetailUiState,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    favoriteIds: Set<String> = emptySet(),
    onToggleFavorite: (TeamScore) -> Unit = {},
    periods: Periods = Periods.FOOTBALL,
) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        modifier = modifier.animateContentSize(),
    ) {
        CardContent(state, onDismiss, onRefresh, favoriteIds, onToggleFavorite, periods)
    }
}

@Composable
private fun CardContent(
    state: DetailUiState,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    favoriteIds: Set<String>,
    onToggleFavorite: (TeamScore) -> Unit,
    periods: Periods,
) {
    val game = state.currentGame
    val cardColor = MaterialTheme.colorScheme.surfaceContainerLow
    val teamColors = remember(game.away, game.home) { TeamColors.matchup(game.away, game.home) }
    Box(Modifier.teamBackdrop(teamColors, cardColor)) { Column {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "${game.away.abbreviation.ifBlank { game.away.shortName }} @ ${game.home.abbreviation.ifBlank { game.home.shortName }}",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onDismiss) {
            Icon(Icons.Filled.Close, contentDescription = "Close")
        }
    }
    Box(Modifier.fillMaxWidth().height(4.dp)) {
        if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 0.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.detail != null) {
            gameDetailItems(state.detail.copy(game = game), favoriteIds, onToggleFavorite, periods, onRefresh)
        } else {
            item(contentType = "header") { ScoreHeader(game, favoriteIds, onToggleFavorite) }
            if (state.error != null) item {
                EmptyState(
                    icon = Icons.Outlined.CloudOff,
                    title = "Couldn't load game details",
                    message = state.error,
                    actionLabel = "Try again",
                    onAction = onRefresh,
                )
            }
        }
    }
    } }
}

/**
 * The top of the pop-up washed in both teams' colours, away on the left blending into home on
 * the right, fading into the card further down: like a blurred photo of the two teams.
 */
private fun Modifier.teamBackdrop(colors: Pair<Color, Color>?, cardColor: Color): Modifier =
    if (colors == null) this else drawBehind {
        val h = minOf(size.height, 300.dp.toPx())
        val (away, home) = colors
        drawRect(
            Brush.horizontalGradient(
                0f to away.copy(alpha = 0.42f),
                0.3f to away.copy(alpha = 0.24f),
                0.5f to lerp(away, home, 0.5f).copy(alpha = 0.08f),
                0.7f to home.copy(alpha = 0.24f),
                1f to home.copy(alpha = 0.42f),
            ),
            size = Size(size.width, h),
        )
        // Fade out downward into the card.
        drawRect(
            Brush.verticalGradient(0f to Color.Transparent, 0.45f to cardColor.copy(alpha = 0.25f), 1f to cardColor, endY = h),
            size = Size(size.width, h),
        )
    }

/** The detail sections, shown for whatever data the game has (pregame games have few). */
internal fun LazyListScope.gameDetailItems(
    detail: GameDetail,
    favoriteIds: Set<String> = emptySet(),
    onToggleFavorite: (TeamScore) -> Unit = {},
    periods: Periods = Periods.FOOTBALL,
    onRefresh: () -> Unit = {},
) {
    item(contentType = "header") { ScoreHeader(detail.game, favoriteIds, onToggleFavorite, detail.location) }
    if (detail.game.away.lineScores.isNotEmpty() || detail.game.home.lineScores.isNotEmpty()) {
        item(contentType = "boxscore") { LineScore(detail.game, periods) }
    }
    if (detail.videos.isNotEmpty()) {
        item(contentType = "highlights") {
            Section("Highlights") { com.scorecheck.app.ui.components.HighlightsRow(detail.videos) }
        }
    }
    // Upcoming games: the predictor leads, then the betting odds, above the player stats.
    val upcoming = detail.game.state == GameState.PRE
    if (upcoming) detail.predictions?.let { p ->
        item(contentType = "section") { Section("Predictions") { PredictionsPanel(p, detail.game) } }
    }
    if (upcoming) detail.betting?.let { odds ->
        item(contentType = "section") { Section("Betting odds") { BettingOddsTable(odds, detail.game) } }
    }
    val field = detail.game.field
    if (field != null) {
        item(contentType = "gamecast") {
            Section(
                "Gamecast",
                action = {
                    IconButton(onClick = onRefresh, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh gamecast", modifier = Modifier.size(18.dp))
                    }
                },
            ) {
                FootballFieldCast(detail.game, field)
                // Predictions live at the bottom of the gamecast while there is one.
                detail.predictions?.let { p ->
                    HorizontalDivider(Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    PredictionsPanel(p, detail.game)
                }
            }
        }
    }
    if (detail.scoringPlays.isNotEmpty()) {
        item(contentType = "section") { Section("Scoring summary") { ScoringSummary(detail.scoringPlays, detail.game, periods) } }
    }
    if (detail.leaders.isNotEmpty()) {
        item(contentType = "section") {
            Section("Game leaders") {
                Leaders(detail.leaders, detail.game)
                SeeAllPlayers(detail)
            }
        }
    } else if (detail.playerStats.isNotEmpty()) {
        item(contentType = "section") { Section("Player stats") { SeeAllPlayers(detail) } }
    }
    if (detail.teamStats.isNotEmpty()) {
        item(contentType = "section") { Section("Team stats") { TeamStats(detail.teamStats, detail.game) } }
    }
    item(contentType = "section") { Section("Game info") { GameInfo(detail) } }
    if (!upcoming) detail.betting?.let { odds ->
        item(contentType = "section") { Section("Betting odds") { BettingOddsTable(odds, detail.game) } }
    }
    if (field == null && !upcoming) detail.predictions?.let { p ->
        item(contentType = "section") { Section("Predictions") { PredictionsPanel(p, detail.game) } }
    }
}

@Composable
private fun Section(title: String, action: (@Composable () -> Unit)? = null, content: @Composable () -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                // Small trailing button, boxed to the title's height so the header row doesn't grow.
                action?.let { Box(Modifier.height(20.dp), contentAlignment = Alignment.Center) { it() } }
            }
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun ScoreHeader(game: Game, favoriteIds: Set<String>, onToggleFavorite: (TeamScore) -> Unit, location: String? = null) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HeaderTeam(game.away, game.away.id in favoriteIds, { onToggleFavorite(game.away) }, Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 8.dp)) {
                if (game.state == GameState.PRE) {
                    Text("vs", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HeaderScore(game.away, game)
                        Text(" – ", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        HeaderScore(game.home, game)
                    }
                }
            }
            HeaderTeam(game.home, game.home.id in favoriteIds, { onToggleFavorite(game.home) }, Modifier.weight(1f))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (game.state == GameState.LIVE) {
                LiveDot()
                Spacer(Modifier.width(6.dp))
            }
            Text(
                when (game.state) {
                    GameState.PRE -> game.startTime?.atZone(ZoneId.systemDefault())?.format(kickoffFormat) ?: game.statusDetail
                    else -> game.statusDetail
                },
                style = MaterialTheme.typography.titleSmall,
                color = if (game.state == GameState.LIVE) com.scorecheck.app.ui.theme.LocalGameColors.current.liveText else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
            )
        }
        game.situation?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // The heartbeat (and why), upset and matchup type, between the status and the venue.
        val badges = LocalDetailBadges.current
        val showsExcitement = badges.excitement != null && badges.excitement.level != com.scorecheck.app.data.ExciteLevel.RESTING
        if (showsExcitement || badges.matchupLabel != null || badges.upsetLevel != null) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                badges.excitement?.takeIf { it.level != com.scorecheck.app.data.ExciteLevel.RESTING }?.let {
                    com.scorecheck.app.ui.components.ExciteTag(it.level)
                    Spacer(Modifier.width(6.dp))
                }
                if (badges.upsetLevel != null) {
                    com.scorecheck.app.ui.components.UpsetTag(level = badges.upsetLevel)
                    Spacer(Modifier.width(6.dp))
                }
                // The tags say how exciting and Upset; the text adds the matchup and why it's exciting.
                val why = listOfNotNull(
                    badges.matchupLabel,
                    *(badges.excitement?.reasons.orEmpty().take(2).toTypedArray()),
                )
                if (why.isNotEmpty()) {
                    Text(why.joinToString("  ·  "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        // Where it's played: stadium and city, when ESPN has them.
        listOfNotNull(game.venue, location ?: game.location).distinct().joinToString("  ·  ").ifBlank { null }?.let {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                Icon(
                    Icons.Outlined.Place,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun HeaderTeam(
    team: TeamScore,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        val onTeamClick = LocalTeamClick.current
        // The logo is a round tap target (its ripple is clipped to a circle); the possession
        // football sits outside that clip, beside the logo on the inside edge.
        Box {
            Box(
                Modifier
                    .clip(CircleShape)
                    .then(if (onTeamClick != null) Modifier.clickable(onClickLabel = "${team.shortName} schedule") { onTeamClick(team) } else Modifier)
                    .padding(4.dp),
            ) { TeamLogo(team.logoUrl, 44.dp) }
            if (team.hasPossession) {
                Icon(
                    Icons.Filled.SportsFootball,
                    contentDescription = "Has possession",
                    tint = com.scorecheck.app.ui.theme.LocalGameColors.current.liveText,
                    modifier = Modifier
                        .align(if (team.isHome) Alignment.CenterStart else Alignment.CenterEnd)
                        .offset(x = if (team.isHome) (-18).dp else 18.dp)
                        .size(16.dp),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            listOfNotNull(team.rank?.toString(), team.shortName).joinToString(" "),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        team.record?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        IconToggleButton(checked = isFavorite, onCheckedChange = { onToggleFavorite() }, modifier = Modifier.size(36.dp)) {
            Icon(
                if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                contentDescription = if (isFavorite) "Remove ${team.shortName} from favorites" else "Add ${team.shortName} to favorites",
                tint = if (isFavorite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HeaderScore(team: TeamScore, game: Game) {
    val dimmed = game.state == GameState.FINAL && !team.isWinner
    Text(
        team.score ?: "-",
        style = MaterialTheme.typography.displaySmall,
        fontWeight = if (dimmed) FontWeight.Normal else FontWeight.Bold,
        color = if (dimmed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
    )
}

/** Slim boxscore: the title sits in the period-header row, then one tight row per team. */
@Composable
private fun LineScore(game: Game, rules: Periods) {
    val periods = maxOf(game.away.lineScores.size, game.home.lineScores.size)
    fun label(i: Int) = rules.column(i, periods)
    // Nine-plus innings need narrower columns to fit beside the team names.
    val cell = Modifier.width(if (periods > 6) 20.dp else 28.dp)
    val tight = MaterialTheme.typography.labelLarge.copy(lineHeight = 16.sp)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Boxscore", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                repeat(periods) { i -> Text(label(i), cell, style = MaterialTheme.typography.labelSmall, color = muted, textAlign = TextAlign.Center) }
                Text("T", cell, style = MaterialTheme.typography.labelSmall, color = muted, textAlign = TextAlign.Center)
            }
            listOf(game.away, game.home).forEach { team ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TeamLogo(team.logoUrl, 16.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(team.abbreviation.ifBlank { team.shortName }, Modifier.weight(1f), style = tight, maxLines = 1)
                    repeat(periods) { i ->
                        Text(team.lineScores.getOrNull(i) ?: "", cell, style = tight, color = muted, textAlign = TextAlign.Center)
                    }
                    Text(team.score ?: "", cell, style = tight, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/**
 * One scoring play, kept to two short lines: "Pass TD 9:12 · 0–7", then who did it
 * ("J. Smith 24 Yd pass to T. Ross"), without the extra-point note.
 */
@Composable
private fun ScoringPlayCell(play: ScoringPlay, logo: String?, alignEnd: Boolean, modifier: Modifier, rules: Periods = Periods.FOOTBALL) {
    val kind = scoreKind(play.type, play.text, rules)
    val textAlign = if (alignEnd) TextAlign.End else TextAlign.Start
    val score = if (play.awayScore != null && play.homeScore != null) "${play.awayScore}–${play.homeScore}" else null
    Column(modifier, horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Team logo on the outside edge, then the play's icon (touchdown, field goal, goal…).
            if (!alignEnd) {
                TeamLogo(logo, 16.dp); Spacer(Modifier.width(5.dp))
                if (kind != ScoreKind.OTHER) { ScoringIcon(kind); Spacer(Modifier.width(5.dp)) }
            }
            Text(
                listOfNotNull(play.type?.let(::shortPlayType), play.clock).joinToString(" "),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            score?.let {
                Text(
                    "  $it",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
            }
            if (alignEnd) {
                if (kind != ScoreKind.OTHER) { Spacer(Modifier.width(5.dp)); ScoringIcon(kind) }
                Spacer(Modifier.width(5.dp)); TeamLogo(logo, 16.dp)
            }
        }
        Text(
            shortPlayText(play.text),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = textAlign,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** "Passing Touchdown" → "Pass TD", "Field Goal Good" → "FG", and so on. */
internal fun shortPlayType(type: String): String = type
    .replace("Field Goal Good", "FG")
    .replace("Field Goal", "FG")
    .replace("Passing", "Pass")
    .replace("Rushing", "Rush")
    .replace("Interception Return", "INT Return")
    .replace("Return Touchdown", "Return TD")
    .replace("Touchdown", "TD")
    .replace("Two-Point", "2-Pt")

/** Drop the trailing extra-point note: "Jadan Baugh 3 Yd Run (Patrick Durkin Kick)" → "Jadan Baugh 3 Yd Run". */
internal fun shortPlayText(text: String): String =
    text.replace(Regex("""\s*\([^()]*\)\s*$"""), "").ifBlank { text }

@Composable
private fun ScoringSummary(plays: List<ScoringPlay>, game: Game, rules: Periods) {
    // Newest first: the latest period on top, and its latest play first. Each period sits in its
    // own faint box, headed by its name and the score when it ended (or the score now, if live).
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        plays.asReversed().groupBy { it.period }.forEach { (period, inPeriod) ->
            val latest = inPeriod.first()
            val scoreThen = if (latest.awayScore != null && latest.homeScore != null) "${latest.awayScore}–${latest.homeScore}" else null
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.035f))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (period == null) "Scoring" else rules.label(period),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    scoreThen?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                inPeriod.forEach { play ->
                    // Each team's plays sit on its own side of the box: away left, home right.
                    val side = when (play.teamId) {
                        game.away.id -> game.away
                        game.home.id -> game.home
                        else -> null
                    }
                    val logo = play.teamLogo ?: side?.logoUrl
                    if (side == null) {
                        ScoringPlayCell(play, logo, alignEnd = false, modifier = Modifier.fillMaxWidth(), rules = rules)
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (side.isHome) Spacer(Modifier.weight(1f))
                            ScoringPlayCell(play, logo, alignEnd = side.isHome, modifier = Modifier.weight(1f), rules = rules)
                            if (!side.isHome) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Leaders(categories: List<LeaderCategory>, game: Game) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        categories.forEachIndexed { i, cat ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(cat.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LeaderCell(cat.away, game.away, Modifier.weight(1f))
                LeaderCell(cat.home, game.home, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun LeaderCell(leader: Leader?, team: TeamScore, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        AsyncImage(
            model = leader?.headshot ?: team.logoUrl,
            contentDescription = null,
            modifier = Modifier.size(36.dp).clip(CircleShape),
        )
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                leader?.let { listOfNotNull(it.name, it.position).joinToString(" · ") } ?: "—",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            leader?.line?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun TeamStats(stats: List<StatLine>, game: Game) {
    val colors = remember(game.away, game.home) { TeamColors.matchup(game.away, game.home) }
    val awayColor = colors?.first ?: MaterialTheme.colorScheme.primary
    val homeColor = colors?.second ?: MaterialTheme.colorScheme.tertiary
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TeamLogo(game.away.logoUrl, 24.dp, contentDescription = game.away.shortName)
            Spacer(Modifier.weight(1f))
            TeamLogo(game.home.logoUrl, 24.dp, contentDescription = game.home.shortName)
        }
        stats.forEach { stat ->
            val a = stat.away.statNumber()
            val h = stat.home.statNumber()
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stat.away, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        stat.label,
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Text(stat.home, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
                if (a != null && h != null && a + h > 0) {
                    Spacer(Modifier.height(4.dp))
                    StatBar(a / (a + h), awayColor, homeColor)
                }
            }
        }
    }
}

/** Two-tone bar: away share from the left, home share from the right, each in its team's colour. */
@Composable
private fun StatBar(awayShare: Float, awayColor: Color, homeColor: Color) {
    Row(Modifier.fillMaxWidth().height(4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        if (awayShare > 0f) {
            Box(Modifier.weight(awayShare).height(4.dp).clip(CircleShape).background(awayColor))
        }
        if (awayShare < 1f) {
            Box(Modifier.weight(1f - awayShare).height(4.dp).clip(CircleShape).background(homeColor))
        }
    }
}

/** Plain numbers and mm:ss times can be compared with a bar; things like "5-12" can't. */
private fun String.statNumber(): Float? = when {
    matches(Regex("""\d+(\.\d+)?""")) -> toFloat()
    matches(Regex("""\d+:\d{2}""")) -> split(":").let { (m, s) -> m.toFloat() * 60 + s.toFloat() }
    else -> null
}

@Composable
private fun GameInfo(detail: GameDetail) {
    val game = detail.game
    val rows = listOfNotNull(
        game.startTime?.let { "Kickoff" to it.atZone(ZoneId.systemDefault()).format(kickoffFormat) },
        game.venue?.let { "Stadium" to it },
        detail.location?.let { "Location" to it },
        detail.attendance?.let { "Attendance" to "%,d".format(it) },
        game.broadcast?.let { "TV" to it },
        // The full lines get their own section below; keep the short one only without it.
        detail.odds?.takeIf { detail.betting == null }?.let { "Line" to it },
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        rows.forEach { (label, value) ->
            Row {
                Text(label, Modifier.width(96.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** "See full player stats": opens every player's stats in a card of its own. */
@Composable
private fun SeeAllPlayers(detail: GameDetail) {
    if (detail.playerStats.isEmpty()) return
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Text("See full player stats")
    }
    if (open) PlayerStatsDialog(detail.game, detail.playerStats) { open = false }
}

/** How far the window behind a blurred card is blurred, in pixels. */
private const val BLUR_BEHIND_RADIUS = 64
