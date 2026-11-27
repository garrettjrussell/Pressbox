package com.scorecheck.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.SportsFootball
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.scorecheck.app.data.Game
import com.scorecheck.app.data.GameDetail
import com.scorecheck.app.data.GameState
import com.scorecheck.app.data.Leader
import com.scorecheck.app.data.LeaderCategory
import com.scorecheck.app.data.ScoringPlay
import com.scorecheck.app.data.StatLine
import com.scorecheck.app.data.TeamScore
import com.scorecheck.app.ui.GameDetailViewModel
import com.scorecheck.app.ui.components.EmptyState
import com.scorecheck.app.ui.components.LiveDot
import kotlinx.coroutines.delay
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val LIVE_REFRESH_MS = 30_000L
private val kickoffFormat = DateTimeFormatter.ofPattern("EEEE, MMM d · h:mm a")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameDetailScreen(onBack: () -> Unit, viewModel: GameDetailViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val detail = state.detail

    // Load once, then keep refreshing while the game is live and the screen is visible.
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val current = viewModel.state.value.detail
                if (current == null || current.game.state == GameState.LIVE) viewModel.refresh()
                delay(LIVE_REFRESH_MS)
            }
        }
    }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        detail?.game?.let { "${it.away.abbreviation.ifBlank { it.away.shortName }} @ ${it.home.abbreviation.ifBlank { it.home.shortName }}" }
                            ?: "Game details",
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = false,
            onRefresh = viewModel::refresh,
            modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
        ) {
            if (state.loading && detail == null) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = padding.calculateBottomPadding() + 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (detail == null) {
                    if (state.error != null) item {
                        EmptyState(
                            icon = Icons.Outlined.CloudOff,
                            title = "Couldn't load this game",
                            message = state.error,
                            actionLabel = "Try again",
                            onAction = viewModel::refresh,
                        )
                    }
                    return@LazyColumn
                }
                gameDetailItems(detail)
            }
        }
    }
}

/** The detail sections, shown for whatever data the game has (pregame games have few). */
internal fun LazyListScope.gameDetailItems(detail: GameDetail) {
    item { ScoreHeader(detail.game) }
    if (detail.game.away.lineScores.isNotEmpty() || detail.game.home.lineScores.isNotEmpty()) {
        item { Section("Line score") { LineScore(detail.game) } }
    }
    if (detail.scoringPlays.isNotEmpty()) {
        item { Section("Scoring summary") { ScoringSummary(detail.scoringPlays, detail.game) } }
    }
    if (detail.leaders.isNotEmpty()) {
        item { Section("Game leaders") { Leaders(detail.leaders, detail.game) } }
    }
    if (detail.teamStats.isNotEmpty()) {
        item { Section("Team stats") { TeamStats(detail.teamStats, detail.game) } }
    }
    item { Section("Game info") { GameInfo(detail) } }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun ScoreHeader(game: Game) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HeaderTeam(game.away, Modifier.weight(1f))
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
            HeaderTeam(game.home, Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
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
                color = if (game.state == GameState.LIVE) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
            )
        }
        game.situation?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HeaderTeam(team: TeamScore, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            AsyncImage(model = team.logoUrl, contentDescription = null, modifier = Modifier.size(56.dp))
            if (team.hasPossession) {
                Icon(
                    Icons.Filled.SportsFootball,
                    contentDescription = "Has possession",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.BottomEnd).size(16.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            listOfNotNull(team.rank?.toString(), team.shortName).joinToString(" "),
            style = MaterialTheme.typography.titleSmall,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        team.record?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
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

@Composable
private fun LineScore(game: Game) {
    val periods = maxOf(game.away.lineScores.size, game.home.lineScores.size)
    fun label(i: Int) = if (i < 4) "${i + 1}" else if (periods == 5) "OT" else "${i - 3}OT"
    val cell = Modifier.width(32.dp)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row {
            Spacer(Modifier.weight(1f))
            repeat(periods) { i ->
                Text(label(i), cell, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
            Text("T", cell, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        listOf(game.away, game.home).forEach { team ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(model = team.logoUrl, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(team.abbreviation.ifBlank { team.shortName }, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                repeat(periods) { i ->
                    Text(team.lineScores.getOrNull(i) ?: "", cell, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                }
                Text(team.score ?: "", cell, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun ScoringSummary(plays: List<ScoringPlay>, game: Game) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        plays.groupBy { it.period }.forEach { (period, inPeriod) ->
            Text(
                when (period) {
                    null -> "Scoring"
                    in 1..4 -> "Quarter $period"
                    else -> "Overtime"
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            inPeriod.forEach { play ->
                val logo = play.teamLogo ?: listOf(game.away, game.home).firstOrNull { it.id == play.teamId }?.logoUrl
                Row(verticalAlignment = Alignment.Top) {
                    AsyncImage(model = logo, contentDescription = null, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            listOfNotNull(play.type, play.clock).joinToString(" · "),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(play.text, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (play.awayScore != null && play.homeScore != null) {
                        Text(
                            "${play.awayScore}–${play.homeScore}",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Leaders(categories: List<LeaderCategory>, game: Game) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(model = game.away.logoUrl, contentDescription = game.away.shortName, modifier = Modifier.size(24.dp))
            Spacer(Modifier.weight(1f))
            AsyncImage(model = game.home.logoUrl, contentDescription = game.home.shortName, modifier = Modifier.size(24.dp))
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
                    StatBar(a / (a + h))
                }
            }
        }
    }
}

/** Two-tone bar: away share from the left in primary, home share in tertiary. */
@Composable
private fun StatBar(awayShare: Float) {
    Row(Modifier.fillMaxWidth().height(4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        if (awayShare > 0f) {
            Box(Modifier.weight(awayShare).height(4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
        }
        if (awayShare < 1f) {
            Box(Modifier.weight(1f - awayShare).height(4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiary))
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
        detail.odds?.let { "Line" to it },
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { (label, value) ->
            Row {
                Text(label, Modifier.width(96.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
