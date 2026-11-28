package com.scorecheck.app.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.scorecheck.app.R
import com.scorecheck.app.ui.components.LogoGradient
import com.scorecheck.app.ui.components.rememberLogoGradient
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.scorecheck.app.data.DgEventSummary
import com.scorecheck.app.data.DgHole
import com.scorecheck.app.data.DgPlayer
import com.scorecheck.app.data.DgWinner
import com.scorecheck.app.data.FavoriteEvent
import com.scorecheck.app.data.RefreshInterval
import com.scorecheck.app.ui.DgEventState
import com.scorecheck.app.ui.DiscGolfViewModel
import com.scorecheck.app.ui.components.EmptyState
import com.scorecheck.app.ui.components.LiveDot
import com.scorecheck.app.ui.components.SectionHeader
import com.scorecheck.app.ui.components.cardEdge
import com.scorecheck.app.ui.theme.LocalGameColors
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val updatedFormat = DateTimeFormatter.ofPattern("h:mm:ss a")
private val dayFormat = DateTimeFormatter.ofPattern("MMM d")
private val dayYearFormat = DateTimeFormatter.ofPattern("MMM d, yyyy")

/** "Nov 28–29", "Nov 28", or "Mar 13–15, 2026" for other years. */
internal fun DgEventSummary.dateLabel(today: LocalDate = LocalDate.now()): String? {
    val s = startDate ?: return null
    val e = endDate ?: s
    val fmt = if (s.year == today.year) dayFormat else dayYearFormat
    return when {
        s == e -> s.format(fmt)
        s.month == e.month && s.year == e.year -> "${s.format(dayFormat)}–${e.dayOfMonth}" + if (s.year != today.year) ", ${s.year}" else ""
        else -> "${s.format(dayFormat)} – ${e.format(fmt)}"
    }
}

private fun Int?.toParLabel(): String = when {
    this == null -> "–"
    this == 0 -> "E"
    this > 0 -> "+$this"
    else -> "$this"
}

// ---------------------------------------------------------------- Live tab: DGPT season

