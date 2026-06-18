package com.openchess.app.ui

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.bhlangonijr.chesslib.Side
import com.openchess.R
import com.openchess.app.data.UiSettings
import com.openchess.vm.BoardContext
import com.openchess.vm.GameState
import com.openchess.vm.MainViewModel
import com.openchess.vm.PlayerState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.*
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayScreen(vm: MainViewModel, settings: UiSettings) {
    val gameState by vm.playGameState.collectAsState()
    val openingName by vm.openingName.collectAsState()
    var boardFlipped by remember { mutableStateOf(false) }
    var gameStarted by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    var showNewGameDialog by remember { mutableStateOf(false) }

    var whiteTime by remember { mutableStateOf(600) }
    var blackTime by remember { mutableStateOf(600) }

    LaunchedEffect(gameState.turn, gameStarted, gameState.isGameOver) {
        if (gameStarted && !gameState.isGameOver) {
            while (true) {
                delay(1000)
                if (gameState.turn == 'w') {
                    if (whiteTime > 0) whiteTime--
                } else {
                    if (blackTime > 0) blackTime--
                }
            }
        }
    }

    if (showNewGameDialog) {
        NewGameDialog(
            onDismiss = { showNewGameDialog = false },
            onPlayHuman = {
                vm.resetGame(BoardContext.PLAY)
                gameStarted = false
                whiteTime = 600
                blackTime = 600
                showNewGameDialog = false
            },
            onPlayComputer = { side, strength ->
                vm.startComputerGame(side, strength)
                gameStarted = true
                whiteTime = 600
                blackTime = 600
                boardFlipped = (side == Side.BLACK)
                showNewGameDialog = false
            }
        )
    }

    Scaffold(
        topBar = {
            PlayScreenHeader(
                moves = gameState.moveHistory,
                onMoveSelected = { ply -> vm.goToMove(ply, BoardContext.PLAY) }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(vertical = 8.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            val topPlayerIsWhite = boardFlipped
            MinimalPlayerInfo(
                name = if (topPlayerIsWhite) "White" else "Black",
                playerState = if (topPlayerIsWhite) gameState.whitePlayerState else gameState.blackPlayerState,
                timeSeconds = if (topPlayerIsWhite) whiteTime else blackTime
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
                contentAlignment = Alignment.Center
            ) {
                ChessBoard(
                    gameState = gameState,
                    boardFlipped = boardFlipped,
                    settings = settings,
                    haptic = haptic,
                    onMove = { move ->
                        if (!gameStarted && gameState.moveHistory.isEmpty()) gameStarted = true
                        vm.makeLocalMove(move, BoardContext.PLAY)
                    },
                    getValidMoves = { square -> vm.getValidMoves(square, BoardContext.PLAY) }
                )
            }

            val bottomPlayerIsWhite = !boardFlipped
            MinimalPlayerInfo(
                name = if (bottomPlayerIsWhite) "White" else "Black",
                playerState = if (bottomPlayerIsWhite) gameState.whitePlayerState else gameState.blackPlayerState,
                timeSeconds = if (bottomPlayerIsWhite) whiteTime else blackTime
            )

            GameToolbar(
                onNewGame = { showNewGameDialog = true },
                onUndo = { vm.undoMove(BoardContext.PLAY) },
                onFlip = { boardFlipped = !boardFlipped },
                onSaveGame = { vm.saveCurrentGame() },
                pgnToExport = gameState.pgn,
                canSaveOrExport = gameState.moveHistory.isNotEmpty()
            )

            OpeningDisplay(openingName = openingName)
        }
    }
}

@Composable
fun PlayScreenHeader(moves: List<String>, onMoveSelected: (Int) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer)
            .statusBarsPadding()
            .padding(bottom = 8.dp)
    ) {
        Text(
            text = "OpenChess",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            textAlign = TextAlign.Center
        )
        MoveHistory(moves = moves, onMoveSelected = onMoveSelected)
    }
}


