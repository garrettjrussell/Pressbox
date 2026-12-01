package com.scorecheck.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Scoreboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Scoreboard
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import com.scorecheck.app.data.ScoresRepository
import com.scorecheck.app.data.Sport
import com.scorecheck.app.data.DiscGolfRepository
import com.scorecheck.app.ui.DiscGolfViewModel
import com.scorecheck.app.ui.screens.DiscGolfEventDialog
import com.scorecheck.app.ui.screens.DiscGolfLiveScreen
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import com.scorecheck.app.ui.components.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.scorecheck.app.data.FeedView
import com.scorecheck.app.data.Game
import com.scorecheck.app.ui.components.icon
import com.scorecheck.app.data.League
import com.scorecheck.app.data.Settings
import com.scorecheck.app.data.SettingsStore
import com.scorecheck.app.data.ThemeMode
import com.scorecheck.app.ui.LocalActivityWindow
import com.scorecheck.app.ui.ScoresViewModel
import com.scorecheck.app.ui.components.CompactNavItem
import com.scorecheck.app.ui.components.CompactNavigationBar
import com.scorecheck.app.ui.requestHighestRefreshRate
import com.scorecheck.app.ui.screens.GameDetailDialog
import com.scorecheck.app.ui.screens.Periods
import com.scorecheck.app.ui.screens.ScoresScreen
import com.scorecheck.app.ui.screens.SettingsScreen
import com.scorecheck.app.ui.theme.AppBackdrop
import com.scorecheck.app.ui.theme.PressboxTheme
import androidx.compose.material3.TopAppBarDefaults

class MainActivity : ComponentActivity() {
    /** A game to open, from an intent (for notifications later): (league, game id). */
    private val openRequest = androidx.compose.runtime.mutableStateOf<Pair<League, String>?>(null)

    private fun handleIntent(intent: android.content.Intent?) {
        val league = intent?.getStringExtra(EXTRA_LEAGUE)
            ?.let { n -> League.entries.firstOrNull { it.name == n } } ?: return
        val game = intent.getStringExtra(EXTRA_GAME) ?: return
        openRequest.value = league to game
    }

