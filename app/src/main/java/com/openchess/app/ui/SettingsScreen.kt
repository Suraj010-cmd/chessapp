package com.openchess.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.openchess.app.data.UiSettings

@Composable
fun SettingsScreen(
    settings: UiSettings,
    onUpdate: (UiSettings) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text("Game Settings", style = MaterialTheme.typography.titleLarge)
        }
        item {
            SettingSwitchItem(
                title = "Enable Sounds",
                subtitle = "Play sounds for moves, captures, and checks.",
                checked = settings.sounds,
                onCheckedChange = { onUpdate(settings.copy(sounds = it)) }
            )
        }
        item {
            SettingSwitchItem(
                title = "Enable Premoves",
                subtitle = "Make a move before it's your turn.",
                checked = settings.premoves,
                onCheckedChange = { onUpdate(settings.copy(premoves = it)) }
            )
        }

        item {
            Divider(modifier = Modifier.padding(vertical = 16.dp))
        }

        item {
            Text("Appearance", style = MaterialTheme.typography.titleLarge)
        }
        item {
            SettingSelectionItem(
                title = "Board Theme",
                currentValue = settings.theme.replaceFirstChar { it.uppercase() },
                options = listOf("Green", "Blue", "Brown"),
                onSelection = { onUpdate(settings.copy(theme = it.lowercase())) }
            )
        }
        item {
            SettingSwitchItem(
                title = "Show Board Coordinates",
                subtitle = "Display ranks (1-8) and files (a-h).",
                checked = settings.showBoardCoordinates,
                onCheckedChange = { onUpdate(settings.copy(showBoardCoordinates = it)) }
            )
        }
        item {
            SettingSwitchItem(
                title = "Dark Mode",
                subtitle = "Use a dark theme for the app interface.",
                checked = settings.themeDark,
                onCheckedChange = { onUpdate(settings.copy(themeDark = it)) }
            )
        }
    }
}

@Composable
fun SettingSwitchItem(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingSelectionItem(
    title: String,
    currentValue: String,
    options: List<String>,
    onSelection: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = true }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(text = currentValue, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded }
        ) {
            OutlinedTextField(
                value = currentValue,
                onValueChange = {},
                readOnly = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier.menuAnchor()
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                options.forEach { selectionOption ->
                    DropdownMenuItem(
                        text = { Text(selectionOption) },
                        onClick = {
                            onSelection(selectionOption)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}
