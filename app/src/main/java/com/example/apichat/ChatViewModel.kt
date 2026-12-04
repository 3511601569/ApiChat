package com.example.apichat

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 一条 UI 上的消息（assistant 消息在流式过程中会被持续更新）
 */
data class UiMessage(
    val id: Long,
    val role: Role,
    val content: String,
    val isStreaming: Boolean = false,
    val isError: Boolean = false
)

class ChatViewModel(app: Application) : AndroidViewModel(app) {

    private val api = ChatApi()

    private val _messages = MutableStateFlow<List<UiMessage>>(emptyList())
    val messages: StateFlow<List<UiMessage>> = _messages.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private var nextId = 1L
    private var currentJob: Job? = null

    fun send(text: String) {
        val input = text.trim()
        if (input.isEmpty() || _busy.value) return

        val ctx = getApplication<Application>()
        val baseUrl = Config.getBaseUrl(ctx)
        val apiKey = Config.getApiKey(ctx)
        val model = Config.getModel(ctx)
        val systemPrompt = Config.getSystemPrompt(ctx)

        if (apiKey.isBlank()) {
            appendError("还没填 API Key，点右上角设置去填一下。")
            return
        }

        val userMsg = UiMessage(nextId++, Role.USER, input)
        val assistantId = nextId++
        _messages.value = _messages.value + userMsg +
                UiMessage(assistantId, Role.ASSISTANT, "", isStreaming = true)
        _busy.value = true

        // 送给 API 的历史：包含 system 之外的全部已有消息（不含刚插入的空 assistant）
        val history = _messages.value
            .filter { it.id != assistantId }
            .filter { !it.isError }
            .map { ChatMessage(if (it.role == Role.USER) "user" else "assistant", it.content) }

        currentJob = viewModelScope.launch {
            val builder = StringBuilder()
            try {
                api.streamChat(baseUrl, apiKey, model, systemPrompt, history)
                    .collect { delta ->
                        builder.append(delta)
                        updateAssistant(assistantId, builder.toString(), streaming = true)
                    }
                if (builder.isEmpty()) {
                    updateAssistant(assistantId, "（模型没有返回内容）", streaming = false)
                } else {
                    updateAssistant(assistantId, builder.toString(), streaming = false)
                }
            } catch (e: Exception) {
                val msg = e.message ?: "未知错误"
                if (builder.isEmpty()) {
                    updateAssistant(assistantId, "请求失败：$msg", streaming = false, error = true)
                } else {
                    // 已经有部分内容，保留并提示中断
                    updateAssistant(
                        assistantId,
                        builder.toString() + "\n\n[连接中断：$msg]",
                        streaming = false,
                        error = true
                    )
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun stop() {
        currentJob?.cancel()
        currentJob = null
        _busy.value = false
        _messages.value = _messages.value.map {
            if (it.isStreaming) it.copy(isStreaming = false) else it
        }
    }

    fun clear() {
        stop()
        _messages.value = emptyList()
    }

    private fun updateAssistant(
        id: Long,
        content: String,
        streaming: Boolean,
        error: Boolean = false
    ) {
        _messages.value = _messages.value.map {
            if (it.id == id) it.copy(content = content, isStreaming = streaming, isError = error) else it
        }
    }

    private fun appendError(text: String) {
        _messages.value = _messages.value +
                UiMessage(nextId++, Role.ASSISTANT, text, isStreaming = false, isError = true)
    }
}