    companion object {
        const val EXTRA_LEAGUE = "league"
        const val EXTRA_GAME = "game"
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleIntent(intent)
        enableEdgeToEdge()
        requestHighestRefreshRate()
        val store = SettingsStore.get(this)
        setContent {
            val settings by store.settings.collectAsStateWithLifecycle()
            // Both themes are dark, so status/nav bar icons are always light.
            DisposableEffect(Unit) {
                val style = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            // The old hot-game alerts are gone: stop their background check and channel on
            // phones that had them.
            LaunchedEffect(Unit) {
                runCatching { androidx.work.WorkManager.getInstance(this@MainActivity).cancelUniqueWork("hot_games") }
                if (android.os.Build.VERSION.SDK_INT >= 26) runCatching {
                    getSystemService(android.app.NotificationManager::class.java)?.deleteNotificationChannel("hot_games")
                }
            }
            CompositionLocalProvider(LocalActivityWindow provides window) {
                PressboxTheme(mode = settings.themeMode, font = settings.font, textScale = settings.textScale, allCaps = settings.allCaps, exciteIcon = settings.exciteIcon) {
                    AppBackdrop(settings.themeMode) {
                        HomeScreen(settings, store, openRequest.value) { openRequest.value = null }
                    }
                }
            }
        }
    }
}

private val MAX_BLUR = 20.dp

private enum class NavTab(val label: String, val selectedIcon: ImageVector, val icon: ImageVector) {
    SCORES("Scores", Icons.Filled.Scoreboard, Icons.Outlined.Scoreboard),
    SETTINGS("Settings", Icons.Filled.Settings, Icons.Outlined.Settings),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(
    settings: Settings,
    store: SettingsStore,
    openRequest: Pair<League, String>? = null,
    onOpenHandled: () -> Unit = {},
) {
    var tab by rememberSaveable { mutableStateOf(NavTab.SCORES) }
    // Opens on whichever sport is first in your tab order.
    var sport by rememberSaveable { mutableStateOf(settings.tabOrder.first()) }
    // Football: one ViewModel per league, so each keeps its own scores, week and filters.
    val league = sport.league ?: League.COLLEGE_FOOTBALL
    // Demo mode swaps college football and the NFL for sample games (a separate ViewModel, so the
    // real scores are back as they were when it's switched off).
    val demo = settings.demoMode && league in com.scorecheck.app.data.demo.DemoRepository.LEAGUES
    val viewModel: ScoresViewModel = viewModel(key = "scores-${league.name}" + if (demo) "-demo" else "") {
        val repo = if (demo) com.scorecheck.app.data.demo.DemoRepository(league) else ScoresRepository(league)
        ScoresViewModel(this[APPLICATION_KEY]!!, repo, league)
    }
    val discGolf: DiscGolfViewModel = viewModel(key = "discgolf") {
        DiscGolfViewModel(this[APPLICATION_KEY]!!, DiscGolfRepository())
    }
    // From an intent: switch to that sport's scores, then open the game there.
    LaunchedEffect(openRequest) {
        val req = openRequest ?: return@LaunchedEffect
        tab = NavTab.SCORES
        Sport.entries.firstOrNull { it.league == req.first }?.let { sport = it }
    }
    LaunchedEffect(openRequest, viewModel) {
        val req = openRequest ?: return@LaunchedEffect
        if (viewModel.league == req.first) {
            viewModel.openGameById(req.second)
            onOpenHandled()
        }
    }
    val detail by viewModel.detail.collectAsStateWithLifecycle()
    val scheduleState by viewModel.schedule.collectAsStateWithLifecycle()
    val standingsState by viewModel.standings.collectAsStateWithLifecycle()
    val divisions by viewModel.divisions.collectAsStateWithLifecycle()
    val timelines by viewModel.timelines.collectAsStateWithLifecycle()
    val race by viewModel.divisionRace.collectAsStateWithLifecycle()
    val playoffRanks by viewModel.playoffRanks.collectAsStateWithLifecycle()
    val scoresNow by viewModel.scores.collectAsStateWithLifecycle()
    val playoff = com.scorecheck.app.data.Playoff(playoffRanks, com.scorecheck.app.data.Playoff.fieldFor(scoresNow.season))
    val dgEvent by discGolf.event.collectAsStateWithLifecycle()
    val onGameClick: (Game) -> Unit = viewModel::openGame
    // 0..1, driven by the pop-up cards; read only in the draw phase so blurring doesn't recompose.
    val blur = remember { mutableFloatStateOf(0f) }
    // The standings sheet blurs separately, so closing a game opened from it keeps the blur.
    val standingsBlur = remember { mutableFloatStateOf(0f) }
    val favoriteIds = remember(settings.favorites, league) { settings.favoriteIds(league) }
    val isDiscGolf = sport == Sport.DISC_GOLF

    Scaffold(
        modifier = Modifier.graphicsLayer {
            // Blur the scores behind the pop-up card (Android 12+; older versions just get the dim scrim).
            val radius = MAX_BLUR.toPx() * maxOf(blur.floatValue, standingsBlur.floatValue)
            renderEffect = if (radius > 0.5f) BlurEffect(radius, radius, TileMode.Clamp) else null
        },
        // The flat theme backdrop shows through.
        containerColor = Color.Transparent,
        topBar = {
            if (tab == NavTab.SETTINGS) {
                TopAppBar(
                    title = { Text("Settings") },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                )
            } else {
                SportTabs(
                    order = settings.tabOrder,
                    selected = sport,
                    onSelect = { sport = it },

                )
            }
        },
        bottomBar = {
            CompactNavigationBar {
                NavTab.entries.forEach { t ->
                    CompactNavItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = if (tab == t) t.selectedIcon else t.icon,
                        label = t.label,
                    )
                }
            }
        },
    ) { padding ->
        when {
            tab == NavTab.SETTINGS -> SettingsScreen(settings, store, padding)
            isDiscGolf -> DiscGolfLiveScreen(discGolf, padding, settings.liveRefresh, settings.favoriteEvents, discGolf::openEvent)
            else -> ScoresScreen(viewModel, padding, settings.liveRefresh, favoriteIds, settings.feedViewFor(league), { store.setFeedView(league, it) },
                showHeartbeat = settings.heartbeat && league in settings.tagLeagues,
                pollMillis = if (demo) 2_000L else null,
                showUpsets = settings.upsetTags && league in settings.tagLeagues,
                onGameClick = onGameClick,
            )
        }
    }

