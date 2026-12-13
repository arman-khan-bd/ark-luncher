package com.ak.launcher.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkTextStyles
import com.ak.launcher.core.designsystem.components.AkCommandRow
import com.ak.launcher.core.designsystem.components.AkFramedPanel
import com.ak.launcher.core.designsystem.components.AkSearchBox
import com.ak.launcher.core.designsystem.components.AkWindowTitleBar

/**
 * Universal multi-source search overlay across apps, contacts, commands, macros, notes, settings & math.
 */
@Composable
fun UniversalSearchOverlay(
    query: String,
    results: List<UniversalSearchResult>,
    onQueryChange: (String) -> Unit,
    onSelectResult: (UniversalSearchResult) -> Unit,
    onDismiss: () -> Unit,
) {
    val styles = LocalAkTextStyles.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AkColors.Background.copy(alpha = 0.84f))
            .imePadding()
            .clickable(onClick = onDismiss)
            .padding(16.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 28.dp)
                .clickable(enabled = false) { },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AkWindowTitleBar(
                title = "UNIVERSAL SEARCH",
                statusTag = "${results.size} HITS",
                active = true,
                trailingActionIcon = Icons.Outlined.Close,
                onTrailingAction = onDismiss,
            )

            AkSearchBox(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = "APPS, CONTACTS, COMMANDS, MACROS, MATH...",
                activeOverride = true,
            )

            AkFramedPanel(
                modifier = Modifier.fillMaxWidth(),
                active = results.isNotEmpty(),
            ) {
                if (query.isBlank()) {
                    Text(
                        text = "Type to search installed apps, contacts, commands, macros, quick notes, settings, or arithmetic (e.g. 24*7).",
                        style = styles.consoleLine,
                        color = AkColors.TextMuted,
                    )
                } else if (results.isEmpty()) {
                    Text(
                        text = "No matching entries on device.",
                        style = styles.consoleLine,
                        color = AkColors.TextMuted,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(results, key = { it.id }) { item ->
                            val icon = when (item) {
                                is UniversalSearchResult.CalculatorResult -> Icons.Outlined.Calculate
                                is UniversalSearchResult.AppResult -> Icons.Outlined.Apps
                                is UniversalSearchResult.ContactResult -> Icons.Outlined.Contacts
                                is UniversalSearchResult.CommandResult -> Icons.Outlined.Terminal
                                is UniversalSearchResult.MacroResult -> Icons.Outlined.PlayArrow
                                is UniversalSearchResult.NoteResult -> Icons.Outlined.EditNote
                                is UniversalSearchResult.SettingResult -> Icons.Outlined.Settings
                            }
                            AkCommandRow(
                                command = "${item.title}  —  ${item.subtitle}",
                                metaTag = item.badge,
                                leadingIcon = icon,
                                active = item is UniversalSearchResult.CalculatorResult,
                                onClick = { onSelectResult(item) },
                            )
                        }
                    }
                }
            }
        }
    }
}
