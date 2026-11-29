package com.scorecheck.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** How often to re-fetch scores while a screen is open. [millis] null = only when you pull to refresh. */
enum class RefreshInterval(val label: String, val millis: Long?) {
    SEC_15("15 seconds", 15_000),
    SEC_30("30 seconds", 30_000),
    MIN_1("1 minute", 60_000),
    MIN_2("2 minutes", 120_000),
    MIN_5("5 minutes", 300_000),
    MANUAL("Manual (pull to refresh)", null);

    companion object {
        val DEFAULT = SEC_30
    }
}

/** Pressbox in graphite, or the same theme on true black. Older saved themes fall back to Pressbox. */
enum class ThemeMode(val label: String) {
    PRESS_BOX("Pressbox"),
    BLACK("OLED Black");

    companion object {
        val DEFAULT = PRESS_BOX
    }
}

/** Named text sizes, as multiples of the phone's own size. Normal is the default. */
enum class TextSize(val label: String, val scale: Float) {
    SMALL("Small", 0.85f),
    NORMAL("Normal", 0.9f),
    LARGE("Large", 1.0f),
    LARGER("Larger", 1.15f),
    LARGEST("Largest", 1.3f);

    companion object {
        val DEFAULT = NORMAL

        /** The named size closest to [scale] (sizes saved by older versions snap to one). */
        fun nearest(scale: Float): TextSize = entries.minBy { kotlin.math.abs(it.scale - scale) }
    }
}

/** The app's typeface. Both keep tabular figures so scores don't shift. Fonts offered by earlier
 * versions (Roboto, Barlow, Oswald, Kanit, Exo 2, Bebas Neue and others) fall back to the default. */
enum class AppFont(val label: String, val note: String) {
    CHAKRA("Chakra Petch", "Blocky, squared"),
    TITILLIUM("Titillium Web", "Clean, motorsport");

    companion object {
        val DEFAULT = CHAKRA
    }
}

/** How the Live and Scores feeds lay out games. */
enum class FeedView(val label: String) {
    STANDARD("Standard"),
    /** Standard cards without the live football field bar. */
    PLAIN("Standard, no field"),
    GRID("Grid"),
    /** Two roomier columns: logos, full short names and bigger scores. */
    GRID_LARGE("Large grid");

    companion object {
        val DEFAULT = STANDARD
    }
}

/**
 * A starred team. Name and logo are kept so Settings can list favorites without a network call.
 * ESPN team ids overlap between leagues, so favorites are scoped by [league].
 */
data class FavoriteTeam(
    val id: String,
    val name: String,
    val logoUrl: String?,
    val league: League = League.COLLEGE_FOOTBALL,
)

data class Settings(
    val liveRefresh: RefreshInterval = RefreshInterval.DEFAULT,
    val detailRefresh: RefreshInterval = RefreshInterval.DEFAULT,
    val themeMode: ThemeMode = ThemeMode.DEFAULT,
    val favorites: List<FavoriteTeam> = emptyList(),
    val feedView: FeedView = FeedView.DEFAULT,
    val favoriteEvents: List<FavoriteEvent> = emptyList(),
    /** Order of the sport tabs across the top; always holds every sport exactly once. */
    val tabOrder: List<Sport> = Sport.entries,
    /** Grid or standard, chosen per sport; sports not set yet use [feedView]. */
    val feedViews: Map<League, FeedView> = emptyMap(),
    val font: AppFont = AppFont.DEFAULT,
    /** Text size relative to the phone's own setting: 1 = as is. */
    val textScale: Float = SettingsStore.TEXT_SCALE_DEFAULT,
    /** Show every label in capital letters, whatever the font. */
    val allCaps: Boolean = false,
    /** Hot games: a notification when a live game gets hot. */
    val hotAlerts: Boolean = true,
    val hotSensitivity: HotSensitivity = HotSensitivity.DEFAULT,
    /** Sports watched for hot games. */
    val hotLeagues: Set<League> = League.entries.toSet(),
    /** Games with one of your favorite teams rate a little hotter. */
    val hotBoostFavorites: Boolean = true,
    /** Show the Hot tag and move hot games to the top of Live. */
    val hotTags: Boolean = true,
    /** Show the Upset alert / Upset tag. */
    val upsetTags: Boolean = true,
    /** How often to check for hot games while the app is closed (Android allows 15 minutes at most). */
    val hotCheckMinutes: Int = 15,
) {
    fun feedViewFor(league: League): FeedView = feedViews[league] ?: feedView

    val favoriteEventIds: Set<String> get() = favoriteEvents.mapTo(HashSet()) { it.id }

    fun favoriteIds(league: League): Set<String> =
        favorites.filter { it.league == league }.mapTo(HashSet()) { it.id }
}

