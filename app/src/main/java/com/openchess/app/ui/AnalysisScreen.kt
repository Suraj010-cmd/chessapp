package com.openchess.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openchess.app.data.UiSettings
import com.openchess.engine.AnalysisLine
import com.openchess.engine.EngineAnalysis
import com.openchess.engine.EngineState
import com.openchess.vm.BoardContext
import com.openchess.vm.MainViewModel
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyzeScreen(vm: MainViewModel, settings: UiSettings, onUpdate: (UiSettings) -> Unit) {
    val engineAnalysis by vm.engineAnalysis.collectAsState()
    val engineState by vm.engineState.collectAsState()
    val gameState by vm.analyzeGameState.collectAsState()
    var boardFlipped by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState()
    var showBottomSheet by remember { mutableStateOf(false) }

    LaunchedEffect(gameState.fen) {
        if (engineState is EngineState.Analyzing) {
            vm.engine.startAnalysis(gameState.fen, settings.analysisDepth)
        }
    }

    // Ensure engine is stopped when leaving the screen
    DisposableEffect(Unit) {
        onDispose {
            if (engineState is EngineState.Analyzing) {
                vm.toggleAnalysis(BoardContext.ANALYZE, settings.analysisDepth, settings.engineLines)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.weight(1f)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                ) {
                    ChessBoard(
                        gameState = gameState,
                        boardFlipped = boardFlipped,
                        settings = settings,
                        haptic = haptic,
                        onMove = { move -> vm.makeLocalMove(move, BoardContext.ANALYZE) },
                        getValidMoves = { square -> vm.getValidMoves(square, BoardContext.ANALYZE) },
                        bestMove = engineAnalysis.bestMove,
                        showBestMoveArrow = settings.showBestMoveArrow
                    )
                }
            }

            if (settings.showEvalBar) {
                Spacer(Modifier.width(8.dp))
                EvaluationBar(engineAnalysis)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        EngineAnalysisInfo(analysis = engineAnalysis, showThreat = settings.showThreats)

        Spacer(modifier = Modifier.height(12.dp))

        AnalysisControls(
            gameState = gameState,
            engineState = engineState,
            onFirst = { vm.goToFirstMove(BoardContext.ANALYZE) },
            onBack = { vm.undoMove(BoardContext.ANALYZE) },
            onAnalyze = { vm.toggleAnalysis(BoardContext.ANALYZE, settings.analysisDepth, settings.engineLines) },
            onForward = { vm.redoMove(BoardContext.ANALYZE) },
            onLast = { vm.goToLastMove(BoardContext.ANALYZE) },
            onTune = { showBottomSheet = true }
        )
    }


    if (showBottomSheet) {
        AnalysisSettingsSheet(
            settings = settings,
            onDismiss = { showBottomSheet = false },
            onUpdate = onUpdate,
            sheetState = sheetState,
            scope = scope
        )
    }
}

@Composable
fun EvaluationBar(analysis: EngineAnalysis) {
    val firstLineScore = analysis.lines.firstOrNull()?.score
    val evalValue = when {
        firstLineScore == null -> 0f
        firstLineScore.startsWith("M") -> if (firstLineScore.contains("-")) -10f else 10f
        else -> firstLineScore.toFloatOrNull() ?: 0f
    }.coerceIn(-10f, 10f)

    // Animate the fill ratio for a smooth visual effect
    val whiteFillRatio by animateFloatAsState(targetValue = 0.5f + (evalValue / 20f), label = "evalAnimation")

    Box(
        modifier = Modifier
            .fillMaxHeight(0.75f) // Adjust height to prevent overlap
            .width(20.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(whiteFillRatio)
                .background(MaterialTheme.colorScheme.surface)
                .align(Alignment.BottomCenter)
        )
    }
}


@Composable
fun AnalysisControls(
    gameState: com.openchess.vm.GameState,
    engineState: EngineState,
    onFirst: () -> Unit,
    onBack: () -> Unit,
    onAnalyze: () -> Unit,
    onForward: () -> Unit,
    onLast: () -> Unit,
    onTune: () -> Unit
) {
    val isAnalyzing = engineState is EngineState.Analyzing

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onFirst, enabled = gameState.canUndo) {
            Icon(Icons.Default.KeyboardDoubleArrowLeft, "First")
        }
        IconButton(onClick = onBack, enabled = gameState.canUndo) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous") // <<<--- THE FIX
        }

        Button(
            onClick = onAnalyze,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isAnalyzing) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                contentColor = if (isAnalyzing) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
            )
        ) {
            Icon(if (isAnalyzing) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = "Analyze")
        }

        IconButton(onClick = onForward, enabled = gameState.canRedo) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next") // <<<--- THE FIX
        }
        IconButton(onClick = onLast, enabled = gameState.canRedo) {
            Icon(Icons.Default.KeyboardDoubleArrowRight, "Last")
        }
        IconButton(onClick = onTune) {
            Icon(Icons.Default.Tune, "Tune Settings")
        }
    }
}


