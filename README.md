# Scorecheck

A simple Android sports score app, starting with college football (FBS).

- **Live** tab: games in progress (auto-refreshes every 30s while visible), plus "Up next" and this week's finals.
- **Scores** tab: pick any week of the season (including bowls/playoffs) to see results, with a Top 25 filter.
- Jetpack Compose + Material 3, with **dynamic color** (Material You) on Android 12+ and a themed-icon-ready launcher icon.

Data comes from ESPN's public scoreboard endpoint (unofficial, no API key).
Other sports can be added via the `League` enum in `data/Models.kt`.

## Build

Requires JDK 17+ and the Android SDK (API 35).

```
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest
```

Or open this folder in Android Studio.
