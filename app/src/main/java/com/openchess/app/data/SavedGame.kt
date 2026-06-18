package com.openchess.app.data

/**
 * Data class to represent a single saved game.
 *
 * @param id A unique identifier for the game, typically a timestamp.
 * @param date The human-readable date and time the game was saved.
 * @param result A string describing the outcome (e.g., "1-0", "1/2-1/2", "In Progress").
 * @param pgn The full Portable Game Notation string for the game.
 */
data class SavedGame(
    val id: Long,
    val date: String,
    val result: String,
    val pgn: String
)