/** App-wide settings, persisted in SharedPreferences and exposed as a flow. */
class SettingsStore internal constructor(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(
        Settings(
            liveRefresh = prefs.enum(KEY_LIVE, RefreshInterval.DEFAULT),
            detailRefresh = prefs.enum(KEY_DETAIL, RefreshInterval.DEFAULT),
            // Older saved modes (System/Light) fall back to the default.
            themeMode = prefs.enum(KEY_MODE, ThemeMode.DEFAULT),
            favorites = decodeFavorites(prefs.getString(KEY_FAVORITES, null)),
            feedView = prefs.enum(KEY_FEED_VIEW, FeedView.DEFAULT),
            favoriteEvents = decodeEvents(prefs.getString(KEY_FAVORITE_EVENTS, null)),
            tabOrder = decodeTabOrder(prefs.getString(KEY_TAB_ORDER, null)),
            font = prefs.enum(KEY_FONT, AppFont.DEFAULT),
            textScale = prefs.getFloat(KEY_TEXT_SCALE, TEXT_SCALE_DEFAULT).coerceIn(TEXT_SCALE_MIN, TEXT_SCALE_MAX),
            allCaps = prefs.getBoolean(KEY_ALL_CAPS, false),
            hotAlerts = prefs.getBoolean(KEY_HOT_ALERTS, true),
            hotSensitivity = prefs.enum(KEY_HOT_SENSITIVITY, HotSensitivity.DEFAULT),
            hotLeagues = prefs.getString(KEY_HOT_LEAGUES, null)
                ?.split(',')?.mapNotNull { n -> League.entries.firstOrNull { it.name == n } }?.toSet()
                ?: League.entries.toSet(),
            hotBoostFavorites = prefs.getBoolean(KEY_HOT_FAVORITES, true),
            hotTags = prefs.getBoolean(KEY_HOT_TAGS, true),
            upsetTags = prefs.getBoolean(KEY_UPSET_TAGS, true),
            hotCheckMinutes = prefs.getInt(KEY_HOT_MINUTES, 15).takeIf { it in HOT_CHECK_CHOICES } ?: 15,
            feedViews = League.entries.mapNotNull { l ->
                prefs.getString(KEY_FEED_VIEW + "_" + l.name, null)
                    ?.let { n -> FeedView.entries.firstOrNull { it.name == n } }
                    ?.let { l to it }
            }.toMap(),
        )
    )
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    fun setLiveRefresh(v: RefreshInterval) = save(KEY_LIVE, v) { it.copy(liveRefresh = v) }
    fun setDetailRefresh(v: RefreshInterval) = save(KEY_DETAIL, v) { it.copy(detailRefresh = v) }
    fun setThemeMode(v: ThemeMode) = save(KEY_MODE, v) { it.copy(themeMode = v) }
    fun setFont(v: AppFont) = save(KEY_FONT, v) { it.copy(font = v) }

    fun setHotAlerts(v: Boolean) = saveBool(KEY_HOT_ALERTS, v) { it.copy(hotAlerts = v) }
    fun setHotSensitivity(v: HotSensitivity) = save(KEY_HOT_SENSITIVITY, v) { it.copy(hotSensitivity = v) }
    fun setHotBoostFavorites(v: Boolean) = saveBool(KEY_HOT_FAVORITES, v) { it.copy(hotBoostFavorites = v) }
    fun setHotTags(v: Boolean) = saveBool(KEY_HOT_TAGS, v) { it.copy(hotTags = v) }
    fun setUpsetTags(v: Boolean) = saveBool(KEY_UPSET_TAGS, v) { it.copy(upsetTags = v) }

    fun setHotCheckMinutes(v: Int) {
        if (v !in HOT_CHECK_CHOICES) return
        prefs.edit().putInt(KEY_HOT_MINUTES, v).apply()
        _settings.update { it.copy(hotCheckMinutes = v) }
    }

    fun toggleHotLeague(league: League) {
        val now = _settings.value.hotLeagues
        val next = if (league in now) now - league else now + league
        prefs.edit().putString(KEY_HOT_LEAGUES, next.joinToString(",") { it.name }).apply()
        _settings.update { it.copy(hotLeagues = next) }
    }

    private fun saveBool(key: String, v: Boolean, change: (Settings) -> Settings) {
        prefs.edit().putBoolean(key, v).apply()
        _settings.update(change)
    }

    fun setAllCaps(v: Boolean) {
        prefs.edit().putBoolean(KEY_ALL_CAPS, v).apply()
        _settings.update { it.copy(allCaps = v) }
    }

    fun setTextScale(v: Float) {
        val scale = v.coerceIn(TEXT_SCALE_MIN, TEXT_SCALE_MAX)
        prefs.edit().putFloat(KEY_TEXT_SCALE, scale).apply()
        _settings.update { it.copy(textScale = scale) }
    }

    fun setFeedView(v: FeedView) = save(KEY_FEED_VIEW, v) { it.copy(feedView = v) }

    /** Grid or standard for one sport only. */
    fun setFeedView(league: League, v: FeedView) =
        save(KEY_FEED_VIEW + "_" + league.name, v) { it.copy(feedViews = it.feedViews + (league to v)) }

    fun toggleFavorite(team: FavoriteTeam) {
        val current = _settings.value.favorites
        fun same(f: FavoriteTeam) = f.id == team.id && f.league == team.league
        val updated = if (current.any(::same)) current.filterNot(::same)
        else (current + team).sortedWith(compareBy({ it.league.ordinal }, { it.name }))
        prefs.edit().putString(KEY_FAVORITES, encodeFavorites(updated)).apply()
        _settings.update { it.copy(favorites = updated) }
    }

    /** Star or un-star a disc golf tournament. Newest events first. */
    fun toggleFavoriteEvent(event: FavoriteEvent) {
        val current = _settings.value.favoriteEvents
        val updated = if (current.any { it.id == event.id }) current.filterNot { it.id == event.id }
        else (current + event).sortedByDescending { it.startDate ?: "" }
        prefs.edit().putString(KEY_FAVORITE_EVENTS, encodeEvents(updated)).apply()
        _settings.update { it.copy(favoriteEvents = updated) }
    }

    /** Move a sport tab one place left ([by] = -1) or right (+1). */
    fun moveTab(sport: Sport, by: Int) {
        val order = _settings.value.tabOrder.toMutableList()
        val from = order.indexOf(sport)
        val to = (from + by).coerceIn(0, order.lastIndex)
        if (from < 0 || from == to) return
        order.add(to, order.removeAt(from))
        prefs.edit().putString(KEY_TAB_ORDER, order.joinToString(",") { it.name }).apply()
        _settings.update { it.copy(tabOrder = order) }
    }

    private fun save(key: String, value: Enum<*>, change: (Settings) -> Settings) {
        prefs.edit().putString(key, value.name).apply()
        _settings.update(change)
    }

    private inline fun <reified E : Enum<E>> android.content.SharedPreferences.enum(key: String, default: E): E =
        getString(key, null)?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default

    companion object {
        private const val KEY_LIVE = "live_refresh"
        private const val KEY_DETAIL = "detail_refresh"
        private const val KEY_MODE = "theme_mode"
        private const val KEY_FAVORITES = "favorites"
        private const val KEY_FEED_VIEW = "feed_view"
        private const val KEY_FAVORITE_EVENTS = "favorite_events"
        private const val KEY_TAB_ORDER = "tab_order"
        private const val KEY_FONT = "font"
        private const val KEY_TEXT_SCALE = "text_scale"
        private const val KEY_ALL_CAPS = "all_caps"
        private const val KEY_HOT_ALERTS = "hot_alerts"
        private const val KEY_HOT_SENSITIVITY = "hot_sensitivity"
        private const val KEY_HOT_LEAGUES = "hot_leagues"
        private const val KEY_HOT_FAVORITES = "hot_favorites"
        private const val KEY_HOT_TAGS = "hot_tags"
        private const val KEY_UPSET_TAGS = "upset_tags"
        private const val KEY_HOT_MINUTES = "hot_minutes"
        val HOT_CHECK_CHOICES = listOf(15, 30, 60)
        const val TEXT_SCALE_MIN = 0.85f
        /** New installs start at Normal: 90% of the phone's text size. */
        const val TEXT_SCALE_DEFAULT = 0.9f
        const val TEXT_SCALE_MAX = 1.3f


        /** Saved order, minus unknown names; sports added in later versions go on the end. */
        internal fun decodeTabOrder(raw: String?): List<Sport> {
            val saved = raw.orEmpty().split(',').mapNotNull { n -> Sport.entries.firstOrNull { it.name == n } }.distinct()
            return saved + Sport.entries.filterNot { it in saved }
        }

        internal fun encodeEvents(list: List<FavoriteEvent>): String = JsonArray(
            list.map { e ->
                buildJsonObject {
                    put("id", e.id)
                    put("name", e.name)
                    e.startDate?.let { put("start", it) }
                    e.endDate?.let { put("end", it) }
                    e.location?.let { put("location", it) }
                    e.tierLabel?.let { put("tier", it) }
                }
            }
        ).toString()

        internal fun decodeEvents(raw: String?): List<FavoriteEvent> = runCatching {
            espnJson.parseToJsonElement(raw ?: return emptyList()).arr.orEmpty().mapNotNull { v ->
                val o = v.obj ?: return@mapNotNull null
                FavoriteEvent(
                    id = o["id"].str ?: return@mapNotNull null,
                    name = o["name"].str ?: "Tournament",
                    startDate = o["start"].str,
                    endDate = o["end"].str,
                    location = o["location"].str,
                    tierLabel = o["tier"].str,
                )
            }
        }.getOrDefault(emptyList())

        internal fun encodeFavorites(list: List<FavoriteTeam>): String = JsonArray(
            list.map { f ->
                buildJsonObject {
                    put("id", f.id)
                    put("name", f.name)
                    f.logoUrl?.let { put("logo", it) }
                    put("league", f.league.name)
                }
            }
        ).toString()

        internal fun decodeFavorites(raw: String?): List<FavoriteTeam> = runCatching {
            espnJson.parseToJsonElement(raw ?: return emptyList()).arr.orEmpty().mapNotNull { e ->
                val o = e.obj ?: return@mapNotNull null
                FavoriteTeam(
                    id = o["id"].str ?: return@mapNotNull null,
                    name = o["name"].str ?: "Team",
                    logoUrl = o["logo"].str,
                    // Favorites saved before NFL support were all college teams.
                    league = League.entries.firstOrNull { it.name == o["league"].str } ?: League.COLLEGE_FOOTBALL,
                )
            }
        }.getOrDefault(emptyList())

        @Volatile private var instance: SettingsStore? = null

        fun get(context: Context): SettingsStore =
            instance ?: synchronized(this) {
                instance ?: SettingsStore(context.applicationContext).also { instance = it }
            }
    }
}
