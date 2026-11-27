package com.fuchiang.AI_Travel

/*
 * AIProviderManager.kt — 統一 AI 入口
 *
 * 使用者只要貼上任一家 AI 的 API Key：
 *   1. 自動判斷是哪一家（Gemini / OpenAI / Claude / Grok / DeepSeek / Groq / Mistral / OpenRouter）
 *   2. 呼叫該家的「模型清單 API」，列出這把 Key 實際能用的對話模型
 *   3. 自動挑一個適合的模型（使用者也可手動指定）
 *   4. 呼叫失敗時若是「模型被關閉 / 不支援 / 無權限」，自動換下一個模型重試
 *   5. API Key 存在 App 私有儲存（其他 App 無法讀取）
 *
 * 使用前：在 MyApplication.onCreate() 加一行  AIProviderManager.init(this)
 *
 * 呼叫方式：
 *   val reply = AIProviderManager.ask("幫我規劃東京三天行程")
 *   val reply = AIProviderManager.ask(prompt, system = "你是旅遊顧問")
 *   val reply = AIProviderManager.ask("辨識這張發票", imageBase64 = base64, imageMimeType = "image/jpeg")
 *   val reply = AIProviderManager.chat(listOf(AIMessage.user("你好"), AIMessage.assistant("嗨"), AIMessage.user("推薦景點")))
 */

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException

// ═════════════════════════ 資料型別 ═════════════════════════

/** 支援的 AI 供應商 */
enum class AIProvider(
    val displayName: String,
    val baseUrl: String,
    /** 用來判斷 Key 屬於哪一家的前綴 */
    val keyPrefixes: List<String>,
    /** 自動挑模型時優先選含這些字的模型（越前面越優先） */
    val preferredKeywords: List<String> = emptyList()
) {
    GEMINI("Google Gemini", "https://generativelanguage.googleapis.com/v1beta", listOf("AIza")),
    ANTHROPIC("Anthropic Claude", "https://api.anthropic.com/v1", listOf("sk-ant-"), listOf("sonnet", "haiku", "opus")),
    OPENROUTER("OpenRouter", "https://openrouter.ai/api/v1", listOf("sk-or-"), listOf("openrouter/auto")),
    XAI("xAI Grok", "https://api.x.ai/v1", listOf("xai-"), listOf("fast", "mini")),
    GROQ("Groq", "https://api.groq.com/openai/v1", listOf("gsk_"), listOf("70b")),
    OPENAI("OpenAI", "https://api.openai.com/v1", listOf("sk-proj-", "sk-svcacct-"), listOf("mini")),
    DEEPSEEK("DeepSeek", "https://api.deepseek.com", emptyList(), listOf("deepseek-chat")),
    MISTRAL("Mistral AI", "https://api.mistral.ai/v1", emptyList(), listOf("medium-latest", "small-latest", "large-latest"));

    /** 除了 Gemini 和 Claude，其他家都用 OpenAI 相容格式 */
    val isOpenAICompatible: Boolean get() = this != GEMINI && this != ANTHROPIC
}

/** 一個可用的模型 */
data class AIModel(
    val id: String,
    val displayName: String,
    val provider: AIProvider,
    val created: Long = 0L
)

/** 一則對話訊息；role 只用 "user" 或 "assistant" */
data class AIMessage(
    val role: String,
    val text: String,
    val imageBase64: String? = null,
    val imageMimeType: String = "image/jpeg"
) {
    companion object {
        fun user(text: String, imageBase64: String? = null, imageMimeType: String = "image/jpeg") =
            AIMessage("user", text, imageBase64, imageMimeType)

        fun assistant(text: String) = AIMessage("assistant", text)
    }
}

class AIApiException(val httpCode: Int, message: String) : Exception(message)

// ═════════════════════════ 主程式 ═════════════════════════

object AIProviderManager {

    private const val TAG = "AIProviderManager"
    private const val PLAIN_PREFS = "ai_provider_prefs"
    private const val K_PROVIDER = "provider"
    private const val K_KEY = "api_key"
    private const val K_SELECTED = "selected_model"
    private const val K_CACHE = "model_cache"
    private const val K_CACHE_PROVIDER = "model_cache_provider"
    private const val K_CACHE_TIME = "model_cache_time"
    private const val CACHE_TTL_MS = 24L * 60 * 60 * 1000
    private const val MAX_TRIES = 4
    private const val ANTHROPIC_VERSION = "2023-06-01"

