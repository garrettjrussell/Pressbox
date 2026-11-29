package com.scorecheck.app.ui.screens

import com.scorecheck.app.ui.components.TeamLogo
import androidx.compose.foundation.clickable
import com.scorecheck.app.data.Sport
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.IconButton
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import com.scorecheck.app.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.scorecheck.app.BuildConfig
import com.scorecheck.app.data.RefreshInterval
import com.scorecheck.app.data.Settings
import com.scorecheck.app.data.SettingsStore
import com.scorecheck.app.data.ThemeMode
import com.scorecheck.app.data.AppFont
import com.scorecheck.app.data.TextSize
import com.scorecheck.app.ui.theme.fontFamilyOf
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.material3.Slider
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(settings: Settings, store: SettingsStore, contentPadding: PaddingValues) {
    var picking by remember { mutableStateOf<RefreshTarget?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
        ),
        // Each section is its own card, with clear space between them.
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "favorites") {
            SettingsCard(
                "Favorites",
                summary = listOfNotNull(
                    settings.favorites.size.takeIf { it > 0 }?.let { "$it team" + if (it == 1) "" else "s" },
                    settings.favoriteEvents.size.takeIf { it > 0 }?.let { "$it event" + if (it == 1) "" else "s" },
                ).joinToString(" · ").ifBlank { "None yet" },
            ) {
                if (settings.favorites.isEmpty() && settings.favoriteEvents.isEmpty()) {
                    Hint(
                        "No favorites yet. Open any game and tap the star next to a team, then use the star " +
                            "filter on the scores tab to see just their games.",
                    )
                }
                settings.favorites.forEach { team ->
                    CardRow(
                        title = team.name,
                        subtitle = team.league.displayName,
                        leading = { TeamLogo(team.logoUrl, 28.dp) },
                        trailing = {
                            IconButton(onClick = { store.toggleFavorite(team) }) {
                                Icon(Icons.Filled.Star, contentDescription = "Remove ${team.name} from favorites", tint = MaterialTheme.colorScheme.tertiary)
                            }
                        },
                    )
                }
                if (settings.favoriteEvents.isNotEmpty()) {
                    SubHeader("Disc golf events", top = if (settings.favorites.isEmpty()) 0.dp else 8.dp)
                    settings.favoriteEvents.forEach { e ->
                        CardRow(
                            title = e.name,
                            subtitle = listOfNotNull(e.toSummary().dateLabel(), e.location).joinToString("  ·  "),
                            trailing = {
                                IconButton(onClick = { store.toggleFavoriteEvent(e) }) {
                                    Icon(Icons.Filled.Star, contentDescription = "Unstar ${e.name}", tint = MaterialTheme.colorScheme.tertiary)
                                }
                            },
                        )
                    }
                }
            }
        }

        item(key = "tabs") {
            SettingsCard("Tab order", summary = settings.tabOrder.joinToString(" · ") { it.tabLabel }) {
                settings.tabOrder.forEachIndexed { i, sport ->
                    CardRow(
                        title = sport.tabLabel,
                        subtitle = sport.fullName,
                        trailing = {
                            Row {
                                IconButton(onClick = { store.moveTab(sport, -1) }, enabled = i > 0) {
                                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Move ${sport.tabLabel} left")
                                }
                                IconButton(onClick = { store.moveTab(sport, 1) }, enabled = i < settings.tabOrder.lastIndex) {
                                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Move ${sport.tabLabel} right")
                                }
                            }
                        },
                    )
                }
            }
        }

        item(key = "updates") {
            SettingsCard("Score updates", summary = settings.liveRefresh.summary()) {
                CardRow(
                    title = "Scores (this week)",
                    subtitle = settings.liveRefresh.summary(),
                    onClick = { picking = RefreshTarget.LIVE },
                )
                CardRow(
                    title = "Game details (live games)",
                    subtitle = settings.detailRefresh.summary(),
                    onClick = { picking = RefreshTarget.DETAIL },
                )
                Hint(
                    "Scores also refresh every time you open the app. Updates only happen while it's open; past " +
                        "weeks don't change, so they load once. Pull down on any list to refresh it yourself.",
                    top = 4.dp,
                )
            }
        }

        item(key = "hot") {
            val context = androidx.compose.ui.platform.LocalContext.current
            // Re-check on each visit to Settings, so the warning clears after you allow notifications.
            val canNotify = remember(settings) { com.scorecheck.app.hot.HotAlerts.canNotify(context) }
            SettingsCard(
                "Hot games",
                summary = (if (settings.hotAlerts) "Alerts on · ${settings.hotSensitivity.label}" else "Alerts off") +
                    listOfNotNull("hot".takeIf { settings.hotTags }, "upset".takeIf { settings.upsetTags })
                        .takeIf { it.isNotEmpty() }?.joinToString(" & ", prefix = " · ", postfix = " tags").orEmpty(),
            ) {
                Hint(
                    "A live game gets hot when it's close and late, goes to overtime, or swings back and forth. " +
                        "Division and conference games, ranked matchups, upsets and your teams count extra.",
                )
                SwitchRow(
                    title = "Hot game alerts",
                    subtitle = "A notification when a live game gets hot, once per game",
                    checked = settings.hotAlerts,
                    onChange = store::setHotAlerts,
                )
                if (settings.hotAlerts && !canNotify) {
                    Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Notifications are off for Pressbox",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = {
                            context.startActivity(
                                android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }) { Text("Allow") }
                    }
                }
                SwitchRow(
                    title = "Hot tags in scores",
                    subtitle = "Tag hot games and move them to the top of Live",
                    checked = settings.hotTags,
                    onChange = store::setHotTags,
                )
                SwitchRow(
                    title = "Upset tags in scores",
                    subtitle = "Upset alert when the favorite is losing, Upset when they lost",
                    checked = settings.upsetTags,
                    onChange = store::setUpsetTags,
                )
                SwitchRow(
                    title = "Boost my teams",
                    subtitle = "Games with a favorite team rate a little hotter",
                    checked = settings.hotBoostFavorites,
                    onChange = store::setHotBoostFavorites,
                )

                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                SubHeader("How many")
                com.scorecheck.app.data.HotSensitivity.entries.forEach { level ->
                    RadioRow(selected = settings.hotSensitivity == level, onClick = { store.setHotSensitivity(level) }, height = 52.dp) {
                        Column(Modifier.weight(1f)) {
                            Text(level.label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                            Text(level.note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                SubHeader("Sports to watch")
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    settings.tabOrder.mapNotNull { it.league }.forEach { lg ->
                        FilterChip(
                            selected = lg in settings.hotLeagues,
                            onClick = { store.toggleHotLeague(lg) },
                            label = { Text(Sport.entries.first { it.league == lg }.tabLabel, maxLines = 1) },
                        )
                    }
                }

                SubHeader("Check while the app is closed", top = 8.dp)
                Row(Modifier.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingsStore.HOT_CHECK_CHOICES.forEach { m ->
                        FilterChip(
                            selected = settings.hotCheckMinutes == m,
                            enabled = settings.hotAlerts,
                            onClick = { store.setHotCheckMinutes(m) },
                            label = { Text(if (m == 60) "Hourly" else "Every $m min", maxLines = 1) },
                        )
                    }
                }
                Hint("While the app is open, every score refresh checks too. Android won't check more often than every 15 minutes when it's closed.", top = 4.dp)
            }
        }

        item(key = "theme") {
            SettingsCard(
                "Theme",
                summary = listOfNotNull(
                    settings.themeMode.label,
                    settings.font.label,
                    TextSize.nearest(settings.textScale).label,
                    "all capitals".takeIf { settings.allCaps },
                ).joinToString(" · "),
            ) {
                // Text first: font, capitals and size; then the colour theme.
                SubHeader("Font")
                // Each name is drawn in its own typeface, so the list doubles as a preview.
                AppFont.entries.forEach { font ->
                    val family = fontFamilyOf(font)
                    RadioRow(selected = settings.font == font, onClick = { store.setFont(font) }, height = 52.dp) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                font.label,
                                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = family),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                            Text(font.note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("24–17", style = MaterialTheme.typography.titleMedium.copy(fontFamily = family), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                SwitchRow(
                    title = "All capitals",
                    subtitle = "Show every label in capital letters, with either font",
                    checked = settings.allCaps,
                    onChange = store::setAllCaps,
                )

                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                // Text size: named stops (Small, Normal, Large, Larger, Largest), each a multiple of the
                // phone's own font size, applied across the whole app.
                val size = TextSize.nearest(settings.textScale)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Text size", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                    Text(
                        size.label + if (size == TextSize.DEFAULT) " (default)" else "",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("A", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(
                        value = size.ordinal.toFloat(),
                        onValueChange = { store.setTextScale(TextSize.entries[it.roundToInt()].scale) },
                        valueRange = 0f..TextSize.entries.lastIndex.toFloat(),
                        steps = TextSize.entries.size - 2,
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    )
                    Text("A", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (size != TextSize.DEFAULT) {
                    TextButton(onClick = { store.setTextScale(SettingsStore.TEXT_SCALE_DEFAULT) }) { Text("Reset to default") }
                }

                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                SubHeader("Colours")
                ThemeMode.entries.forEach { mode ->
                    RadioRow(selected = settings.themeMode == mode, onClick = { store.setThemeMode(mode) }) {
                        Text(mode.label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
                Hint(
                    when (settings.themeMode) {
                        ThemeMode.PRESS_BOX -> "Graphite greys with one scoreboard-amber accent for winners and favorites."
                        ThemeMode.BLACK -> "Pressbox on true black, which saves power on OLED screens."
                    },
                    top = 4.dp,
                )
            }
        }

        item(key = "about") {
            SettingsCard("About", summary = "Version ${BuildConfig.VERSION_NAME}") {
                val built = java.time.Instant.ofEpochMilli(BuildConfig.BUILD_TIME)
                    .atZone(java.time.ZoneId.systemDefault())
                    .format(java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy 'at' h:mm a"))
                Text("Pressbox", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.GIT_SHA})\n" +
                        "Built $built\n" +
                        "Scores from ESPN, disc golf from PDGA Live and DGPT.com",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }

    picking?.let { target ->
        val current = if (target == RefreshTarget.LIVE) settings.liveRefresh else settings.detailRefresh
        RefreshPicker(
            title = if (target == RefreshTarget.LIVE) "Scores refresh" else "Game details refresh",
            current = current,
            onPick = {
                if (target == RefreshTarget.LIVE) store.setLiveRefresh(it) else store.setDetailRefresh(it)
                picking = null
            },
            onDismiss = { picking = null },
        )
    }
}

private enum class RefreshTarget { LIVE, DETAIL }

private fun RefreshInterval.summary(): String =
    if (millis == null) label else "Every $label" + if (this == RefreshInterval.DEFAULT) " (default)" else ""

/**
 * One settings section: a card whose title row folds it open or closed. Closed, it shows a
 * one-line [summary] of its current values. Cards start closed; the choice lasts while the
 * app stays open.
 */
@Composable
private fun SettingsCard(title: String, summary: String? = null, content: @Composable ColumnScope.() -> Unit) {
    var open by rememberSaveable(title) { mutableStateOf(false) }
    val turn by animateFloatAsState(if (open) 180f else 0f, label = "chevron")
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().animateContentSize(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = if (open) "Collapse $title" else "Expand $title") { open = !open }
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                if (!open && summary != null) {
                    Text(summary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Icon(
                Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp).graphicsLayer { rotationZ = turn },
            )
        }
        if (open) {
            Column(Modifier.padding(start = 16.dp, end = 8.dp, bottom = 10.dp)) { content() }
        }
    }
}

/** A row with a title, a line of explanation and a switch; the whole row toggles it. */
@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(end = 8.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** A label for a group inside a card. */
@Composable
private fun SubHeader(text: String, top: androidx.compose.ui.unit.Dp = 0.dp) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = top, bottom = 2.dp),
    )
}

@Composable
private fun Hint(text: String, top: androidx.compose.ui.unit.Dp = 0.dp) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = top, end = 8.dp, bottom = 4.dp),
    )
}

/** A row in a card: optional leading item, title and subtitle, optional trailing controls. */
@Composable
private fun CardRow(
    title: String,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(MaterialTheme.shapes.small)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.let { it(); Spacer(Modifier.width(12.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        }
        trailing?.invoke()
    }
}

/** A radio-button row; [content] fills the space after the button. */
@Composable
private fun RadioRow(
    selected: Boolean,
    onClick: () -> Unit,
    height: androidx.compose.ui.unit.Dp = 44.dp,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(height)
            .padding(end = 8.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(12.dp))
        content()
    }
}

@Composable
private fun RefreshPicker(
    title: String,
    current: RefreshInterval,
    onPick: (RefreshInterval) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                RefreshInterval.entries.forEach { option ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .selectable(selected = option == current, role = Role.RadioButton) { onPick(option) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = option == current, onClick = null, modifier = Modifier.padding(horizontal = 8.dp))
                        Text(option.label + if (option == RefreshInterval.DEFAULT) " (default)" else "")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}
