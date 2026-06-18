package com.openchess.vm

import android.util.Log
import com.github.bhlangonijr.chesslib.Board

object EngineSanConverter {

    private const val TAG = "EngineSanConverter"

    fun convertUciToSan(fen: String, uciMoves: List<String>): List<String> {
        if (uciMoves.isEmpty()) {
            return emptyList()
        }

        Log.d(TAG, "--- Starting conversion for FEN: $fen ---")
        Log.d(TAG, "Input UCI moves: ${uciMoves.joinToString(" ")}")

        return try {
            val tempBoard = Board()
            tempBoard.loadFromFen(fen)
            val sanMoves = mutableListOf<String>()

            for (uciMove in uciMoves) {
                // Find the correct Move object from the list of legal moves.
                val legalMove = tempBoard.legalMoves().find { it.toString() == uciMove }

                if (legalMove != null) {
                    // --- THE FIX ---
                    // Instead of using the unreliable '.san' property,
                    // we now use our own trusted SanGenerator.
                    val san = SanGenerator.getSan(legalMove, tempBoard)
                    sanMoves.add(san)
                    Log.d(TAG, "Successfully converted '$uciMove' -> '$san'")

                    // Apply the move to the board for the next iteration.
                    tempBoard.doMove(legalMove)
                } else {
                    Log.w(TAG, "Failed to find legal move for '$uciMove'. Using fallback.")
                    sanMoves.add(uciMove)
                }
            }
            Log.d(TAG, "--- Finished conversion. Output SAN: ${sanMoves.joinToString(" ")} ---")
            sanMoves
        } catch (e: Exception) {
            Log.e(TAG, "CRITICAL ERROR during conversion: ${e.message}. Falling back to UCI.", e)
            uciMoves
        }
    }
}