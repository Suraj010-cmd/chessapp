package com.openchess.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.openchess.app.data.SavedGame
import com.openchess.vm.BoardContext
import com.openchess.vm.MainViewModel

@Composable
fun SavedGamesScreen(
    vm: MainViewModel,
    onGameSelected: () -> Unit // Callback to switch to another screen
) {
    val savedGames by vm.savedGames.collectAsState()

    if (savedGames.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text("No saved games found.", style = MaterialTheme.typography.bodyLarge)
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(savedGames) { game ->
                SavedGameCard(
                    game = game,
                    onLoad = {
                        vm.loadPgn(game.pgn, BoardContext.ANALYZE)
                        onGameSelected()
                    },
                    onDelete = { vm.deleteSavedGame(game.id) }
                )
            }
        }
    }
}

@Composable
fun SavedGameCard(
    game: SavedGame,
    onLoad: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onLoad),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = game.date, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Result: ${game.result}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete Game")
            }
        }
    }
}
