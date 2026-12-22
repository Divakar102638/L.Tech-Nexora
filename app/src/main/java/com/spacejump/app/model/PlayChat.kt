package com.spacejump.app.model

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Text-only OpenRouter chat used by Nexora Play. It never receives screen content. */
object PlayChat {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun reply(apiKey: String, model: String, userText: String): String =
        complete("https://openrouter.ai/api/v1/chat/completions", apiKey, model, userText, "OpenRouter")

    suspend fun replyGroq(apiKey: String, userText: String): String =
        complete("https://api.groq.com/openai/v1/chat/completions", apiKey, "llama-3.3-70b-versatile", userText, "Groq")

    private suspend fun complete(endpoint: String, apiKey: String, model: String, userText: String, provider: String): String = withContext(Dispatchers.IO) {
        require(apiKey.isNotBlank()) { "Add your $provider API key in Settings." }
        require(userText.isNotBlank()) { "I didn't hear anything. Please try again." }
        val body = JSONObject()
            .put("model", model)
            .put("stream", false)
            .put("temperature", 0.4)
            .put("max_tokens", 500)
            .put("messages", JSONArray()
                .put(JSONObject().put("role", "system").put("content",
                    "You are L.Tech Nexora, a helpful voice assistant. Reply conversationally and concisely. " +
                    "The user may speak English or Telugu. Reply in the language they used. " +
                    "This is voice-only chat: you cannot see the screen, open apps, or perform actions on the phone."))
                .put(JSONObject().put("role", "user").put("content", userText)))

        val request = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer $apiKey")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()

        http.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching { JSONObject(raw).optJSONObject("error")?.optString("message") }.getOrNull()
                throw IllegalStateException("$provider error ${response.code}: ${detail?.takeIf { it.isNotBlank() } ?: "Please check your model, key and credits."}")
            }
            val answer = JSONObject(raw).optJSONArray("choices")
                ?.optJSONObject(0)?.optJSONObject("message")?.optString("content").orEmpty().trim()
            if (answer.isBlank()) throw IllegalStateException("The AI returned an empty answer. Please try again.")
            answer
        }
    }
}
