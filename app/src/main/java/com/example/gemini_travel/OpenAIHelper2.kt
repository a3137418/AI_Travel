package com.example.gemini_travel

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * OpenAI GPT-4o API Helper
 * 支援翻譯和行程規劃功能
 */
object OpenAIHelper2 {

    // ⚠️ 請將 API Key 改成從安全的地方讀取
    // 可以使用 BuildConfig、local.properties 或環境變數
    private const val API_KEY = BuildConfig.OPENAI_API_KEY // 替換成您的 OpenAI API Key

    private const val API_URL = "https://a3137-mii9wgng-eastus2.openai.azure.com/openai/v1/chat/completions"
    private const val MODEL = "gpt-4o" // 使用 GPT-4o 模型

    /**
     * 通用的 OpenAI API 呼叫函數
     */
    private suspend fun callOpenAI(
        prompt: String,
        temperature: Float = 0.7f,
        maxTokens: Int = 1000
    ): String {
        return withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                // ✅ 檢查 API Key
                if (API_KEY == "YOUR_OPENAI_API_KEY_HERE" || API_KEY.isBlank()) {
                    return@withContext "錯誤：請設定正確的 OpenAI API Key"
                }

                // 建立連線
                val url = URL(API_URL)
                connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "POST"
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setRequestProperty("Authorization", "Bearer $API_KEY")
                connection.doOutput = true
                connection.connectTimeout = 30000 // 30 秒超時
                connection.readTimeout = 30000

                // 建立請求 JSON
                val requestBody = JSONObject().apply {
                    put("model", MODEL)
                    put("messages", JSONArray().apply {
                        put(JSONObject().apply {
                            put("role", "user")
                            put("content", prompt)
                        })
                    })
                    put("temperature", temperature)
                    put("max_tokens", maxTokens)
                }

                // ✅ 記錄請求（調試用）
                println("OpenAI Request: ${requestBody.toString()}")

                // 發送請求
                OutputStreamWriter(connection.outputStream).use { writer ->
                    writer.write(requestBody.toString())
                    writer.flush()
                }

                // 讀取回應
                val responseCode = connection.responseCode
                println("OpenAI Response Code: $responseCode")

                if (responseCode == HttpURLConnection.HTTP_OK) {
                    val response = BufferedReader(InputStreamReader(connection.inputStream)).use { reader ->
                        reader.readText()
                    }

                    // ✅ 檢查回應是否為空
                    if (response.isBlank()) {
                        return@withContext "錯誤：API 回應為空"
                    }

                    println("OpenAI Response: $response")

                    // 解析 JSON 回應
                    try {
                        val jsonResponse = JSONObject(response)
                        val choices = jsonResponse.getJSONArray("choices")
                        if (choices.length() > 0) {
                            val message = choices.getJSONObject(0).getJSONObject("message")
                            val content = message.getString("content").trim()
                            if (content.isBlank()) {
                                "錯誤：AI 回應內容為空"
                            } else {
                                content
                            }
                        } else {
                            "錯誤：AI 沒有生成任何回應"
                        }
                    } catch (e: Exception) {
                        println("JSON 解析錯誤: ${e.message}")
                        "錯誤：無法解析 API 回應 - ${e.message}"
                    }
                } else {
                    // 讀取錯誤訊息
                    val errorStream = connection.errorStream
                    val errorResponse = if (errorStream != null) {
                        BufferedReader(InputStreamReader(errorStream)).use { it.readText() }
                    } else {
                        "無詳細錯誤訊息"
                    }

                    println("OpenAI Error Response: $errorResponse")

                    // ✅ 解析常見錯誤
                    when (responseCode) {
                        401 -> "錯誤：API Key 無效或未授權"
                        429 -> "錯誤：請求過於頻繁，請稍後再試"
                        500, 502, 503 -> "錯誤：OpenAI 伺服器暫時無法回應"
                        else -> "API 錯誤 ($responseCode): $errorResponse"
                    }
                }
            } catch (e: java.net.UnknownHostException) {
                println("網路錯誤: ${e.message}")
                "錯誤：無法連接到 OpenAI 伺服器，請檢查網路連線"
            } catch (e: java.net.SocketTimeoutException) {
                println("超時錯誤: ${e.message}")
                "錯誤：連線超時，請檢查網路狀況"
            } catch (e: org.json.JSONException) {
                println("JSON 錯誤: ${e.message}")
                "錯誤：回應格式異常 - ${e.message}"
            } catch (e: Exception) {
                e.printStackTrace()
                println("未知錯誤: ${e.javaClass.simpleName} - ${e.message}")
                "連線錯誤：${e.javaClass.simpleName} - ${e.message}"
            } finally {
                connection?.disconnect()
            }
        }
    }

    /**
     * 1. 翻譯功能
     * @param text 要翻譯的文字
     * @param targetLang 目標語言（預設：日文）
     * @return 翻譯結果
     */
    suspend fun translate(text: String, targetLang: String = "日文"): String {
        val prompt = """
            請將以下文字翻譯成$targetLang。
            只需給出翻譯結果，不要包含發音或額外解釋。
            
            文字：$text
        """.trimIndent()

        return callOpenAI(prompt, temperature = 0.3f, maxTokens = 500)
    }

    /**
     * 2. 行程規劃功能
     * @param destination 目的地
     * @param days 天數
     * @param budget 預算（台幣）
     * @param style 旅遊風格
     * @return 行程規劃結果
     */
    suspend fun planTrip(
        destination: String,
        days: Int,
        budget: Float,
        style: String
    ): String {
        val prompt = """
            請為我規劃一個 $destination 的 $days 天旅行。
            預算約為台幣 ${budget.toInt()} 元。
            旅遊風格偏好：$style。
            
            請依照以下格式回傳（不要使用 Markdown 符號）：
            
            標題：[一句吸引人的行程名稱]
            
            [第一天]
            上午：...
            下午：...
            晚上：...
            
            [第二天]
            上午：...
            下午：...
            晚上：...
            
            (依此類推，共 $days 天)
            
            總花費預估：...
        """.trimIndent()

        return callOpenAI(prompt, temperature = 0.8f, maxTokens = 2000)
    }

    /**
     * 3. 智能對話功能（可選）
     * @param userMessage 使用者訊息
     * @return AI 回應
     */
    suspend fun chat(userMessage: String): String {
        return callOpenAI(userMessage, temperature = 0.7f, maxTokens = 1000)
    }

    /**
     * 4. 景點推薦功能（範例）
     * @param destination 目的地
     * @param interests 興趣列表
     * @return 景點推薦
     */
    suspend fun recommendAttractions(
        destination: String,
        interests: List<String>
    ): String {
        val interestStr = interests.joinToString("、")
        val prompt = """
            我計劃前往 $destination 旅遊。
            我的興趣是：$interestStr。
            
            請推薦 5 個適合我的景點，每個景點包含：
            1. 景點名稱
            2. 簡短介紹（1-2 句話）
            3. 推薦理由
            
            請用清晰的格式列出，不要使用 Markdown。
        """.trimIndent()

        return callOpenAI(prompt, temperature = 0.7f, maxTokens = 1500)
    }
}