package com.scorecheck.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import com.scorecheck.app.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.scorecheck.app.data.Conference
import com.scorecheck.app.ui.Filters

/** Favorites star, conference picker and Top 25 toggle, shared by both tabs. */
@Composable
fun FilterBar(
    filters: Filters,
    conferences: List<Conference>,
    onConference: (Conference) -> Unit,
    onTopTwentyFive: (Boolean) -> Unit,
    onFavorites: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    showTopTwentyFive: Boolean = true,
    /** Shown before the favorites star (the grid/standard toggle). */
    leading: @Composable () -> Unit = {},
    /** Shown after the filters (the standings button). */
    trailing: @Composable () -> Unit = {},
) {
    // Scrolls sideways if the chips don't all fit (small phones, big text).
    Row(
        modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        leading()
        FilterChip(
            selected = filters.favoritesOnly,
            onClick = { onFavorites(!filters.favoritesOnly) },
            label = {
                Icon(
                    if (filters.favoritesOnly) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    contentDescription = "Favorites only",
                    modifier = Modifier.size(FilterChipDefaults.IconSize),
                )
            },
        )
        var expanded by remember { mutableStateOf(false) }
        if (conferences.size > 1) Box {
            FilterChip(
                selected = filters.conference != conferences.first() && !filters.favoritesOnly,
                // Favorites mode searches all of FBS, so the conference doesn't apply.
                enabled = !filters.favoritesOnly,
                onClick = { expanded = true },
                label = { Text(filters.conference.name) },
                trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = "Choose conference") },
            )
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                conferences.forEach { c ->
                    DropdownMenuItem(
                        text = { Text(c.name) },
                        onClick = {
                            expanded = false
                            onConference(c)
                        },
                        trailingIcon = if (c == filters.conference) {
                            { Icon(Icons.Filled.Check, contentDescription = "Selected") }
                        } else null,
                    )
                }
            }
        }
        if (showTopTwentyFive) FilterChip(
            selected = filters.topTwentyFiveOnly,
            onClick = { onTopTwentyFive(!filters.topTwentyFiveOnly) },
            label = { Text("Top 25") },
            leadingIcon = if (filters.topTwentyFiveOnly) {
                { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
            } else null,
        )
        trailing()
    }
}