    /** 不是一般對話用的模型（向量、語音、繪圖、即時語音…）一律排除 */
    private val EXCLUDE_KEYWORDS = listOf(
        "embed", "whisper", "tts", "dall-e", "moderation", "realtime", "audio", "transcribe",
        "image", "imagen", "search", "guard", "rerank", "ocr", "babbage", "davinci", "sora",
        "veo", "live", "robotics", "aqa", "computer-use", "codex", "deep-research", "learnlm"
    )

    private var prefs: SharedPreferences? = null
    private val p: SharedPreferences
        get() = prefs ?: error("請先在 MyApplication.onCreate() 呼叫 AIProviderManager.init(this)")

    /** 在 MyApplication.onCreate() 呼叫一次 */
    fun init(context: Context) {
        // 本專案已移除 security-crypto（部分裝置 Keystore 異常會閃退），改用一般私有儲存（僅本 App 可讀）
        prefs = context.applicationContext.getSharedPreferences(PLAIN_PREFS, Context.MODE_PRIVATE)
    }

    // ───────────────────────── 目前設定 ─────────────────────────

    val currentProvider: AIProvider?
        get() = p.getString(K_PROVIDER, null)?.let { runCatching { AIProvider.valueOf(it) }.getOrNull() }

    val currentKey: String?
        get() = p.getString(K_KEY, null)

    fun isConfigured(): Boolean = currentProvider != null && !currentKey.isNullOrBlank()

    /** 顯示用：sk-pro…ab12 */
    fun maskedKey(): String = currentKey?.let {
        if (it.length > 12) it.take(6) + "…" + it.takeLast(4) else "****"
    } ?: ""

    fun getSelectedModel(): String? = p.getString(K_SELECTED, null)

    /** 傳 null = 改回自動選擇 */
    fun setSelectedModel(modelId: String?) {
        p.edit().apply { if (modelId == null) remove(K_SELECTED) else putString(K_SELECTED, modelId) }.apply()
    }

    fun clearKey() {
        p.edit().remove(K_PROVIDER).remove(K_KEY).remove(K_SELECTED).apply()
        clearCache()
    }

    fun clearCache() {
        p.edit().remove(K_CACHE).remove(K_CACHE_PROVIDER).remove(K_CACHE_TIME).apply()
    }

    // ───────────────────────── 設定 Key（自動判斷供應商） ─────────────────────────

    data class SetupResult(val provider: AIProvider, val models: List<AIModel>)

    /** 使用者貼上 Key 後呼叫：判斷供應商、驗證 Key、抓模型清單、儲存 */
    suspend fun setupKey(apiKey: String): SetupResult {
        val key = apiKey.trim()
        val (provider, models) = detectProvider(key)
        p.edit()
            .putString(K_PROVIDER, provider.name)
            .putString(K_KEY, key)
            .remove(K_SELECTED)
            .apply()
        saveCache(provider, models)
        return SetupResult(provider, models)
    }

    /** 只判斷、不儲存 */
    suspend fun detectProvider(apiKey: String): Pair<AIProvider, List<AIModel>> {
        val key = apiKey.trim()
        if (key.length < 20 || key.contains(' ')) throw AIApiException(0, "API Key 格式不正確")

        var lastError: Exception? = null
        for (provider in candidatesFor(key)) {
            try {
                val models = fetchModels(provider, key)
                if (models.isNotEmpty()) return provider to models
                lastError = AIApiException(0, "${provider.displayName} 沒有可用的對話模型")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                Log.d(TAG, "不是 ${provider.displayName}：${e.message}")
            }
        }
        throw lastError ?: AIApiException(0, "無法辨識這把 API Key 屬於哪一家 AI")
    }

    /** 依前綴列出可能的供應商；前綴不明確時會逐一實際測試 */
    private fun candidatesFor(key: String): List<AIProvider> {
        AIProvider.entries.firstOrNull { pv -> pv.keyPrefixes.any { key.startsWith(it) } }
            ?.let { return listOf(it) }
        return if (key.startsWith("sk-")) {
            listOf(AIProvider.OPENAI, AIProvider.DEEPSEEK)        // 舊版 OpenAI Key 和 DeepSeek 都是 sk- 開頭
        } else {
            listOf(AIProvider.MISTRAL, AIProvider.OPENAI, AIProvider.DEEPSEEK)
        }
    }

    // ───────────────────────── 模型清單 ─────────────────────────

