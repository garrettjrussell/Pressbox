package com.scorecheck.app.data

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsStoreTest {
    @Test fun defaultsAreUnchanged() {
        // The original behavior: 30-second refresh for both the Live tab and open live games.
        assertEquals(30_000L, RefreshInterval.DEFAULT.millis)
        val s = Settings()
        assertEquals(RefreshInterval.SEC_30, s.liveRefresh)
        assertEquals(RefreshInterval.SEC_30, s.detailRefresh)
        assertEquals(ThemeMode.DARK, s.themeMode)
        assertEquals(FeedView.STANDARD, s.feedView)
    }

    @Test fun freshInstallUsesDefaults() {
        val store = SettingsStore(ApplicationProvider.getApplicationContext<Context>())
        assertEquals(Settings(), store.settings.value)
    }

    @Test fun changesArePersisted() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsStore(context)
        store.setLiveRefresh(RefreshInterval.MIN_2)
        store.setThemeMode(ThemeMode.BLACK)
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        assertEquals("MIN_2", prefs.getString("live_refresh", null))
        assertEquals("BLACK", prefs.getString("theme_mode", null))
    }

    @Test fun favoritesToggleAndPersist() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsStore(context)
        val osu = FavoriteTeam("194", "Ohio State", "https://example/osu.png")
        store.toggleFavorite(osu)
        store.toggleFavorite(FavoriteTeam("8", "Arkansas", null))
        assertEquals(listOf("Arkansas", "Ohio State"), store.settings.value.favorites.map { it.name })
        // A fresh store (like after an app restart) reads them back.
        assertEquals(store.settings.value.favorites, SettingsStore(context).settings.value.favorites)
        store.toggleFavorite(osu)
        assertEquals(setOf("8"), store.settings.value.favoriteIds)
    }

    @Test fun removedThemeModesFallBackToDark() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString("theme_mode", "LIGHT").commit()
        assertEquals(ThemeMode.DARK, SettingsStore(context).settings.value.themeMode)
    }

    @Test fun corruptFavoritesDataIsIgnored() {
        assertEquals(emptyList<FavoriteTeam>(), SettingsStore.decodeFavorites("not json"))
        assertEquals(emptyList<FavoriteTeam>(), SettingsStore.decodeFavorites(null))
    }
}
