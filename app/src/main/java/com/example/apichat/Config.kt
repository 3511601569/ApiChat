package com.example.apichat

import android.content.Context

/**
 * 简单的本地配置存储（SharedPreferences，明文）。
 * 个人自用，不处理加密。
 */
object Config {
    private const val PREF_NAME = "apichat_prefs"

    private const val KEY_BASE_URL = "base_url"
    private const val KEY_API_KEY = "api_key"
    private const val KEY_MODEL = "model"
    private const val KEY_SYSTEM = "system_prompt"

    // 默认值：OpenAI 兼容接口。换成中转/自建地址时，只改 baseUrl 即可。
    const val DEFAULT_BASE_URL = "https://api.openai.com/v1"
    const val DEFAULT_MODEL = "gpt-4o-mini"
    const val DEFAULT_SYSTEM = ""

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun getBaseUrl(context: Context): String =
        prefs(context).getString(KEY_BASE_URL, DEFAULT_BASE_URL) ?: DEFAULT_BASE_URL

    fun setBaseUrl(context: Context, value: String) {
        prefs(context).edit().putString(KEY_BASE_URL, value.trim()).apply()
    }

    fun getApiKey(context: Context): String =
        prefs(context).getString(KEY_API_KEY, "") ?: ""

    fun setApiKey(context: Context, value: String) {
        prefs(context).edit().putString(KEY_API_KEY, value.trim()).apply()
    }

    fun getModel(context: Context): String =
        prefs(context).getString(KEY_MODEL, DEFAULT_MODEL) ?: DEFAULT_MODEL

    fun setModel(context: Context, value: String) {
        prefs(context).edit().putString(KEY_MODEL, value.trim()).apply()
    }

    fun getSystemPrompt(context: Context): String =
        prefs(context).getString(KEY_SYSTEM, DEFAULT_SYSTEM) ?: ""

    fun setSystemPrompt(context: Context, value: String) {
        prefs(context).edit().putString(KEY_SYSTEM, value).apply()
    }

    /** 拼接成完整的 chat/completions 地址，容忍用户填/不填结尾斜杠、是否带 /v1 */
    fun buildEndpoint(baseUrl: String): String {
        val trimmed = baseUrl.trim().trimEnd('/')
        return when {
            trimmed.endsWith("/chat/completions") -> trimmed
            else -> "$trimmed/chat/completions"
        }
    }
}
