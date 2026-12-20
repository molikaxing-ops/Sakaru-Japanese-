package com.sakura.japanese.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The scenery choice and lesson bookmarks. Kept in its own file so the format of the existing
 * progress save does not change.
 */
class ExtrasStore(context: Context) {
    private val prefs = context.getSharedPreferences("sakura_extras", Context.MODE_PRIVATE)

    var scenery by mutableStateOf(prefs.getString("scenery", "classic") ?: "classic")
        private set

    private val positions = mutableStateMapOf<String, String>()

    init {
        for ((key, value) in prefs.all) {
            if (key.startsWith(POSITION) && value is String) positions[key.removePrefix(POSITION)] = value
        }
    }

    fun chooseScenery(id: String) {
        scenery = id
        prefs.edit().putString("scenery", id).apply()
    }

    /** The character last viewed in a lesson, or null if the lesson is not in progress. */
    fun position(lesson: String): String? = positions[lesson]

    fun savePosition(lesson: String, char: String) {
        positions[lesson] = char
        prefs.edit().putString(POSITION + lesson, char).apply()
    }

    fun clearPosition(lesson: String) {
        positions.remove(lesson)
        prefs.edit().remove(POSITION + lesson).apply()
    }

    fun clearPositions() {
        positions.keys.toList().forEach(::clearPosition)
    }

    private companion object {
        const val POSITION = "position:"
    }
}
