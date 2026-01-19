//package com.example.gemini_travel
//
//import android.util.Log
//import com.google.ai.client.generativeai.GenerativeModel
//import com.google.ai.client.generativeai.type.generationConfig
//import kotlinx.coroutines.Dispatchers
//import kotlinx.coroutines.withContext
//import org.json.JSONArray
//import org.json.JSONObject
//import kotlinx.coroutines.withContext
//import java.io.BufferedReader
//import java.io.InputStreamReader
//import java.io.OutputStreamWriter
//import java.net.HttpURLConnection
//import java.net.URL
//import java.util.UUID
///**
// * AI 核心助手 (使用 Google Gemini)
// * 負責：行程規劃、翻譯、地點推薦、交通查詢
// */
//object GeminiHelper_self {
//
//    // ⚠️ 請填入你的 Google Gemini API Key
//    // 建議之後移到 BuildConfig 安全存放
//    private const val GEMINI_API_KEY = BuildConfig.GEMINI_API_KEY
//
//    // 使用 Gemini 2.5 Flash 模型 (速度快、便宜、支援 JSON 模式)
//    private val model by lazy {
//        GenerativeModel(
//            modelName = "gemini-2.5-flash",
//            apiKey = GEMINI_API_KEY,
//            generationConfig = generationConfig {
//                temperature = 0.7f
//                responseMimeType = "application/json" // 🔥 強制回傳 JSON，這行最關鍵
//            }
//        )
//    }
//
//    // 一般文字模型 (翻譯/查詢用，不需要強制 JSON)
//    private val textModel by lazy {
//        GenerativeModel(
//            modelName = "gemini-2.5-flash",
//            apiKey = GEMINI_API_KEY
//        )
//    }
//
//    // 1. 行程規劃功能
//    suspend fun planTrip(
//        destination: String,
//        days: Int,
//        budget: Float,
//        style: String,
//        extraRequirements: String
//    ): AIItinerary? {
//        return withContext(Dispatchers.IO) {
//            try {
//                val prompt = """
//                    你是一個專業的旅遊規劃師。請為我規劃一個 $destination 的 $days 天旅行。
//                    預算約為台幣 ${budget.toInt()} 元，旅遊風格：$style。
//                    使用者額外需求：$extraRequirements
//
//                    請嚴格依照以下 JSON 結構回傳 (不要 Markdown，純 JSON)：
//                    {
//                      "tripName": "充滿創意的行程標題",
//                      "description": "行程總結與預算建議(約100字)",
//                      "dailyPlans": [
//                        {
//                          "day": 1,
//                          "events": [
//                            {
//                              "time": "09:00",
//                              "title": "景點或餐廳名稱",
//                              "description": "活動亮點介紹",
//                              "type": "ATTRACTION"
//                            }
//                          ]
//                        }
//                      ]
//                    }
//
//                    type 只能是: ATTRACTION, FOOD, TRANSPORT, HOTEL, SHOPPING, ACTIVITY, REST, OTHER
//                """.trimIndent()
//
//                // 呼叫 Gemini
//                val response = model.generateContent(prompt)
//                val jsonString = response.text ?: return@withContext null
//
//                Log.d("AI_PLAN", "Response: $jsonString")
//
//                // 解析 JSON
//                val jsonObject = JSONObject(jsonString)
//                val tripName = jsonObject.optString("tripName", "AI 推薦行程")
//                val description = jsonObject.optString("description", "")
//                val daysJson = jsonObject.optJSONArray("dailyPlans")
//
//                val dailyPlans = mutableListOf<AIDailyPlan>()
//
//                if (daysJson != null) {
//                    for (i in 0 until daysJson.length()) {
//                        val dayObj = daysJson.getJSONObject(i)
//                        val dayIndex = dayObj.optInt("day", i + 1)
//                        val eventsJson = dayObj.optJSONArray("events")
//
//                        val events = mutableListOf<AIEvent>()
//                        if (eventsJson != null) {
//                            for (j in 0 until eventsJson.length()) {
//                                val evObj = eventsJson.getJSONObject(j)
//                                events.add(
//                                    AIEvent(
//                                        time = evObj.optString("time", "00:00"),
//                                        title = evObj.optString("title", "未命名活動"),
//                                        description = evObj.optString("description", ""),
//                                        type = evObj.optString("type", "ATTRACTION")
//                                    )
//                                )
//                            }
//                        }
//                        dailyPlans.add(AIDailyPlan(dayIndex, events))
//                    }
//                }
//
//                AIItinerary(tripName, description, dailyPlans)
//
//            } catch (e: Exception) {
//                Log.e("AI_PLAN", "Error: ${e.message}")
//                e.printStackTrace()
//                null
//            }
//        }
//    }
//
//    // 2. 翻譯功能
//    suspend fun translate(text: String, sourceLang: String, targetLang: String): String {
//        return withContext(Dispatchers.IO) {
//            try {
//                val prompt = """
//                    請將以下 $sourceLang 翻譯成 $targetLang。
//                    直接給出翻譯結果，不要包含任何解釋或引號。
//                    原文：$text
//                """.trimIndent()
//
//                val response = textModel.generateContent(prompt)
//                response.text?.trim() ?: "翻譯失敗"
//            } catch (e: Exception) {
//                Log.e("AI_TRANSLATE", "Error: ${e.message}")
//                "連線錯誤"
//            }
//        }
//    }
//
//    // 3. 地點推薦功能
//    suspend fun recommendPlaces(location: String, category: String, requirements: String = ""): List<Place> {
//        return withContext(Dispatchers.IO) {
//            try {
//                val categoryText = when (category) {
//                    "food" -> "美食餐廳、在地小吃"
//                    "hotel" -> "住宿、飯店、民宿"
//                    else -> "旅遊景點"
//                }
//
//                val requirementText = if (requirements.isNotBlank()) "特別需求：$requirements" else ""
//
//                val prompt = """
//                    我目前在「$location」。$requirementText
//                    請推薦 6 個附近的「$categoryText」。
//
//                    請依照以下 JSON 格式回傳：
//                    [
//                      {
//                        "name": "地點名稱",
//                        "description": "詳細介紹(約50字)",
//                        "rating": 4.5,
//                        "location": "地址或區域",
//                        "emoji": "📍",
//                        "keywords": "3個英文關鍵字(逗號分隔)"
//                      }
//                    ]
//                """.trimIndent()
//
//                val response = model.generateContent(prompt)
//                val jsonString = response.text ?: return@withContext emptyList()
//
//                val jsonArray = JSONArray(jsonString)
//                val places = mutableListOf<Place>()
//
//                val typeEnum = when (category) {
//                    "food" -> PlaceType.RESTAURANT
//                    else -> PlaceType.ATTRACTION
//                }
//
//                for (i in 0 until jsonArray.length()) {
//                    val obj = jsonArray.getJSONObject(i)
//                    places.add(
//                        Place(
//                            id = UUID.randomUUID().toString(),
//                            name = obj.optString("name"),
//                            type = typeEnum,
//                            rating = obj.optDouble("rating", 4.0),
//                            location = obj.optString("location"),
//                            description = obj.optString("description"),
//                            imageEmoji = obj.optString("emoji", "📍"),
//                            photoKeywords = obj.optString("keywords", "view")
//                        )
//                    )
//                }
//                places
//            } catch (e: Exception) {
//                Log.e("AI_RECOMMEND", "Error: ${e.message}")
//                emptyList()
//            }
//        }
//    }
//
//    // 4. 交通查詢
//    suspend fun queryTransportation(origin: String, destination: String, date: String): String {
//        return withContext(Dispatchers.IO) {
//            try {
//                val prompt = "我想從 $origin 到 $destination，時間 $date。請列出推薦的交通方式(新幹線/火車/巴士)，包含時間與預估費用(繁體中文)。"
//                val response = textModel.generateContent(prompt)
//                response.text ?: "無法查詢"
//            } catch (e: Exception) { "查詢失敗" }
//        }
//    }
//}