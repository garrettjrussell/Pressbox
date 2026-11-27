package com.scorecheck.app.data

import android.content.Context
import androidx.compose.ui.graphics.Color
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

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    BLACK("Black (OLED)"),
}

/** Color theme. [seed] null = follow the wallpaper (Material You, Android 12+). */
enum class ThemeColor(val label: String, val seed: Color?) {
    WALLPAPER("Wallpaper", null),
    TURF("Turf", Color(0xFF2B6A46)),
    OCEAN("Ocean", Color(0xFF1F5FAF)),
    CRIMSON("Crimson", Color(0xFFA6192E)),
    ORANGE("Orange", Color(0xFFBF5700)),
    GRAPE("Grape", Color(0xFF5E3A99)),
    GOLD("Gold", Color(0xFFB3893C)),
}

/** How the Live and Scores feeds lay out games. */
enum class FeedView(val label: String) {
    STANDARD("Standard"),
    DETAILED("Detailed"),
    SCORES_ONLY("Scores only"),
    GRID("Grid");

    companion object {
        val DEFAULT = STANDARD
    }
}

/** A starred team. Name and logo are kept so Settings can list favorites without a network call. */
data class FavoriteTeam(val id: String, val name: String, val logoUrl: String?)

data class Settings(
    val liveRefresh: RefreshInterval = RefreshInterval.DEFAULT,
    val detailRefresh: RefreshInterval = RefreshInterval.DEFAULT,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themeColor: ThemeColor = ThemeColor.WALLPAPER,
    val favorites: List<FavoriteTeam> = emptyList(),
    val feedView: FeedView = FeedView.DEFAULT,
) {
    val favoriteIds: Set<String> get() = favorites.mapTo(HashSet()) { it.id }
}

/** App-wide settings, persisted in SharedPreferences and exposed as a flow. */
class SettingsStore internal constructor(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(
        Settings(
            liveRefresh = prefs.enum(KEY_LIVE, RefreshInterval.DEFAULT),
            detailRefresh = prefs.enum(KEY_DETAIL, RefreshInterval.DEFAULT),
            themeMode = prefs.enum(KEY_MODE, ThemeMode.SYSTEM),
            themeColor = prefs.enum(KEY_COLOR, ThemeColor.WALLPAPER),
            favorites = decodeFavorites(prefs.getString(KEY_FAVORITES, null)),
            feedView = prefs.enum(KEY_FEED_VIEW, FeedView.DEFAULT),
        )
    )
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    fun setLiveRefresh(v: RefreshInterval) = save(KEY_LIVE, v) { it.copy(liveRefresh = v) }
    fun setDetailRefresh(v: RefreshInterval) = save(KEY_DETAIL, v) { it.copy(detailRefresh = v) }
    fun setThemeMode(v: ThemeMode) = save(KEY_MODE, v) { it.copy(themeMode = v) }
    fun setThemeColor(v: ThemeColor) = save(KEY_COLOR, v) { it.copy(themeColor = v) }

    fun setFeedView(v: FeedView) = save(KEY_FEED_VIEW, v) { it.copy(feedView = v) }

    fun toggleFavorite(team: FavoriteTeam) {
        val current = _settings.value.favorites
        val updated = if (current.any { it.id == team.id }) current.filterNot { it.id == team.id }
        else (current + team).sortedBy { it.name }
        prefs.edit().putString(KEY_FAVORITES, encodeFavorites(updated)).apply()
        _settings.update { it.copy(favorites = updated) }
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
        private const val KEY_COLOR = "theme_color"
        private const val KEY_FAVORITES = "favorites"
        private const val KEY_FEED_VIEW = "feed_view"

        internal fun encodeFavorites(list: List<FavoriteTeam>): String = JsonArray(
            list.map { f ->
                buildJsonObject {
                    put("id", f.id)
                    put("name", f.name)
                    f.logoUrl?.let { put("logo", it) }
                }
            }
        ).toString()

        internal fun decodeFavorites(raw: String?): List<FavoriteTeam> = runCatching {
            espnJson.parseToJsonElement(raw ?: return emptyList()).arr.orEmpty().mapNotNull { e ->
                val o = e.obj ?: return@mapNotNull null
                FavoriteTeam(o["id"].str ?: return@mapNotNull null, o["name"].str ?: "Team", o["logo"].str)
            }
        }.getOrDefault(emptyList())

        @Volatile private var instance: SettingsStore? = null

        fun get(context: Context): SettingsStore =
            instance ?: synchronized(this) {
                instance ?: SettingsStore(context.applicationContext).also { instance = it }
            }
    }
}