/** This year's Disc Golf Pro Tour season: starred, live now, upcoming, then completed (latest first). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscGolfLiveScreen(
    viewModel: DiscGolfViewModel,
    contentPadding: PaddingValues,
    refresh: RefreshInterval,
    favorites: List<FavoriteEvent>,
    onOpen: (DgEventSummary) -> Unit,
) {
    val state by viewModel.home.collectAsStateWithLifecycle()
    val year by viewModel.year.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val intervalMs = refresh.millis
    LaunchedEffect(lifecycleOwner, intervalMs, viewModel, year) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.refreshHome()
            if (intervalMs == null) return@repeatOnLifecycle
            while (true) {
                delay(intervalMs)
                viewModel.refreshHome()
            }
        }
    }

    val today = LocalDate.now()
    val favoriteIds = remember(favorites) { favorites.mapTo(HashSet()) { it.id } }
    val season = state.events
    val live = season.filter { it.isLive(today) }
    val upcoming = season.filter { it.startDate?.isAfter(today) == true }
    val completed = season.filter { it.endDate?.isBefore(today) == true }.reversed()
    // Starred events: use the season's fresh copy when it's a DGPT event, else what was saved.
    val starred = remember(favorites, season) {
        favorites.map { f -> season.firstOrNull { it.id == f.id } ?: f.toSummary() }
    }

    PullToRefreshBox(
        isRefreshing = state.refreshing || (state.loading && state.lastUpdated == null),
        onRefresh = { viewModel.refreshHome(manual = true) },
        modifier = Modifier.fillMaxSize().padding(top = contentPadding.calculateTopPadding()),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            state.lastUpdated?.let { updated ->
                item {
                    Text(
                        "$year DGPT & Majors  ·  Updated ${updated.atZone(ZoneId.systemDefault()).format(updatedFormat)}  ·  Scores from PDGA Live",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (state.error != null && state.lastUpdated == null) {
                item {
                    EmptyState(
                        icon = Icons.Outlined.CloudOff,
                        title = "Couldn't load the DGPT schedule",
                        message = state.error,
                        actionLabel = "Try again",
                        onAction = { viewModel.refreshHome(manual = true) },
                    )
                }
                return@LazyColumn
            }
            eventSection("Starred", starred, favoriteIds, today, onOpen, state.winners)
            eventSection("Live now", live, favoriteIds, today, onOpen, state.winners)
            eventSection("Upcoming · ${upcoming.size}", upcoming, favoriteIds, today, onOpen, state.winners)
            eventSection("Completed · ${completed.size}", completed, favoriteIds, today, onOpen, state.winners)
            if (state.lastUpdated != null && season.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Outlined.EventBusy,
                        title = "No $year DGPT or Major events posted yet",
                        message = "Every other event is on the Events tab.",
                    )
                }
            }
        }
    }
}

private fun LazyListScope.eventSection(
    title: String,
    events: List<DgEventSummary>,
    favoriteIds: Set<String>,
    today: LocalDate,
    onOpen: (DgEventSummary) -> Unit,
    winners: Map<String, List<DgWinner>> = emptyMap(),
) {
    if (events.isEmpty()) return
    item(key = "h-$title", contentType = "header") { SectionHeader(title) }
    items(events, key = { "$title-${it.id}" }, contentType = { "event" }) { e ->
        EventRow(
            e, starred = e.id in favoriteIds, live = e.isLive(today), onClick = { onOpen(e) }, today = today,
            winners = winners[e.id].orEmpty(), gradient = rememberLogoGradient(e.logoUrl),
        )
    }
}

// ---------------------------------------------------------------- Scores tab: search + starred

@Composable
fun DiscGolfSearchScreen(
    viewModel: DiscGolfViewModel,
    contentPadding: PaddingValues,
    favorites: List<FavoriteEvent>,
    onOpen: (DgEventSummary) -> Unit,
) {
    val state by viewModel.search.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    val favoriteIds = remember(favorites) { favorites.mapTo(HashSet()) { it.id } }

    Column(Modifier.fillMaxSize().padding(top = contentPadding.calculateTopPadding())) {
        OutlinedTextField(
            value = state.query,
            onValueChange = viewModel::setQuery,
            placeholder = { Text("Search events, places or players") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = if (state.query.isNotEmpty()) {
                { IconButton(onClick = { viewModel.setQuery("") }) { Icon(Icons.Filled.Close, contentDescription = "Clear search") } }
            } else null,
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        )
        Box(Modifier.fillMaxWidth().height(4.dp)) {
            if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            val searching = state.query.trim().length >= 3
            when {
                !searching -> {
                    if (favorites.isEmpty()) {
                        item {
                            EmptyState(
                                icon = Icons.Filled.Search,
                                title = "Find any tournament",
                                message = "Search by event name, city or player. Star events to keep them here and on the Live tab.",
                            )
                        }
                    } else {
                        eventSection("Starred", favorites.map { it.toSummary() }, favoriteIds, today, onOpen)
                    }
                }
                state.error != null -> item {
                    EmptyState(icon = Icons.Outlined.CloudOff, title = "Search failed", message = state.error)
                }
                !state.loading && state.results.isEmpty() -> item {
                    EmptyState(icon = Icons.Outlined.EventBusy, title = "No tournaments found")
                }
                else -> eventSection("Results · ${state.results.size}", state.results, favoriteIds, today, onOpen)
            }
            item {
                Text(
                    "Scores from PDGA Live",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------- Event row

@Composable
fun EventRow(
    event: DgEventSummary,
    starred: Boolean,
    live: Boolean,
    onClick: () -> Unit,
    today: LocalDate = LocalDate.now(),
    winners: List<DgWinner> = emptyList(),
    gradient: LogoGradient? = null,
) {
    val finished = !live && event.endDate?.isBefore(today) == true
    // With a logo, the card takes its colours from it. Without one, the same status colours as the
    // football cards: blue while live, the finished-game red when over.
    val container = when {
        gradient != null -> Color.Transparent
        live -> LocalGameColors.current.liveContainer
        finished -> LocalGameColors.current.finalContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    ElevatedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().cardEdge(),
        colors = CardDefaults.elevatedCardColors(containerColor = container, contentColor = MaterialTheme.colorScheme.onSurface),
    ) {
        Row(
            Modifier
                .then(
                    if (gradient != null) Modifier.background(Brush.linearGradient(listOf(gradient.start, gradient.end)))
                    else Modifier
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            event.logoUrl?.let { url ->
                Box(
                    Modifier.size(width = 64.dp, height = 48.dp).clip(RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                }
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (live) {
                        LiveDot()
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "LIVE",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = LocalGameColors.current.liveText,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        event.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (starred) {
                        Icon(
                            Icons.Filled.Star, "Starred event",
                            Modifier.padding(start = 4.dp).size(14.dp),
                            tint = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
                Text(
                    listOfNotNull(event.dateLabel(), event.location).joinToString("  ·  "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (finished && winners.isNotEmpty()) WinnersLine(winners.take(2))
            }
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = 8.dp)) {
                when {
                    event.isProMajor -> TourBadge(R.drawable.badge_pdga_major, "PDGA Major")
                    event.isDgpt -> TourBadge(R.drawable.badge_dgpt, "DGPT")
                    else -> event.tierLabel?.let { TierBadge(it) }
                }
                event.players?.let {
                    Text(
                        if (it == 1) "1 player" else "$it players",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

private val Gold = Color(0xFFFFC94D)

/** "2026 ▾": pick which season the Disc Golf main feed shows (this year and the four before). */
@Composable
fun YearPicker(year: Int, years: List<Int>, onYear: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }) {
            Text("$year", style = MaterialTheme.typography.titleSmall)
            Icon(Icons.Filled.ArrowDropDown, contentDescription = "Choose season")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            years.forEach { y ->
                DropdownMenuItem(
                    text = { Text("$y season") },
                    onClick = { open = false; onYear(y) },
                    trailingIcon = if (y == year) { { Icon(Icons.Filled.Check, contentDescription = "Selected") } } else null,
                )
            }
        }
    }
}

