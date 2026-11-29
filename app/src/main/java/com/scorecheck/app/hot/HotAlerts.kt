package com.scorecheck.app.hot

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.scorecheck.app.MainActivity
import com.scorecheck.app.R
import com.scorecheck.app.data.Game
import com.scorecheck.app.data.Heat
import com.scorecheck.app.data.Hotness
import com.scorecheck.app.data.League
import com.scorecheck.app.data.Settings

/**
 * Hot-game notifications: one per game, the first time it turns hot. Tapping opens the app on that
 * sport with the game's card open. Already-alerted games are remembered for two days.
 */
object HotAlerts {
    const val CHANNEL = "hot_games"
    const val EXTRA_LEAGUE = "hot_league"
    const val EXTRA_GAME = "hot_game"
    private const val PREFS = "hot_alerts"
    private const val KEEP_MS = 2 * 24 * 60 * 60 * 1000L

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) != null) return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Hot games", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "When a live game gets close, late or wild"
            }
        )
    }

    fun canNotify(context: Context): Boolean =
        (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    /**
     * Rates [games] and notifies for each one that's hot and hasn't been alerted yet.
     * Returns the games alerted this time.
     */
    fun check(
        context: Context,
        league: League,
        games: List<Game>,
        divisions: Map<String, String>,
        settings: Settings,
        favoriteIds: Set<String>,
    ): List<Game> {
        if (!settings.hotAlerts || league !in settings.hotLeagues) return emptyList()
        val hot = games.mapNotNull { g ->
            Hotness.of(g, league, divisions, favoriteIds, settings.hotBoostFavorites)
                ?.takeIf { it.isHot(settings.hotSensitivity) }?.let { g to it }
        }
        if (hot.isEmpty()) return emptyList()
        val fresh = hot.filter { (g, _) -> markIfNew(context, g.id) }
        if (fresh.isEmpty() || !canNotify(context)) return fresh.map { it.first }
        ensureChannel(context)
        fresh.forEach { (g, heat) -> notify(context, league, g, heat) }
        return fresh.map { it.first }
    }

    /** True the first time a game id is seen (and remembers it); false after that. */
    internal fun markIfNew(context: Context, gameId: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        // Forget games alerted more than two days ago.
        val stale = prefs.all.filter { (_, v) -> (v as? Long)?.let { now - it > KEEP_MS } ?: true }.keys
        if (stale.isNotEmpty()) prefs.edit().apply { stale.forEach(::remove) }.apply()
        if (prefs.contains(gameId)) return false
        prefs.edit().putLong(gameId, now).apply()
        return true
    }

    /** "Michigan 21, Ohio State 24" / "4th quarter 2:13 · Division rivals · 2 lead changes". */
    internal fun texts(game: Game, heat: Heat): Pair<String, String> {
        val title = "Hot game: ${game.away.shortName} ${game.away.score ?: 0}, ${game.home.shortName} ${game.home.score ?: 0}"
        val body = (listOf(game.statusDetail) + heat.reasons.take(2)).filter { it.isNotBlank() }.joinToString("  ·  ")
        return title to body
    }

    private fun notify(context: Context, league: League, game: Game, heat: Heat) {
        val (title, body) = texts(game, heat)
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_LEAGUE, league.name)
            putExtra(EXTRA_GAME, game.id)
        }
        val pending = PendingIntent.getActivity(
            context, game.id.hashCode(), open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification_hot)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(game.id.hashCode(), n)
        } catch (_: SecurityException) {
            // Permission was revoked between the check and now; nothing to do.
        }
    }
}
