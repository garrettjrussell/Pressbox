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
        assertEquals(ThemeMode.PRESS_BOX, s.themeMode)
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
        assertEquals(setOf("8"), store.settings.value.favoriteIds(League.COLLEGE_FOOTBALL))
    }

    @Test fun removedThemeModesFallBackToPressBox() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        for (old in listOf("LIGHT", "DARK", "MIDNIGHT")) {
            prefs.edit().putString("theme_mode", old).commit()
            assertEquals(old, ThemeMode.PRESS_BOX, SettingsStore(context).settings.value.themeMode)
        }
        // Black (OLED) users keep a black theme: it's now Pressbox on true black.
        prefs.edit().putString("theme_mode", "BLACK").commit()
        assertEquals(ThemeMode.BLACK, SettingsStore(context).settings.value.themeMode)
    }

    @Test fun favoritesAreSeparatePerSportEvenWithTheSameEspnId() {
        val store = SettingsStore(ApplicationProvider.getApplicationContext<Context>())
        store.toggleFavorite(FavoriteTeam("2", "Auburn", null, League.COLLEGE_FOOTBALL))
        store.toggleFavorite(FavoriteTeam("2", "Bills", null, League.NFL))
        assertEquals(setOf("2"), store.settings.value.favoriteIds(League.COLLEGE_FOOTBALL))
        assertEquals(setOf("2"), store.settings.value.favoriteIds(League.NFL))
        store.toggleFavorite(FavoriteTeam("2", "Bills", null, League.NFL))
        assertEquals(emptySet<String>(), store.settings.value.favoriteIds(League.NFL))
        assertEquals(setOf("2"), store.settings.value.favoriteIds(League.COLLEGE_FOOTBALL))
    }

    @Test fun favoritesSavedBeforeNflSupportAreCollegeTeams() {
        val old = """[{"id":"57","name":"Florida"}]"""
        assertEquals(League.COLLEGE_FOOTBALL, SettingsStore.decodeFavorites(old).single().league)
    }

    @Test fun starredEventsToggleAndPersist() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsStore(context)
        val event = FavoriteEvent("96402", "MVP Big Easy Open", "2026-03-13", "2026-03-15", "New Orleans, LA", "Elite")
        store.toggleFavoriteEvent(event)
        assertEquals(setOf("96402"), store.settings.value.favoriteEventIds)
        assertEquals(listOf(event), SettingsStore(context).settings.value.favoriteEvents)
        store.toggleFavoriteEvent(event)
        assertEquals(emptySet<String>(), store.settings.value.favoriteEventIds)
    }

    @Test fun corruptFavoritesDataIsIgnored() {
        assertEquals(emptyList<FavoriteTeam>(), SettingsStore.decodeFavorites("not json"))
        assertEquals(emptyList<FavoriteTeam>(), SettingsStore.decodeFavorites(null))
    }

    @Test fun tabOrderMovesAndPersists() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsStore(context)
        assertEquals(
            listOf(Sport.COLLEGE_FOOTBALL, Sport.NFL, Sport.COLLEGE_BASKETBALL, Sport.NBA, Sport.MLB, Sport.MLS, Sport.DISC_GOLF),
            store.settings.value.tabOrder,
        )
        store.moveTab(Sport.COLLEGE_BASKETBALL, -1)
        store.moveTab(Sport.COLLEGE_BASKETBALL, -1)
        store.moveTab(Sport.COLLEGE_BASKETBALL, -1)           // already first: no change
        store.moveTab(Sport.DISC_GOLF, 1)                     // already last: no change
        val expected = listOf(Sport.COLLEGE_BASKETBALL, Sport.COLLEGE_FOOTBALL, Sport.NFL, Sport.NBA, Sport.MLB, Sport.MLS, Sport.DISC_GOLF)
        assertEquals(expected, store.settings.value.tabOrder)
        assertEquals(expected, SettingsStore(context).settings.value.tabOrder)   // survives a restart
    }

    @Test fun savedTabOrderGainsNewSportsAtTheEnd() {
        // An order saved before CBB existed, plus a name this version doesn't know.
        assertEquals(
            listOf(Sport.DISC_GOLF, Sport.NFL, Sport.COLLEGE_FOOTBALL, Sport.COLLEGE_BASKETBALL, Sport.NBA, Sport.MLB, Sport.MLS),
            SettingsStore.decodeTabOrder("DISC_GOLF,NFL,CRICKET,COLLEGE_FOOTBALL"),
        )
        assertEquals(Sport.entries, SettingsStore.decodeTabOrder(null))
    }

    @Test fun gridOrStandardPerSport() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsStore(context)
        store.setFeedView(League.NBA, FeedView.GRID)
        assertEquals(FeedView.GRID, store.settings.value.feedViewFor(League.NBA))
        assertEquals(FeedView.STANDARD, store.settings.value.feedViewFor(League.NFL))
        val reopened = SettingsStore(context).settings.value
        assertEquals(FeedView.GRID, reopened.feedViewFor(League.NBA))
        assertEquals(FeedView.STANDARD, reopened.feedViewFor(League.COLLEGE_FOOTBALL))
    }

    @Test fun plainStandardViewPersists() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        SettingsStore(context).setFeedView(League.COLLEGE_FOOTBALL, FeedView.PLAIN)
        assertEquals(FeedView.PLAIN, SettingsStore(context).settings.value.feedViewFor(League.COLLEGE_FOOTBALL))
    }

    @Test fun fontChoicePersists() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(AppFont.CHAKRA, SettingsStore(context).settings.value.font)
        SettingsStore(context).setFont(AppFont.TITILLIUM)
        assertEquals(AppFont.TITILLIUM, SettingsStore(context).settings.value.font)
    }

    @Test fun textScalePersistsAndStaysInRange() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(0.9f, SettingsStore(context).settings.value.textScale)
        SettingsStore(context).setTextScale(1.15f)
        assertEquals(1.15f, SettingsStore(context).settings.value.textScale)
        SettingsStore(context).setTextScale(5f)
        assertEquals(SettingsStore.TEXT_SCALE_MAX, SettingsStore(context).settings.value.textScale)
    }

    @Test fun removedFontsFallBackToTheDefault() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString("font", "GEIST").commit()
        assertEquals(AppFont.CHAKRA, SettingsStore(context).settings.value.font)
    }

    @Test fun allCapsPersists() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(false, SettingsStore(context).settings.value.allCaps)
        SettingsStore(context).setAllCaps(true)
        assertEquals(true, SettingsStore(context).settings.value.allCaps)
    }

    @Test fun namedTextSizes() {
        assertEquals(TextSize.SMALL, TextSize.nearest(0.85f))
        assertEquals(TextSize.NORMAL, TextSize.nearest(0.9f))
        assertEquals(TextSize.LARGE, TextSize.nearest(1f))
        assertEquals(TextSize.LARGE, TextSize.nearest(1.05f))     // an older in-between size snaps to the nearest name
        assertEquals(TextSize.NORMAL, TextSize.nearest(SettingsStore.TEXT_SCALE_DEFAULT))
        assertEquals(TextSize.DEFAULT, TextSize.NORMAL)
    }


    @Test fun hotGameSettingsPersist() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val s0 = SettingsStore(context).settings.value
        assertEquals(true, s0.hotAlerts)
        assertEquals(HotSensitivity.NORMAL, s0.hotSensitivity)
        assertEquals(League.entries.toSet(), s0.hotLeagues)
        val store = SettingsStore(context)
        store.setHotAlerts(false)
        store.setHotSensitivity(HotSensitivity.FEWER)
        store.toggleHotLeague(League.MLS)
        store.setHotTags(false)
        store.setUpsetTags(false)
        store.setHotBoostFavorites(false)
        store.setHotCheckMinutes(30)
        store.setHotCheckMinutes(7)                    // not a choice: ignored
        val s = SettingsStore(context).settings.value
        assertEquals(false, s.hotAlerts)
        assertEquals(HotSensitivity.FEWER, s.hotSensitivity)
        assertEquals(League.entries.toSet() - League.MLS, s.hotLeagues)
        assertEquals(false, s.hotTags)
        assertEquals(false, s.upsetTags)
        assertEquals(false, s.hotBoostFavorites)
        assertEquals(30, s.hotCheckMinutes)
    }
}
