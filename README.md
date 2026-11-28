# Sportscast

A simple Android sports score app for college football (FBS), the NFL and PDGA disc golf, each in its own tab at the top.

- **Scores** tab (one per sport): week and season dropdowns (this season and the four before, from ESPN's
  history); live games first, then upcoming and final games by day. Only the week in progress auto-refreshes.
- **Filters** on both tabs: pick a conference (or all of FBS) and/or Top 25 only. Remembered between launches.
- **Game details**: tap any game for a pop-up card (background blurs on Android 12+; fling it away in any direction or tap X to close) with the score header, line score, scoring summary, game leaders,
  team stats and game info (stadium, attendance, TV, betting line). Live games refresh every 30s.
- **Feed views** (top-bar toggle on Live and Scores): Standard (default) or Grid (small tiles in as
  many columns as fit the screen: 3 on most phones).
- **Favorites**: star teams from a game's details card; the star chip on the Live and Scores tabs
  shows only their games (across all of FBS). Manage favorites in Settings.
- **Settings** tab: refresh intervals (default 30s for the Live tab and open live games; 15s to 5 min or manual),
  and theme: Dark (deep charcoal), Black (OLED), or Midnight (midnight black, electric blue, sunset orange, with a subtle glow-and-grain texture).

Football data comes from ESPN's public scoreboard endpoint (unofficial, no API key). Disc golf comes from
PDGA Live's public feeds (`www.pdga.com/apps/tournament/live-api/...`). The main Disc Golf feed is the
current year's Disc Golf Pro Tour season (PDGA tier "Disc Golf Pro Tour") plus the pro Majors (Champions
Cup, European Open, US Women's, Pro Worlds, USDGC), with MPO/FPO winners on finished events; every other
event is searchable on the Events tab. Seasons come from PDGA's tournament search (any year; the app offers
the current season and the four before it), with event logos and titles from DGPT.com's schedule (2024 on).
Cards take a gradient from each event's logo and show the DGPT or PDGA Major badge. Event pop-ups show round leaderboards with hole-by-hole scores.
Sports are entries in the `League` enum in `data/Models.kt` (college football, NFL); add more there.

## Build

Requires JDK 17+ and the Android SDK (API 35).

```
./gradlew assembleRelease      # app/build/outputs/apk/release/Sportscast-<version>.apk (optimized; use this one on a phone)
./gradlew assembleDebug        # app/build/outputs/apk/debug/Sportscast-<version>.apk (debuggable; noticeably slower scrolling)
```

Each build is versioned by its build time (UTC), e.g. `2026.11.28.1430`, so every new APK installs over
the last one. Settings → About shows the version, the git commit and when it was built.

```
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
