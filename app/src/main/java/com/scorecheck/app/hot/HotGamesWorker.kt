package com.scorecheck.app.hot

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.scorecheck.app.data.League
import com.scorecheck.app.data.ScoresRepository
import com.scorecheck.app.data.Settings
import com.scorecheck.app.data.SettingsStore
import java.util.concurrent.TimeUnit

/**
 * Checks the live scoreboards of the watched sports for games that just turned hot, while the app
 * is closed. Android runs periodic work at most every 15 minutes; while the app is open, every
 * scoreboard refresh checks too, so alerts come much sooner then.
 */
class HotGamesWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val settings = SettingsStore.get(applicationContext).settings.value
        if (!settings.hotAlerts) return Result.success()
        for (league in settings.hotLeagues.sortedBy { it.ordinal }) {
            runCatching {
                val repo = repoFor(league)
                val games = repo.scoreboard().games
                if (games.none { it.state == com.scorecheck.app.data.GameState.LIVE }) return@runCatching
                val divisions = runCatching { repo.divisions() }.getOrDefault(emptyMap())
                HotAlerts.check(applicationContext, league, games, divisions, settings, settings.favoriteIds(league))
            }
        }
        return Result.success()
    }

    companion object {
        private const val WORK = "hot_games"

        /** Tests swap in a fake repository. */
        internal var repoFor: (League) -> ScoresRepository = { ScoresRepository(it) }

        /** Start, restart (new interval) or stop the background check to match [settings]. */
        fun schedule(context: Context, settings: Settings) {
            val wm = WorkManager.getInstance(context)
            if (!settings.hotAlerts || settings.hotLeagues.isEmpty()) {
                wm.cancelUniqueWork(WORK)
                return
            }
            val request = PeriodicWorkRequestBuilder<HotGamesWorker>(settings.hotCheckMinutes.toLong(), TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}
