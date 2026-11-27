# Scorecheck

A simple Android sports score app, starting with college football (FBS).

- **Live** tab: games in progress (auto-refreshes every 30s while visible), plus "Up next" and this week's finals.
- **Scores** tab: pick any week of the season (including bowls/playoffs) to see results.
- **Filters** on both tabs: pick a conference (or all of FBS) and/or Top 25 only. Remembered between launches.
- **Game details**: tap any game for the score header, line score, scoring summary, game leaders,
  team stats and game info (stadium, attendance, TV, betting line). Live games refresh every 30s.
- Jetpack Compose + Material 3, with **dynamic color** (Material You) on Android 12+ and a themed-icon-ready launcher icon.

Data comes from ESPN's public scoreboard endpoint (unofficial, no API key).
Other sports can be added via the `League` enum in `data/Models.kt`.

## Build

Requires JDK 17+ and the Android SDK (API 35).

```
./gradlew assembleDebug        # app/build/outputs/apk/debug/Scorecheck-0.1.0.apk
./gradlew testDebugUnitTest    # parser tests + screenshot renders in app/build/screenshots
```

Or open this folder in Android Studio.
