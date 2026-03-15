package com.fuchiang.AI_Travel

import android.graphics.Bitmap
import android.util.Log
import com.google.ai.client.generativeai.GenerativeModel
import com.google.ai.client.generativeai.type.content
import com.google.ai.client.generativeai.type.generationConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * AI 核心助手 (使用 Google Gemini)
 * 負責：行程規劃、翻譯、地點推薦、交通查詢
 */
object GeminiHelper {

    // ✅ 動態讀取
    private fun getApiKey(): String {
        val customKey = MockData.userGeminiApiKey.value
        return if (customKey.isNotBlank()) customKey else BuildConfig.GEMINI_API_KEY
    }

    // 2. 動態生成模型 (因為 Key 可能改變，不能用 lazy)
    private fun getJsonModel(): GenerativeModel {
        return GenerativeModel(
            modelName = "gemini-2.5-flash",
            apiKey = getApiKey(),
            generationConfig = generationConfig {
                temperature = 0.7f
                responseMimeType = "application/json"
            }
        )
    }

    private fun getTextModel(): GenerativeModel {
        return GenerativeModel(
            modelName = "gemini-2.5-flash",
            apiKey = getApiKey()
        )
    }

    // 1. 翻譯功能
    suspend fun translate(text: String, sourceLang: String, targetLang: String): String {
        return withContext(Dispatchers.IO) {
            try {
                val prompt = """
                    請將以下這段 $sourceLang 文字翻譯成 $targetLang。
                    直接給出翻譯結果，不要包含任何解釋、引號或拼音。
                    原文：$text
                """.trimIndent()

                val response = getTextModel().generateContent(prompt)
                response.text?.trim() ?: "翻譯失敗"
            } catch (e: Exception) {
                Log.e("Gemini", "Translate Error: ${e.message}")
                "連線錯誤 (請檢查 API Key)"
            }
        }
    }

    suspend fun translate(text: String, targetLang: String): String = translate(text, "自動偵測", targetLang)

    // 2. 行程規劃功能
    suspend fun planTrip(destination: String, days: Int, budget: Float, style: String, extraRequirements: String): AIItinerary? {
        return withContext(Dispatchers.IO) {
            try {
                val prompt = """
                    你是一個專業的旅遊規劃師。請為我規劃一個 $destination 的 $days 天旅行。
                    預算約為台幣 ${budget.toInt()} 元，旅遊風格：$style。
                    使用者額外需求：$extraRequirements
                    
                    請嚴格依照以下 JSON 結構回傳 (不要 Markdown，純 JSON)：
                    {
                      "tripName": "充滿創意的行程標題",
                      "description": "行程總結與預算建議(約100字)",
                      "dailyPlans": [
                        {
                          "day": 1,
                          "events": [
                            { "time": "09:00", "title": "景點或餐廳名稱", "description": "活動亮點介紹", "type": "ATTRACTION" }
                          ]
                        }
                      ]
                    }
                    type 只能是: ATTRACTION, FOOD, TRANSPORT, HOTEL, SHOPPING, ACTIVITY, REST, OTHER
                """.trimIndent()

                val response = getJsonModel().generateContent(prompt)
                val jsonString = response.text ?: return@withContext null

                val jsonObject = JSONObject(jsonString)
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
                Log.e("Gemini", "Plan Trip Error: ${e.message}")
                null
            }
        }
    }

