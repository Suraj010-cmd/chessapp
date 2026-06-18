package com.openchess.engine

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import com.openchess.vm.EngineSanConverter
import kotlinx.coroutines.delay


private const val TAG = "EngineWrapper"

// --- Authoritative Data Classes for Engine Output ---
data class EngineAnalysis(
    val depth: Int = 0,
    val lines: List<AnalysisLine> = emptyList(),
    val bestMove: String? = null
)

data class AnalysisLine(
    val id: Int, // MultiPV line number
    val score: String,
    val moves: List<String>,
    val threat: String? = null
)

// --- State Management ---
sealed class EngineState {
    object Idle : EngineState()
    object Analyzing : EngineState()
    data class Searching(val moves: List<String>) : EngineState()
}

/**
 * A higher-level wrapper around the UciEngine that provides a cleaner API
 * for starting/stopping analysis, searching for moves, and interpreting results.
 */
class EngineWrapper(
    private val scope: CoroutineScope,
    context: Context
) {
    private val uciEngine = UciEngine(scope, context)
    private var parsingJob: Job? = null
    private var showThreat = false
    private var currentFenForAnalysis: String = ""

    private val _state = MutableStateFlow<EngineState>(EngineState.Idle)
    val state: StateFlow<EngineState> = _state.asStateFlow()

    private val _analysisFlow = MutableStateFlow(EngineAnalysis())
    val analysisFlow: StateFlow<EngineAnalysis> = _analysisFlow.asStateFlow()

    init {
        uciEngine.initialize()
        startOutputParsing()
    }

    private fun startOutputParsing() {
        parsingJob = scope.launch {
            uciEngine.uciOutput.collect { line ->
                Log.d(TAG, "UCI <--- $line")
                parseUciOutput(line)
            }
        }
    }

    private fun parseUciOutput(line: String) {
        val currentState = _state.value
        val parts = line.split(" ")

        when (currentState) {
            is EngineState.Idle -> {
                if (line == "uciok") Log.i(TAG, "UCI handshake complete.")
                if (line == "readyok") Log.i(TAG, "Engine is ready.")
            }
            is EngineState.Analyzing, is EngineState.Searching -> {
                if (parts.first() == "info" && parts.contains("score")) {
                    parseInfoLine(parts)
                } else if (parts.first() == "bestmove") {
                    val bestMove = parts.getOrNull(1)
                    val ponder = parts.getOrNull(3)
                    _analysisFlow.update { it.copy(bestMove = bestMove) }
                    if (_state.value is EngineState.Searching) {
                        _state.value = EngineState.Idle
                    } else if (showThreat && bestMove != null) {
                        sendCommand("position move $bestMove")
                        sendCommand("go depth 1")
                    }
                }
            }
        }
    }

    private fun parseInfoLine(parts: List<String>) {
        try {
            // Parse depth, multipv, and score from the UCI string parts
            val depthIndex = parts.indexOf("depth")
            val depth = if (depthIndex != -1) parts[depthIndex + 1].toInt() else _analysisFlow.value.depth
            val multipvIndex = parts.indexOf("multipv")
            val lineId = if (multipvIndex != -1) parts[multipvIndex + 1].toInt() else 1
            val scoreTypeIndex = parts.indexOf("score")
            val score = when (parts[scoreTypeIndex + 1]) {
                "cp" -> "%.2f".format(parts[scoreTypeIndex + 2].toFloat() / 100)
                "mate" -> "M${parts[scoreTypeIndex + 2]}"
                else -> "N/A"
            }

            val movesIndex = parts.indexOf("pv")
            val uciMoves = if (movesIndex != -1) parts.subList(movesIndex + 1, parts.size) else emptyList()

            // --- LOGGING & CONVERSION ---
            Log.d(TAG, "parseInfoLine: Extracted UCI moves: ${uciMoves.joinToString(" ")}")
            val sanMoves = EngineSanConverter.convertUciToSan(currentFenForAnalysis, uciMoves)
            Log.d(TAG, "parseInfoLine: Converter returned SAN moves: ${sanMoves.joinToString(" ")}")
            // -----------------------------

            val threat = if (showThreat && lineId == 1 && uciMoves.isNotEmpty()) {
                _analysisFlow.value.lines.find { it.id == 1 }?.threat
            } else {
                null
            }

            val newLine = AnalysisLine(id = lineId, score = score, moves = sanMoves, threat = threat)

            _analysisFlow.update { currentAnalysis ->
                val existingLines = currentAnalysis.lines.toMutableList()
                val existingLineIndex = existingLines.indexOfFirst { it.id == lineId }

                if (existingLineIndex != -1) {
                    existingLines[existingLineIndex] = newLine
                } else {
                    existingLines.add(newLine)
                }
                currentAnalysis.copy(depth = depth, lines = existingLines.sortedBy { it.id })
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse info line: $parts", e)
        }
    }

    fun setEngineOptions(lines: Int, threats: Boolean = false) {
        showThreat = threats
        sendCommand("setoption name MultiPV value $lines")
    }

    private var analysisJob: Job? = null

    fun startAnalysis(fen: String, depth: Int) {
        analysisJob?.cancel() // Cancel any previous restart job
        analysisJob = scope.launch {
            _analysisFlow.value = EngineAnalysis()
            sendCommand("stop")
            delay(100)
            sendCommand("ucinewgame")

            _state.value = EngineState.Analyzing
            currentFenForAnalysis = fen
            sendCommand("position fen $fen")
            sendCommand("go depth $depth")

            Log.i(TAG, "Started analysis for FEN: $fen")
        }
    }

    fun clearAnalysis() {
        _analysisFlow.value = EngineAnalysis()
    }

    fun stopAnalysis() {
        analysisJob?.cancel()
        sendCommand("stop")
        _state.value = EngineState.Idle
        Log.i(TAG, "Stopped analysis.")
    }

    fun searchBestMove(initialFen: String, moves: List<String>, depth: Int) {
        if (_state.value != EngineState.Idle) return
        _state.value = EngineState.Searching(moves)
        _analysisFlow.value = EngineAnalysis()

        val positionCommand = when {
            initialFen == "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1" && moves.isNotEmpty() ->
                "position startpos moves ${moves.joinToString(" ")}"
            moves.isNotEmpty() -> "position fen $initialFen moves ${moves.joinToString(" ")}"
            else -> "position fen $initialFen"
        }
        sendCommand(positionCommand)
        sendCommand("go depth $depth")
        Log.i(TAG, "Searching for best move with depth $depth.")
    }

    private fun sendCommand(command: String) {
        Log.d(TAG, "UCI ---> $command")
        uciEngine.sendCommand(command)
    }

    fun shutdown() {
        parsingJob?.cancel()
        analysisJob?.cancel()
        uciEngine.shutdown()
        Log.i(TAG, "Engine wrapper shut down.")
    }
}

