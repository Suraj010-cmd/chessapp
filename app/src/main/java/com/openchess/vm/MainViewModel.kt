package com.openchess.vm

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece as ChessLibPiece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move as ChessLibMove
import com.github.bhlangonijr.chesslib.pgn.PgnHolder
import com.openchess.app.data.Opening
import com.openchess.app.data.OpeningPersistence
import com.openchess.app.data.SavedGame
import com.openchess.app.data.SavedGamePersistence
import com.openchess.app.util.Sfx
import com.openchess.engine.EngineAnalysis
import com.openchess.engine.EngineState
import com.openchess.engine.EngineWrapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.abs


// --- Domain Data Classes ---
data class Move(val from: String, val to: String, val promotion: Char? = null)
data class Piece(val type: Char, val color: Char)
typealias BoardMap = Map<String, Piece?>

data class Puzzle(
    val fen: String,
    val solution: List<String>,
    val prompt: String
)

data class PlayerState(
    val capturedPieces: List<Piece> = emptyList(),
    val materialAdvantage: Int = 0
)

data class GameState(
    val boardMap: BoardMap = emptyMap(),
    val turn: Char = 'w',
    val fen: String = "",
    val pgn: String = "",
    val isCheckmate: Boolean = false,
    val isStalemate: Boolean = false,
    val lastMove: Move? = null,
    val whitePlayerState: PlayerState = PlayerState(),
    val blackPlayerState: PlayerState = PlayerState(),
    val moveHistory: List<String> = emptyList(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false
) {
    val isGameOver: Boolean = isCheckmate || isStalemate
}

sealed class UiEvent {
    data class MoveMade(val move: Move) : UiEvent()
    data class Info(val message: String) : UiEvent()
    data class Error(val message: String, val exception: Throwable? = null) : UiEvent()
}

enum class BoardContext {
    PLAY, ANALYZE, PUZZLE
}

// Helper data class for returning multiple values from material calculation
private data class MaterialCalculationResult(
    val whiteCaptured: List<Piece>,
    val blackCaptured: List<Piece>,
    val whiteMaterial: Int,
    val blackMaterial: Int
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    val engine = EngineWrapper(viewModelScope, application)
    private var computerSide: Side? = null
    private var computerStrength = 15 // Default strength (depth)

    private val boards = mapOf(
        BoardContext.PLAY to Board(),
        BoardContext.ANALYZE to Board(),
        BoardContext.PUZZLE to Board()
    )
    private val moveStacks = mapOf(
        BoardContext.PLAY to mutableListOf<ChessLibMove>(),
        BoardContext.ANALYZE to mutableListOf<ChessLibMove>(),
        BoardContext.PUZZLE to mutableListOf<ChessLibMove>()
    )
    private val redoStacks = mapOf(
        BoardContext.PLAY to mutableListOf<ChessLibMove>(),
        BoardContext.ANALYZE to mutableListOf<ChessLibMove>(),
        BoardContext.PUZZLE to mutableListOf<ChessLibMove>()
    )
    private val initialFens = mutableMapOf<BoardContext, String>()

    private val _playGameState = MutableStateFlow(GameState(fen = STARTING_FEN))
    val playGameState: StateFlow<GameState> = _playGameState.asStateFlow()

    private val _analyzeGameState = MutableStateFlow(GameState(fen = STARTING_FEN))
    val analyzeGameState: StateFlow<GameState> = _analyzeGameState.asStateFlow()

    private val _puzzleGameState = MutableStateFlow(GameState(fen = STARTING_FEN))
    val puzzleGameState: StateFlow<GameState> = _puzzleGameState.asStateFlow()

    private val _uiEvents = MutableSharedFlow<UiEvent>(
        replay = 0, extraBufferCapacity = 8, onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val uiEvents: SharedFlow<UiEvent> = _uiEvents.asSharedFlow()

    val engineAnalysis: StateFlow<EngineAnalysis> = engine.analysisFlow
    val engineState: StateFlow<EngineState> = engine.state

    private val _openings = MutableStateFlow<List<Opening>>(emptyList())
    val openings: StateFlow<List<Opening>> = _openings.asStateFlow()

    private val _savedGames = MutableStateFlow<List<SavedGame>>(emptyList())
    val savedGames: StateFlow<List<SavedGame>> = _savedGames.asStateFlow()


    private val _currentPuzzle = MutableStateFlow<Puzzle?>(null)
    val currentPuzzle: StateFlow<Puzzle?> = _currentPuzzle.asStateFlow()
    private var puzzleSolutionProgress = 0
    private val puzzles = listOf(
        Puzzle("r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3", listOf("f3e5"), "White to play the best move"),
        Puzzle("rnbq1rk1/ppp2ppp/3p1n2/2b1p3/2B1P3/3P1N2/PPP2PPP/RNBQ1RK1 w - - 0 6", listOf("c4f7"), "White to win material"),
        Puzzle("4k3/8/8/8/8/8/4p3/4K3 w - - 0 1", listOf("e1e2"), "White to move and draw")
    )

    private val _openingName = MutableStateFlow("")
    val openingName: StateFlow<String> = _openingName.asStateFlow()


    init {
        resetGame(BoardContext.PLAY)
        resetGame(BoardContext.ANALYZE)
        initializeEngine()
        loadOpenings()
        loadSavedGames()
        loadNextPuzzle()
    }

    private fun initializeEngine() {
        viewModelScope.launch {
            engine.analysisFlow.collect { analysis ->
                analysis.bestMove?.let { bestMove ->
                    if (computerSide != null && playGameState.value.turn == computerSide?.toChar()) {
                        val from = bestMove.substring(0, 2)
                        val to = bestMove.substring(2, 4)
                        val promotion = if (bestMove.length > 4) bestMove[4].uppercaseChar() else null
                        makeLocalMove(Move(from, to, promotion), BoardContext.PLAY)
                    }
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        engine.shutdown()
    }

    fun toggleAnalysis(context: BoardContext, depth: Int, lines: Int) {
        engine.setEngineOptions(lines)
        if (engine.state.value is EngineState.Analyzing) {
            engine.stopAnalysis()
            emitInfo("Engine analysis stopped.")
        } else {
            val board = boards[context] ?: return
            engine.startAnalysis(board.fen, depth)
            emitInfo("Engine analysis started.")
        }
    }

    fun startComputerGame(playerSide: Side, strength: Int) {
        resetGame(BoardContext.PLAY)
        computerSide = playerSide.flip()
        computerStrength = strength
        emitInfo("New game vs. Computer (Level $strength). You are ${playerSide.name}.")
        if (computerSide == Side.WHITE) {
            requestEngineMove()
        }
    }

    private fun requestEngineMove() {
        if (computerSide == null) return
        val board = boards[BoardContext.PLAY] ?: return
        if (board.isMated || board.isStaleMate) return

        val moves = moveStacks[BoardContext.PLAY]?.map { it.toString() } ?: emptyList()
        val initialFen = initialFens[BoardContext.PLAY] ?: STARTING_FEN

        engine.searchBestMove(initialFen, moves, depth = computerStrength)
    }

    fun resetGame(context: BoardContext) {
        val board = boards[context] ?: return
        board.loadFromFen(STARTING_FEN)
        moveStacks[context]?.clear()
        redoStacks[context]?.clear()
        initialFens[context] = STARTING_FEN
        updateGameState(context)
        if (context == BoardContext.PLAY) {
            computerSide = null
            emitInfo("Game reset")
            Sfx.playSound(Sfx.Sound.GAME_START)
        }
    }

    fun makeLocalMove(move: Move, context: BoardContext) {
        val board = boards[context] ?: return
        viewModelScope.launch {
            try {
                val fromSq = Square.valueOf(move.from.uppercase())
                val toSq = Square.valueOf(move.to.uppercase())
                val promotionPieceType = move.promotion?.let {
                    when (it.uppercaseChar()) {
                        'Q' -> PieceType.QUEEN; 'R' -> PieceType.ROOK
                        'B' -> PieceType.BISHOP; 'N' -> PieceType.KNIGHT
                        else -> null
                    }
                }
                val matchedMove = board.legalMoves().find { libMove ->
                    libMove.from == fromSq && libMove.to == toSq && (promotionPieceType == null || libMove.promotion?.pieceType == promotionPieceType)
                }

                if (matchedMove != null) {
                    val boardBefore = Board().apply { loadFromFen(board.fen) }
                    val isCapture = boardBefore.getPiece(toSq) != ChessLibPiece.NONE

                    board.doMove(matchedMove, true)
                    moveStacks[context]?.add(matchedMove)
                    // If we make a move while browsed back in history, clear the redo stack (create new variation)
                    redoStacks[context]?.clear()

                    if (context == BoardContext.PLAY) {
                        val isComputerMove = computerSide != null && board.sideToMove == computerSide!!.flip()
                        val sound = when {
                            board.isMated -> Sfx.Sound.GAME_END
                            board.isStaleMate -> Sfx.Sound.GAME_DRAW
                            board.isKingAttacked -> Sfx.Sound.MOVE_CHECK
                            isCastle(matchedMove, boardBefore) -> Sfx.Sound.CASTLE
                            isCapture -> Sfx.Sound.CAPTURE
                            move.promotion != null -> Sfx.Sound.PROMOTE
                            isComputerMove -> Sfx.Sound.MOVE_OPPONENT
                            else -> Sfx.Sound.MOVE_SELF
                        }
                        Sfx.playSound(sound)
                    }

                    updateGameState(context, lastMove = move)
                    _uiEvents.emit(UiEvent.MoveMade(move))

                    if (context == BoardContext.ANALYZE) {
                        engine.clearAnalysis()
                    }

                    if (context == BoardContext.PLAY && computerSide != null && board.sideToMove == computerSide) {
                        requestEngineMove()
                    }

                } else {
                    emitInfo("Illegal move attempted: ${move.from}-${move.to}")
                    if (context == BoardContext.PLAY) Sfx.playSound(Sfx.Sound.ILLEGAL)
                }
            } catch (e: Exception) {
                emitError("Failed to make move", e)
            }
        }
    }

    fun undoMove(context: BoardContext) {
        val board = boards[context] ?: return
        val moveStack = moveStacks[context] ?: return

        if (moveStack.isEmpty()) return
        board.undoMove()
        val popped = moveStack.removeAt(moveStack.lastIndex)
        redoStacks[context]?.add(popped)
        updateGameState(context)
        if (context == BoardContext.PLAY) Sfx.playSound(Sfx.Sound.UNDO)
    }

    fun redoMove(context: BoardContext) {
        val board = boards[context] ?: return
        val redoStack = redoStacks[context] ?: return

        if (redoStack.isEmpty()) return
        val redoMove = redoStack.removeAt(redoStack.lastIndex)
        board.doMove(redoMove, true)
        moveStacks[context]?.add(redoMove)
        updateGameState(context)
    }

    fun goToMove(ply: Int, context: BoardContext) {
        viewModelScope.launch {
            val board = boards[context] ?: return@launch
            val moveStack = moveStacks[context] ?: return@launch
            val redoStack = redoStacks[context] ?: return@launch
            val currentPly = moveStack.size

            if (ply == currentPly) return@launch

            if (ply < currentPly) {
                val movesToUndo = currentPly - ply
                repeat(movesToUndo) {
                    if (moveStack.isNotEmpty()) {
                        board.undoMove()
                        redoStack.add(moveStack.removeAt(moveStack.lastIndex))
                    }
                }
            } else { // ply > currentPly
                val movesToRedo = ply - currentPly
                repeat(movesToRedo) {
                    if (redoStack.isNotEmpty()) {
                        val move = redoStack.removeAt(redoStack.lastIndex)
                        board.doMove(move)
                        moveStack.add(move)
                    }
                }
            }
            updateGameState(context)
        }
    }

    fun goToFirstMove(context: BoardContext) {
        goToMove(0, context)
    }

    fun goToLastMove(context: BoardContext) {
        val totalMoves = (moveStacks[context]?.size ?: 0) + (redoStacks[context]?.size ?: 0)
        goToMove(totalMoves, context)
    }

    fun loadPgn(pgn: String, context: BoardContext) {
        val board = boards[context] ?: return
        val moveStack = moveStacks[context] ?: return
        viewModelScope.launch {
            try {
                val pgnHolder = PgnHolder("NO_PATH").apply { loadPgn(pgn) }
                val game = pgnHolder.games.firstOrNull() ?: return@launch
                game.loadMoveText()

                val startFen = game.fen ?: STARTING_FEN
                board.loadFromFen(startFen)
                moveStack.clear()
                redoStacks[context]?.clear()

                game.halfMoves.forEach {
                    // Do not call doMove with true, as it clears the redo stack which we need
                    board.doMove(it)
                    moveStack.add(it)
                }
                initialFens[context] = startFen
                updateGameState(context)
                emitInfo("Loaded PGN successfully")
            } catch (e: Exception) {
                emitError("Failed to load PGN", e)
            }
        }
    }

    fun loadFen(fen: String, context: BoardContext) {
        val board = boards[context] ?: return
        try {
            board.loadFromFen(fen)
            moveStacks[context]?.clear()
            redoStacks[context]?.clear()
            initialFens[context] = fen
            updateGameState(context)
            emitInfo("Loaded FEN: $fen")
        } catch (e: Exception) {
            emitError("Invalid FEN string", e)
        }
    }

    fun getValidMoves(fromSquare: String, context: BoardContext): Set<String> {
        val board = boards[context] ?: return emptySet()
        return try {
            val square = Square.valueOf(fromSquare.uppercase())
            if (board.getPiece(square).pieceSide != board.sideToMove) emptySet()
            else board.legalMoves().filter { it.from == square }.map { it.to.toString().lowercase() }.toSet()
        } catch (e: IllegalArgumentException) {
            emptySet()
        }
    }

    fun loadNextPuzzle() {
        val nextPuzzle = puzzles.random()
        _currentPuzzle.value = nextPuzzle
        loadFen(nextPuzzle.fen, BoardContext.PUZZLE)
        puzzleSolutionProgress = 0
        emitInfo("New Puzzle Loaded: ${nextPuzzle.prompt}")
        Sfx.playSound(Sfx.Sound.EVENT_START)
    }

    fun makePuzzleMove(move: Move) {
        val puzzle = _currentPuzzle.value ?: return
        val expectedMove = puzzle.solution.getOrNull(puzzleSolutionProgress)
        val board = boards[BoardContext.PUZZLE] ?: return

        if (expectedMove == "${move.from}${move.to}") {
            makeLocalMove(move, BoardContext.PUZZLE)
            puzzleSolutionProgress++
            if (puzzleSolutionProgress >= puzzle.solution.size) {
                emitInfo("Puzzle solved!")
                Sfx.playSound(Sfx.Sound.PUZZLE_CORRECT)
            }
        } else {
            emitError("Incorrect move, try again!")
            Sfx.playSound(Sfx.Sound.PUZZLE_WRONG)
            board.loadFromFen(puzzle.fen)
            updateGameState(BoardContext.PUZZLE)
        }
    }

    // --- Data Persistence ---
    private fun loadOpenings() {
        viewModelScope.launch(Dispatchers.IO) {
            val initialOpenings = OpeningPersistence.loadInitialOpenings(getApplication())
            val userOpenings = OpeningPersistence.loadOpenings(getApplication())
            _openings.value = (initialOpenings + userOpenings).distinctBy { it.name }
        }
    }

    fun addOpening(opening: Opening) {
        val currentOpenings = _openings.value.filter { it.name != opening.name }
        _openings.value = currentOpenings + opening
        viewModelScope.launch(Dispatchers.IO) {
            OpeningPersistence.saveOpenings(getApplication(), _openings.value)
        }
    }

    private fun loadSavedGames() {
        viewModelScope.launch(Dispatchers.IO) {
            _savedGames.value = SavedGamePersistence.loadGames(getApplication())
        }
    }

    fun saveCurrentGame() {
        val gameState = _playGameState.value
        if (gameState.moveHistory.isEmpty()) {
            emitError("Cannot save an empty game.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val result = when {
                gameState.isCheckmate -> if (gameState.turn == 'b') "1-0" else "0-1"
                gameState.isStalemate -> "1/2-1/2"
                else -> "*"
            }
            val formatter = SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.getDefault())
            val newGame = SavedGame(
                id = System.currentTimeMillis(),
                date = formatter.format(Date()),
                result = result,
                pgn = gameState.pgn
            )
            SavedGamePersistence.addGame(getApplication(), newGame)
            loadSavedGames() // Refresh the list
            emitInfo("Game saved successfully.")
        }
    }

    fun deleteSavedGame(gameId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            SavedGamePersistence.deleteGame(getApplication(), gameId)
            loadSavedGames() // Refresh the list
        }
    }


    private fun getGameStateFlow(context: BoardContext): MutableStateFlow<GameState> {
        return when (context) {
            BoardContext.PLAY -> _playGameState
            BoardContext.ANALYZE -> _analyzeGameState
            BoardContext.PUZZLE -> _puzzleGameState
        }
    }

    private fun updateGameState(context: BoardContext, lastMove: Move? = null) {
        val board = boards[context] ?: return
        val stateFlow = getGameStateFlow(context)
        val newBoardMap = Square.values().filterNot { it == Square.NONE }.associate { sq ->
            val piece = board.getPiece(sq)
            sq.toString().lowercase() to if (piece != ChessLibPiece.NONE) piece.toDomainPiece() else null
        }
        val materialResult = calculateMaterial(newBoardMap.values.filterNotNull())
        val moveHistory = buildFullSanList(context)
        val pgn = generatePgn(context, moveHistory)

        checkOpening(context, pgn)

        stateFlow.value = GameState(
            boardMap = newBoardMap,
            turn = if (board.sideToMove == Side.WHITE) 'w' else 'b',
            fen = board.fen,
            pgn = pgn,
            isCheckmate = board.isMated,
            isStalemate = board.isStaleMate,
            lastMove = if (board.isMated || board.isStaleMate) null else lastMove,
            whitePlayerState = PlayerState(
                capturedPieces = materialResult.blackCaptured,
                materialAdvantage = (materialResult.whiteMaterial - materialResult.blackMaterial).coerceAtLeast(0)
            ),
            blackPlayerState = PlayerState(
                capturedPieces = materialResult.whiteCaptured,
                materialAdvantage = (materialResult.blackMaterial - materialResult.whiteMaterial).coerceAtLeast(0)
            ),
            moveHistory = moveHistory,
            canUndo = moveStacks[context]?.isNotEmpty() == true,
            canRedo = redoStacks[context]?.isNotEmpty() == true
        )
    }

    private fun generatePgn(context: BoardContext, sanList: List<String>): String {
        if (sanList.isEmpty()) return ""

        val initialFen = initialFens[context] ?: STARTING_FEN
        val tempBoard = Board()
        tempBoard.loadFromFen(initialFen)

        val pgnBuilder = StringBuilder()
        var currentSide = tempBoard.sideToMove
        var moveCounter = tempBoard.moveCounter

        sanList.forEach { san ->
            if (currentSide == Side.WHITE) {
                pgnBuilder.append("$moveCounter. ")
            } else if (pgnBuilder.isEmpty()) {
                pgnBuilder.append("$moveCounter... ")
            }

            pgnBuilder.append(san).append(" ")

            if (currentSide == Side.BLACK) {
                moveCounter++
            }
            currentSide = currentSide.flip()
        }

        return pgnBuilder.toString().trim()
    }

    private fun buildFullSanList(context: BoardContext): List<String> {
        val tag = "SanBuilder_ViewModel"
        val moveStack = moveStacks[context] ?: return emptyList()
        val redoStack = redoStacks[context] ?: return emptyList()

        // Combine moves from both stacks to get the full game history
        val allMoves = moveStack + redoStack.reversed()
        if (allMoves.isEmpty()) return emptyList()

        return try {
            val tempBoard = Board()
            val initialFen = initialFens[context] ?: STARTING_FEN
            tempBoard.loadFromFen(initialFen)

            val sanList = mutableListOf<String>()

            for (move in allMoves) {
                val san = SanGenerator.getSan(move, tempBoard)
                sanList.add(san)
                tempBoard.doMove(move)
            }
            sanList
        } catch (e: Exception) {
            Log.e(tag, "CRITICAL ERROR while building SAN list: ${e.message}", e)
            (moveStack + redoStack.reversed()).map { it.toString() }
        }
    }

    private fun normalizePgn(pgn: String): String {
        val moveNumberRegex = "\\d+\\.+\\s*".toRegex()
        return pgn.replace(moveNumberRegex, "")
            .trim()
            .replace(Regex("\\s+"), " ")
    }

    private fun checkOpening(context: BoardContext, pgn: String) {
        if (context == BoardContext.PLAY) {
            if (pgn.isBlank()) {
                _openingName.value = ""
                return
            }

            val normalizedGamePgn = normalizePgn(pgn)

            val matchedOpening = _openings.value
                .filter { opening ->
                    val normalizedOpeningPgn = normalizePgn(opening.pgn)
                    normalizedOpeningPgn.isNotEmpty() && normalizedGamePgn.startsWith(normalizedOpeningPgn)
                }
                .maxByOrNull { it.pgn.length }

            val moveCount = (moveStacks[BoardContext.PLAY]?.size ?: 0) + (redoStacks[BoardContext.PLAY]?.size ?: 0)
            _openingName.value = matchedOpening?.name ?: if (moveCount > 4) "Custom Variation" else ""
        }
    }


    private fun calculateMaterial(currentPieces: List<Piece>): MaterialCalculationResult {
        val pieceValues = mapOf('P' to 1, 'N' to 3, 'B' to 3, 'R' to 5, 'Q' to 9)

        val initialPieceCount = mapOf(
            Piece('P', 'w') to 8, Piece('N', 'w') to 2, Piece('B', 'w') to 2, Piece('R', 'w') to 2, Piece('Q', 'w') to 1,
            Piece('P', 'b') to 8, Piece('N', 'b') to 2, Piece('B', 'b') to 2, Piece('R', 'b') to 2, Piece('Q', 'b') to 1
        )
        val currentPieceCount = currentPieces.groupingBy { it }.eachCount()
        val whiteCaptured = mutableListOf<Piece>()
        val blackCaptured = mutableListOf<Piece>()

        initialPieceCount.forEach { (piece, initialCount) ->
            val capturedCount = initialCount - (currentPieceCount[piece] ?: 0)
            if (capturedCount > 0) {
                repeat(capturedCount) {
                    if (piece.color == 'w') blackCaptured.add(piece) else whiteCaptured.add(piece)
                }
            }
        }

        val whiteMaterial = currentPieces.filter { it.color == 'w' }.sumOf { pieceValues[it.type] ?: 0 }
        val blackMaterial = currentPieces.filter { it.color == 'b' }.sumOf { pieceValues[it.type] ?: 0 }

        return MaterialCalculationResult(whiteCaptured, blackCaptured, whiteMaterial, blackMaterial)
    }

    private fun isCastle(move: ChessLibMove, board: Board): Boolean {
        return board.getPiece(move.from).pieceType == PieceType.KING &&
                abs(move.from.file.ordinal - move.to.file.ordinal) == 2
    }

    private fun ChessLibPiece.toDomainPiece(): Piece {
        val type = when (this.pieceType) {
            PieceType.PAWN -> 'P'; PieceType.KNIGHT -> 'N'; PieceType.BISHOP -> 'B'
            PieceType.ROOK -> 'R'; PieceType.QUEEN -> 'Q'; PieceType.KING -> 'K'
            else -> '?'
        }
        return Piece(type, if (this.pieceSide == Side.WHITE) 'w' else 'b')
    }

    private fun Side.toChar() = if (this == Side.WHITE) 'w' else 'b'

    private fun emitInfo(msg: String) {
        viewModelScope.launch { _uiEvents.emit(UiEvent.Info(msg)) }
    }

    private fun emitError(msg: String, cause: Throwable? = null) {
        viewModelScope.launch { _uiEvents.emit(UiEvent.Error(msg, cause)) }
    }

    companion object {
        private const val STARTING_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
    }
}

