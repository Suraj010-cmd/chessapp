package com.openchess.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NavigateNext
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.openchess.app.data.UiSettings
import com.openchess.vm.BoardContext
import com.openchess.vm.MainViewModel

@Composable
fun PuzzlesScreen(vm: MainViewModel, settings: UiSettings) {
    val puzzle by vm.currentPuzzle.collectAsState()
    val gameState by vm.puzzleGameState.collectAsState()
    val boardFlipped by remember(gameState.turn) { mutableStateOf(gameState.turn == 'b') }
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = puzzle?.prompt ?: "Loading puzzle...",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        ) {
            ChessBoard(
                gameState = gameState,
                boardFlipped = boardFlipped,
                settings = settings,
                haptic = haptic, // <<<--- THE FIX
                onMove = { move -> vm.makePuzzleMove(move) },
                getValidMoves = { square -> vm.getValidMoves(square, BoardContext.PUZZLE) }
            )
        }
        Button(
            onClick = { vm.loadNextPuzzle() },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text("Next Puzzle")
            Icon(Icons.Default.NavigateNext, contentDescription = "Next")
        }
        if (gameState.isCheckmate) {
            Text(
                "Puzzle Solved!",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