    // 3. 地點推薦功能
    suspend fun recommendPlaces(location: String, category: String, requirements: String = ""): List<Place> {
        return withContext(Dispatchers.IO) {
            try {
                val categoryText = when (category) { "food" -> "美食餐廳"; "hotel" -> "住宿飯店"; else -> "旅遊景點" }
                val requirementText = if (requirements.isNotBlank()) "特別需求：$requirements" else ""

                val prompt = """
                    我目前在「$location」。$requirementText
                    請推薦 10 個附近的「$categoryText」。
                    請依照以下 JSON 格式回傳：
                    [
                      { "name": "地點名稱", "description": "詳細介紹", "rating": 4.5, "location": "地址或區域", "emoji": "📍", "keywords": "關鍵字" }
                    ]
                """.trimIndent()

                val response = getJsonModel().generateContent(prompt)
                val jsonString = response.text ?: return@withContext emptyList()
                val jsonArray = JSONArray(jsonString)
                val places = mutableListOf<Place>()
                val typeEnum = when (category) { "food" -> PlaceType.RESTAURANT; else -> PlaceType.ATTRACTION }

                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    places.add(Place(java.util.UUID.randomUUID().toString(), obj.optString("name"), typeEnum, obj.optDouble("rating", 4.0), obj.optString("location"), obj.optString("description"), obj.optString("emoji", "📍"), obj.optString("keywords", "view")))
                }
                places
            } catch (e: Exception) { emptyList() }
        }
    }

    // 4. 交通查詢
    suspend fun queryTransportation(origin: String, destination: String, date: String): String {
        return withContext(Dispatchers.IO) {
            try {
                val prompt = "我想從 $origin 到 $destination，時間 $date。請列出推薦的交通方式。"
                val response = getTextModel().generateContent(prompt)
                response.text ?: "無法查詢"
            } catch (e: Exception) { "查詢失敗" }
        }
    }
    // ✅ 5. [新增] 產生打包清單
    suspend fun generatePackingList(destination: String, days: Int, dateRange: String): List<String> {
        return withContext(Dispatchers.IO) {
            try {
                val prompt = """
                    我要去 $destination 旅行 $days 天 (日期: $dateRange)。
                    請列出 5-8 項必備的打包物品（例如衣物、證件、電子產品等）。
                    請直接回傳物品名稱，用逗號分隔，不要有編號或額外文字。
                    範例：護照, 變壓器, 暈車藥
                """.trimIndent()

                val response = getTextModel().generateContent(prompt)
                val text = response.text ?: return@withContext emptyList()

                // 解析回傳字串 (逗號分隔)
                text.split("[,，、\n]".toRegex())
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
            } catch (e: Exception) {
                Log.e("Gemini", "Packing List Error: ${e.message}")
                emptyList()
            }
        }
    }
    // ===== Feature 3: 智慧發票掃描 =====
    suspend fun scanReceipt(bitmap: Bitmap): ScannedReceiptData? {
        return withContext(Dispatchers.IO) {
            try {
                // 壓縮至最大 1024px，降低傳輸量以加快辨識速度
                val maxSize = 1024
                val resized = if (bitmap.width > maxSize || bitmap.height > maxSize) {
                    val scale = minOf(maxSize.toFloat() / bitmap.width, maxSize.toFloat() / bitmap.height)
                    android.graphics.Bitmap.createScaledBitmap(
                        bitmap,
                        (bitmap.width * scale).toInt(),
                        (bitmap.height * scale).toInt(),
                        true
                    )
                } else bitmap

                val prompt = """
                    請分析這張發票或收據圖片，並以 JSON 格式回傳以下資訊：
                    {
                      "title": "商店名稱或消費品項",
                      "amount": 金額數字(不含貨幣符號),
                      "currency": "貨幣代碼(TWD/JPY/USD/KRW/EUR/CNY)",
                      "category": "消費類別(餐飲/交通/購物/住宿/景點/其他)",
                      "date": "日期(yyyy/MM/dd格式，若無法辨識則留空)"
                    }
                    若無法辨識金額，amount 請填 0。
                """.trimIndent()

                val response = getJsonModel().generateContent(
                    content {
                        image(resized)
                        text(prompt)
                    }
                )
                val jsonString = response.text ?: return@withContext null
                val obj = JSONObject(jsonString)
                ScannedReceiptData(
                    title = obj.optString("title", ""),
                    amount = obj.optDouble("amount", 0.0),
                    currency = obj.optString("currency", "TWD"),
                    category = obj.optString("category", "其他"),
                    date = obj.optString("date", "")
                )
            } catch (e: Exception) {
                Log.e("Gemini", "scanReceipt Error: ${e.message}")
                null
            }
        }
    }

    // ===== 行程顧問模式：帶入行程內容的對話 =====
    suspend fun chatWithTripContext(
        history: List<ChatMessage>,
        userMessage: String,
        trip: Trip,
        events: List<TripEvent>
    ): String {
        return withContext(Dispatchers.IO) {
            try {
                val historyPrompt = history.takeLast(10).joinToString("\n") { msg ->
                    if (msg.fromUser) "User: ${msg.content}" else "AI: ${msg.content}"
                }

                val eventsByDay = events.groupBy { it.day }.toSortedMap()
                val tripContext = buildString {
                    appendLine("行程名稱：${trip.name}")
                    appendLine("目的地：${trip.destination}")
                    appendLine("日期：${trip.dateRange}，共 ${trip.days} 天")
                    appendLine()
                    if (eventsByDay.isEmpty()) {
                        appendLine("（此行程尚無任何活動安排）")
                    } else {
                        eventsByDay.forEach { (day, dayEvents) ->
                            appendLine("DAY $day：")
                            dayEvents.sortedBy { it.time }.forEach { ev ->
                                appendLine("  [${ev.id}] ${ev.time} - ${ev.title}（${ev.type}）：${ev.description}")
                            }
                        }
                    }
                }

                val prompt = """
                    你是一位專業 AI 旅遊顧問，協助使用者調整現有旅遊行程。

                    【當前行程】
                    $tripContext

                    【對話歷史】
                    $historyPrompt

                    User: $userMessage

                    請用繁體中文回覆，適當使用 Emoji 增加親切感。

                    若使用者要求修改行程（新增、修改、刪除活動），請在回覆正文之後，附上以下格式的 JSON 區塊：
                    ```json
                    {
                      "has_changes": true,
                      "changes": [
                        {
                          "action": "add",
                          "event_id": "",
                          "day": 1,
                          "time": "14:00",
                          "title": "活動名稱",
                          "description": "活動說明",
                          "type": "ATTRACTION"
                        }
                      ]
                    }
                    ```
                    action 只能填 add / update / remove。
                    update 和 remove 時，event_id 必須填寫上面行程中括號內的 ID。
                    type 只能用：ATTRACTION / FOOD / TRANSPORT / HOTEL / SHOPPING / ACTIVITY / REST / OTHER。
                    若不需要修改行程，請勿輸出 JSON 區塊。

                    AI:
                """.trimIndent()

                val response = getTextModel().generateContent(prompt)
                response.text?.trim() ?: "抱歉，目前無法回應，請稍後再試。"
            } catch (e: Exception) {
                Log.e("Gemini", "chatWithTripContext Error: ${e.message}")
                "連線錯誤，請檢查網路或 API Key。"
            }
        }
    }

    // ✅ [新增] 聊天功能 (支援上下文)
    suspend fun chat(history: List<ChatMessage>, userMessage: String): String {
        return withContext(Dispatchers.IO) {
            try {
                // 將歷史訊息轉換為 Prompt 格式，讓 AI 懂上下文
                val historyPrompt = history.joinToString("\n") { msg ->
                    if (msg.fromUser) "User: ${msg.content}" else "AI: ${msg.content}"
                }

                val prompt = """
                    你是一位專業、熱情且幽默的 AI 旅遊顧問。
                    請根據以下對話歷史回答使用者的問題。
                    回答請簡潔有力，並適當使用 Emoji 增加親切感。
                    
                    [對話歷史]
                    $historyPrompt
                    
                    User: $userMessage
                    AI: 
                """.trimIndent()

                val response = getTextModel().generateContent(prompt)
                response.text?.trim() ?: "抱歉，我現在無法思考，請稍後再試。"
            } catch (e: Exception) {
                Log.e("Gemini", "Chat Error: ${e.message}")
                "連線錯誤，請檢查網路或 API Key。"
            }
        }
    }

}