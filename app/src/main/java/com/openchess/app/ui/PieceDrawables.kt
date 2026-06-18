package com.openchess.app.ui

import androidx.annotation.DrawableRes
import com.openchess.R
import com.openchess.vm.Piece

/**
 * Provides the drawable resource ID for a given chess piece.
 * This is a centralized utility to avoid code duplication.
 */
@DrawableRes
fun pieceToDrawableRes(piece: Piece): Int {
    return when (piece.color) {
        'w' -> when (piece.type) {
            'P' -> R.drawable.wp
            'N' -> R.drawable.wn
            'B' -> R.drawable.wb
            'R' -> R.drawable.wr
            'Q' -> R.drawable.wq
            'K' -> R.drawable.wk
            else -> android.R.drawable.ic_menu_help
        }
        'b' -> when (piece.type) {
            'P' -> R.drawable.bp
            'N' -> R.drawable.bn
            'B' -> R.drawable.bb
            'R' -> R.drawable.br
            'Q' -> R.drawable.bq
            'K' -> R.drawable.bk
            else -> android.R.drawable.ic_menu_help
        }
        else -> android.R.drawable.ic_menu_help
    }
}