    // Under the game and schedule pop-ups, so a game or team opened from it lands on top.
    standingsState?.let { s ->
        if (!isDiscGolf) com.scorecheck.app.ui.screens.StandingsDialog(
            state = s,
            league = league,
            tabs = viewModel.standingsTabs,
            favoriteIds = favoriteIds,
            onTab = viewModel::selectStandingsTab,
            onGroup = viewModel::selectStandingsGroup,
            onRetry = viewModel::retryStandings,
            onTeamClick = viewModel::openSchedule,
            onDismiss = viewModel::closeStandings,
            onVisibility = { v -> standingsBlur.floatValue = v },
        )
    }
    detail?.let {
        // Player names in the full stats card open the player's own card, loaded through here.
        androidx.compose.runtime.CompositionLocalProvider(com.scorecheck.app.ui.screens.LocalPlayerLoader provides viewModel::playerProfile) {
        GameDetailDialog(
            state = it,
            onDismiss = viewModel::closeGame,
            onRefresh = viewModel::refreshGame,
            refreshMillis = settings.detailRefresh.millis,
            favoriteIds = favoriteIds,
            onToggleFavorite = { team -> store.toggleFavorite(team.toFavorite(league)) },
            onVisibility = { v -> blur.floatValue = v },
            periods = Periods.of(league),
            onTeamClick = viewModel::openSchedule,
            badges = run {
                // Rate from the live scoreboard's copy (the one the list uses): the summary's clock
                // can be missing, which would make the game look later than it is.
                val g = it.game
                val excitement = com.scorecheck.app.data.GameRules.excitement(g, league, timelines[g.id], divisions, race, playoff)
                    ?.takeIf { settings.heartbeat && league in settings.tagLeagues }
                val showTags = settings.upsetTags && league in settings.tagLeagues
                com.scorecheck.app.ui.screens.DetailBadges(
                    excitement = excitement,
                    matchupLabel = com.scorecheck.app.data.GameRules.matchupLabel(g, league, divisions),
                    upsetLevel = if (showTags) com.scorecheck.app.data.GameRules.upsetLevel(g, league) else null,
                    finished = g.state == com.scorecheck.app.data.GameState.FINAL,
                )
            },
            onFieldRefresh = { viewModel.refresh() },
        )
        }
    }
    scheduleState?.let { s ->
        com.scorecheck.app.ui.screens.TeamScheduleDialog(s, currentGameId = detail?.game?.id, onDismiss = viewModel::closeSchedule)
    }
    dgEvent?.let { ev ->
        DiscGolfEventDialog(
            state = ev,
            viewModel = discGolf,
            starred = ev.summary.id in settings.favoriteEventIds,
            onToggleStar = {
                val details = ev.event
                store.toggleFavoriteEvent(
                    ev.summary.toFavorite().let { f ->
                        // Prefer the fuller details from the event feed when we have them.
                        if (details == null) f else f.copy(
                            name = details.name,
                            startDate = details.startDate?.toString() ?: f.startDate,
                            endDate = details.endDate?.toString() ?: f.endDate,
                            location = details.location ?: f.location,
                            tierLabel = details.tierLabel ?: f.tierLabel,
                        )
                    }
                )
            },
            refreshMillis = settings.detailRefresh.millis,
            onDismiss = discGolf::closeEvent,
            onVisibility = { v -> blur.floatValue = v },
        )
    }
}

/** Sport tabs across the very top, with the view toggle at the end. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SportTabs(
    selected: Sport,
    order: List<Sport> = Sport.entries,
    onSelect: (Sport) -> Unit,
    trailing: @Composable () -> Unit = {},
) {
    Surface(color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Seven sports don't fit at full width: the row scrolls, the selected tab kept in view.
            PrimaryScrollableTabRow(
                selectedTabIndex = order.indexOf(selected).coerceAtLeast(0),
                containerColor = Color.Transparent,
                divider = {},
                edgePadding = 0.dp,
                modifier = Modifier.weight(1f),
            ) {
                order.forEach { sport ->
                    Tab(
                        selected = sport == selected,
                        onClick = { onSelect(sport) },
                        text = { Text(sport.tabLabel, style = MaterialTheme.typography.titleSmall, maxLines = 1) },
                        selectedContentColor = MaterialTheme.colorScheme.primary,
                        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            trailing()
        }
    }
}

