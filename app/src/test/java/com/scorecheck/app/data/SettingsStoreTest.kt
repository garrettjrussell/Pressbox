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
        assertEquals(ThemeMode.SYSTEM, s.themeMode)
        assertEquals(ThemeColor.WALLPAPER, s.themeColor)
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
}