@Composable
fun EngineAnalysisInfo(analysis: EngineAnalysis, showThreat: Boolean) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp),
        elevation = CardDefaults.cardElevation(2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(
                "Engine Analysis (Depth: ${analysis.depth})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))

            if (analysis.lines.isEmpty() && analysis.bestMove == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Start analysis to see evaluations", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(analysis.lines) { line ->
                        AnalysisLineItem(line, showThreat)
                    }
                }
            }
        }
    }
}

@Composable
fun AnalysisLineItem(line: AnalysisLine, showThreat: Boolean) {
    val scoreColor = when {
        line.score.startsWith("M") -> MaterialTheme.colorScheme.error
        abs(line.score.toFloatOrNull() ?: 0f) > 0.5 -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = line.score,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = scoreColor,
            modifier = Modifier.width(60.dp)
        )
        Text(
            text = line.moves.firstOrNull() ?: "",
            fontFamily = FontFamily.Monospace,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = line.moves.drop(1).joinToString(" "),
            fontFamily = FontFamily.Monospace,
            fontSize = 14.sp,
            softWrap = false,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        if (showThreat && line.threat != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = line.threat,
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.tertiary
            )
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalysisSettingsSheet(
    settings: UiSettings,
    onDismiss: () -> Unit,
    onUpdate: (UiSettings) -> Unit,
    sheetState: SheetState,
    scope: kotlinx.coroutines.CoroutineScope
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Analysis Settings", style = MaterialTheme.typography.headlineSmall)

            SettingSwitchItem(
                title = "Show Best Move Arrow",
                subtitle = "Draws an arrow on the board for the engine's top choice.",
                checked = settings.showBestMoveArrow,
                onCheckedChange = { onUpdate(settings.copy(showBestMoveArrow = it)) }
            )

            HorizontalDivider() // <<<--- THE FIX

            // Eval Bar Toggle
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Show Evaluation Bar", modifier = Modifier.weight(1f))
                Switch(checked = settings.showEvalBar, onCheckedChange = { onUpdate(settings.copy(showEvalBar = it)) })
            }

            // Show Threats Toggle
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Show Threats", modifier = Modifier.weight(1f))
                Switch(checked = settings.showThreats, onCheckedChange = { onUpdate(settings.copy(showThreats = it)) })
            }

            // Engine Lines Slider
            Column {
                Text("Engine Lines: ${settings.engineLines}")
                Slider(
                    value = settings.engineLines.toFloat(),
                    onValueChange = { onUpdate(settings.copy(engineLines = it.toInt())) },
                    valueRange = 1f..5f,
                    steps = 3
                )
            }


            // Analysis Depth Slider
            Column {
                Text("Analysis Depth: ${settings.analysisDepth}")
                Slider(
                    value = settings.analysisDepth.toFloat(),
                    onValueChange = { onUpdate(settings.copy(analysisDepth = it.toInt())) },
                    valueRange = 5f..25f,
                    steps = 19
                )
            }


            Button(
                onClick = {
                    scope.launch { sheetState.hide() }.invokeOnCompletion {
                        if (!sheetState.isVisible) {
                            onDismiss()
                        }
                    }
                },
                modifier = Modifier.align(Alignment.End)
            ) {
                Text("Done")
            }
        }
    }
}