    suspend fun getModels(forceRefresh: Boolean = false): List<AIModel> {
        val provider = currentProvider ?: throw AIApiException(0, "請先設定 API Key")
        val key = currentKey ?: throw AIApiException(0, "請先設定 API Key")
        if (!forceRefresh) loadCache(provider)?.let { return it }
        val list = fetchModels(provider, key)
        if (list.isEmpty()) throw AIApiException(0, "這把 Key 沒有可用的對話模型")
        saveCache(provider, list)
        return list
    }

    /** 目前實際會用的模型 */
    suspend fun getActiveModel(): String {
        val list = getModels()
        val selected = getSelectedModel()
        return if (selected != null && list.any { it.id == selected }) selected else list.first().id
    }

    private suspend fun fetchModels(provider: AIProvider, key: String): List<AIModel> {
        val raw: List<AIModel> = when (provider) {
            AIProvider.GEMINI -> fetchGeminiModels(key)
            AIProvider.ANTHROPIC -> {
                val json = JSONObject(http("GET", "${provider.baseUrl}/models?limit=1000", anthropicHeaders(key)))
                json.optJSONArray("data").objects().map {
                    AIModel(it.getString("id"), it.optString("display_name").ifBlank { it.getString("id") }, provider)
                }
            }
            else -> {
                val json = JSONObject(http("GET", "${provider.baseUrl}/models", openAIHeaders(provider, key)))
                json.optJSONArray("data").objects().map {
                    AIModel(
                        id = it.getString("id"),
                        displayName = it.optString("name").ifBlank { it.getString("id") },
                        provider = provider,
                        created = it.optLong("created")
                    )
                }
            }
        }
        return rank(provider, raw.filter { isChatModel(provider, it.id) }.distinctBy { it.id })
    }

    private suspend fun fetchGeminiModels(key: String): List<AIModel> {
        val result = mutableListOf<AIModel>()
        var pageToken: String? = null
        do {
            val token = pageToken
            val url = "${AIProvider.GEMINI.baseUrl}/models?pageSize=1000" +
                    (if (token != null) "&pageToken=" + URLEncoder.encode(token, "UTF-8") else "")
            val json = JSONObject(http("GET", url, mapOf("x-goog-api-key" to key)))
            json.optJSONArray("models").objects().forEach { m ->
                val methods = m.optJSONArray("supportedGenerationMethods")
                val canChat = methods != null && (0 until methods.length()).any { methods.optString(it) == "generateContent" }
                if (canChat) {
                    val id = m.optString("name").removePrefix("models/")
                    result += AIModel(id, m.optString("displayName").ifBlank { id }, AIProvider.GEMINI)
                }
            }
            pageToken = json.optString("nextPageToken").ifBlank { null }
        } while (pageToken != null)
        return result
    }

    private fun isChatModel(provider: AIProvider, id: String): Boolean {
        val l = id.lowercase()
        if (EXCLUDE_KEYWORDS.any { l.contains(it) }) return false
        return when (provider) {
            AIProvider.GEMINI -> l.startsWith("gemini")
            AIProvider.OPENAI ->
                (l.startsWith("gpt-") || l.startsWith("o1") || l.startsWith("o3") ||
                        l.startsWith("o4") || l.startsWith("chatgpt")) &&
                        !l.endsWith("-pro") && !l.contains("-pro-")   // -pro 系列只能用 Responses API
            else -> true
        }
    }

    // ───────────────────────── 自動挑選規則 ─────────────────────────

    private fun stability(id: String): Int {
        val l = id.lowercase()
        return if (listOf("preview", "exp", "beta", "alpha").any { l.contains(it) }) 1 else 0
    }

    private fun geminiFamily(id: String): Int = when {
        id.contains("flash-lite") -> 1
        id.contains("flash") -> 0
        id.contains("pro") -> 2
        else -> 3
    }

    private fun geminiVersion(id: String): Double =
        Regex("""gemini-(\d+(?:\.\d+)?)""").find(id)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0

    private fun rank(provider: AIProvider, list: List<AIModel>): List<AIModel> = when (provider) {
        AIProvider.GEMINI -> list.sortedWith(
            compareBy<AIModel>({ stability(it.id) }, { geminiFamily(it.id) }, { -geminiVersion(it.id) }, { it.id.length })
        )
        else -> list.sortedWith(
            compareBy<AIModel>(
                { stability(it.id) },
                { m ->
                    val i = provider.preferredKeywords.indexOfFirst { kw -> m.id.lowercase().contains(kw) }
                    if (i < 0) Int.MAX_VALUE else i
                },
                { -it.created },          // 越新越前面（Claude 的清單本身就是新到舊）
                { it.id.length }
            )
        )
    }

