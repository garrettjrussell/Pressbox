package com.scorecheck.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.IconButton
import coil3.compose.AsyncImage
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import com.scorecheck.app.data.ThemeColor
import com.scorecheck.app.data.ThemeMode
import com.scorecheck.app.ui.components.SectionHeader
import com.scorecheck.app.ui.theme.supportsWallpaperColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
                    leadingContent = { AsyncImage(model = team.logoUrl, contentDescription = null, modifier = Modifier.size(32.dp)) },
                    headlineContent = { Text(team.name) },
                    trailingContent = {
                        IconButton(onClick = { store.toggleFavorite(team) }) {
                            Icon(Icons.Filled.Star, contentDescription = "Remove ${team.name} from favorites", tint = MaterialTheme.colorScheme.primary)
                        }
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
            }
        }

        item { SectionHeader("Score updates", Modifier.padding(top = 12.dp)) }
        item {
            OutlinedCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp)) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "By default, the Live tab refreshes every ${RefreshInterval.DEFAULT.label}, and an open game " +
                            "card refreshes every ${RefreshInterval.DEFAULT.label} while the game is live. Updates only " +
                            "happen while the app is open. Past weeks don't change, so they load once; pull down on " +
                            "any list to refresh it yourself.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item {
            SettingRow("Live tab", settings.liveRefresh.summary()) { picking = RefreshTarget.LIVE }
        }
        item {
            SettingRow("Game details (live games)", settings.detailRefresh.summary()) { picking = RefreshTarget.DETAIL }
        }

        item { SectionHeader("Appearance", Modifier.padding(top = 12.dp)) }
        item {
            Text("Mode", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(vertical = 8.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { i, mode ->
                    SegmentedButton(
                        selected = settings.themeMode == mode,
                        onClick = { store.setThemeMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size),
                        icon = {},
                        label = { Text(if (mode == ThemeMode.BLACK) "Black" else mode.label, maxLines = 1) },
                    )
                }
            }
            if (settings.themeMode == ThemeMode.BLACK) {
                Text(
                    "Pure black backgrounds save power on OLED screens.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        item {
            Text("Color", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ThemeColor.entries
                    .filter { it != ThemeColor.WALLPAPER || supportsWallpaperColors }
                    .forEach { c ->
                        ColorSwatch(c, selected = settings.themeColor == c) { store.setThemeColor(c) }
                    }
            }
        }

        item { SectionHeader("About", Modifier.padding(top = 12.dp)) }
        item {
            ListItem(
                headlineContent = { Text("Scorecheck ${BuildConfig.VERSION_NAME}") },
                supportingContent = { Text("Scores and stats from ESPN's public scoreboard.") },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
        }
    }

    picking?.let { target ->
        val current = if (target == RefreshTarget.LIVE) settings.liveRefresh else settings.detailRefresh
        RefreshPicker(
            title = if (target == RefreshTarget.LIVE) "Live tab refresh" else "Game details refresh",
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

@Composable
private fun ColorSwatch(color: ThemeColor, selected: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(64.dp)) {
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(color.seed ?: MaterialTheme.colorScheme.primaryContainer)
                .then(
                    if (selected) Modifier.border(BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface), CircleShape)
                    else Modifier
                )
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            when {
                selected -> Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = if (color.seed == null) MaterialTheme.colorScheme.onPrimaryContainer else Color.White,
                )
                color.seed == null -> Icon(Icons.Outlined.Wallpaper, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(color.label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}
