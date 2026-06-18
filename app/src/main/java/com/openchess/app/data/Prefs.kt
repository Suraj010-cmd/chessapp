package com.openchess.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

object Prefs {

    // General Keys
    private val SOUND_KEY = booleanPreferencesKey("sounds")
    private val THEME_KEY = stringPreferencesKey("theme")
    private val PREMOVES_KEY = booleanPreferencesKey("premoves")
    private val THEME_DARK_KEY = booleanPreferencesKey("theme_dark")
    private val SHOW_BOARD_COORDS_KEY = booleanPreferencesKey("show_board_coords") // New key

    // Analysis Keys
    private val SHOW_EVAL_BAR_KEY = booleanPreferencesKey("show_eval_bar")
    private val SHOW_THREATS_KEY = booleanPreferencesKey("show_threats")
    private val ENGINE_LINES_KEY = intPreferencesKey("engine_lines")
    private val ANALYSIS_DEPTH_KEY = intPreferencesKey("analysis_depth")
    private val SHOW_BEST_MOVE_ARROW_KEY = booleanPreferencesKey("show_best_move_arrow")


    suspend fun load(context: Context): UiSettings {
        return context.dataStore.data.map { prefs ->
            UiSettings(
                sounds = prefs[SOUND_KEY] ?: true,
                theme = prefs[THEME_KEY] ?: "green",
                premoves = prefs[PREMOVES_KEY] ?: true,
                themeDark = prefs[THEME_DARK_KEY] ?: false,
                showBoardCoordinates = prefs[SHOW_BOARD_COORDS_KEY] ?: true, // Load new setting
                showEvalBar = prefs[SHOW_EVAL_BAR_KEY] ?: true,
                showThreats = prefs[SHOW_THREATS_KEY] ?: false,
                engineLines = prefs[ENGINE_LINES_KEY] ?: 3,
                analysisDepth = prefs[ANALYSIS_DEPTH_KEY] ?: 15,
                showBestMoveArrow = prefs[SHOW_BEST_MOVE_ARROW_KEY] ?: true
            )
        }.first()
    }

    suspend fun save(context: Context, settings: UiSettings) {
        context.dataStore.edit { prefs ->
            prefs[SOUND_KEY] = settings.sounds
            prefs[THEME_KEY] = settings.theme
            prefs[PREMOVES_KEY] = settings.premoves
            prefs[THEME_DARK_KEY] = settings.themeDark
            prefs[SHOW_BOARD_COORDS_KEY] = settings.showBoardCoordinates // Save new setting
            prefs[SHOW_EVAL_BAR_KEY] = settings.showEvalBar
            prefs[SHOW_THREATS_KEY] = settings.showThreats
            prefs[ENGINE_LINES_KEY] = settings.engineLines
            prefs[ANALYSIS_DEPTH_KEY] = settings.analysisDepth
            prefs[SHOW_BEST_MOVE_ARROW_KEY] = settings.showBestMoveArrow
        }
    }
}
