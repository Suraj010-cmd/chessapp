package com.openchess.vm

import android.util.Log
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.move.Move as ChessLibMove

/**
 * A self-contained, in-house utility for generating Standard Algebraic Notation (SAN).
 */
object SanGenerator {

    private const val TAG = "SanGenerator"

    private fun isCastleMove(move: ChessLibMove, board: Board): Boolean {
        val piece = board.getPiece(move.from)
        return piece.pieceType == PieceType.KING && kotlin.math.abs(move.from.file.ordinal - move.to.file.ordinal) == 2
    }

    private fun isCaptureMove(move: ChessLibMove, board: Board): Boolean {
        if (board.getPiece(move.to) != Piece.NONE) {
            return true
        }
        val piece = board.getPiece(move.from)
        return piece.pieceType == PieceType.PAWN && move.from.file != move.to.file
    }

    fun getSan(move: ChessLibMove, board: Board): String {
        Log.d(TAG, "--- Generating SAN for move: ${move} on FEN: ${board.fen} ---")

        if (isCastleMove(move, board)) {
            val san = if (move.to.file.ordinal > move.from.file.ordinal) "O-O" else "O-O-O"
            Log.d(TAG, "=> Detected castle move. Final SAN: $san")
            return san
        }

        val piece = board.getPiece(move.from)
        val san = StringBuilder()
        val isCapture = isCaptureMove(move, board)

        Log.d(TAG, "Piece: ${piece.pieceType}, IsCapture: $isCapture")

        if (piece.pieceType == PieceType.PAWN) {
            if (isCapture) {
                // **FIX #2:** Get the last character of the enum name (e.g., 'e' from "FILE_E").
                val file = move.from.file.name.last().lowercaseChar()
                san.append(file)
                Log.d(TAG, "Pawn capture. Appending file: '$file'")
            }
        } else {
            // **FIX #1:** Use a 'when' statement for correct piece characters.
            val pieceChar = when (piece.pieceType) {
                PieceType.KNIGHT -> 'N'
                PieceType.BISHOP -> 'B'
                PieceType.ROOK -> 'R'
                PieceType.QUEEN -> 'Q'
                PieceType.KING -> 'K'
                else -> '?' // Should not happen
            }
            san.append(pieceChar)
            Log.d(TAG, "Piece move. Appending char: '$pieceChar'")

            val ambiguousMovers = board.legalMoves().filter {
                it.to == move.to && board.getPiece(it.from) == piece && it.from != move.from
            }

            if (ambiguousMovers.isNotEmpty()) {
                Log.w(TAG, "Ambiguity detected! Other movers: ${ambiguousMovers.joinToString()}")
                val onSameFile = ambiguousMovers.any { it.from.file == move.from.file }
                val onSameRank = ambiguousMovers.any { it.from.rank == move.from.rank }

                if (!onSameFile) {
                    // **FIX #2:** Use .name().last() here as well.
                    val file = move.from.file.name.last().lowercaseChar()
                    san.append(file)
                    Log.d(TAG, "Disambiguating with file: '$file'")
                } else if (!onSameRank) {
                    // **FIX #2:** Use .name().last() here as well.
                    val rank = move.from.rank.name.last()
                    san.append(rank)
                    Log.d(TAG, "Disambiguating with rank: '$rank'")
                } else {
                    val fromSq = move.from.toString().lowercase()
                    san.append(fromSq)
                    Log.d(TAG, "Disambiguating with full square: '$fromSq'")
                }
            }
        }

        if (isCapture) {
            san.append('x')
            Log.d(TAG, "Appending capture 'x'")
        }

        val dest = move.to.toString().lowercase()
        san.append(dest)
        Log.d(TAG, "Appending destination: '$dest'")

        move.promotion?.pieceType?.let { promotionPieceType ->
            val promoChar = when (promotionPieceType) {
                PieceType.QUEEN -> 'Q'
                PieceType.ROOK -> 'R'
                PieceType.BISHOP -> 'B'
                PieceType.KNIGHT -> 'N'
                else -> '?'
            }
            san.append('=').append(promoChar)
            Log.d(TAG, "Appending promotion: '=$promoChar'")
        }

        val boardAfterMove = board.clone()
        boardAfterMove.doMove(move)

        if (boardAfterMove.isMated) {
            san.append('#')
            Log.d(TAG, "Appending checkmate '#'")
        } else if (boardAfterMove.isKingAttacked) {
            san.append('+')
            Log.d(TAG, "Appending check '+'")
        }

        val finalSan = san.toString()
        Log.d(TAG, "--- Final SAN: '$finalSan' ---")
        return finalSan
    }
}