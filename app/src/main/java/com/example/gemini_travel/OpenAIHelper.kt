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

    // ✅ 僅使用官方標準網址
    private const val OPENAI_STD_URL = "https://api.openai.com/v1/chat/completions"

    private suspend fun callOpenAI(prompt: String, temperature: Float = 0.7f, maxTokens: Int = 1000): String {
        return withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                // 1. 取得使用者輸入的 Key (去除前後空白)
                val apiKey = MockData.userOpenAiApiKey.value.trim()

                // 2. 檢查 Key 是否為空
                if (apiKey.isBlank()) {
                    return@withContext "錯誤：請先至「帳號 > 一般設定 > AI 模型」輸入您的 OpenAI API Key。"
                }

                val url = URL(OPENAI_STD_URL)
                connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "POST"
                connection.setRequestProperty("Content-Type", "application/json")
                // ✅ 官方 API 必須使用 Bearer Token
                connection.setRequestProperty("Authorization", "Bearer $apiKey")
                connection.doOutput = true

                val requestBody = JSONObject().apply {
                    put("model", "gpt-4o") // 或 gpt-3.5-turbo
                    put("messages", JSONArray().apply {
                        put(JSONObject().apply {
                            put("role", "user")
                            put("content", prompt)
                        })
                    })
                    put("temperature", temperature)
                    put("max_tokens", maxTokens)
                }

                // 發送請求
                OutputStreamWriter(connection.outputStream).use { writer ->
                    writer.write(requestBody.toString())
                    writer.flush()
                }

                // 3. 處理回應
                if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                    val response = BufferedReader(InputStreamReader(connection.inputStream)).use { it.readText() }
                    val jsonResponse = JSONObject(response)
                    jsonResponse.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim()
                } else {
                    // ✅ 讀取錯誤訊息 (重要：這能告訴我們為什麼 400)
                    val errorStream = connection.errorStream
                    val errorResponse = if (errorStream != null) {
                        BufferedReader(InputStreamReader(errorStream)).use { it.readText() }
                    } else {
                        "無詳細錯誤訊息"
                    }
                    Log.e("OpenAI", "API Error: ${connection.responseCode} - $errorResponse")

                    // 針對 401/400 給出更友善的提示
                    when (connection.responseCode) {
                        401 -> "錯誤：API Key 無效，請檢查設定。"
                        429 -> "錯誤：額度不足或請求過於頻繁 (Rate Limit)。"
                        else -> "API 錯誤 (${connection.responseCode}): $errorResponse"
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                "連線錯誤：${e.message}"
            } finally {
                connection?.disconnect()
            }
        }
    }

    // 1. 翻譯功能
    suspend fun translate(text: String, sourceLang: String, targetLang: String): String {
        val prompt = "請將以下 $sourceLang 翻譯成 $targetLang。直接給出翻譯結果，不要包含任何解釋。\n原文：$text"
        return callOpenAI(prompt, temperature = 0.3f, maxTokens = 500)
    }

    // 2. 行程規劃
    suspend fun planTrip(destination: String, days: Int, budget: Float, style: String, extraRequirements: String): AIItinerary? {
        val prompt = """
            請為我規劃一個 $destination 的 $days 天旅行，預算 $budget 元，風格：$style。
            需求：$extraRequirements
            請回傳 JSON 格式：
            { "tripName": "標題", "description": "簡介", "dailyPlans": [ { "day": 1, "events": [ { "time": "09:00", "title": "名稱", "description": "說明", "type": "ATTRACTION" } ] } ] }
            type 只能是: ATTRACTION, FOOD, TRANSPORT, HOTEL, SHOPPING, ACTIVITY, REST, OTHER
        """.trimIndent()

        val jsonString = callOpenAI(prompt, temperature = 0.7f, maxTokens = 3000)

        // 如果 API 回傳錯誤訊息，直接回傳 null
        if (jsonString.startsWith("錯誤") || jsonString.startsWith("連線錯誤")) {
            Log.e("OpenAI", "PlanTrip Failed: $jsonString")
            return null
        }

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
        } catch (e: Exception) {
            Log.e("OpenAI", "JSON Parse Error: ${e.message}")
            null
        }
    }

    // 3. 推薦
    suspend fun recommendPlaces(location: String, category: String, requirements: String = ""): List<Place> {
        val categoryText = when (category) { "food" -> "美食餐廳"; "hotel" -> "住宿飯店"; else -> "旅遊景點" }
        val prompt = """
            我目前在「$location」。需求：$requirements
            請推薦 20 個附近的「$categoryText」。
            請回傳 JSON Array: [{ "name": "名稱", "description": "30字簡介", "rating": 4.5, "location": "區域", "emoji": "📍", "keywords": "英文關鍵字" }]
            不要使用 Markdown，直接回傳 JSON。
        """.trimIndent()

        val jsonString = callOpenAI(prompt, maxTokens = 3500)

        if (jsonString.startsWith("錯誤")) return emptyList()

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
        return callOpenAI("交通查詢：從 $origin 到 $destination，時間 $date。請列出推薦方式(繁體中文)。")
    }

    // 5. 打包清單
    suspend fun generatePackingList(destination: String, days: Int, dateRange: String): List<String> {
        val prompt = "我要去 $destination 旅行 $days 天 ($dateRange)。列出 5-8 項必備打包物品，用逗號分隔，不要有編號。"
        val result = callOpenAI(prompt)
        return if (result.startsWith("錯誤")) {
            emptyList()
        } else {
            result.split("[,，、\n]".toRegex()).map { it.trim() }.filter { it.isNotBlank() }
        }
    }
}