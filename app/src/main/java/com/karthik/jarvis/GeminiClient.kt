package com.karthik.jarvis

import org.json.JSONArray
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection

internal class GeminiException(message: String) : Exception(message)

internal object GeminiClient {
    private const val ENDPOINT =
        "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"

    fun ask(key: String, history: List<Pair<String, String>>, prompt: String): String {
        val contents = JSONArray()
        for ((role, text) in history) contents.put(turn(role, text))
        contents.put(turn("user", prompt))
        val instruction = "You are Jarvis, Karthik's friendly personal voice assistant. " +
            "Reply naturally and concisely, normally in one to three sentences, using plain spoken language. " +
            "You can converse and answer questions, but do not claim to have controlled devices, performed actions, " +
            "searched the live internet, or accessed private data. Device commands are handled separately by the app."
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", instruction))))
            .put("contents", contents)
            .put("generationConfig", JSONObject().put("maxOutputTokens", 512))
            .toString()

        val connection = URL(ENDPOINT).openConnection() as HttpsURLConnection
        try {
            connection.requestMethod = "POST"
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 15000
            connection.readTimeout = 30000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("x-goog-api-key", key)
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            if (code !in 200..299) {
                connection.errorStream?.close()
                throw GeminiException(when (code) {
                    400 -> "Gemini rejected the request. Check your API key and model."
                    401, 403 -> "Gemini could not authorize this key. Check your Jarvis API key and project."
                    404 -> "The selected Gemini model is unavailable for your project."
                    429 -> "Gemini's usage limit was reached. Try again later."
                    500, 502, 503, 504 -> "Gemini is temporarily unavailable. Try again later."
                    else -> "Gemini returned an error (HTTP $code)."
                })
            }
            val result = JSONObject(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
            val candidate = result.optJSONArray("candidates")?.optJSONObject(0)
            val parts = candidate?.optJSONObject("content")?.optJSONArray("parts")
            val texts = mutableListOf<String>()
            if (parts != null) {
                for (i in 0 until parts.length()) {
                    val part = parts.optJSONObject(i) ?: continue
                    if (!part.optBoolean("thought", false)) {
                        val text = part.optString("text", "").trim()
                        if (text.isNotEmpty()) texts.add(text)
                    }
                }
            }
            return texts.joinToString("\n").ifBlank {
                throw GeminiException("Gemini did not provide an answer. Try rephrasing your question.")
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun turn(role: String, text: String) = JSONObject()
        .put("role", role)
        .put("parts", JSONArray().put(JSONObject().put("text", text)))
}
