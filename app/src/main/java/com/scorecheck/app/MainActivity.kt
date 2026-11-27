package com.scorecheck.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.scorecheck.app.ui.theme.ScorecheckTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestHighestRefreshRate()
        val store = SettingsStore.get(this)
        setContent {
            val settings by store.settings.collectAsStateWithLifecycle()
            val dark = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK, ThemeMode.BLACK -> true
            }
            // Status/nav bar icons follow the app's theme, not just the system's.
            DisposableEffect(dark) {
                val style = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            CompositionLocalProvider(LocalActivityWindow provides window) {
                ScorecheckTheme(mode = settings.themeMode, color = settings.themeColor) {
                    HomeScreen(settings, store)
                }
            }
        }
    }
}

private val MAX_BLUR = 20.dp

private enum class Tab(val label: String, val selectedIcon: ImageVector, val icon: ImageVector) {
    LIVE("Live", Icons.Filled.LiveTv, Icons.Outlined.LiveTv),
    SCORES("Scores", Icons.Filled.History, Icons.Outlined.History),
    SETTINGS("Settings", Icons.Filled.Settings, Icons.Outlined.Settings),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(settings: Settings, store: SettingsStore, viewModel: ScoresViewModel = viewModel()) {
    var tab by rememberSaveable { mutableStateOf(Tab.LIVE) }
    val detail by viewModel.detail.collectAsStateWithLifecycle()
    val onGameClick: (Game) -> Unit = viewModel::openGame
    // 0..1, driven by the details pop-up; read only in the draw phase so blurring doesn't recompose.
    val blur = remember { mutableFloatStateOf(0f) }
    val favoriteIds = remember(settings.favorites) { settings.favoriteIds }

    Scaffold(
        modifier = Modifier.graphicsLayer {
            // Blur the scores behind the details card (Android 12+; older versions just get the dim scrim).
            val radius = MAX_BLUR.toPx() * blur.floatValue
            renderEffect = if (radius > 0.5f) BlurEffect(radius, radius, TileMode.Clamp) else null
        },
        topBar = {
            TopAppBar(
                title = { Text(if (tab == Tab.SETTINGS) "Settings" else League.COLLEGE_FOOTBALL.displayName) },
                actions = {
                    if (tab != Tab.SETTINGS) ViewPicker(settings.feedView, store::setFeedView)
                },
            )
        },
        bottomBar = {
            CompactNavigationBar {
                Tab.entries.forEach { t ->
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
            Tab.LIVE -> LiveScreen(viewModel, padding, settings.liveRefresh, favoriteIds, settings.feedView, onGameClick)
            Tab.SCORES -> ResultsScreen(viewModel, padding, favoriteIds, settings.feedView, onGameClick)
            Tab.SETTINGS -> SettingsScreen(settings, store, padding)
        }
    }

    detail?.let {
        GameDetailDialog(
            state = it,
            onDismiss = viewModel::closeGame,
            onRefresh = viewModel::refreshDetail,
            refreshMillis = settings.detailRefresh.millis,
            favoriteIds = favoriteIds,
            onToggleFavorite = { team -> store.toggleFavorite(team.toFavorite()) },
            onVisibility = { v -> blur.floatValue = v },
        )
    }
}

/** Top-bar button showing the current feed layout; tap to pick another. */
@Composable
private fun ViewPicker(current: FeedView, onPick: (FeedView) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(current.icon, contentDescription = "Change view (now ${current.label})")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            FeedView.entries.forEach { v ->
                DropdownMenuItem(
                    leadingIcon = { Icon(v.icon, contentDescription = null) },
                    text = { Text(v.label + if (v == FeedView.DEFAULT) " (default)" else "") },
                    trailingIcon = if (v == current) {
                        { Icon(Icons.Filled.Check, contentDescription = "Selected") }
                    } else null,
                    onClick = {
                        open = false
                        onPick(v)
                    },
                )
            }
        }
    }
}