    // ───────────────────────── 對話（含自動備援） ─────────────────────────

    /** 單次提問 */
    suspend fun ask(
        prompt: String,
        system: String? = null,
        imageBase64: String? = null,
        imageMimeType: String = "image/jpeg"
    ): String = chat(listOf(AIMessage.user(prompt, imageBase64, imageMimeType)), system)

    /** 多輪對話；messages 要以 user 開頭、user/assistant 交替 */
    suspend fun chat(messages: List<AIMessage>, system: String? = null): String {
        val provider = currentProvider ?: throw AIApiException(0, "請先到設定頁輸入 API Key")
        val key = currentKey ?: throw AIApiException(0, "請先到設定頁輸入 API Key")

        val list = getModels().map { it.id }
        val selected = getSelectedModel()?.takeIf { it in list }
        val order = (listOfNotNull(selected) + list).distinct().take(MAX_TRIES)

        var lastError: Exception? = null
        for (model in order) {
            try {
                return callModel(provider, key, model, messages, system)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                if (!isModelUnavailable(e)) throw e
                Log.w(TAG, "模型 $model 無法使用，改用下一個：${e.message}")
                if (model == selected) setSelectedModel(null)
                clearCache()
            }
        }
        throw lastError ?: AIApiException(0, "沒有可用的模型")
    }

    /** 指定模型呼叫（不做備援） */
    suspend fun callModel(
        provider: AIProvider, key: String, model: String,
        messages: List<AIMessage>, system: String?
    ): String = when (provider) {
        AIProvider.GEMINI -> callGemini(key, model, messages, system)
        AIProvider.ANTHROPIC -> callAnthropic(key, model, messages, system)
        else -> callOpenAICompatible(provider, key, model, messages, system)
    }

    private suspend fun callGemini(key: String, model: String, messages: List<AIMessage>, system: String?): String {
        val contents = JSONArray()
        messages.forEach { m ->
            val parts = JSONArray()
            m.imageBase64?.let {
                parts.put(JSONObject().put("inline_data", JSONObject().put("mime_type", m.imageMimeType).put("data", it)))
            }
            parts.put(JSONObject().put("text", m.text))
            contents.put(JSONObject().put("role", if (m.role == "assistant") "model" else "user").put("parts", parts))
        }
        val body = JSONObject().put("contents", contents)
        if (!system.isNullOrBlank()) {
            body.put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
        }
        val res = JSONObject(
            http("POST", "${AIProvider.GEMINI.baseUrl}/models/$model:generateContent",
                mapOf("x-goog-api-key" to key), body.toString())
        )
        val candidates = res.optJSONArray("candidates")
        if (candidates == null || candidates.length() == 0) {
            val reason = res.optJSONObject("promptFeedback")?.optString("blockReason")
            throw AIApiException(200, "回應被安全機制擋下：${reason?.ifBlank { null } ?: "未知原因"}")
        }
        return candidates.getJSONObject(0).optJSONObject("content")?.optJSONArray("parts").objects()
            .filterNot { it.optBoolean("thought") }
            .joinToString("") { it.optString("text") }
            .trim()
    }

    private suspend fun callAnthropic(key: String, model: String, messages: List<AIMessage>, system: String?): String {
        val msgs = JSONArray()
        messages.forEach { m ->
            val content = JSONArray()
            m.imageBase64?.let {
                content.put(
                    JSONObject().put("type", "image").put(
                        "source",
                        JSONObject().put("type", "base64").put("media_type", m.imageMimeType).put("data", it)
                    )
                )
            }
            content.put(JSONObject().put("type", "text").put("text", m.text))
            msgs.put(JSONObject().put("role", if (m.role == "assistant") "assistant" else "user").put("content", content))
        }
        val body = JSONObject().put("model", model).put("max_tokens", 4096).put("messages", msgs)
        if (!system.isNullOrBlank()) body.put("system", system)

        val res = JSONObject(http("POST", "${AIProvider.ANTHROPIC.baseUrl}/messages", anthropicHeaders(key), body.toString()))
        return res.optJSONArray("content").objects()
            .filter { it.optString("type") == "text" }
            .joinToString("") { it.optString("text") }
            .trim()
    }

