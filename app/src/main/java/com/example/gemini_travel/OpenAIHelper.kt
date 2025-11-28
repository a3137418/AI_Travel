package com.example.gemini_travel

import android.util.Log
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
 * Azure OpenAI GPT-4o API Helper
 */
object OpenAIHelper {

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

    // 1. 翻譯功能
    suspend fun translate(text: String, targetLang: String = "日文"): String {
        val prompt = """
            請將以下文字翻譯成$targetLang。
            只需給出翻譯結果，不要包含發音或額外解釋。
            文字：$text
        """.trimIndent()

        return callOpenAI(prompt, temperature = 0.3f, maxTokens = 500)
    }

    // 2. 行程規劃功能
    suspend fun planTrip(
        destination: String,
        days: Int,
        budget: Float,
        style: String
    ): AIItinerary? {
        val prompt = """
            請為我規劃一個 $destination 的 $days 天旅行，預算約台幣 ${budget.toInt()} 元，風格：$style。
            
            請嚴格遵守以下 JSON 格式回傳（不要包含 Markdown ```json 標記）：
            {
              "tripName": "充滿創意的行程標題",
              "description": "約50字的行程總結與預算建議",
              "days": [
                {
                  "day": 1,
                  "events": [
                    { "time": "09:00", "title": "活動標題", "description": "簡短說明", "type": "TRANSPORT" },
                    { "time": "10:30", "title": "景點名稱", "description": "說明", "type": "ATTRACTION" },
                    { "time": "12:00", "title": "餐廳名稱", "description": "說明", "type": "FOOD" },
                    { "time": "14:00", "title": "飯店名稱", "description": "入住", "type": "HOTEL" }
                  ]
                },
                { "day": 2, "events": [] }
              ]
            }
            注意：type 只能是 ATTRACTION, FOOD, TRANSPORT, HOTEL 其中之一。
        """.trimIndent()

        val jsonString = callOpenAI(prompt, temperature = 0.7f, maxTokens = 3000)

        if (jsonString.isBlank()) return null

        return try {
            // 清理 Markdown 標記 (有些模型會習慣加 ```json)
            val cleanJson = jsonString.replace("```json", "").replace("```", "").trim()
            val jsonObject = JSONObject(cleanJson)

            val tripName = jsonObject.optString("tripName", "AI 推薦行程")
            val description = jsonObject.optString("description", "")
            val daysJson = jsonObject.optJSONArray("days")

            val dailyPlans = mutableListOf<AIDailyPlan>()

            if (daysJson != null) {
                for (i in 0 until daysJson.length()) {
                    val dayObj = daysJson.getJSONObject(i)
                    val dayIndex = dayObj.optInt("day", i + 1)
                    val eventsJson = dayObj.optJSONArray("events")

                    val events = mutableListOf<AIEvent>()
                    if (eventsJson != null) {
                        for (j in 0 until eventsJson.length()) {
                            val evObj = eventsJson.getJSONObject(j)
                            events.add(AIEvent(
                                time = evObj.optString("time", "00:00"),
                                title = evObj.optString("title", "未命名活動"),
                                description = evObj.optString("description", ""),
                                type = evObj.optString("type", "ATTRACTION")
                            ))
                        }
                    }
                    dailyPlans.add(AIDailyPlan(dayIndex, events))
                }
            }

            AIItinerary(tripName, description, dailyPlans)
        } catch (e: Exception) {
            Log.e("OpenAI", "Parsing Error: ${e.message}")
            null
        }
    }
}