@Composable
fun MinimalPlayerInfo(
    name: String,
    playerState: PlayerState,
    timeSeconds: Int
) {
    val timeString = String.format(
        Locale.ROOT,
        "%02d:%02d",
        TimeUnit.SECONDS.toMinutes(timeSeconds.toLong()),
        timeSeconds % 60
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.Person,
                contentDescription = "Player Avatar",
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .padding(4.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    playerState.capturedPieces.sortedBy { it.type }.forEach { piece ->
                        Image(
                            painter = painterResource(id = pieceToDrawableRes(piece)),
                            contentDescription = "Captured ${piece.type}",
                            modifier = Modifier.height(16.dp)
                        )
                    }
                    if (playerState.materialAdvantage > 0) {
                        Text(
                            text = "+${playerState.materialAdvantage}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }
            }
        }

        Text(
            timeString,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier
                .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewGameDialog(
    onDismiss: () -> Unit,
    onPlayHuman: () -> Unit,
    onPlayComputer: (Side, Int) -> Unit
) {
    var selectedTab by remember { mutableStateOf(0) }
    var selectedSide by remember { mutableStateOf(Side.WHITE) }
    var computerStrength by remember { mutableStateOf(10f) }

    fun getStrengthLabel(strength: Int): String {
        return when {
            strength <= 5 -> "Beginner"
            strength <= 12 -> "Intermediate"
            strength <= 17 -> "Advanced"
            else -> "Expert"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.SportsEsports, contentDescription = "New Game") },
        title = { Text("Start a New Game") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("vs Human") },
                        icon = { Icon(Icons.Default.Person, contentDescription = "vs Human") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("vs AI") },
                        icon = { Icon(Icons.Default.Computer, contentDescription = "vs Computer") }
                    )
                }

                Spacer(Modifier.height(24.dp))

                when (selectedTab) {
                    0 -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.People,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "Play against a friend on this device.",
                                style = MaterialTheme.typography.bodyLarge,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    1 -> {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Choose your side:", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    OutlinedButton(
                                        onClick = { selectedSide = Side.WHITE },
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(
                                            width = if (selectedSide == Side.WHITE) 2.dp else 1.dp,
                                            color = if (selectedSide == Side.WHITE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                        )
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.wk),
                                            contentDescription = "White King",
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("White")
                                    }
                                    OutlinedButton(
                                        onClick = { selectedSide = Side.BLACK },
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(
                                            width = if (selectedSide == Side.BLACK) 2.dp else 1.dp,
                                            color = if (selectedSide == Side.BLACK) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                        )
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.bk),
                                            contentDescription = "Black King",
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("Black")
                                    }
                                }
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "AI Strength: ${getStrengthLabel(computerStrength.toInt())}",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Slider(
                                    value = computerStrength,
                                    onValueChange = { computerStrength = it },
                                    valueRange = 1f..20f,
                                    steps = 18
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedTab == 0) onPlayHuman()
                    else onPlayComputer(selectedSide, computerStrength.toInt())
                }
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                Text("Play")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun GameToolbar(
    onNewGame: () -> Unit,
    onUndo: () -> Unit,
    onFlip: () -> Unit,
    onSaveGame: () -> Unit,
    pgnToExport: String,
    canSaveOrExport: Boolean
) {
    var showOptionsMenu by remember { mutableStateOf(false) }
    val context = LocalContext.current

    fun exportPgn() {
        val sendIntent: Intent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, pgnToExport)
            type = "text/plain"
        }
        val shareIntent = Intent.createChooser(sendIntent, null)
        context.startActivity(shareIntent)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp),
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onNewGame, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.Add, contentDescription = "New Game")
            }
            IconButton(onClick = onUndo, modifier = Modifier.size(32.dp)) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo Move")
            }
            IconButton(onClick = onFlip, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.SwapHoriz, contentDescription = "Flip Board")
            }
            Box {
                IconButton(onClick = { showOptionsMenu = true }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Options")
                }
                DropdownMenu(
                    expanded = showOptionsMenu,
                    onDismissRequest = { showOptionsMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Save Game") },
                        onClick = {
                            onSaveGame()
                            showOptionsMenu = false
                        },
                        leadingIcon = { Icon(Icons.Default.Save, contentDescription = "Save Game") },
                        enabled = canSaveOrExport
                    )
                    DropdownMenuItem(
                        text = { Text("Export PGN") },
                        onClick = {
                            exportPgn()
                            showOptionsMenu = false
                        },
                        leadingIcon = { Icon(Icons.Default.Share, contentDescription = "Export PGN") },
                        enabled = canSaveOrExport
                    )
                }
            }
        }
    }
}


@Composable
fun OpeningDisplay(openingName: String) {
    AnimatedVisibility(
        visible = openingName.isNotBlank(),
        enter = fadeIn(animationSpec = tween(300)),
        exit = fadeOut(animationSpec = tween(300))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 24.dp), // Use heightIn to allow it to be invisible
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = openingName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun MoveHistory(moves: List<String>, modifier: Modifier = Modifier, onMoveSelected: (Int) -> Unit) {
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(moves.size) {
        if (moves.isNotEmpty()) {
            val lastIndex = moves.chunked(2).size - 1
            coroutineScope.launch {
                listState.animateScrollToItem(index = lastIndex)
            }
        }
    }

    LazyRow(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        itemsIndexed(moves.chunked(2)) { index, movePair ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .padding(horizontal = 4.dp)
            ) {
                Text(
                    text = "${index + 1}.",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.padding(end = 6.dp)
                )
                Text(
                    text = movePair.getOrNull(0) ?: "",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .clickable { onMoveSelected((index * 2) + 1) }
                )
                if (movePair.size > 1) {
                    Text(
                        text = movePair.getOrNull(1) ?: "",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.clickable { onMoveSelected((index * 2) + 2) }
                    )
                }
            }
        }
    }
}

