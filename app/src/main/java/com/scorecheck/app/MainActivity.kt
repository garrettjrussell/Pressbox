package com.scorecheck.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import com.scorecheck.app.data.ScoresRepository
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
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
import com.scorecheck.app.ui.screens.LiveScreen
import com.scorecheck.app.ui.screens.ResultsScreen
import com.scorecheck.app.ui.screens.SettingsScreen
import com.scorecheck.app.ui.theme.AppBackdrop
import com.scorecheck.app.ui.theme.ScorecheckTheme
import androidx.compose.material3.TopAppBarDefaults

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
            CompositionLocalProvider(LocalActivityWindow provides window) {
                ScorecheckTheme(mode = settings.themeMode) {
                    AppBackdrop(settings.themeMode) { HomeScreen(settings, store) }
                }
            }
        }
    }
}

private val MAX_BLUR = 20.dp

private enum class NavTab(val label: String, val selectedIcon: ImageVector, val icon: ImageVector) {
    LIVE("Live", Icons.Filled.LiveTv, Icons.Outlined.LiveTv),
    SCORES("Scores", Icons.Filled.History, Icons.Outlined.History),
    SETTINGS("Settings", Icons.Filled.Settings, Icons.Outlined.Settings),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(settings: Settings, store: SettingsStore) {
    var tab by rememberSaveable { mutableStateOf(NavTab.LIVE) }
    var sport by rememberSaveable { mutableStateOf(League.COLLEGE_FOOTBALL) }
    // One ViewModel per sport, so each keeps its own scores, week and filters while you switch.
    val viewModel: ScoresViewModel = viewModel(key = "scores-${sport.name}") {
        ScoresViewModel(this[APPLICATION_KEY]!!, ScoresRepository(sport), sport)
    }
    val detail by viewModel.detail.collectAsStateWithLifecycle()
    val onGameClick: (Game) -> Unit = viewModel::openGame
    // 0..1, driven by the details pop-up; read only in the draw phase so blurring doesn't recompose.
    val blur = remember { mutableFloatStateOf(0f) }
    val favoriteIds = remember(settings.favorites, sport) { settings.favoriteIds(sport) }

    Scaffold(
        modifier = Modifier.graphicsLayer {
            // Blur the scores behind the details card (Android 12+; older versions just get the dim scrim).
            val radius = MAX_BLUR.toPx() * blur.floatValue
            renderEffect = if (radius > 0.5f) BlurEffect(radius, radius, TileMode.Clamp) else null
        },
        // The backdrop (flat, or Midnight's textured one) shows through.
        containerColor = Color.Transparent,
        topBar = {
            if (tab == NavTab.SETTINGS) {
                TopAppBar(
                    title = { Text("Settings") },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                )
            } else {
                SportTabs(
                    selected = sport,
                    onSelect = { sport = it },
                    feedView = settings.feedView,
                    onFeedView = store::setFeedView,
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
        when (tab) {
            NavTab.LIVE -> LiveScreen(viewModel, padding, settings.liveRefresh, favoriteIds, settings.feedView, onGameClick)
            NavTab.SCORES -> ResultsScreen(viewModel, padding, favoriteIds, settings.feedView, onGameClick)
            NavTab.SETTINGS -> SettingsScreen(settings, store, padding)
        }
    }

    detail?.let {
        GameDetailDialog(
            state = it,
            onDismiss = viewModel::closeGame,
            onRefresh = viewModel::refreshDetail,
            refreshMillis = settings.detailRefresh.millis,
            favoriteIds = favoriteIds,
            onToggleFavorite = { team -> store.toggleFavorite(team.toFavorite(sport)) },
            onVisibility = { v -> blur.floatValue = v },
        )
    }
}

/** Sport tabs across the very top, with the view toggle at the end. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SportTabs(
    selected: League,
    onSelect: (League) -> Unit,
    feedView: FeedView,
    onFeedView: (FeedView) -> Unit,
) {
    Surface(color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PrimaryTabRow(
                selectedTabIndex = selected.ordinal,
                containerColor = Color.Transparent,
                divider = {},
                modifier = Modifier.weight(1f),
            ) {
                League.entries.forEach { league ->
                    Tab(
                        selected = league == selected,
                        onClick = { onSelect(league) },
                        text = { Text(league.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1) },
                        selectedContentColor = MaterialTheme.colorScheme.primary,
                        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            ViewPicker(feedView, onFeedView)
        }
    }
}

/** Top-bar toggle between the standard list and the grid. Shows the layout you'll switch to. */
@Composable
private fun ViewPicker(current: FeedView, onPick: (FeedView) -> Unit) {
    val next = if (current == FeedView.GRID) FeedView.STANDARD else FeedView.GRID
    IconButton(onClick = { onPick(next) }) {
        Icon(next.icon, contentDescription = "Switch to ${next.label.lowercase()} view")
    }
}
