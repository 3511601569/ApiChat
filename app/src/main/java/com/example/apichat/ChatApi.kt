package com.example.apichat

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * OpenAI 兼容的流式对话客户端。
 * 只依赖 OkHttp + org.json（Android 自带），不引第三方 JSON 库。
 */
class ChatApi {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)   // 流式响应不设读超时
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val ioScope = CoroutineScope(Dispatchers.IO)

    /**
     * 发起流式请求，每收到一段增量文本就 emit 一次。
     * 失败时通过 close(IOException) 传递错误。
     */
    fun streamChat(
        baseUrl: String,
        apiKey: String,
        model: String,
        systemPrompt: String,
        history: List<ChatMessage>
    ): Flow<String> = callbackFlow {
        val messages = JSONArray().apply {
            if (systemPrompt.isNotBlank()) {
                put(JSONObject().put("role", "system").put("content", systemPrompt))
            }
            history.forEach { m ->
                put(JSONObject().put("role", m.role).put("content", m.content))
            }
        }

        val payload = JSONObject().apply {
            put("model", model)
            put("messages", messages)
            put("stream", true)
        }

        val request = Request.Builder()
            .url(Config.buildEndpoint(baseUrl))
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        val job: Job = ioScope.launch {
            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        val errBody = response.body?.string().orEmpty()
                        close(IOException("HTTP ${response.code}: ${errBody.take(500)}"))
                        return@use
                    }

                    val source = response.body?.source()
                    if (source == null) {
                        close(IOException("响应体为空"))
                        return@use
                    }

                    while (!source.exhausted()) {
                        val line = source.readUtf8Line() ?: break
                        if (line.isBlank()) continue
                        if (!line.startsWith("data:")) continue

                        val data = line.removePrefix("data:").trim()
                        if (data == "[DONE]") break
                        if (data.isEmpty()) continue

                        val delta = extractDelta(data)
                        if (delta != null && delta.isNotEmpty()) {
                            trySendBlocking(delta)
                        }
                    }
                    close(null)
                }
            } catch (e: Exception) {
                close(IOException(e.message ?: "网络请求失败"))
            }
        }

        awaitClose { job.cancel() }
    }

    /** 从一行 SSE data JSON 中取出增量文本，取不到返回 null */
    private fun extractDelta(data: String): String? {
        return try {
            val obj = JSONObject(data)
            val choices = obj.optJSONArray("choices") ?: return null
            if (choices.length() == 0) return null
            val choice = choices.getJSONObject(0)
            val delta = choice.optJSONObject("delta") ?: return null
            delta.optString("content", "")
        } catch (e: Exception) {
            null
        }
    }
}