/** "🏆 MPO G. Buhr −11 · FPO H. Handley −9" on finished event cards, in gold. */
@Composable
private fun WinnersLine(winners: List<DgWinner>) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        Icon(Icons.Filled.EmojiEvents, contentDescription = "Winners", tint = Gold, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            buildAnnotatedString {
                winners.forEachIndexed { i, w ->
                    if (i > 0) withStyle(SpanStyle(color = Color.White.copy(alpha = 0.45f))) { append("  ·  ") }
                    withStyle(SpanStyle(color = Color.White.copy(alpha = 0.6f), fontWeight = FontWeight.Medium)) { append("${w.division} ") }
                    withStyle(SpanStyle(color = Gold, fontWeight = FontWeight.SemiBold)) { append(w.shortName) }
                    w.toPar?.let { withStyle(SpanStyle(color = Gold.copy(alpha = 0.85f))) { append(" ${it.toParLabel()}") } }
                }
            },
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The tour's own badge artwork (bundled, so it shows offline and for older seasons too). Every
 * badge gets the same box and is scaled to fit it, so wide and tall logos read as the same size.
 */
@Composable
private fun TourBadge(res: Int, description: String) {
    Box(Modifier.size(width = 72.dp, height = 28.dp), contentAlignment = Alignment.CenterEnd) {
        Image(
            painter = painterResource(res),
            contentDescription = description,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
            alignment = Alignment.CenterEnd,
        )
    }
}

@Composable
private fun TierBadge(label: String) {
    Text(
        label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black.copy(alpha = 0.25f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

// ---------------------------------------------------------------- Event pop-up

/** Tournament leaderboard in the same swipe-away pop-up card as game details. */
@Composable
fun DiscGolfEventDialog(
    state: DgEventState,
    viewModel: DiscGolfViewModel,
    starred: Boolean,
    onToggleStar: () -> Unit,
    refreshMillis: Long?,
    onDismiss: () -> Unit,
    onVisibility: (Float) -> Unit,
) {
    val live = state.summary.isLive(LocalDate.now()) ||
        (state.event?.startDate?.let { s -> state.event.endDate?.let { e -> !LocalDate.now().isBefore(s) && !LocalDate.now().isAfter(e) } } == true)
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestRefresh by rememberUpdatedState(viewModel::refreshEvent)
    LaunchedEffect(lifecycleOwner, live, refreshMillis) {
        if (!live || refreshMillis == null) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(refreshMillis)
                latestRefresh()
            }
        }
    }
    SwipeAwayCardDialog(onDismiss = onDismiss, onVisibility = onVisibility) { dismiss, modifier ->
        DiscGolfEventCard(
            state = state,
            live = live,
            starred = starred,
            onToggleStar = onToggleStar,
            onDivision = viewModel::selectDivision,
            onRound = viewModel::selectRound,
            onRetry = viewModel::refreshEvent,
            onClose = dismiss,
            modifier = modifier,
        )
    }
}

@Composable
internal fun DiscGolfEventCard(
    state: DgEventState,
    live: Boolean,
    starred: Boolean,
    onToggleStar: () -> Unit,
    onDivision: (String) -> Unit,
    onRound: (Int) -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uri = LocalUriHandler.current
    var expanded by rememberSaveable(state.division, state.round) { mutableStateOf<String?>(null) }
    val ev = state.event
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        modifier = modifier.animateContentSize(),
    ) {
        // Header: name, dates, star and close
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp), verticalAlignment = Alignment.Top) {
            state.summary.logoUrl?.let { url ->
                AsyncImage(
                    model = url, contentDescription = null, contentScale = ContentScale.Fit,
                    modifier = Modifier.padding(top = 6.dp, end = 12.dp).size(width = 72.dp, height = 56.dp),
                )
            }
            Column(Modifier.weight(1f).padding(top = 6.dp)) {
                Text(
                    ev?.name ?: state.summary.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(ev?.dateRange ?: state.summary.dateLabel(), ev?.location ?: state.summary.location, ev?.tierLabel ?: state.summary.tierLabel)
                        .joinToString("  ·  "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (live) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                        LiveDot()
                        Spacer(Modifier.width(6.dp))
                        Text("LIVE", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = LocalGameColors.current.liveText)
                    }
                }
            }
            IconToggleButton(checked = starred, onCheckedChange = { onToggleStar() }) {
                Icon(
                    if (starred) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    contentDescription = if (starred) "Unstar event" else "Star event",
                    tint = if (starred) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Close") }
        }

        // Division and round pickers
        if (ev != null) {
            if (ev.divisions.size > 1) {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ev.divisions, key = { it.code }) { d ->
                        FilterChip(
                            selected = d.code == state.division,
                            onClick = { onDivision(d.code) },
                            label = { Text(d.code) },
                        )
                    }
                }
            }
            if (ev.rounds.size > 1) {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ev.rounds, key = { it.number }) { r ->
                        FilterChip(
                            selected = r.number == state.round,
                            onClick = { onRound(r.number) },
                            label = { Text(r.label) },
                        )
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(4.dp)) {
            if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        }

        val board = state.leaderboard
        // Start at the top when scores first arrive and when switching division or round. (Without
        // this the list stays anchored to the PDGA link, which was the only row before scores
        // loaded.) Live refreshes keep your place.
        val listState = rememberLazyListState()
        LaunchedEffect(state.division, state.round, board != null) {
            if (board != null) listState.scrollToItem(0)
        }
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            when {
                state.error != null && board == null -> item {
                    EmptyState(icon = Icons.Outlined.CloudOff, title = "Couldn't load scores", message = state.error, actionLabel = "Try again", onAction = onRetry)
                }
                board == null -> {}
                board.players.isEmpty() -> item { EmptyState(icon = Icons.Outlined.EventBusy, title = "No scores posted yet") }
                else -> {
                    state.winner?.let { w -> item(key = "winner") { WinnerBanner(w, state.division) } }
                    item(key = "header") { LeaderboardHeader() }
                    items(board.players, key = { it.id }) { p ->
                        PlayerRow(
                            player = p,
                            holes = board.holes,
                            expanded = expanded == p.id,
                            onClick = { expanded = if (expanded == p.id) null else p.id },
                        )
                    }
                }
            }
            item(key = "pdga") {
                TextButton(
                    onClick = {
                        val div = state.division?.let { "/$it" } ?: ""
                        uri.openUri("https://www.pdga.com/live/event/${state.summary.id}$div")
                    },
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Text("Scores from PDGA Live")
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.padding(start = 6.dp).size(16.dp))
                }
            }
        }
    }
}

