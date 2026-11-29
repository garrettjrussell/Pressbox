package com.scorecheck.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import com.scorecheck.app.ui.screens.GameDetailCard
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.scorecheck.app.data.GameSummaryParser
import com.scorecheck.app.data.ScoreboardParser
import com.scorecheck.app.ui.components.GameCard
import com.scorecheck.app.ui.components.SectionHeader
import com.scorecheck.app.ui.screens.gameDetailItems
import com.scorecheck.app.ui.theme.ScorecastTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Scoreboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.scorecheck.app.data.FavoriteTeam
import com.scorecheck.app.data.SettingsStore
import com.scorecheck.app.data.ThemeMode
import com.scorecheck.app.ui.components.CompactNavItem
import com.scorecheck.app.ui.components.CompactNavigationBar
import com.scorecheck.app.ui.screens.SettingsScreen
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import com.scorecheck.app.data.FeedView
import com.scorecheck.app.ui.components.FeedGameCard
import com.scorecheck.app.ui.components.columns
import com.scorecheck.app.ui.components.fullWidthItem
import coil3.asImage
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders key UI to PNGs under app/build/screenshots so layout changes can be eyeballed
 * without a device. Uses fixture data (no network), so team logos render blank.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h900dp-xhdpi")
class ScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun fixture(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()

    private fun save(name: String) {
        val dir = File("build/screenshots").apply { mkdirs() }
        compose.waitForIdle()
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun gameCardsBlack() = gameCards(ThemeMode.BLACK, "game_cards")


    @Config(qualifiers = "w400dp-h2400dp-xhdpi")
    @Test fun pressBoxSettings() {
        val store = SettingsStore(compose.activity)
        store.setThemeMode(ThemeMode.PRESS_BOX)
        compose.setContent {
            val settings by store.settings.collectAsState()
            ScorecastTheme(mode = ThemeMode.PRESS_BOX) {
                Scaffold { padding -> SettingsScreen(settings, store, padding) }
            }
        }
        save("press_box_settings")
    }

    @Config(qualifiers = "w400dp-h2800dp-xhdpi")
    @Test fun fontSettings() {
        val store = SettingsStore(compose.activity)
        compose.setContent {
            val settings by store.settings.collectAsState()
            ScorecastTheme(mode = ThemeMode.PRESS_BOX, font = settings.font) {
                Scaffold { padding -> SettingsScreen(settings, store, padding) }
            }
        }
        // Cards start folded with a one-line summary; open two of them.
        compose.onNodeWithText("Chakra Petch · Small").assertExists()
        compose.onNodeWithText("Theme").performClick()
        compose.onNodeWithText("Text").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Show every label in capital letters, with any font").assertExists()
        save("font_settings")
    }

    /** The new fonts and the biggest text size, on real cards. */
    @Config(qualifiers = "w400dp-h1700dp-xhdpi")
    @Test fun fontSamples() {
        val games = ScoreboardParser.parse(fixture("scoreboard.json")).games
        compose.setContent {
            Column(Modifier.background(Color.Black)) {
                listOf(
                    Triple(com.scorecheck.app.data.AppFont.CHAKRA, 1f, false),
                    Triple(com.scorecheck.app.data.AppFont.KANIT, 1f, false),
                    Triple(com.scorecheck.app.data.AppFont.EXO, 1f, false),
                    Triple(com.scorecheck.app.data.AppFont.TITILLIUM, 1f, false),
                    Triple(com.scorecheck.app.data.AppFont.BARLOW, 1f, true),
                ).forEach { (font, scale, caps) ->
                    ScorecastTheme(mode = ThemeMode.PRESS_BOX, font = font, textScale = scale, allCaps = caps) {
                        Column(Modifier.background(MaterialTheme.colorScheme.background).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SectionHeader("${font.label}" + if (caps) " · all capitals" else "")
                            games.take(2).forEach { GameCard(it, setOf("194"), onClick = {}) }
                        }
                    }
                }
            }
        }
        save("font_samples")
    }

    @Config(qualifiers = "w400dp-h120dp-xhdpi")
    @Test fun scoringIcons() {
        compose.setContent {
            ScorecastTheme(mode = ThemeMode.PRESS_BOX) {
                androidx.compose.foundation.layout.Row(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    com.scorecheck.app.ui.screens.ScoreKind.entries.filter { it != com.scorecheck.app.ui.screens.ScoreKind.OTHER }.forEach {
                        com.scorecheck.app.ui.screens.ScoringIcon(it, size = 24.dp)
                    }
                }
            }
        }
        save("scoring_icons")
    }

    @Test fun gameCardsPressBox() = gameCards(ThemeMode.PRESS_BOX, "game_cards_press_box")

    private fun standingsShot(state: com.scorecheck.app.ui.StandingsUiState, league: com.scorecheck.app.data.League, name: String) {
        compose.setContent {
            ScorecastTheme(mode = ThemeMode.PRESS_BOX) {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    com.scorecheck.app.ui.screens.StandingsCard(
                        state, league,
                        tabs = buildList {
                            add(com.scorecheck.app.ui.StandingsTab.STANDINGS)
                            if (league.hasRankings) add(com.scorecheck.app.ui.StandingsTab.RANKINGS)
                            if (!league.byDay) add(com.scorecheck.app.ui.StandingsTab.POSTSEASON)
                        },
                        favoriteIds = setOf("84"), onTab = {}, onGroup = {}, onRetry = {}, onTeamClick = {}, onGameClick = {}, onDismiss = {},
                        modifier = Modifier.padding(8.dp).fillMaxWidth().heightIn(max = 1180.dp),
                    )
                }
            }
        }
        save(name)
    }

    @Config(qualifiers = "w400dp-h1200dp-xhdpi")
    @Test fun standingsCollege() = standingsShot(
        com.scorecheck.app.ui.StandingsUiState(groupId = "5", groups = com.scorecheck.app.data.StandingsParser.parse(fixture("standings_cfb.json"))),
        com.scorecheck.app.data.League.COLLEGE_FOOTBALL, "standings_cfb",
    )

    @Config(qualifiers = "w400dp-h1200dp-xhdpi")
    @Test fun standingsNfl() = standingsShot(
        com.scorecheck.app.ui.StandingsUiState(groups = com.scorecheck.app.data.StandingsParser.parse(fixture("standings_nfl.json"))),
        com.scorecheck.app.data.League.NFL, "standings_nfl",
    )

    @Config(qualifiers = "w400dp-h1200dp-xhdpi")
    @Test fun standingsRankings() = standingsShot(
        com.scorecheck.app.ui.StandingsUiState(tab = com.scorecheck.app.ui.StandingsTab.RANKINGS, polls = com.scorecheck.app.data.RankingsParser.parse(fixture("rankings_cfb.json"))),
        com.scorecheck.app.data.League.COLLEGE_FOOTBALL, "standings_rankings",
    )

    @Config(qualifiers = "w400dp-h1200dp-xhdpi")
    @Test fun standingsPostseason() {
        val games = ScoreboardParser.parse(fixture("postseason_cfb.json")).games
        val (cfp, bowls) = games.partition { it.note?.contains("Playoff") == true }
        standingsShot(
            com.scorecheck.app.ui.StandingsUiState(
                tab = com.scorecheck.app.ui.StandingsTab.POSTSEASON,
                postseason = listOf(com.scorecheck.app.ui.PostseasonRound("College Football Playoff", cfp), com.scorecheck.app.ui.PostseasonRound("Bowl games", bowls)),
            ),
            com.scorecheck.app.data.League.COLLEGE_FOOTBALL, "standings_postseason",
        )
    }

    /** Scoring summary across four quarters: one faint box per quarter, newest first. */
    @Config(qualifiers = "w400dp-h1400dp-xhdpi")
    @Test fun scoringByQuarter() {
        val base = GameSummaryParser.parse("401", fixture("summary.json"))!!
        val mich = base.game.away.id; val osu = base.game.home.id
        fun play(team: String, type: String, text: String, q: Int, clock: String, a: Int, h: Int) =
            com.scorecheck.app.data.ScoringPlay(team, null, type, text, q, clock, "$a", "$h")
        val plays = listOf(
            play(osu, "Passing Touchdown", "J. Smith 24 Yd pass to T. Ross (Kick)", 1, "9:12", 0, 7),
            play(mich, "Field Goal Good", "D. Kick 41 Yd Field Goal", 1, "2:01", 3, 7),
            play(osu, "Rushing Touchdown", "Q. Judkins 3 Yd Run (Kick)", 2, "11:40", 3, 14),
            play(mich, "Passing Touchdown", "A. Jones 18 Yd pass to C. Loveland (Kick)", 2, "0:38", 10, 14),
            play(osu, "Field Goal Good", "J. Fielding 33 Yd Field Goal", 3, "7:44", 10, 17),
            play(mich, "Rushing Touchdown", "K. Lee 2 Yd Run (Kick)", 4, "6:43", 17, 17),
            play(osu, "Passing Touchdown", "J. Smith 9 Yd pass to E. Egbuka (Kick)", 4, "1:12", 17, 24),
        )
        val detail = base.copy(scoringPlays = plays)
        compose.setContent {
            ScorecastTheme(mode = ThemeMode.PRESS_BOX) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    androidx.compose.foundation.lazy.LazyColumn(Modifier.padding(12.dp)) {
                        gameDetailItems(detail)
                    }
                }
            }
        }
        save("scoring_by_quarter")
    }

    @Config(qualifiers = "w400dp-h260dp-xhdpi")
    @Test fun boldWinners() {
        val games = ScoreboardParser.parse(fixture("scoreboard.json")).games.filter { it.state == com.scorecheck.app.data.GameState.FINAL }
        compose.setContent {
            Column(Modifier.background(Color.Black)) {
                listOf(false, true).forEach { bold ->
                    ScorecastTheme(mode = ThemeMode.PRESS_BOX, boldWinners = bold) {
                        Column(Modifier.background(MaterialTheme.colorScheme.background).padding(12.dp)) {
                            games.forEach { GameCard(it, emptySet(), onClick = {}) }
                        }
                    }
                }
            }
        }
        save("bold_winners")
    }

    /** Press Box (designed with unslop): the CFB tab, then a live game's pop-up. */
    @Config(qualifiers = "w400dp-h860dp-xhdpi")
    @Test fun pressBoxScores() {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val repo = object : com.scorecheck.app.data.ScoresRepository() {
            override suspend fun scoreboard(week: com.scorecheck.app.data.Week?, conference: com.scorecheck.app.data.Conference, season: Int?) =
                ScoreboardParser.parse(fixture("scoreboard.json"))
        }
        val vm = ScoresViewModel(app, repo)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        compose.setContent {
            ScorecastTheme(mode = ThemeMode.PRESS_BOX) {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    topBar = { com.scorecheck.app.SportTabs(selected = com.scorecheck.app.data.Sport.COLLEGE_FOOTBALL, onSelect = {}) },
                    bottomBar = { SampleNavBar(selected = 0) },
                ) { padding ->
                    com.scorecheck.app.ui.screens.ScoresScreen(
                        vm, padding, com.scorecheck.app.data.RefreshInterval.SEC_30, setOf("194"), FeedView.STANDARD,
                    ) {}
                }
            }
        }
        compose.waitForIdle()
        save("press_box_scores")
    }

    @Config(qualifiers = "w400dp-h900dp-xhdpi")
    @Test fun pressBoxDetail() {
        val live = ScoreboardParser.parse(fixture("scoreboard.json")).games.first { it.field != null }
        val detail = GameSummaryParser.parse("401", fixture("summary.json"))!!.let { it.copy(game = it.game.copy(state = com.scorecheck.app.data.GameState.LIVE, statusDetail = live.statusDetail)) }
        compose.setContent {
            ScorecastTheme(mode = ThemeMode.PRESS_BOX) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.TopCenter) {
                    GameDetailCard(
                        state = DetailUiState(game = live, detail = detail, loading = false),
                        onDismiss = {}, onRefresh = {},
                        modifier = Modifier.padding(8.dp).fillMaxWidth().heightIn(max = 860.dp),
                    )
                }
            }
        }
        save("press_box_detail")
    }

    private fun gameCards(mode: ThemeMode, name: String) {
        val games = ScoreboardParser.parse(fixture("scoreboard.json")).games
        // Team logos come from the network, which tests can't reach; stand in a local image so the
        // logo drop shadows are visible in the render.
        fun stand() = androidx.core.content.ContextCompat.getDrawable(compose.activity, com.scorecheck.app.R.drawable.ic_launcher_monochrome)!!
            .mutate().apply { setTint(android.graphics.Color.rgb(250, 140, 60)) }
        compose.setContent {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalInspectionMode provides true,
                coil3.compose.LocalAsyncImagePreviewHandler provides coil3.compose.AsyncImagePreviewHandler { stand().asImage() },
            ) {
            ScorecastTheme(mode = mode) {
                Column(
                    Modifier.background(MaterialTheme.colorScheme.background).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SectionHeader("Live now · 1")
                    games.forEach { GameCard(it, setOf("194"), onClick = {}) }
                }
            }
        }
        }
        save(name)
    }

    @Test fun viewStandard() = feedView(FeedView.STANDARD)
    @Test fun viewPlain() = feedView(FeedView.PLAIN)
    @Test fun viewGridLarge() = feedView(FeedView.GRID_LARGE)
    @Test fun viewGrid() = feedView(FeedView.GRID)

    @Config(qualifiers = "w800dp-h400dp-xhdpi")
    @Test fun viewGridLandscape() = feedView(FeedView.GRID, "view_grid_landscape")

    private fun feedView(view: FeedView, name: String = "view_${view.name.lowercase()}") {
        val board = ScoreboardParser.parse(fixture("scoreboard.json"))
        // Repeat the fixture games so the grid shows several rows.
        val games = board.games + board.games.map { it.copy(id = it.id + "b") }
        compose.setContent {
            ScorecastTheme(mode = ThemeMode.PRESS_BOX) {
                LazyVerticalGrid(
                    columns = view.columns,
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
                ) {
                    fullWidthItem { SectionHeader(view.label) }
                    items(games, key = { it.id }) { FeedGameCard(it, view, setOf("194"), onClick = {}) }
                }
            }
        }
        save(name)
    }

    /** Full Midnight screen: textured backdrop, transparent tabs, glass-edged cards, bottom bar. */
    @Config(qualifiers = "w400dp-h860dp-xhdpi")
    @Test fun midnightHome() {
        val board = ScoreboardParser.parse(fixture("scoreboard.json"))
        val games = board.games + board.games.map { it.copy(id = it.id + "b") }
        compose.setContent {
            ScorecastTheme(mode = ThemeMode.PRESS_BOX) {
                com.scorecheck.app.ui.theme.AppBackdrop(ThemeMode.PRESS_BOX) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        topBar = {
                            com.scorecheck.app.SportTabs(
                                selected = com.scorecheck.app.data.Sport.COLLEGE_FOOTBALL,
                                onSelect = {},
                            )
                        },
                        bottomBar = { SampleNavBar(selected = 0) },
                    ) { padding ->
                        Column(
                            Modifier.padding(padding).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SectionHeader("Live now · 2")
                            games.forEach { GameCard(it, setOf("194"), onClick = {}) }
                        }
                    }
                }
            }
        }
        save("press_box_home")
    }

    @Config(qualifiers = "w400dp-h860dp-xhdpi")
    @Test fun discGolfWeek() {
        val all = com.scorecheck.app.data.buildSeason(
            com.scorecheck.app.data.PdgaTourParser.page(fixture("pdga_tour_p0.html")).events,
            com.scorecheck.app.data.DgptScheduleParser.items(fixture("dgpt_schedule.html")),
        )
        // Logo events first (stand-in image below), then a couple without logos.
        val events = all.filter { it.logoUrl != null }.take(4) + all.filter { it.logoUrl == null }.take(2)
        val today = events[1].startDate!!   // so the list shows finished, live and upcoming events
        val gradients = listOf(
            com.scorecheck.app.ui.components.LogoColors.fromSwatches(0xFFFF7A1A.toInt(), 0xFF7A2E00.toInt(), null, null, null),
            com.scorecheck.app.ui.components.LogoColors.fromSwatches(0xFF2F6BFF.toInt(), 0xFF0A1F66.toInt(), null, null, null),
            com.scorecheck.app.ui.components.LogoColors.fromSwatches(0xFF22884C.toInt(), 0xFF0B3D20.toInt(), null, null, null),
            com.scorecheck.app.ui.components.LogoColors.fromSwatches(0xFFB0186E.toInt(), 0xFF3F0828.toInt(), null, null, null),
        )
        val winners = com.scorecheck.app.data.PdgaParser.winners(fixture("pdga_top_players.json"))
        compose.setContent {
            ScorecastTheme(mode = ThemeMode.PRESS_BOX) {
                com.scorecheck.app.ui.theme.AppBackdrop(ThemeMode.PRESS_BOX) {
                    androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.ui.platform.LocalInspectionMode provides true,
                        coil3.compose.LocalAsyncImagePreviewHandler provides coil3.compose.AsyncImagePreviewHandler { logo().asImage() },
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionHeader("2026 DGPT & Majors")
                            events.forEachIndexed { i, e ->
                                com.scorecheck.app.ui.screens.EventRow(
                                    e, starred = i == 2, live = e.isLive(today), onClick = {}, today = today,
                                    winners = winners, gradient = gradients.getOrNull(i)?.takeIf { e.logoUrl != null },
                                )
                            }
                        }
                    }
                }
            }
        }
        save("discgolf_week")
    }

    /** Stand-in for a network event logo: a coloured badge drawn in code. */
    private fun logo(): android.graphics.drawable.Drawable =
        android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.OVAL
            colors = intArrayOf(0xFFFF7A1A.toInt(), 0xFF2F6BFF.toInt())
            setSize(160, 120)
        }

    @Config(qualifiers = "w400dp-h1000dp-xhdpi")
    @Test fun discGolfLeaderboard() {
        val ev = com.scorecheck.app.data.PdgaParser.event("96402", fixture("pdga_event.json"))!!
        val rd = com.scorecheck.app.data.PdgaParser.round(fixture("pdga_round_final.json"), "MPO", 3)!!
        val summary = com.scorecheck.app.data.DgEventSummary("96402", ev.name, ev.startDate, ev.endDate, "ES", ev.tierLabel, ev.location, 136)
        compose.setContent {
            ScorecastTheme(mode = ThemeMode.PRESS_BOX) {
                Box(Modifier.fillMaxSize().background(Color(0xFF222222)), contentAlignment = Alignment.Center) {
                    com.scorecheck.app.ui.screens.DiscGolfEventCard(
                        state = com.scorecheck.app.ui.DgEventState(summary, ev, "MPO", 3, rd, loading = false, winners = mapOf("MPO" to rd.players.first())),
                        live = false, starred = true,
                        onToggleStar = {}, onDivision = {}, onRound = {}, onRetry = {}, onClose = {},
                        modifier = Modifier.padding(16.dp).fillMaxWidth().heightIn(max = 940.dp),
                    )
                }
            }
        }
        // Open the runner-up's scorecard.
        compose.onNodeWithText("Richard Wysocki").performClick()
        compose.waitForIdle()
        save("discgolf_leaderboard")
    }

    /** The football Scores tab: filters, week and season dropdowns, then games by section. */
    @Config(qualifiers = "w400dp-h860dp-xhdpi")
    @Test fun scoresScreen() {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val repo = object : com.scorecheck.app.data.ScoresRepository() {
            override suspend fun scoreboard(week: com.scorecheck.app.data.Week?, conference: com.scorecheck.app.data.Conference, season: Int?) =
                ScoreboardParser.parse(fixture("scoreboard.json"))
        }
        val vm = ScoresViewModel(app, repo)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        compose.setContent {
            ScorecheckThemeAlias {
                Scaffold(
                    containerColor = Color.Transparent,
                    topBar = { com.scorecheck.app.SportTabs(selected = com.scorecheck.app.data.Sport.COLLEGE_FOOTBALL, onSelect = {}) },
                    bottomBar = { SampleNavBar(selected = 0) },
                ) { padding ->
                    com.scorecheck.app.ui.screens.ScoresScreen(
                        vm, padding, com.scorecheck.app.data.RefreshInterval.SEC_30, setOf("194"), FeedView.STANDARD,
                    ) {}
                }
            }
        }
        compose.waitForIdle()
        save("scores_screen")
    }

    /** The CBB tab: same cards as football, a game-day dropdown and a "2026–27" season. */
    @Config(qualifiers = "w400dp-h860dp-xhdpi")
    @Test fun basketballScores() = dailyScores(com.scorecheck.app.data.Sport.COLLEGE_BASKETBALL, "cbb_scoreboard.json", "cbb_scores")

    @Config(qualifiers = "w400dp-h860dp-xhdpi")
    @Test fun nbaScores() = dailyScores(com.scorecheck.app.data.Sport.NBA, "nba_scoreboard.json", "nba_scores")

    @Config(qualifiers = "w400dp-h860dp-xhdpi")
    @Test fun mlbScores() = dailyScores(com.scorecheck.app.data.Sport.MLB, "mlb_scoreboard.json", "mlb_scores")

    @Config(qualifiers = "w400dp-h860dp-xhdpi")
    @Test fun mlsScores() = dailyScores(com.scorecheck.app.data.Sport.MLS, "mls_scoreboard.json", "mls_scores")

    private fun dailyScores(sport: com.scorecheck.app.data.Sport, fixtureName: String, out: String) {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val league = sport.league!!
        val repo = object : com.scorecheck.app.data.ScoresRepository(league) {
            override suspend fun scoreboard(week: com.scorecheck.app.data.Week?, conference: com.scorecheck.app.data.Conference, season: Int?) =
                ScoreboardParser.parse(fixture(fixtureName), league.fillCalendar)
        }
        val vm = ScoresViewModel(app, repo, league)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        compose.setContent {
            ScorecheckThemeAlias {
                Scaffold(
                    containerColor = Color.Transparent,
                    topBar = { com.scorecheck.app.SportTabs(selected = sport, onSelect = {}) },
                    bottomBar = { SampleNavBar(selected = 0) },
                ) { padding ->
                    com.scorecheck.app.ui.screens.ScoresScreen(
                        vm, padding, com.scorecheck.app.data.RefreshInterval.SEC_30, emptySet(), FeedView.STANDARD,
                    ) {}
                }
            }
        }
        compose.waitForIdle()
        save(out)
    }

    /** The Disc Golf page: search box, season chip, then the season's events. */
    @Config(qualifiers = "w400dp-h860dp-xhdpi")
    @Test fun discGolfPage() {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val repo = object : com.scorecheck.app.data.DiscGolfRepository() {
            override suspend fun tourSeason(year: Int) = com.scorecheck.app.data.buildSeason(
                com.scorecheck.app.data.PdgaTourParser.page(fixture("pdga_tour_p0.html")).events, emptyMap(),
            )
            override suspend fun dgptSchedule(year: Int) = com.scorecheck.app.data.DgptScheduleParser.items(fixture("dgpt_schedule.html"))
            override suspend fun winners(eventId: String) = com.scorecheck.app.data.PdgaParser.winners(fixture("pdga_top_players.json"))
        }
        val vm = DiscGolfViewModel(app, repo) { java.time.LocalDate.of(2026, 3, 14) }
        compose.setContent {
            ScorecheckThemeAlias {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalInspectionMode provides true,
                    coil3.compose.LocalAsyncImagePreviewHandler provides coil3.compose.AsyncImagePreviewHandler { logo().asImage() },
                ) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        topBar = { com.scorecheck.app.SportTabs(selected = com.scorecheck.app.data.Sport.DISC_GOLF, onSelect = {}) },
                        bottomBar = { SampleNavBar(selected = 0) },
                    ) { padding ->
                        com.scorecheck.app.ui.screens.DiscGolfLiveScreen(
                            vm, padding, com.scorecheck.app.data.RefreshInterval.SEC_30, emptyList(),
                        ) {}
                    }
                }
            }
        }
        compose.waitForIdle()
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        compose.waitForIdle()
        save("discgolf_page")
    }

    @Composable
    private fun ScorecheckThemeAlias(content: @Composable () -> Unit) =
        ScorecastTheme(mode = ThemeMode.BLACK) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { content() }
        }

    @Config(qualifiers = "w400dp-h120dp-xhdpi")
    @Test fun sportTabs() {
        compose.setContent {
            ScorecastTheme(mode = ThemeMode.PRESS_BOX) {
                com.scorecheck.app.SportTabs(
                    selected = com.scorecheck.app.data.Sport.DISC_GOLF,
                    onSelect = {},
                    trailing = { androidx.compose.foundation.layout.Spacer(Modifier.size(48.dp)) },
                )
            }
        }
        save("sport_tabs")
    }

    @Config(qualifiers = "w400dp-h1100dp-xhdpi")
    @Test fun settings() {
        val store = SettingsStore(compose.activity)
        compose.setContent {
            val settings by store.settings.collectAsState()
            ScorecastTheme(mode = ThemeMode.PRESS_BOX) {
                Scaffold(bottomBar = { SampleNavBar(selected = 2) }) { padding ->
                    SettingsScreen(settings.copy(themeMode = ThemeMode.PRESS_BOX, favorites = listOf(FavoriteTeam("194", "Ohio State", null), FavoriteTeam("130", "Michigan", null))), store, padding)
                }
            }
        }
        save("settings")
    }

    /** OLED black theme with the compact bottom bar. */
    @Test fun blackTheme() {
        val games = ScoreboardParser.parse(fixture("scoreboard.json")).games
        compose.setContent {
            ScorecastTheme(mode = ThemeMode.BLACK) {
                Scaffold(bottomBar = { SampleNavBar(selected = 0) }) { padding ->
                    Column(
                        Modifier.padding(padding).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SectionHeader("Live now · 1")
                        games.forEach { GameCard(it, setOf("194"), onClick = {}) }
                    }
                }
            }
        }
        save("black_theme")
    }

    @Composable
    private fun SampleNavBar(selected: Int) {
        CompactNavigationBar {
            listOf("Scores" to Icons.Filled.Scoreboard, "Settings" to Icons.Filled.Settings)
                .forEachIndexed { i, (label, icon) -> CompactNavItem(i == selected, {}, icon, label) }
        }
    }

    /** The pop-up as it appears over the list: dimmed scores behind, details card on top. */
    /** A live football game: team-colour backdrop, then the field gamecast under the score. */
    @Config(qualifiers = "w400dp-h900dp-xhdpi")
    @Test fun gameDetailLive() {
        val live = ScoreboardParser.parse(fixture("scoreboard.json")).games.first { it.field != null }
        val detail = GameSummaryParser.parse("401", fixture("summary.json"))!!.let { it.copy(game = it.game.copy(state = com.scorecheck.app.data.GameState.LIVE, statusDetail = live.statusDetail)) }
        compose.setContent {
            ScorecastTheme() {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.TopCenter) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        GameCard(live, emptySet(), onClick = {})
                        GameDetailCard(
                            state = DetailUiState(game = live, detail = detail, loading = false),
                            onDismiss = {}, onRefresh = {},
                            modifier = Modifier.fillMaxWidth().heightIn(max = 720.dp),
                        )
                    }
                }
            }
        }
        save("game_detail_live")
    }

    /** The small team schedule pop-up opened from a logo in the game pop-up. */
    @Config(qualifiers = "w400dp-h700dp-xhdpi")
    @Test fun teamSchedule() {
        val schedule = com.scorecheck.app.data.TeamScheduleParser.parse("194", fixture("team_schedule.json"))!!
        val team = ScoreboardParser.parse(fixture("scoreboard.json")).games.first().home
        val current = schedule.games[schedule.focusIndex].id
        compose.setContent {
            ScorecastTheme() {
                Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                    com.scorecheck.app.ui.screens.TeamScheduleCard(
                        com.scorecheck.app.ui.ScheduleUiState(team, schedule, loading = false), current, onDismiss = {},
                    )
                }
            }
        }
        save("team_schedule")
    }

    @Test fun gameDetailPopup() {
        val board = ScoreboardParser.parse(fixture("scoreboard.json"))
        val detail = GameSummaryParser.parse("401", fixture("summary.json"))!!
        compose.setContent {
            ScorecastTheme() {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    // Note: Robolectric doesn't render RenderEffect, so the real app's background blur isn't visible here.
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        board.games.forEach { GameCard(it, setOf("194"), onClick = {}) }
                    }
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.32f)), contentAlignment = Alignment.Center) {
                        GameDetailCard(
                            state = DetailUiState(game = detail.game, detail = detail, loading = false),
                            onDismiss = {}, onRefresh = {}, favoriteIds = setOf("194"),
                            modifier = Modifier.padding(16.dp).fillMaxWidth().heightIn(max = 800.dp),
                        )
                    }
                }
            }
        }
        save("game_detail_popup")
    }

    /** Upcoming game: little data, so the card shrinks to fit instead of filling the screen. */
    @Test fun gameDetailPopupPregame() {
        val pre = ScoreboardParser.parse(fixture("scoreboard.json")).games.first { it.id == "403" }
        compose.setContent {
            ScorecastTheme(mode = ThemeMode.PRESS_BOX) {
                Box(Modifier.fillMaxSize().background(Color(0xFF333333)), contentAlignment = Alignment.Center) {
                    GameDetailCard(
                        state = DetailUiState(
                            game = pre,
                            detail = com.scorecheck.app.data.GameDetail(pre, emptyList(), emptyList(), emptyList(), "Columbus, OH", null, "OSU -7.5"),
                            loading = false,
                        ),
                        onDismiss = {}, onRefresh = {},
                        modifier = Modifier.padding(16.dp).fillMaxWidth().heightIn(max = 800.dp),
                    )
                }
            }
        }
        save("game_detail_popup_pregame")
    }

    @Config(qualifiers = "w400dp-h1900dp-xhdpi")
    @Test fun gameDetail() {
        val detail = GameSummaryParser.parse("401", fixture("summary.json"))!!
        compose.setContent {
            ScorecastTheme() {
                LazyColumn(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) { gameDetailItems(detail) }
            }
        }
        save("game_detail")
    }
}
