package com.scorecheck.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.scorecheck.app.data.Game
import com.scorecheck.app.data.League
import com.scorecheck.app.ui.GameDetailViewModel
import com.scorecheck.app.ui.ScoresViewModel
import com.scorecheck.app.ui.screens.GameDetailScreen
import com.scorecheck.app.ui.screens.LiveScreen
import com.scorecheck.app.ui.screens.ResultsScreen
import com.scorecheck.app.ui.theme.ScorecheckTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ScorecheckTheme { ScorecheckApp() }
        }
    }
}

private object Routes {
    const val HOME = "home"
    const val GAME = "game/{${GameDetailViewModel.ARG_GAME_ID}}"
    fun game(id: String) = "game/$id"
}

@Composable
private fun ScorecheckApp() {
    val nav = rememberNavController()
    NavHost(
        navController = nav,
        startDestination = Routes.HOME,
        enterTransition = { slideIntoContainer(SlideDirection.Start) },
        exitTransition = { slideOutOfContainer(SlideDirection.Start) },
        popEnterTransition = { slideIntoContainer(SlideDirection.End) },
        popExitTransition = { slideOutOfContainer(SlideDirection.End) },
    ) {
        composable(Routes.HOME) {
            HomeScreen(onGameClick = { game -> nav.navigate(Routes.game(game.id)) })
        }
        composable(
            Routes.GAME,
            arguments = listOf(navArgument(GameDetailViewModel.ARG_GAME_ID) { type = NavType.StringType }),
        ) {
            GameDetailScreen(onBack = { nav.popBackStack() })
        }
    }
}

private enum class Tab(val label: String, val selectedIcon: ImageVector, val icon: ImageVector) {
    LIVE("Live", Icons.Filled.LiveTv, Icons.Outlined.LiveTv),
    SCORES("Scores", Icons.Filled.History, Icons.Outlined.History),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(onGameClick: (Game) -> Unit, viewModel: ScoresViewModel = viewModel()) {
    var tab by rememberSaveable { mutableStateOf(Tab.LIVE) }

    Scaffold(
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
}
