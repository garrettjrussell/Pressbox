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
import androidx.compose.foundation.layout.width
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
import com.scorecheck.app.ui.theme.PressboxTheme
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
            PressboxTheme(mode = ThemeMode.PRESS_BOX) {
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
            PressboxTheme(mode = ThemeMode.PRESS_BOX, font = settings.font) {
                Scaffold { padding -> SettingsScreen(settings, store, padding) }
            }
        }
        // Cards start folded with a one-line summary; open two of them.
        compose.onNodeWithText("Pressbox · Chakra Petch · Normal").assertExists()
        compose.onNodeWithText("Theme").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Show every label in capital letters, with either font").assertExists()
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
                    Triple(com.scorecheck.app.data.AppFont.TITILLIUM, 1f, false),
                    Triple(com.scorecheck.app.data.AppFont.CHAKRA, 1f, true),
                ).forEach { (font, scale, caps) ->
                    PressboxTheme(mode = ThemeMode.PRESS_BOX, font = font, textScale = scale, allCaps = caps) {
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
            PressboxTheme(mode = ThemeMode.PRESS_BOX) {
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

    /** The excitement heartbeat at each level, with upsets, on standard cards and grid tiles. */
    @Config(qualifiers = "w400dp-h900dp-xhdpi")
    @Test fun excitementTags() {
        val games = ScoreboardParser.parse(fixture("scoreboard.json")).games
        val live = games.first { it.state == com.scorecheck.app.data.GameState.LIVE }.copy(field = null)
        val final = games.first { it.state == com.scorecheck.app.data.GameState.FINAL }
        val levels = com.scorecheck.app.data.ExciteLevel.entries.reversed()
        val cards = levels.mapIndexed { i, l -> live.copy(id = "live$i") to l }
        compose.setContent {
            PressboxTheme(mode = ThemeMode.PRESS_BOX) {
                androidx.compose.runtime.CompositionLocalProvider(
                    com.scorecheck.app.ui.components.LocalExcitement provides cards.associate { (g, l) -> g.id to l },
                    com.scorecheck.app.ui.components.LocalUpsetLevels provides mapOf(
                        "live0" to com.scorecheck.app.data.UpsetLevel.ON,
                        final.id to com.scorecheck.app.data.UpsetLevel.DONE,
                        games.last().id to com.scorecheck.app.data.UpsetLevel.PREGAME,
                    ),
                    com.scorecheck.app.ui.components.LocalMatchupLabels provides mapOf("live0" to "SEC Champ", "live1" to "AFC West", final.id to "Conference"),
                    com.scorecheck.app.ui.components.LocalRaceTags provides mapOf("live1" to "Division race", final.id to "Division race"),
                ) {
                    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader("Live now · 4")
                        cards.forEach { (g, _) -> GameCard(g, emptySet(), onClick = {}) }
                        GameCard(final, emptySet(), onClick = {})
                        GameCard(games.last(), emptySet(), onClick = {})
                        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            cards.take(2).forEach { (g, _) ->
                                Box(Modifier.size(width = 120.dp, height = 84.dp)) { com.scorecheck.app.ui.components.GridGameCard(g, emptySet(), onClick = {}) }
                            }
                            Box(Modifier.size(width = 120.dp, height = 84.dp)) { com.scorecheck.app.ui.components.GridGameCard(final, emptySet(), onClick = {}) }
                        }
                    }
                }
            }
        }
        save("excitement_tags")
    }

    /** Frames of the four heartbeats, for checking the animation (stitched into a GIF outside the test). */
    @Config(qualifiers = "w220dp-h150dp-xxhdpi")
    @Test fun heartbeatFrames() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            PressboxTheme(mode = ThemeMode.PRESS_BOX) {
                Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLow).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.scorecheck.app.data.ExciteLevel.entries.forEach { com.scorecheck.app.ui.components.ExciteTag(it) }
                }
            }
        }
        val dir = File("build/screenshots/heartbeat").apply { mkdirs() }
        repeat(48) { f ->
            compose.mainClock.advanceTimeBy(40)
            val view = compose.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            File(dir, "f%02d.png".format(f)).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    /** Upcoming games show the spread in place of the TV line. */
    @Config(qualifiers = "w400dp-h1000dp-xhdpi")
    @Test fun upcomingSpreads() {
        val games = ScoreboardParser.parse(fixture("scoreboard.json")).games
        val base = games.last()
        fun t(tm: com.scorecheck.app.data.TeamScore, id: String, name: String, abbr: String, rec: String) = tm.copy(id = id, name = name, shortName = name, abbreviation = abbr, record = rec, score = null, logoUrl = null)
        val g1 = base.copy(id = "s1", away = t(base.away, "car", "Panthers", "CAR", "5-5"), home = t(base.home, "tb", "Buccaneers", "TB", "3-7"), oddsFavoriteId = "tb", spread = "-3.5", overUnder = "43.5", broadcast = "ESPN")
        val g2 = base.copy(id = "s2", away = t(base.away, "iu", "Indiana", "IU", "10-2").copy(rank = 14), home = t(base.home, "ucla", "UCLA", "UCLA", "10-2").copy(rank = 9), oddsFavoriteId = "iu", spread = "-13.5", overUnder = "38.5", broadcast = "FOX")
        compose.setContent {
            PressboxTheme(mode = ThemeMode.PRESS_BOX) {
                androidx.compose.runtime.CompositionLocalProvider(
                    com.scorecheck.app.ui.components.LocalMatchupLabels provides mapOf("s1" to "NFC South", "s2" to "Big Ten Champ", "s4" to "B1G", "s5" to "AAC"),
                    com.scorecheck.app.ui.components.LocalRaceTags provides mapOf("s1" to "Division race", "s2" to "CFP bubble", "s4" to "Playoff race", "s5" to "Conf race"),
                    com.scorecheck.app.ui.components.LocalUpsetLevels provides mapOf("s2" to com.scorecheck.app.data.UpsetLevel.PREGAME),
                ) {
                    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader("Upcoming")
                        GameCard(g1, emptySet(), onClick = {})
                        GameCard(g2, emptySet(), onClick = {})
                        GameCard(g1.copy(id = "s3", spread = null), emptySet(), onClick = {})   // no odds: TV
                        GameCard(g2.copy(id = "s4", away = g2.away.copy(name = "Penn State", shortName = "Penn State", rank = 6, record = "10-2"), home = g2.home.copy(name = "Ohio State", shortName = "Ohio State", rank = 3, record = "11-1"), spread = "-6.5", oddsFavoriteId = g2.home.id), emptySet(), onClick = {})
                        GameCard(g2.copy(id = "s5", away = g2.away.copy(name = "Tulane", shortName = "Tulane", rank = null, record = "8-3"), home = g2.home.copy(name = "Memphis", shortName = "Memphis", rank = null, record = "8-3"), spread = "-2.5", oddsFavoriteId = g2.home.id), emptySet(), onClick = {})
                    }
                }
            }
        }
        save("upcoming_spreads")
    }

    /** Long names, a record and the possession football beside a division and race tag, at phone width. */
    @Config(qualifiers = "w360dp-h400dp-xhdpi")
    @Test fun tightMiddleColumn() {
        val games = ScoreboardParser.parse(fixture("scoreboard.json")).games
        val live = games.first { it.state == com.scorecheck.app.data.GameState.LIVE }.copy(id = "pan", field = null)
        val pan = live.copy(
            away = live.away.copy(shortName = "Panthers", name = "Panthers", rank = null, record = "5-5", hasPossession = true, score = "3"),
            home = live.home.copy(shortName = "Buccaneers", name = "Buccaneers", rank = null, record = "3-7", hasPossession = false, score = "0"),
        )
        compose.setContent {
            PressboxTheme(mode = ThemeMode.PRESS_BOX) {
                androidx.compose.runtime.CompositionLocalProvider(
                    com.scorecheck.app.ui.components.LocalMatchupLabels provides mapOf("pan" to "NFC South", "pre" to "NFC South"),
                    com.scorecheck.app.ui.components.LocalRaceTags provides mapOf("pan" to "Division race", "pre" to "Division race"),
                    com.scorecheck.app.ui.components.LocalExcitement provides mapOf("pan" to com.scorecheck.app.data.ExciteLevel.TENSE),
                ) {
                    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GameCard(pan, emptySet(), onClick = {})
                        GameCard(pan.copy(id = "pre", state = com.scorecheck.app.data.GameState.PRE, away = pan.away.copy(score = null, hasPossession = false), home = pan.home.copy(score = null)), emptySet(), onClick = {})
                    }
                }
            }
        }
        save("tight_middle")
    }

    /** The middle column on every kind of card, one width: everything right-aligned against the scores. */
    @Config(qualifiers = "w400dp-h900dp-xhdpi")
    @Test fun middleColumnAll() {
        val games = ScoreboardParser.parse(fixture("scoreboard.json")).games
        val live = games.first { it.state == com.scorecheck.app.data.GameState.LIVE }.copy(field = null)
        val final = games.first { it.state == com.scorecheck.app.data.GameState.FINAL }
        fun t(tm: com.scorecheck.app.data.TeamScore, name: String, abbr: String, rec: String, rank: Int? = null, score: String? = null, ball: Boolean = false) =
            tm.copy(name = name, shortName = name, abbreviation = abbr, record = rec, rank = rank, score = score, hasPossession = ball)
        val panLive = live.copy(id = "a", away = t(live.away, "Panthers", "CAR", "5-5", score = "3", ball = true), home = t(live.home, "Buccaneers", "TB", "3-7", score = "0"))
        val panPre = panLive.copy(id = "b", state = com.scorecheck.app.data.GameState.PRE, away = t(live.away, "Panthers", "CAR", "5-5"), home = t(live.home, "Buccaneers", "TB", "3-7"),
            oddsFavoriteId = live.home.id, spread = "-3.5")
        val iuPre = panPre.copy(id = "c", away = t(live.away, "Indiana", "IU", "10-2", 14), home = t(live.home, "UCLA", "UCLA", "10-2", 9), spread = "-13.5", oddsFavoriteId = live.away.id)
        val michLive = live.copy(id = "d")
        compose.setContent {
            PressboxTheme(mode = ThemeMode.PRESS_BOX) {
                androidx.compose.runtime.CompositionLocalProvider(
                    com.scorecheck.app.ui.components.LocalMatchupLabels provides mapOf("a" to "NFC South", "b" to "NFC South", "c" to "Big Ten Champ", "d" to "SEC Champ", final.id to "AFC West"),
                    com.scorecheck.app.ui.components.LocalRaceTags provides mapOf("a" to "Division race", "b" to "Division race", "c" to "CFP bubble"),
                    com.scorecheck.app.ui.components.LocalUpsetLevels provides mapOf("c" to com.scorecheck.app.data.UpsetLevel.PREGAME, "d" to com.scorecheck.app.data.UpsetLevel.ON, final.id to com.scorecheck.app.data.UpsetLevel.DONE),
                    com.scorecheck.app.ui.components.LocalExcitement provides mapOf("a" to com.scorecheck.app.data.ExciteLevel.TENSE, "d" to com.scorecheck.app.data.ExciteLevel.NAIL_BITER),
                ) {
                    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GameCard(panLive, emptySet(), onClick = {})
                        GameCard(michLive, emptySet(), onClick = {})
                        GameCard(panPre, emptySet(), onClick = {})
                        GameCard(iuPre, emptySet(), onClick = {})
                        GameCard(final, emptySet(), onClick = {})
                    }
                }
            }
        }
        save("middle_all")
    }

    /** The full player stats card: NFL (a table per category) and NBA (one box score). */
    @Config(qualifiers = "w400dp-h860dp-xhdpi")
    @Test fun playerStatsNfl() = playerStatsShot("players_nfl.json", "player_stats_nfl")

    @Config(qualifiers = "w400dp-h900dp-xhdpi")
    @Test fun playerStatsNba() = playerStatsShot("players_nba.json", "player_stats_nba")

    private fun playerStatsShot(file: String, name: String) {
        val detail = GameSummaryParser.parse("1", fixture(file))!!
        compose.setContent {
            PressboxTheme(mode = ThemeMode.PRESS_BOX) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(12.dp)) {
                    com.scorecheck.app.ui.screens.PlayerStatsCard(detail.game, detail.playerStats, onClose = {}, modifier = Modifier.fillMaxWidth().heightIn(max = 860.dp))
                }
            }
        }
        save(name)
    }

    /** The player card, from a player's ESPN page. */
    @Config(qualifiers = "w400dp-h860dp-xhdpi")
    @Test fun playerCardNba() = playerCardShot("athlete_nba", "player_card_nba")

    @Config(qualifiers = "w400dp-h860dp-xhdpi")
    @Test fun playerCardNfl() = playerCardShot("athlete_nfl", "player_card_nfl")

    private fun playerCardShot(base: String, name: String) {
        val profile = com.scorecheck.app.data.PlayerProfileParser.parse(fixture("$base.json"), fixture("${base}_overview.json"))!!
        val fallback = com.scorecheck.app.data.PlayerStatRow(profile.name, null, emptyList())
        compose.setContent {
            PressboxTheme(mode = ThemeMode.PRESS_BOX) {
                // On a key colour, at the card's real size (330dp wide, 70% of the screen tall), so the
                // preview can lay it over a blurred screen.
                Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFFFF00FF)), contentAlignment = Alignment.Center) {
                    com.scorecheck.app.ui.screens.PlayerCard(Result.success(profile), fallback, onClose = {}, modifier = Modifier.width(330.dp).heightIn(max = 600.dp))
                }
            }
        }
        save(name)
    }

    /** Every excitement icon style at every level. */
    @Config(qualifiers = "w320dp-h420dp-xxhdpi")
    @Test fun exciteIcons() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            PressboxTheme(mode = ThemeMode.PRESS_BOX) {
                Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLow).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    com.scorecheck.app.data.ExciteIcon.entries.forEach { icon ->
                        androidx.compose.runtime.CompositionLocalProvider(com.scorecheck.app.ui.components.LocalExciteIcon provides icon) {
                            androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                com.scorecheck.app.data.ExciteLevel.entries.forEach { com.scorecheck.app.ui.components.ExciteTag(it) }
                            }
                        }
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(300)
        save("excite_icons")
    }

    @Config(qualifiers = "w400dp-h1400dp-xhdpi")
    @Test fun excitementSettings() {
        val store = SettingsStore(compose.activity)
        compose.setContent {
            val settings by store.settings.collectAsState()
            PressboxTheme(mode = ThemeMode.PRESS_BOX) { Scaffold { padding -> SettingsScreen(settings, store, padding) } }
        }
        compose.onNodeWithText("Excitement & upsets").performClick()
        compose.waitForIdle()
        save("excitement_settings")
    }

    private fun standingsShot(state: com.scorecheck.app.ui.StandingsUiState, league: com.scorecheck.app.data.League, name: String) {
        compose.setContent {
            PressboxTheme(mode = ThemeMode.PRESS_BOX) {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    com.scorecheck.app.ui.screens.StandingsCard(
                        state, league,
                        tabs = buildList {
                            add(com.scorecheck.app.ui.StandingsTab.STANDINGS)
                            if (league.hasRankings) add(com.scorecheck.app.ui.StandingsTab.RANKINGS)
                        },
                        favoriteIds = setOf("84"), onTab = {}, onGroup = {}, onRetry = {}, onTeamClick = {}, onDismiss = {},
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


    @Config(qualifiers = "w400dp-h260dp-xhdpi")
    @Test fun boldWinners() {
        val games = ScoreboardParser.parse(fixture("scoreboard.json")).games.filter { it.state == com.scorecheck.app.data.GameState.FINAL }
        compose.setContent {
            Column(Modifier.background(Color.Black)) {
                listOf(ThemeMode.PRESS_BOX, ThemeMode.BLACK).forEach { mode ->
                    PressboxTheme(mode = mode) {
                        Column(Modifier.background(MaterialTheme.colorScheme.background).padding(12.dp)) {
                            games.forEach { GameCard(it, emptySet(), onClick = {}) }
                        }
                    }
                }
            }
        }
        save("bold_winners")
    }

    /** Pressbox (designed with unslop): the CFB tab, then a live game's pop-up. */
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
            PressboxTheme(mode = ThemeMode.PRESS_BOX) {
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
            PressboxTheme(mode = ThemeMode.PRESS_BOX) {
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
            PressboxTheme(mode = mode) {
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
            PressboxTheme(mode = ThemeMode.PRESS_BOX) {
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
            PressboxTheme(mode = ThemeMode.PRESS_BOX) {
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
            PressboxTheme(mode = ThemeMode.PRESS_BOX) {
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
            PressboxTheme(mode = ThemeMode.PRESS_BOX) {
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
        PressboxTheme(mode = ThemeMode.BLACK) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { content() }
        }

    @Config(qualifiers = "w400dp-h120dp-xhdpi")
    @Test fun sportTabs() {
        compose.setContent {
            PressboxTheme(mode = ThemeMode.PRESS_BOX) {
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
            PressboxTheme(mode = ThemeMode.PRESS_BOX) {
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
            PressboxTheme(mode = ThemeMode.BLACK) {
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
        val detail = GameSummaryParser.parse("401", fixture("summary.json"))!!.let {
            it.copy(game = it.game.copy(state = com.scorecheck.app.data.GameState.LIVE, statusDetail = live.statusDetail, home = it.game.home.copy(hasPossession = true)))
        }
        compose.setContent {
            PressboxTheme() {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.TopCenter) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        GameCard(live, emptySet(), onClick = {})
                        androidx.compose.runtime.CompositionLocalProvider(
                            com.scorecheck.app.ui.screens.LocalDetailBadges provides com.scorecheck.app.ui.screens.DetailBadges(
                                com.scorecheck.app.data.Excitement(com.scorecheck.app.data.ExciteLevel.RACING, listOf("Seesaw · 4 lead changes", "Close late")), "Divisional",
                            ),
                        ) {
                            GameDetailCard(
                                state = DetailUiState(game = live, detail = detail, loading = false),
                                onDismiss = {}, onRefresh = {},
                                modifier = Modifier.fillMaxWidth().heightIn(max = 720.dp),
                            )
                        }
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
            PressboxTheme() {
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
            PressboxTheme() {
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
            PressboxTheme(mode = ThemeMode.PRESS_BOX) {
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
            PressboxTheme() {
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