    private suspend fun callOpenAICompatible(
        provider: AIProvider, key: String, model: String, messages: List<AIMessage>, system: String?
    ): String {
        val msgs = JSONArray()
        if (!system.isNullOrBlank()) msgs.put(JSONObject().put("role", "system").put("content", system))
        messages.forEach { m ->
            val role = if (m.role == "assistant") "assistant" else "user"
            if (m.imageBase64 == null) {
                msgs.put(JSONObject().put("role", role).put("content", m.text))
            } else {
                val content = JSONArray()
                    .put(JSONObject().put("type", "text").put("text", m.text))
                    .put(
                        JSONObject().put("type", "image_url").put(
                            "image_url", JSONObject().put("url", "data:${m.imageMimeType};base64,${m.imageBase64}")
                        )
                    )
                msgs.put(JSONObject().put("role", role).put("content", content))
            }
        }
        // 不送 temperature / max_tokens：新一代推理模型會拒絕這些參數
        val body = JSONObject().put("model", model).put("messages", msgs)

        val res = JSONObject(http("POST", "${provider.baseUrl}/chat/completions", openAIHeaders(provider, key), body.toString()))
        val choices = res.optJSONArray("choices")
        if (choices == null || choices.length() == 0) throw AIApiException(200, "AI 沒有回傳內容")
        val message = choices.getJSONObject(0).optJSONObject("message")
        return when (val c = message?.opt("content")) {
            is String -> c
            is JSONArray -> c.objects().joinToString("") { it.optString("text") }
            else -> ""
        }.trim()
    }

    // ───────────────────────── 工具 ─────────────────────────

    /** AI 回傳 ```json ... ``` 時取出純 JSON，方便原本的解析程式使用 */
    fun extractJson(text: String): String {
        val t = text.trim()
        Regex("```(?:json)?\\s*([\\s\\S]*?)```").find(t)?.let { return it.groupValues[1].trim() }
        val start = t.indexOfFirst { it == '{' || it == '[' }
        val end = t.indexOfLast { it == '}' || it == ']' }
        return if (start >= 0 && end > start) t.substring(start, end + 1) else t
    }

    /** 判斷是不是「這個模型不能用」（而不是 Key / 網路 / 額度問題） */
    fun isModelUnavailable(e: Throwable): Boolean {
        if (e !is AIApiException) return false
        if (e.httpCode == 404) return true
        val m = (e.message ?: "").lowercase()
        return listOf(
            "not found", "does not exist", "not supported", "unsupported", "no longer available",
            "decommissioned", "deprecated", "has been shut down", "limit: 0", "do not have access",
            "does not have access", "invalid model", "model_not_found"
        ).any { m.contains(it) }
    }

    /** 把錯誤轉成給使用者看的中文 */
    fun friendlyMessage(e: Throwable): String {
        val msg = e.message ?: ""
        return when {
            e is UnknownHostException || e is SocketTimeoutException -> "網路連線失敗，請檢查網路"
            e !is AIApiException -> msg.ifBlank { "發生未知錯誤" }
            e.httpCode == 401 || msg.contains("API_KEY_INVALID") || msg.contains("API key not valid", true) ->
                "API Key 無效或已過期"
            e.httpCode == 402 || msg.contains("insufficient", true) -> "帳戶餘額不足，請先到該平台儲值"
            e.httpCode == 429 -> "請求太頻繁或額度已用完，請稍後再試"
            e.httpCode == 403 -> "這把 Key 沒有權限：$msg"
            else -> msg.ifBlank { "發生未知錯誤（HTTP ${e.httpCode}）" }
        }
    }

    private fun anthropicHeaders(key: String) = mapOf(
        "x-api-key" to key,
        "anthropic-version" to ANTHROPIC_VERSION
    )

    private fun openAIHeaders(provider: AIProvider, key: String): Map<String, String> {
        val h = mutableMapOf("Authorization" to "Bearer $key")
        if (provider == AIProvider.OPENROUTER) h["X-Title"] = "AI_Travel"
        return h
    }

