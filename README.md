# Scorecheck

A simple Android sports score app, starting with college football (FBS).

- **Live** tab: games in progress (auto-refreshes every 30s while visible), plus "Up next" and this week's finals.
- **Scores** tab: pick any week of the season (including bowls/playoffs) to see results.
- **Filters** on both tabs: pick a conference (or all of FBS) and/or Top 25 only. Remembered between launches.
- **Game details**: tap any game for a pop-up card (background blurs on Android 12+; fling it away in any direction or tap X to close) with the score header, line score, scoring summary, game leaders,
  team stats and game info (stadium, attendance, TV, betting line). Live games refresh every 30s.
- **Feed views** (top-bar button on Live and Scores): Standard (default), Detailed (bigger cards with
  full names, broadcast, venue and line score), Scores only (compact rows), and Grid (small tiles in as
  many columns as fit the screen).
- **Favorites**: star teams from a game's details card; the star chip on the Live and Scores tabs
  shows only their games (across all of FBS). Manage favorites in Settings.
- **Settings** tab: refresh intervals (default 30s for the Live tab and open live games; 15s to 5 min or manual),
  theme mode (System / Light / Dark / Black OLED; main text stays white in dark modes) and accent color (Wallpaper, Turf, Ocean, Crimson, Orange, Grape, Gold).
- Jetpack Compose + Material 3, with **dynamic color** (Material You) on Android 12+ and a themed-icon-ready launcher icon.

Data comes from ESPN's public scoreboard endpoint (unofficial, no API key).
Other sports can be added via the `League` enum in `data/Models.kt`.

## Build

Requires JDK 17+ and the Android SDK (API 35).

```
./gradlew assembleRelease      # app/build/outputs/apk/release/Scorecheck-0.1.0.apk (optimized; use this one on a phone)
./gradlew assembleDebug        # app/build/outputs/apk/debug/Scorecheck-0.1.0.apk (debuggable; noticeably slower scrolling)
./gradlew testDebugUnitTest    # parser tests + screenshot renders in app/build/screenshots
```

Or open this folder in Android Studio.

Release builds are signed with the key named in `keystore.properties` (gitignored, along with the
`.jks` file). Without that file, release builds fall back to the debug key. Keep the key backed up:
updates to an installed app must be signed with the same key.

## Smooth scrolling

- The app asks the display for its highest refresh rate (90/120 Hz where supported).
- Game models are marked stable (`compose-stability.conf`) so unchanged cards skip recomposition on refresh;
  check with `./gradlew assembleRelease -PcomposeReports` (reports in `app/build/compose-reports`).
- A baseline profile (`app/src/main/baseline-prof.txt` + Compose's own) is installed by `profileinstaller`,
  so scrolling code is precompiled instead of running interpreted on first launch.
