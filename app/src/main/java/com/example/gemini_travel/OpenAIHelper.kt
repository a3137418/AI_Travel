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
import java.util.UUID

object OpenAIHelper {

    // ✅ 官方 OpenAI API 端點
    private const val OPENAI_API_URL = "https://api.openai.com/v1/chat/completions"

    // ✅ 預設 API Key (從 BuildConfig 讀取，可選)
    private const val DEFAULT_API_KEY = BuildConfig.OPENAI_API_KEY


    private suspend fun callOpenAI(
        prompt: String,
        temperature: Float = 0.7f,
        maxTokens: Int = 1000
    ): String {
        return withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                // ✅ 優先使用用戶自訂的 Key，否則使用預設 Key
                val customKey = MockData.userOpenAiApiKey.value
                val apiKey = if (customKey.isNotBlank()) {
                    Log.d("OpenAI", "✅ 使用自訂 API Key")
                    customKey
                } else if (DEFAULT_API_KEY.isNotBlank()) {
                    Log.d("OpenAI", "✅ 使用預設 API Key")
                    DEFAULT_API_KEY
                } else {
                    Log.e("OpenAI", "❌ 未設定 API Key")
                    return@withContext "錯誤：請在設定中輸入 OpenAI API Key"
                }

                val url = URL(OPENAI_API_URL)
                connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "POST"
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setRequestProperty("Authorization", "Bearer $apiKey")
                connection.doOutput = true
                connection.connectTimeout = 30000 // 30 秒超時
                connection.readTimeout = 30000

                // ✅ 構建請求體
                val requestBody = JSONObject().apply {
                    put("model", "gpt-5-nano") // ✅ 使用較便宜的模型
                    put("messages", JSONArray().apply {
                        put(JSONObject().apply {
                            put("role", "user")
                            put("content", prompt)
                        })
                    })
                    put("temperature", temperature)
                    put("max_tokens", maxTokens)
                }

                Log.d("OpenAI", "📤 發送請求: ${requestBody.toString().take(100)}...")

                OutputStreamWriter(connection.outputStream).use { writer ->
                    writer.write(requestBody.toString())
                    writer.flush()
                }

                val responseCode = connection.responseCode
                Log.d("OpenAI", "📥 回應代碼: $responseCode")

                if (responseCode == HttpURLConnection.HTTP_OK) {
                    val response = BufferedReader(
                        InputStreamReader(connection.inputStream)
                    ).use { it.readText() }

                    Log.d("OpenAI", "✅ API 回應成功")

                    val jsonResponse = JSONObject(response)
                    val content = jsonResponse
                        .getJSONArray("choices")
                        .getJSONObject(0)
                        .getJSONObject("message")
                        .getString("content")
                        .trim()

                    return@withContext content
                } else {
                    val errorStream = connection.errorStream
                    val errorResponse = if (errorStream != null) {
                        BufferedReader(InputStreamReader(errorStream)).use { it.readText() }
                    } else {
                        "無錯誤詳情"
                    }

                    Log.e("OpenAI", "❌ API 錯誤 $responseCode: $errorResponse")

                    // ✅ 根據錯誤碼提供友善提示
                    return@withContext when (responseCode) {
                        401 -> "錯誤：API Key 無效，請檢查設定"
                        429 -> "錯誤：請求過於頻繁，請稍後再試"
                        500, 502, 503 -> "錯誤：OpenAI 服務暫時無法使用"
                        else -> "錯誤：API 回傳 $responseCode"
                    }
                }
            } catch (e: java.net.SocketTimeoutException) {
                Log.e("OpenAI", "❌ 連線超時", e)
                "錯誤：連線超時，請檢查網路"
            } catch (e: Exception) {
                Log.e("OpenAI", "❌ 呼叫失敗", e)
                e.printStackTrace()
                "連線錯誤：${e.message}"
            } finally {
                connection?.disconnect()
            }
        }
    }

    // 1. 翻譯
    suspend fun translate(text: String, sourceLang: String, targetLang: String): String {
        val prompt = "請將以下 $sourceLang 翻譯成 $targetLang。直接給出翻譯結果。\n原文：$text"
        return callOpenAI(prompt, temperature = 0.3f, maxTokens = 500)
    }

    // 2. 行程規劃
    suspend fun planTrip(destination: String, days: Int, budget: Float, style: String, extraRequirements: String): AIItinerary? {
        val prompt = """
            請為我規劃一個 $destination 的 $days 天旅行，預算 $budget 元，風格：$style。
            需求：$extraRequirements
            請回傳 JSON 格式：
            { "tripName": "標題", "description": "簡介", "dailyPlans": [ { "day": 1, "events": [ { "time": "09:00", "title": "名稱", "description": "說明", "type": "ATTRACTION" } ] } ] }
        """.trimIndent()

        val jsonString = callOpenAI(prompt, temperature = 0.7f, maxTokens = 3000)
        if (jsonString.startsWith("錯誤") || jsonString.startsWith("連線錯誤")) return null

        return try {
            val cleanJson = jsonString.replace("```json", "").replace("```", "").trim()
            val jsonObject = JSONObject(cleanJson)
            val tripName = jsonObject.optString("tripName", "AI 推薦行程")
            val description = jsonObject.optString("description", "")
            val daysJson = jsonObject.optJSONArray("dailyPlans")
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
                            events.add(AIEvent(evObj.optString("time"), evObj.optString("title"), evObj.optString("description"), evObj.optString("type")))
                        }
                    }
                    dailyPlans.add(AIDailyPlan(dayIndex, events))
                }
            }
            AIItinerary(tripName, description, dailyPlans)
        } catch (e: Exception) { null }
    }
    // 3. 推薦
    suspend fun recommendPlaces(location: String, category: String, requirements: String = ""): List<Place> {
        val categoryText = when (category) { "food" -> "美食餐廳"; "hotel" -> "住宿飯店"; else -> "旅遊景點" }

        val prompt = """
            我目前在「$location」。需求：$requirements
            請推薦 20 個附近的「$categoryText」。
            請回傳 JSON Array，每個物件包含：
            { "name": "名稱", "description": "30字簡介", "rating": 4.5, "location": "區域", "emoji": "📍", "keywords": "英文關鍵字" }
            不要使用 Markdown，直接回傳 JSON。
        """.trimIndent()

        val jsonString = callOpenAI(prompt, maxTokens = 3500) // ✅ 增加 Token 上限

        return try {
            val cleanJson = jsonString.replace("```json", "").replace("```", "").trim()
            val jsonArray = JSONArray(cleanJson)
            val places = mutableListOf<Place>()
            val typeEnum = when (category) { "food" -> PlaceType.RESTAURANT; else -> PlaceType.ATTRACTION }
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                places.add(Place(UUID.randomUUID().toString(), obj.optString("name"), typeEnum, obj.optDouble("rating", 4.5), obj.optString("location"), obj.optString("description"), obj.optString("emoji", "📍"), obj.optString("keywords", "view")))
            }
            places
        } catch(e: Exception) { emptyList() }
    }
    // 4. 交通
    suspend fun queryTransportation(origin: String, destination: String, date: String): String {
        return callOpenAI("交通查詢：從 $origin 到 $destination，時間 $date")
    }
    // ✅ 5. [新增] 產生打包清單
    suspend fun generatePackingList(destination: String, days: Int, dateRange: String): List<String> {
        val prompt = "我要去 $destination 旅行 $days 天 ($dateRange)。列出 5-8 項必備打包物品，用逗號分隔，不要有編號。"
        val result = callOpenAI(prompt)
        return result.split("[,，、\n]".toRegex()).map { it.trim() }.filter { it.isNotBlank() }
    }
}