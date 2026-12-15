package com.universalmind.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ChatApiResult(
    val text: String?,
    val error: String?,
)

object UmApiClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(65, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun send(
        conversationId: String,
        message: String,
        history: List<ChatMessage>,
    ): ChatApiResult = withContext(Dispatchers.IO) {
        val baseUrl = BuildConfig.UM_API_BASE_URL.trim().trimEnd('/')
        if (!baseUrl.startsWith("https://")) {
            return@withContext ChatApiResult(
                null,
                "HTTPS-сервер UM не настроен.",
            )
        }

        val historyJson = JSONArray()
        history.takeLast(50).forEach { item ->
            if (item.role == "user" || item.role == "assistant") {
                historyJson.put(
                    JSONObject()
                        .put("role", item.role)
                        .put("content", item.content),
                )
            }
        }

        val payload = JSONObject()
            .put("message", message)
            .put("conversation_id", conversationId)
            .put("history", historyJson)

        val request = Request.Builder()
            .url("$baseUrl/api/chat")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .header("Accept", "application/json")
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val detail = try {
                        JSONObject(body).optString("detail", "Ошибка сервера UM")
                    } catch (_: Exception) {
                        "Ошибка сервера UM (${response.code})"
                    }
                    ChatApiResult(null, detail)
                } else {
                    val text = JSONObject(body).optString("response").trim()
                    if (text.isEmpty()) {
                        ChatApiResult(null, "Сервер UM вернул пустой ответ.")
                    } else {
                        ChatApiResult(text, null)
                    }
                }
            }
        } catch (error: Exception) {
            ChatApiResult(null, "Не удалось подключиться к серверу UM: ${error.message}")
        }
    }
}
