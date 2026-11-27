package com.scorecheck.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.scorecheck.app.ui.LocalActivityWindow
import com.scorecheck.app.ui.requestHighestRefreshRate
import com.scorecheck.app.ui.screens.GameDetailDialog
import com.scorecheck.app.data.Game
import com.scorecheck.app.data.League
import com.scorecheck.app.ui.ScoresViewModel
import com.scorecheck.app.ui.screens.LiveScreen
import com.scorecheck.app.ui.screens.ResultsScreen
import com.scorecheck.app.ui.theme.ScorecheckTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestHighestRefreshRate()
        setContent {
            CompositionLocalProvider(LocalActivityWindow provides window) {
                ScorecheckTheme { HomeScreen() }
            }
        }
    }
}

private val MAX_BLUR = 20.dp

private enum class Tab(val label: String, val selectedIcon: ImageVector, val icon: ImageVector) {
    LIVE("Live", Icons.Filled.LiveTv, Icons.Outlined.LiveTv),
    SCORES("Scores", Icons.Filled.History, Icons.Outlined.History),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(viewModel: ScoresViewModel = viewModel()) {
    var tab by rememberSaveable { mutableStateOf(Tab.LIVE) }
    val detail by viewModel.detail.collectAsStateWithLifecycle()
    val onGameClick: (Game) -> Unit = viewModel::openGame
    // 0..1, driven by the details pop-up; read only in the draw phase so blurring doesn't recompose.
    val blur = remember { mutableFloatStateOf(0f) }

    Scaffold(
        modifier = Modifier.graphicsLayer {
            // Blur the scores behind the details card (Android 12+; older versions just get the dim scrim).
            val radius = MAX_BLUR.toPx() * blur.floatValue
            renderEffect = if (radius > 0.5f) BlurEffect(radius, radius, TileMode.Clamp) else null
        },
        topBar = { TopAppBar(title = { Text(League.COLLEGE_FOOTBALL.displayName) }) },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(if (tab == t) t.selectedIcon else t.icon, contentDescription = null) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { padding ->
        when (tab) {
            Tab.LIVE -> LiveScreen(viewModel, padding, onGameClick)
            Tab.SCORES -> ResultsScreen(viewModel, padding, onGameClick)
        }
    }

    detail?.let {
        GameDetailDialog(
            state = it,
            onDismiss = viewModel::closeGame,
            onRefresh = viewModel::refreshDetail,
            onVisibility = { v -> blur.floatValue = v },
        )
    }
}
