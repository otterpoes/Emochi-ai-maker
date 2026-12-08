package com.example.emochiaimaker // <-- match your package name

import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class GeneratedCharacter(
    val name: String,
    val intro: String,
    val greeting: String,
    val personality: String,
    val appearancePrompt: String
)

object AiCharacterGenerator {

    private const val MODEL = "gemini-2.5-flash"

    fun generate(
        apiKey: String,
        userSpecs: String,
        onSuccess: (GeneratedCharacter) -> Unit,
        onError: (String) -> Unit
    ) {
        val mainHandler = Handler(Looper.getMainLooper())

        Thread {
            try {
                val endpoint =
                    "https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent"
                val url = URL(endpoint)
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 20_000
                    readTimeout = 30_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("x-goog-api-key", apiKey.trim())
                }

                val systemPrompt = """
                    You are an expert AI roleplay character designer for the app Emochi.
                    Based strictly on the user's specifications, generate a rich, compelling character.
                    Return ONLY valid JSON with these exact string keys:
                    - "name": Character's name (concise)
                    - "intro": Short 1-2 sentence tagline/bio shown on the profile card
                    - "greeting": Immersive first message from the character to the user (include *actions* and "dialogue")
                    - "personality": Detailed character description, traits, backstory, speech style, and roleplay instructions
                    - "appearancePrompt": Visual prompt describing their anime/character look, outfit, hair, eyes, and vibe for image generation
                """.trimIndent()

                val body = JSONObject().apply {
                    put("contents", JSONArray().apply {
                        put(JSONObject().apply {
                            put("parts", JSONArray().apply {
                                put(JSONObject().put("text", "$systemPrompt\n\nUser specifications:\n$userSpecs"))
                            })
                        })
                    })
                    put("generationConfig", JSONObject().apply {
                        put("responseMimeType", "application/json")
                        put("temperature", 0.85)
                    })
                }

                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use {
                    it.write(body.toString())
                }

                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val rawResponse = BufferedReader(InputStreamReader(stream)).use { it.readText() }

                if (code !in 200..299) {
                    mainHandler.post { onError("API Error ($code): $rawResponse") }
                    return@Thread
                }

                val json = JSONObject(rawResponse)
                val text = json.getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text")

                val charJson = JSONObject(text)
                val result = GeneratedCharacter(
                    name = charJson.optString("name", ""),
                    intro = charJson.optString("intro", ""),
                    greeting = charJson.optString("greeting", ""),
                    personality = charJson.optString("personality", ""),
                    appearancePrompt = charJson.optString("appearancePrompt", "")
                )

                mainHandler.post { onSuccess(result) }
            } catch (e: Exception) {
                mainHandler.post { onError(e.message ?: "Unknown error") }
            }
        }.start()
    }
}
