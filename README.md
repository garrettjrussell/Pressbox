# Pressbox

A native Android scores app with seven sports, each a tab across the top: **CFB** (college
football, FBS), the **NFL**, **CBB** (men's college basketball, Division I), the **NBA**,
**MLB**, **MLS** and **Disc Golf** (PDGA). Live games refresh on their own, and any week
(or, for the daily sports, any game day) of the last five seasons is a dropdown away. You can reorder the tabs in Settings. Tap a game or tournament for a
pop-up card with the details; fling it away in any direction to close it.

Football, basketball, baseball and soccer scores come from ESPN's public scoreboard and disc golf from PDGA Live, with
event logos from DGPT.com. None of these need an account or an API key.

**[Download Pressbox.apk](https://github.com/garrettjrussell/Scorecast/raw/main/Pressbox.apk)** (signed release build; see [Install](#install))

## What's in it

- **Scores** (CFB, NFL, CBB, NBA, MLB, MLS): week and season dropdowns (this season and the four before), a
  button back to the current week, live games first, then upcoming and final games by
  day. Upcoming games are light grey, finished games dark grey with the winner in yellow,
  live games blue with a green clock. Filters: favorites, conference and Top 25. Standard
  standard (with the live football field bar), standard without it, grid or large grid:
  tap the view chip left of the favorites star to step through them, separately for each sport. CBB, NBA, MLB and MLS look the same, with a game-day dropdown in
  place of weeks; basketball seasons read "2026–27". Line scores show quarters, halves or
  innings, and MLB and MLS pop-ups list scoring plays and goals.
- **Live football gamecast**: a mini field on each live game's card (ball spot, drive,
  first-down marker) and a full field in the game pop-up with end zones in team colours,
  line of scrimmage, first-down line, the drive so far and the last play.
- **Game details**: score header washed in both teams' colours, boxscore, scoring summary in two columns (each team's plays on its own side, with an icon per play:
  touchdown, field goal, two-point, safety, goal, run), leaders, team
  stats with bars in each team's colour (never the same colour twice), game info, betting
  odds (spread, total and moneyline, live during games, plus the opening lines) and
  predictions (ESPN's matchup predictor, pregame and live win probability with a chart of
  its swings, against-the-spread records). A slim boxscore sits above the gamecast, which has
  its own refresh button and, during live football, holds the predictions too. Live games keep refreshing.
- **Disc Golf**: the Disc Golf Pro Tour season plus the pro Majors, with a season picker,
  event logos, background gradients taken from each logo, DGPT / PDGA Major badges and
  winners on finished events. Search covers every PDGA event. Tournament pop-ups show
  leaderboards by division and round, hole-by-hole scorecards and a winner banner.
- **Standings**: the Standings button next to the week and season pickers opens a sheet with
  conference, division or league tables (tap a team for its schedule); college adds polls (CFP
  committee, AP, Coaches). Game pop-ups show where the game is played.
- **Excitement tags**: live games worth watching get an animated tag (Crowd roar by default; seven
  other styles in Settings → Theme): **Tense** (pink: close games that matter, seesaws, defensive
  battles), **Shootout** (light blue: high-scoring and close), **Comeback** (violet: back from a
  big deficit) and **Nail-biter** (red: within 8 in the last 8 minutes, one score in the last 2, or
  overtime; 4th quarter only). Quiet games show nothing. Matchup weight counts: good or ranked
  teams, conference/division games between respectable teams, division and conference races, and
  college football's playoff picture; two teams at .500 or worse rate very low. Lead changes and
  comebacks come from each game's feed of scoring plays. Rules per sport live in `data/rules/`.
- **Player stats**: "See full player stats" under Game leaders opens a card with every player's
  stats for both teams (a table per category in football and baseball, the box score in
  basketball, the roster in soccer), with headshots and team colours. Tap a player for their own
  card from their ESPN page: photo, bio, headline numbers, season and career stats, last 5 games.
- **Race tags**: amber "Division race" (a team leading or within a game), "Conf race" (college:
  within a conference loss), "Playoff race" and "CFP bubble" (the CFP committee's top 12, 24
  from 2027) on upcoming and live games.
