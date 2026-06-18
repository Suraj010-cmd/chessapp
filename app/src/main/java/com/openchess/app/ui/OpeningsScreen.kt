package com.openchess.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openchess.app.data.Opening
import com.openchess.app.data.UiSettings
import com.openchess.vm.BoardContext
import com.openchess.vm.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpeningsScreen(vm: MainViewModel, settings: UiSettings) {
    val openings by vm.openings.collectAsState()
    var showDialog by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    // This screen will display the state of the analysis board
    val gameState by vm.analyzeGameState.collectAsState()

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add New Opening")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            Text("Your Openings", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(bottom = 8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .padding(vertical = 8.dp)
            ) {
                ChessBoard(
                    gameState = gameState,
                    boardFlipped = false,
                    settings = settings,
                    haptic = haptic, // <<<--- THE FIX
                    onMove = {},
                    getValidMoves = { emptySet() }
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (openings.isEmpty()) {
                    item { Text("No openings saved. Tap '+' to add one.", modifier = Modifier.padding(16.dp)) }
                } else {
                    items(openings) { opening ->
                        OpeningListItem(opening = opening) {
                            // Load the PGN into the analysis board
                            vm.loadPgn(opening.pgn, BoardContext.ANALYZE)
                        }
                    }
                }
            }
        }
    }
    if (showDialog) {
        AddNewOpeningDialog(
            onDismiss = { showDialog = false },
            onSave = { name, pgn ->
                vm.addOpening(Opening(name, pgn))
                showDialog = false
            }
        )
    }
}

@Composable
fun OpeningListItem(opening: Opening, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(opening.name, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(opening.pgn, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun AddNewOpeningDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, pgn: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var pgn by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add New Opening") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Opening Name") },
                    placeholder = { Text("e.g., Sicilian Defense") }
                )
                OutlinedTextField(
                    value = pgn,
                    onValueChange = { pgn = it },
                    label = { Text("PGN") },
                    placeholder = { Text("1. e4 c5 2. Nf3") },
                    modifier = Modifier.height(100.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank() && pgn.isNotBlank()) {
                        onSave(name, pgn)
                    }
                },
                enabled = name.isNotBlank() && pgn.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
