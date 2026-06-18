package com.openchess.app.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * Handles saving and loading the user's saved games using SharedPreferences.
 * Games are stored as a JSON string.
 */
object SavedGamePersistence {

    private const val PREFS_NAME = "chess_saved_games_prefs"
    private const val KEY_SAVED_GAMES = "saved_games_list"
    private val gson = Gson()

    fun saveGames(context: Context, games: List<SavedGame>) {
        val jsonString = gson.toJson(games)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_SAVED_GAMES, jsonString).apply()
    }

    fun loadGames(context: Context): List<SavedGame> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val jsonString = prefs.getString(KEY_SAVED_GAMES, null)
        return if (jsonString != null) {
            val type = object : TypeToken<List<SavedGame>>() {}.type
            gson.fromJson<List<SavedGame>>(jsonString, type).sortedByDescending { it.id }
        } else {
            emptyList()
        }
    }

    fun addGame(context: Context, game: SavedGame) {
        val currentGames = loadGames(context).toMutableList()
        currentGames.add(0, game)
        saveGames(context, currentGames)
    }

    fun deleteGame(context: Context, gameId: Long) {
        val currentGames = loadGames(context).toMutableList()
        currentGames.removeAll { it.id == gameId }
        saveGames(context, currentGames)
    }
}
