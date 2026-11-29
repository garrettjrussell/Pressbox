package com.scorecheck.app.ui.screens

import com.scorecheck.app.ui.components.TeamLogo
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.IconButton
import coil3.compose.AsyncImage
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.scorecheck.app.BuildConfig
import com.scorecheck.app.data.RefreshInterval
import com.scorecheck.app.data.Settings
import com.scorecheck.app.data.SettingsStore
import com.scorecheck.app.data.ThemeMode
import com.scorecheck.app.data.AppFont
import com.scorecheck.app.ui.theme.fontFamilyOf
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.material3.Slider
import kotlin.math.roundToInt
import com.scorecheck.app.ui.components.SectionHeader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(settings: Settings, store: SettingsStore, contentPadding: PaddingValues) {
    var picking by remember { mutableStateOf<RefreshTarget?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item { SectionHeader("Favorite teams") }
        if (settings.favorites.isEmpty()) {
            item {
                Text(
                    "No favorites yet. Open any game and tap the star next to a team. Then use the star " +
                        "filter on the Live and Scores tabs to see just their games.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        } else {
            items(settings.favorites, key = { "fav-${it.id}" }) { team ->
                ListItem(
                    leadingContent = { TeamLogo(team.logoUrl, 32.dp) },
                    headlineContent = { Text(team.name) },
                    supportingContent = { Text(team.league.displayName) },
                    trailingContent = {
                        IconButton(onClick = { store.toggleFavorite(team) }) {
                            Icon(Icons.Filled.Star, contentDescription = "Remove ${team.name} from favorites", tint = MaterialTheme.colorScheme.tertiary)
                        }
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
            }
        }

        if (settings.favoriteEvents.isNotEmpty()) {
            item { SectionHeader("Starred disc golf events", Modifier.padding(top = 12.dp)) }
            items(settings.favoriteEvents, key = { "event-${it.id}" }) { e ->
                ListItem(
                    headlineContent = { Text(e.name) },
                    supportingContent = {
                        Text(listOfNotNull(e.toSummary().let { s -> s.dateLabel() }, e.location).joinToString("  ·  "))
                    },
                    trailingContent = {
                        IconButton(onClick = { store.toggleFavoriteEvent(e) }) {
                            Icon(Icons.Filled.Star, contentDescription = "Unstar ${e.name}", tint = MaterialTheme.colorScheme.tertiary)
                        }
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
            }
        }

        item { SectionHeader("Tab order", Modifier.padding(top = 12.dp)) }
        itemsIndexed(settings.tabOrder, key = { _, s -> "tab-${s.name}" }) { i, sport ->
            ListItem(
                headlineContent = { Text(sport.tabLabel) },
                supportingContent = { Text(sport.fullName) },
                trailingContent = {
                    Row {
                        IconButton(onClick = { store.moveTab(sport, -1) }, enabled = i > 0) {
                            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Move ${sport.tabLabel} left")
                        }
                        IconButton(onClick = { store.moveTab(sport, 1) }, enabled = i < settings.tabOrder.lastIndex) {
                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Move ${sport.tabLabel} right")
                        }
                    }
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.animateItem(),
            )
        }

        item { SectionHeader("Score updates", Modifier.padding(top = 12.dp)) }
        item {
            OutlinedCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp)) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "By default, the week in progress refreshes every ${RefreshInterval.DEFAULT.label}, and an open game " +
                            "card refreshes every ${RefreshInterval.DEFAULT.label} while the game is live. Updates only " +
                            "happen while the app is open. Past weeks and seasons don't change, so they load once; pull down on " +
                            "any list to refresh it yourself.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item {
            SettingRow("Scores (this week)", settings.liveRefresh.summary()) { picking = RefreshTarget.LIVE }
        }
        item {
            SettingRow("Game details (live games)", settings.detailRefresh.summary()) { picking = RefreshTarget.DETAIL }
        }

        item { SectionHeader("Appearance", Modifier.padding(top = 12.dp)) }
        item {
            Text("Theme", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(vertical = 8.dp))
            // A short radio list: four themes don't fit side by side without cutting off names.
            Column {
                ThemeMode.entries.forEach { mode ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .selectable(selected = settings.themeMode == mode, role = Role.RadioButton) { store.setThemeMode(mode) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = settings.themeMode == mode, onClick = null)
                        Spacer(Modifier.width(12.dp))
                        Text(mode.label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            Text(
                when (settings.themeMode) {
                    ThemeMode.PRESS_BOX -> "Graphite greys with one scoreboard-amber accent for winners and favorites."
                    ThemeMode.BLACK -> "Press Box on true black, which saves power on OLED screens."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }

        item {
            Text("Font", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
            // Each name is drawn in its own typeface, so the list doubles as a preview.
            Column {
                AppFont.entries.forEach { font ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .selectable(selected = settings.font == font, role = Role.RadioButton) { store.setFont(font) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = settings.font == font, onClick = null)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                font.label,
                                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = fontFamilyOf(font) ?: FontFamily.Default),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                            Text(font.note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            "24–17",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = fontFamilyOf(font) ?: FontFamily.Default),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item {
            // Text size: a multiple of the phone's own font size, applied across the whole app.
            Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Text size", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                Text(
                    "${(settings.textScale * 100).roundToInt()}%" + if (settings.textScale == 1f) " (default)" else "",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("A", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(
                    value = settings.textScale,
                    onValueChange = { store.setTextScale((it * 20).roundToInt() / 20f) },   // 5% steps
                    valueRange = SettingsStore.TEXT_SCALE_MIN..SettingsStore.TEXT_SCALE_MAX,
                    steps = ((SettingsStore.TEXT_SCALE_MAX - SettingsStore.TEXT_SCALE_MIN) * 20).roundToInt() - 1,
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                )
                Text("A", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (settings.textScale != 1f) {
                TextButton(onClick = { store.setTextScale(1f) }) { Text("Reset to default") }
            }
        }

        item { SectionHeader("About", Modifier.padding(top = 12.dp)) }
        item {
            ListItem(
                headlineContent = { Text("Scorecast") },
                supportingContent = {
                    val built = java.time.Instant.ofEpochMilli(BuildConfig.BUILD_TIME)
                        .atZone(java.time.ZoneId.systemDefault())
                        .format(java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy 'at' h:mm a"))
                    Text(
                        "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.GIT_SHA})\n" +
                            "Built $built\n" +
                            "Scores and stats from ESPN's public scoreboard.",
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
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

@Composable
private fun SettingRow(title: String, value: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(value) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onClick),
    )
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
