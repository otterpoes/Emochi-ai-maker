package com.example.emochiaimaker // <-- match your package name

import android.content.Context
import org.json.JSONObject

object CharacterStore {
    private const val PREFS = "emochi_ai_prefs"
    private const val KEY_CHAR = "last_generated_char"

    @Volatile
    var onCharacterUpdated: ((GeneratedCharacter?) -> Unit)? = null

    fun save(context: Context, char: GeneratedCharacter) {
        val json = JSONObject().apply {
            put("name", char.name)
            put("intro", char.intro)
            put("greeting", char.greeting)
            put("personality", char.personality)
            put("appearancePrompt", char.appearancePrompt)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CHAR, json.toString())
            .apply()

        onCharacterUpdated?.invoke(char)
    }

    fun load(context: Context): GeneratedCharacter? {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_CHAR, null) ?: return null
        return try {
            val json = JSONObject(raw)
            GeneratedCharacter(
                name = json.optString("name", ""),
                intro = json.optString("intro", ""),
                greeting = json.optString("greeting", ""),
                personality = json.optString("personality", ""),
                appearancePrompt = json.optString("appearancePrompt", "")
            )
        } catch (_: Exception) {
            null
        }
    }
}
