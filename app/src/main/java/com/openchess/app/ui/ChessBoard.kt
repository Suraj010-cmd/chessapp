package com.openchess.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.openchess.app.data.UiSettings
import com.openchess.app.util.BoardColors
import com.openchess.app.util.BoardThemes
import com.openchess.vm.GameState
import com.openchess.vm.Move
import com.openchess.vm.Piece
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun ChessBoard(
    gameState: GameState,
    boardFlipped: Boolean,
    settings: UiSettings,
    haptic: HapticFeedback,
    onMove: (Move) -> Unit,
    getValidMoves: (String) -> Set<String>,
    bestMove: String? = null,
    showBestMoveArrow: Boolean = false
) {
    var selectedSquare by remember { mutableStateOf<String?>(null) }
    var validMoves by remember { mutableStateOf(setOf<String>()) }
    var draggedPiece by remember { mutableStateOf<Piece?>(null) }
    var dragStartSquare by remember { mutableStateOf<String?>(null) }
    var dragPosition by remember { mutableStateOf(Offset.Zero) }
    var showPromotionDialog by remember { mutableStateOf(false) }
    var promotionMove by remember { mutableStateOf<Move?>(null) }

    val animatedPieceOffsets = remember { mutableStateMapOf<String, Animatable<Offset, *>>() }
    val coroutineScope = rememberCoroutineScope()


    LaunchedEffect(gameState.fen) {
        selectedSquare = null
        validMoves = emptySet()
    }

    val currentTheme = BoardThemes.getTheme(settings.theme)

    fun handleMoveAttempt(from: String, to: String) {
        val piece = gameState.boardMap[from]
        val promotionRank = if (piece?.color == 'w') '8' else '1'
        if (piece?.type == 'P' && to.endsWith(promotionRank)) {
            promotionMove = Move(from, to)
            showPromotionDialog = true
        } else {
            onMove(Move(from, to))
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        selectedSquare = null
        validMoves = emptySet()
    }

    if (showPromotionDialog && promotionMove != null) {
        PromotionDialog(
            pieceColor = gameState.turn,
            onPieceSelected = { promotionChar ->
                onMove(promotionMove!!.copy(promotion = promotionChar))
                showPromotionDialog = false
                promotionMove = null
            },
            onDismiss = {
                showPromotionDialog = false
                promotionMove = null
            }
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
    ) {
        val density = LocalDensity.current
        val squareSizeDp = this.maxWidth / 8
        val squareSizePx = with(density) { squareSizeDp.toPx() }

        BoardSquares(gameState, selectedSquare, currentTheme, boardFlipped, settings)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(gameState) {
                    detectTapGestures { offset ->
                        if (gameState.isGameOver || squareSizePx <= 0f) return@detectTapGestures
                        val tappedSquare = offsetToSquare(offset, squareSizePx, boardFlipped)
                        val pieceOnSquare = gameState.boardMap[tappedSquare]

                        if (draggedPiece != null) return@detectTapGestures

                        if (selectedSquare == null) {
                            if (pieceOnSquare?.color == gameState.turn) {
                                selectedSquare = tappedSquare
                                validMoves = getValidMoves(tappedSquare)
                            }
                        } else {
                            if (tappedSquare in validMoves) {
                                handleMoveAttempt(selectedSquare!!, tappedSquare)
                            } else if (pieceOnSquare?.color == gameState.turn) {
                                selectedSquare = tappedSquare
                                validMoves = getValidMoves(tappedSquare)
                            } else {
                                selectedSquare = null
                                validMoves = emptySet()
                            }
                        }
                    }

                    detectDragGestures(
                        onDragStart = { offset ->
                            if (gameState.isGameOver) return@detectDragGestures
                            val fromSquare = offsetToSquare(offset, squareSizePx, boardFlipped)
                            val piece = gameState.boardMap[fromSquare]
                            if (piece?.color == gameState.turn) {
                                draggedPiece = piece
                                dragStartSquare = fromSquare
                                dragPosition = offset
                                selectedSquare = fromSquare
                                validMoves = getValidMoves(fromSquare)
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                        onDrag = { change, dragAmount ->
                            if (draggedPiece != null) {
                                change.consume()
                                dragPosition += dragAmount
                            }
                        },
                        onDragEnd = {
                            if (dragStartSquare != null) {
                                val toSquare = offsetToSquare(dragPosition, squareSizePx, boardFlipped)
                                if (toSquare in validMoves) {
                                    handleMoveAttempt(dragStartSquare!!, toSquare)
                                }
                            }
                            selectedSquare = null
                            validMoves = emptySet()
                            draggedPiece = null
                            dragStartSquare = null
                        },
                        onDragCancel = {
                            draggedPiece = null
                            dragStartSquare = null
                            selectedSquare = null
                            validMoves = emptySet()
                        }
                    )
                }
        ) {
            if (showBestMoveArrow && !bestMove.isNullOrBlank() && bestMove.length >= 4) {
                val from = bestMove.substring(0, 2)
                val to = bestMove.substring(2, 4)
                BestMoveArrow(
                    fromSquare = from,
                    toSquare = to,
                    squareSizePx = squareSizePx,
                    boardFlipped = boardFlipped,
                    color = Color(0xBF3366CC) // A nice semi-transparent blue
                )
            }

            // --- Animate Piece Positions ---
            gameState.boardMap.forEach { (square, piece) ->
                if (piece != null && square != dragStartSquare) {
                    val (file, rank) = squareToFileAndRank(square)
                    val displayRank = if (boardFlipped) rank else 7 - rank
                    val displayFile = if (boardFlipped) 7 - file else file
                    val targetOffset = Offset(displayFile * squareSizePx, displayRank * squareSizePx)

                    val animatable = animatedPieceOffsets.getOrPut(square) {
                        Animatable(targetOffset, Offset.VectorConverter) // <<<--- FIX #1
                    }

                    LaunchedEffect(square, gameState.fen) { // <<<--- FIX #2: Keyed more robustly
                        if (animatable.value != targetOffset) {
                            coroutineScope.launch {
                                animatable.animateTo(targetOffset, animationSpec = tween(150))
                            }
                        }
                    }


                    PieceImage(
                        piece = piece,
                        modifier = Modifier
                            .size(squareSizeDp)
                            .offset {
                                IntOffset(
                                    animatable.value.x.roundToInt(),
                                    animatable.value.y.roundToInt()
                                )
                            }
                    )
                }
            }

            validMoves.forEach { square ->
                val (file, rank) = squareToFileAndRank(square)
                val displayRank = if (boardFlipped) rank else 7 - rank
                val displayFile = if (boardFlipped) 7 - file else file

                ValidMoveIndicator(
                    modifier = Modifier
                        .size(squareSizeDp)
                        .offset {
                            IntOffset(
                                (displayFile * squareSizePx).roundToInt(),
                                (displayRank * squareSizePx).roundToInt()
                            )
                        },
                    color = currentTheme.validMoveIndicator
                )
            }
            draggedPiece?.let { piece ->
                PieceImage(
                    piece = piece,
                    modifier = Modifier
                        .zIndex(1f)
                        .size(squareSizeDp)
                        .offset {
                            IntOffset(
                                (dragPosition.x - squareSizePx / 2).roundToInt(),
                                (dragPosition.y - squareSizePx / 2).roundToInt()
                            )
                        }
                )
            }
        }
    }
}

@Composable
private fun BestMoveArrow(
    fromSquare: String,
    toSquare: String,
    squareSizePx: Float,
    boardFlipped: Boolean,
    color: Color
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val (fromFile, fromRank) = squareToFileAndRank(fromSquare)
        val (toFile, toRank) = squareToFileAndRank(toSquare)

        val displayFromRank = if (boardFlipped) fromRank else 7 - fromRank
        val displayFromFile = if (boardFlipped) 7 - fromFile else fromFile
        val displayToRank = if (boardFlipped) toRank else 7 - toRank
        val displayToFile = if (boardFlipped) 7 - toFile else toFile

        val start = Offset(
            (displayFromFile * squareSizePx) + squareSizePx / 2,
            (displayFromRank * squareSizePx) + squareSizePx / 2
        )
        val end = Offset(
            (displayToFile * squareSizePx) + squareSizePx / 2,
            (displayToRank * squareSizePx) + squareSizePx / 2
        )

        val arrowVector = end - start
        val angle = atan2(arrowVector.y, arrowVector.x)
        val length = hypot(arrowVector.x, arrowVector.y)

        val shaftWidth = squareSizePx * 0.19f
        val headLength = squareSizePx * 0.60f
        val headWidth = shaftWidth * 2.8f

        // Draw everything in one rotated coordinate system
        withTransform({
            rotate(
                degrees = Math.toDegrees(angle.toDouble()).toFloat(),
                pivot = start
            )
        }) {
            // Shaft
            drawRoundRect(
                color = color.copy(alpha = 0.35f),
                topLeft = Offset(start.x, start.y - shaftWidth / 2),
                size = Size(length - headLength + 5f, shaftWidth),
                cornerRadius = CornerRadius(0f)
            )

            // Arrowhead (triangle)
            val headStartX = start.x + length - headLength
            val path = Path().apply {
                moveTo(start.x + length, start.y)
                lineTo(headStartX, start.y - headWidth / 2)
                lineTo(headStartX, start.y + headWidth / 2)
                close()
            }
            drawPath(path = path, color = color.copy(alpha = 0.55f))
        }
    }
}


@Composable
private fun BoardSquares(
    gameState: GameState,
    selectedSquare: String?,
    theme: BoardColors,
    boardFlipped: Boolean,
    settings: UiSettings
) {
    var whiteKingSquare: String? = null
    var blackKingSquare: String? = null
    if (gameState.isGameOver) {
        gameState.boardMap.forEach { (square, piece) ->
            if (piece?.type == 'K') {
                if (piece.color == 'w') whiteKingSquare = square
                else blackKingSquare = square
            }
        }
    }

    val ranks = if (boardFlipped) 1..8 else 8 downTo 1
    val files = "abcdefgh"

    Column(modifier = Modifier.fillMaxSize()) {
        for (rank in ranks) {
            Row(modifier = Modifier.weight(1f)) {
                for (file in (if (boardFlipped) files.reversed() else files)) {
                    val square = "$file$rank"
                    val isLight = (file.code - 'a'.code + rank) % 2 != 0
                    val squareColor = when {
                        gameState.isStalemate && (square == whiteKingSquare || square == blackKingSquare) -> theme.stalemateKing
                        gameState.isCheckmate && square == (if (gameState.turn == 'w') blackKingSquare else whiteKingSquare) -> theme.winnerKing
                        gameState.isCheckmate && square == (if (gameState.turn == 'w') whiteKingSquare else blackKingSquare) -> theme.loserKing
                        square == selectedSquare -> theme.selectedSquare
                        square == gameState.lastMove?.from || square == gameState.lastMove?.to -> theme.lastMoveHighlight
                        else -> if (isLight) theme.lightSquare else theme.darkSquare
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(squareColor)
                    ) {
                        if (settings.showBoardCoordinates) {
                            val coordinateColor = if (isLight) theme.darkSquare else theme.lightSquare
                            if (file == 'a') {
                                Text(
                                    text = rank.toString(),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(start = 1.dp, top = 1.dp),
                                    color = coordinateColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (rank == 1) {
                                Text(
                                    text = file.toString(),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(start = 1.dp, top = 1.dp),
                                    color = coordinateColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun PieceImage(piece: Piece, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(id = pieceToDrawableRes(piece)),
        contentDescription = "Chess piece ${piece.type}",
        modifier = modifier
    )
}

@Composable
fun PromotionDialog(pieceColor: Char, onPieceSelected: (Char) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Promote Pawn") },
        text = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                listOf('Q', 'R', 'B', 'N').forEach { pieceType ->
                    PieceImage(
                        piece = Piece(type = pieceType, color = pieceColor),
                        modifier = Modifier
                            .size(48.dp)
                            .clickable { onPieceSelected(pieceType) }
                    )
                }
            }
        },
        confirmButton = {}
    )
}

@Composable
fun ValidMoveIndicator(modifier: Modifier = Modifier, color: Color) {
    Box(modifier = modifier.padding(4.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxSize(0.3f)
                .background(color, shape = CircleShape)
        )
    }
}

private fun offsetToSquare(offset: Offset, squareSize: Float, boardFlipped: Boolean): String {
    if (squareSize <= 0f) return ""
    val fileIndex = (offset.x / squareSize).toInt().coerceIn(0, 7)
    val rankIndex = (offset.y / squareSize).toInt().coerceIn(0, 7)

    val file = if (boardFlipped) "hgfedcba"[fileIndex] else "abcdefgh"[fileIndex]
    val rank = if (boardFlipped) rankIndex + 1 else 8 - rankIndex
    return "$file$rank"
}

private fun squareToFileAndRank(square: String): Pair<Int, Int> {
    val fileIndex = "abcdefgh".indexOf(square[0])
    val rankIndex = square[1].digitToInt() - 1
    return fileIndex to rankIndex
}

