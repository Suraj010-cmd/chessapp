package com.openchess.app.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.openchess.R
import java.io.InputStreamReader

/**
 * Handles saving and loading the user's custom openings using SharedPreferences.
 * Openings are stored as a JSON string.
 *
 * NOTE: To use this, you must add the Gson library to your app's build.gradle file:
 * implementation("com.google.code.gson:gson:2.9.0")
 */
object OpeningPersistence {

    private const val PREFS_NAME = "chess_openings_prefs"
    private const val KEY_OPENINGS = "openings_list"
    private val gson = Gson()

    fun saveOpenings(context: Context, openings: List<Opening>) {
        val jsonString = gson.toJson(openings)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_OPENINGS, jsonString).apply()
    }

    fun loadOpenings(context: Context): List<Opening> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val jsonString = prefs.getString(KEY_OPENINGS, null)
        return if (jsonString != null) {
            val type = object : TypeToken<List<Opening>>() {}.type
            gson.fromJson(jsonString, type)
        } else {
            emptyList()
        }
    }

    fun loadInitialOpenings(context: Context): List<Opening> {
        val inputStream = context.resources.openRawResource(R.raw.openings)
        val reader = InputStreamReader(inputStream)
        val type = object : TypeToken<List<Opening>>() {}.type
        return gson.fromJson(reader, type)
    }
}