/** Trophy card for a finished event: the division's winner, final score and prize. */
@Composable
private fun WinnerBanner(winner: DgPlayer, division: String?) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(LocalGameColors.current.finalContainer)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = Gold, modifier = Modifier.size(32.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                listOfNotNull("Winner", division).joinToString(" · ") + if (winner.wonPlayoff) "  ·  won playoff" else "",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(winner.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Gold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val detail = listOfNotNull(winner.total?.let { "$it strokes" }, winner.prize).joinToString("  ·  ")
            if (detail.isNotEmpty()) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(winner.toPar.toParLabel(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    }
}

private val placeWidth = 36.dp
private val numWidth = 44.dp

@Composable
private fun LeaderboardHeader() {
    val style = MaterialTheme.typography.labelSmall
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp)) {
        Text("Pos", Modifier.width(placeWidth), style = style, color = color)
        Text("Player", Modifier.weight(1f), style = style, color = color)
        Text("Total", Modifier.width(numWidth), style = style, color = color, textAlign = TextAlign.End)
        Text("Rd", Modifier.width(numWidth), style = style, color = color, textAlign = TextAlign.End)
        Text("Thru", Modifier.width(numWidth), style = style, color = color, textAlign = TextAlign.End)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun PlayerRow(player: DgPlayer, holes: List<DgHole>, expanded: Boolean, onClick: () -> Unit) {
    val thru = when {
        player.completed -> "F"
        player.played > 0 -> "${player.played}"
        else -> player.teeTime?.take(5)?.let { t ->
            runCatching { java.time.LocalTime.parse(t).format(DateTimeFormatter.ofPattern("h:mm")) }.getOrDefault(t)
        } ?: "–"
    }
    val onCourse = !player.completed && player.played > 0
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .background(if (expanded) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent)
            .padding(horizontal = 4.dp, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                player.place?.let { (if (player.tied) "T" else "") + it } ?: "–",
                Modifier.width(placeWidth),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(Modifier.weight(1f)) {
                Text(player.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val sub = listOfNotNull(player.rating?.let { "$it" }, player.location).joinToString("  ·  ")
                if (sub.isNotEmpty()) {
                    Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Text(
                player.toPar.toParLabel(),
                Modifier.width(numWidth),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = parColor(player.toPar),
                textAlign = TextAlign.End,
            )
            Text(
                player.roundToPar.toParLabel().takeIf { player.played > 0 || player.completed } ?: "–",
                Modifier.width(numWidth),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
            )
            Text(
                thru,
                Modifier.width(numWidth),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (onCourse) FontWeight.Bold else FontWeight.Normal,
                color = if (onCourse) LocalGameColors.current.liveText else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
            )
        }
        if (expanded) Scorecard(player, holes)
    }
}

/** Under par in green, over par in soft red, even in the normal text colour. */
@Composable
private fun parColor(toPar: Int?): Color = when {
    toPar == null || toPar == 0 -> MaterialTheme.colorScheme.onSurface
    toPar < 0 -> Color(0xFF7EE2A0)
    else -> Color(0xFFFF9C94)
}

/** Hole-by-hole card: hole numbers, par and the player's score, coloured by result. */
@Composable
private fun Scorecard(player: DgPlayer, holes: List<DgHole>) {
    val chunks = holes.indices.chunked(9)
    Column(Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        chunks.forEach { idx ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ScorecardRow("Hole", idx.map { holes[it].label }, muted = true)
                ScorecardRow("Par", idx.map { holes[it].par?.toString() ?: "" }, muted = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Score", Modifier.width(44.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    idx.forEach { i ->
                        val score = player.holeScores.getOrNull(i)
                        val par = holes[i].par
                        ScoreCell(score, par, Modifier.weight(1f))
                    }
                }
            }
        }
        val extra = listOfNotNull(
            player.roundScore?.let { "Round $it" },
            player.roundRating?.let { "Rating $it" },
            player.total?.let { "Total $it" },
            player.prize?.let { "Prize $it" },
        )
        if (extra.isNotEmpty()) {
            Text(extra.joinToString("  ·  "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ScorecardRow(label: String, values: List<String>, muted: Boolean) {
    Row {
        Text(label, Modifier.width(44.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        values.forEach {
            Text(
                it,
                Modifier.weight(1f),
                style = MaterialTheme.typography.labelSmall,
                color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Birdie or better in green, bogey or worse in red; par plain. */
@Composable
private fun ScoreCell(score: Int?, par: Int?, modifier: Modifier) {
    val diff = if (score != null && par != null) score - par else null
    val bg = when {
        diff == null -> Color.Transparent
        diff <= -2 -> Color(0xFF1E8E4E)
        diff == -1 -> Color(0xFF2E7D4F).copy(alpha = 0.55f)
        diff == 1 -> Color(0xFFB3261E).copy(alpha = 0.45f)
        diff >= 2 -> Color(0xFFB3261E).copy(alpha = 0.8f)
        else -> Color.Transparent
    }
    Box(modifier.padding(horizontal = 1.dp), contentAlignment = Alignment.Center) {
        Text(
            score?.toString() ?: "",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            // Pars stay muted so birdies and bogeys stand out.
            color = if (diff == 0) MaterialTheme.colorScheme.onSurfaceVariant else Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(bg)
                .padding(vertical = 2.dp),
        )
    }
}