    private suspend fun http(
        method: String, url: String, headers: Map<String, String>, body: String? = null
    ): String = withContext(Dispatchers.IO) {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 90_000
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            if (code !in 200..299) throw AIApiException(code, extractError(text).ifBlank { "HTTP $code" })
            text
        } finally {
            conn.disconnect()
        }
    }

    private fun extractError(body: String): String = try {
        val j = JSONObject(body)
        when (val e = j.opt("error")) {
            is JSONObject -> e.optString("message").ifBlank { e.toString() }
            is String -> e
            else -> j.optString("message").ifBlank { j.optString("detail").ifBlank { body.take(300) } }
        }
    } catch (_: Exception) {
        body.take(300)
    }

    private fun JSONArray?.objects(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

    private fun saveCache(provider: AIProvider, list: List<AIModel>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("id", it.id).put("name", it.displayName).put("created", it.created))
        }
        p.edit()
            .putString(K_CACHE, arr.toString())
            .putString(K_CACHE_PROVIDER, provider.name)
            .putLong(K_CACHE_TIME, System.currentTimeMillis())
            .apply()
    }

    private fun loadCache(provider: AIProvider): List<AIModel>? {
        if (p.getString(K_CACHE_PROVIDER, null) != provider.name) return null
        if (System.currentTimeMillis() - p.getLong(K_CACHE_TIME, 0) > CACHE_TTL_MS) return null
        val raw = p.getString(K_CACHE, null) ?: return null
        return try {
            JSONArray(raw).objects().map {
                AIModel(it.getString("id"), it.optString("name"), provider, it.optLong("created"))
            }.takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }
}

// ═════════════════════════ 設定頁 UI ═════════════════════════

/**
 * 放到 AccountScreen（設定頁）裡：
 *   AISettingsSection()
 * 取代原本分開輸入 Gemini Key / OpenAI Key 的欄位。
 */
@Composable
fun AISettingsSection(modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var keyInput by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var provider by remember { mutableStateOf(AIProviderManager.currentProvider) }
    var maskedKey by remember { mutableStateOf(AIProviderManager.maskedKey()) }
    var models by remember { mutableStateOf<List<AIModel>>(emptyList()) }
    var selected by remember { mutableStateOf(AIProviderManager.getSelectedModel()) }
    var expanded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    fun launchTask(action: suspend () -> Unit) {
        scope.launch {
            busy = true
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = "❌ " + AIProviderManager.friendlyMessage(e)
                isError = true
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(Unit) {
        if (AIProviderManager.isConfigured()) launchTask { models = AIProviderManager.getModels() }
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("AI 設定", style = MaterialTheme.typography.titleMedium)

        provider?.let {
            Text("目前使用：${it.displayName}（$maskedKey）", style = MaterialTheme.typography.bodyMedium)
        }

        OutlinedTextField(
            value = keyInput,
            onValueChange = { keyInput = it },
            label = { Text("貼上任一家 AI 的 API Key") },
            singleLine = true,
            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showKey = !showKey }) {
                    Icon(
                        if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (showKey) "隱藏" else "顯示"
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            "支援 Gemini、OpenAI、Claude、Grok、DeepSeek、Groq、Mistral、OpenRouter，會自動判斷",
            style = MaterialTheme.typography.bodySmall
        )

        Button(
            onClick = {
                status = "偵測中…"
                isError = false
                launchTask {
                    val r = AIProviderManager.setupKey(keyInput)
                    provider = r.provider
                    maskedKey = AIProviderManager.maskedKey()
                    models = r.models
                    selected = null
                    keyInput = ""
                    status = "✅ 偵測到 ${r.provider.displayName}，可用 ${r.models.size} 個模型"
                }
            },
            enabled = !busy && keyInput.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) { Text("偵測並儲存") }

        if (models.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            selected?.let { "手動：$it" } ?: "自動（${models.first().id}）",
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        DropdownMenuItem(
                            text = { Text("自動選擇（建議）") },
                            onClick = {
                                AIProviderManager.setSelectedModel(null)
                                selected = null
                                expanded = false
                            }
                        )
                        models.forEach { m ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(m.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(m.id, style = MaterialTheme.typography.bodySmall)
                                    }
                                },
                                onClick = {
                                    AIProviderManager.setSelectedModel(m.id)
                                    selected = m.id
                                    expanded = false
                                }
                            )
                        }
                    }
                }
                Spacer(Modifier.width(4.dp))
                IconButton(onClick = { launchTask { models = AIProviderManager.getModels(forceRefresh = true) } }, enabled = !busy) {
                    Icon(Icons.Default.Refresh, contentDescription = "重新整理模型清單")
                }
            }

            OutlinedButton(
                onClick = {
                    status = "測試中…"
                    isError = false
                    launchTask {
                        val reply = AIProviderManager.ask("請用一句繁體中文打招呼，並說出你是哪個 AI 模型")
                        status = "🤖 $reply"
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) { Text("測試連線") }
        }

        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        status?.let {
            Text(
                it,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