- **Upset tags**: the favorite (by ranking, else record) losing. College football colours them:
  green before kickoff when the odds favor the lower-ranked team, orange when the favorite is tied
  or up a touchdown or less, red when the underdog leads; finished upsets are always red.
  Settings → Excitement & upsets has switches for both and which sports show them.
- **Matchup labels**: "Divisional" (NFL, NBA, MLB), "Conference" (college, MLS) or a short title-game label ("SEC Champ") on every game
  it applies to, in the cards and the game pop-up.
- **Team schedules**: tap a team's logo in a game pop-up for a small card with its season,
  results and upcoming games.
- **Favorites** for teams and tournaments, kept per sport.
- **Settings**: tab order (up/down arrows), refresh intervals (30 seconds by default) and two themes:
  Pressbox (graphite greys with one scoreboard-amber accent for winners and favorites; live
  games stay blue) and OLED Black, the same theme on true black. Pressbox was designed with
  [unslop](https://github.com/heydamir/unslop) by Damir Sokolovsky (CC BY 4.0).
  The Theme card also holds the text options: Chakra Petch (default) or Titillium Web, bundled
  under the SIL Open Font License (licenses in `app/src/main/assets/font-licenses`); an
  all-capitals switch; and a text size slider: Small (85%), Normal (90%, default), Large (100%),
  Larger (115%), Largest (130%). Each Settings section is its own card, folded by default with a
  one-line summary; tap a card's title to open it.

## Repository layout

| Path | Purpose |
| --- | --- |
| `app/src/main/java/com/scorecheck/app/MainActivity.kt` | Sport tabs, bottom bar, pop-up cards |
| `app/src/main/java/.../data/` | ESPN, PDGA Live and DGPT.com feeds and their parsers; settings and on-phone caches |
| `app/src/main/java/.../ui/screens/` | Scores, Disc Golf, game and tournament pop-ups, Settings |
| `app/src/main/java/.../ui/components/` | Game cards, grid tiles, filters, navigation bar, logo colours |
| `app/src/main/java/.../ui/theme/` | Pressbox and OLED Black themes and game colours |
| `app/src/main/res/` | Launcher icon (round PNG: the PB monogram, blue P and amber B on a graphite disc), DGPT and PDGA badges, fonts |
| `app/src/test/` | Unit and screenshot tests with trimmed copies of real ESPN, PDGA and DGPT responses |
| `gradle/libs.versions.toml` | Library versions |

The app was called Scorecheck, then Scorecast, and is now Pressbox. The code package is still
`com.scorecheck.app`, the original name. Changing it would
make Android treat new builds as a different app, so it stays.

## Build

Needs JDK 17+ and the Android SDK (API 35). Or open the folder in Android Studio.

```
./gradlew assembleRelease     # app/build/outputs/apk/release/Pressbox-<version>.apk
./gradlew testDebugUnitTest   # tests; screenshots land in app/build/screenshots
```

Each build is versioned by its build time (UTC), e.g. `2026.11.28.1430`, so every new APK
installs over the last one. Settings → About shows the version, commit and build time.

Release builds are signed with the key named in `keystore.properties`. That file and the
`.jks` key are kept out of git: put them in the project folder to sign builds. Without
them, release builds fall back to the debug key, and Android won't install those over a
copy signed with the real key.

## Install

On the phone, open the [download link](https://github.com/garrettjrussell/Scorecast/raw/main/Pressbox.apk) in a web browser such as Chrome. Use the browser rather than the GitHub app,
which shows the file instead of downloading it. Then open the downloaded file. Android may
ask once to allow installs from your browser, and Play Protect may offer to scan it.

New versions install over the old one and keep favorites and settings. The file is
replaced with each update; Settings → About shows which version you have.

To publish a new build: `./gradlew assembleRelease`, then copy
`app/build/outputs/apk/release/Pressbox-<version>.apk` over `Pressbox.apk` and commit it.

## Notes

- **Data sources:** these are the same unofficial feeds the ESPN, PDGA Live and DGPT
  websites use, so they can change without notice. Each has its own parser in `data/`.
- **Disc golf caching:** seasons, logos and winners are saved on the phone, so the page
  opens instantly; past seasons are never downloaded again.
- **Smooth scrolling:** the app requests the display's highest refresh rate, and stable
  game models (`compose-stability.conf`) let unchanged cards skip redrawing. A baseline
  profile precompiles the scrolling code.
