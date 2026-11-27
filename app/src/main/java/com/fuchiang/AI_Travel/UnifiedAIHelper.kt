package com.fuchiang.AI_Travel

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

/**
 * 統一 AI 入口（改版）
 * 所有 AI 功能都透過 AIProviderManager，
 * 使用者只要輸入任一家 AI 的 API Key（Gemini / OpenAI / Claude / Grok / DeepSeek / Groq / Mistral / OpenRouter）即可使用，
 * 模型會依該 Key 可用的模型自動挑選，模型下架時自動切換。
 */
object UnifiedAIHelper {

    private const val TAG = "UnifiedAIHelper"

    /** 是否已有可用的 Key（新設定或舊版設定都算） */
    fun hasAnyKey(): Boolean =
        AIProviderManager.isConfigured() ||
                MockData.userGeminiApiKey.value.isNotBlank() ||
                MockData.userOpenAiApiKey.value.isNotBlank()

    /**
     * 舊版使用者只在 MockData 存過 Gemini / OpenAI Key：
     * 第一次呼叫時自動搬到 AIProviderManager（自動偵測 + 抓模型清單）
     */
    private suspend fun ensureConfigured() {
        if (AIProviderManager.isConfigured()) return
        val preferOpenAI = MockData.selectedAIModel.value == "GPT-4o"
        val legacyKeys = listOf(
            if (preferOpenAI) MockData.userOpenAiApiKey.value else MockData.userGeminiApiKey.value,
            if (preferOpenAI) MockData.userGeminiApiKey.value else MockData.userOpenAiApiKey.value
        ).filter { it.isNotBlank() }

        var lastError: Exception? = null
        for (key in legacyKeys) {
            try {
                AIProviderManager.setupKey(key)
                Log.d(TAG, "已將舊版 API Key 轉移到新設定：${AIProviderManager.currentProvider?.displayName}")
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: AIApiException(0, "請先到「個人中心 → AI 模型設定」輸入 API Key")
    }

    private suspend fun ask(prompt: String, system: String? = null): String {
        ensureConfigured()
        return AIProviderManager.ask(prompt, system)
    }

    // 1. 翻譯
    suspend fun translate(text: String, sourceLang: String, targetLang: String): String = try {
        ask(
            """
            請將以下這段 $sourceLang 文字翻譯成 $targetLang。
            直接給出翻譯結果，不要包含任何解釋、引號或拼音。
            原文：$text
            """.trimIndent()
        ).ifBlank { "翻譯失敗" }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Translate Error", e)
        "翻譯失敗：${AIProviderManager.friendlyMessage(e)}"
    }

    // 2. 行程規劃
    suspend fun planTrip(destination: String, days: Int, budget: Float, style: String, extraRequirements: String): AIItinerary? = try {
        val reply = ask(
            """
            你是一個專業的旅遊規劃師。請為我規劃一個 $destination 的 $days 天旅行。
            預算約為台幣 ${budget.toInt()} 元，旅遊風格：$style。
            使用者額外需求：$extraRequirements

            請嚴格依照以下 JSON 結構回傳 (不要 Markdown，純 JSON，不要任何其他文字)：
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
        )
        parseItinerary(AIProviderManager.extractJson(reply))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Plan Trip Error: ${AIProviderManager.friendlyMessage(e)}", e)
        null
    }

    private fun parseItinerary(json: String): AIItinerary {
        val obj = JSONObject(json)
        val dailyPlans = mutableListOf<AIDailyPlan>()
        val daysJson = obj.optJSONArray("dailyPlans")
        if (daysJson != null) {
            for (i in 0 until daysJson.length()) {
                val dayObj = daysJson.getJSONObject(i)
                val events = mutableListOf<AIEvent>()
                val eventsJson = dayObj.optJSONArray("events")
                if (eventsJson != null) {
                    for (j in 0 until eventsJson.length()) {
                        val ev = eventsJson.getJSONObject(j)
                        events.add(
                            AIEvent(
                                time = ev.optString("time", "00:00"),
                                title = ev.optString("title", "未命名活動"),
                                description = ev.optString("description", ""),
                                type = ev.optString("type", "ATTRACTION")
                            )
                        )
                    }
                }
                dailyPlans.add(AIDailyPlan(dayObj.optInt("day", i + 1), events))
            }
        }
        return AIItinerary(
            obj.optString("tripName", "AI 推薦行程"),
            obj.optString("description", ""),
            dailyPlans
        )
    }

    // 3. 地點推薦
    suspend fun recommendPlaces(location: String, category: String, requirements: String): List<Place> = try {
        val categoryText = when (category) { "food" -> "美食餐廳"; "hotel" -> "住宿飯店"; else -> "旅遊景點" }
        val requirementText = if (requirements.isNotBlank()) "特別需求：$requirements" else ""
        val reply = ask(
            """
            我目前在「$location」。$requirementText
            請推薦 10 個附近的「$categoryText」。
            請只回傳 JSON 陣列，不要任何其他文字，格式如下：
            [
              { "name": "地點名稱", "description": "詳細介紹", "rating": 4.5, "location": "地址或區域", "emoji": "📍", "keywords": "關鍵字" }
            ]
            """.trimIndent()
        )
        val json = AIProviderManager.extractJson(reply)
        // 有些模型會包成 { "places": [...] }
        val arr = if (json.trimStart().startsWith("{")) {
            val o = JSONObject(json)
            o.keys().asSequence().mapNotNull { o.optJSONArray(it) }.firstOrNull() ?: JSONArray()
        } else JSONArray(json)

        val typeEnum = if (category == "food") PlaceType.RESTAURANT else PlaceType.ATTRACTION
        (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.map { o ->
            Place(
                java.util.UUID.randomUUID().toString(),
                o.optString("name"),
                typeEnum,
                o.optDouble("rating", 4.0),
                o.optString("location"),
                o.optString("description"),
                o.optString("emoji", "📍"),
                o.optString("keywords", "view")
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Recommend Error: ${AIProviderManager.friendlyMessage(e)}", e)
        emptyList()
    }

    // 4. 交通查詢
    suspend fun queryTransportation(origin: String, destination: String, date: String): String = try {
        ask("我想從 $origin 到 $destination，時間 $date。請列出推薦的交通方式。").ifBlank { "無法查詢" }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        "查詢失敗：${AIProviderManager.friendlyMessage(e)}"
    }

    // 5. 打包清單
    suspend fun generatePackingList(destination: String, days: Int, dateRange: String): List<String> = try {
        val text = ask(
            """
            我要去 $destination 旅行 $days 天 (日期: $dateRange)。
            請列出 5-8 項必備的打包物品（例如衣物、證件、電子產品等）。
            請直接回傳物品名稱，用逗號分隔，不要有編號或額外文字。
            範例：護照, 變壓器, 暈車藥
            """.trimIndent()
        )
        text.split("[,，、\n]".toRegex())
            .map { it.trim().trimStart('-', '*', '•', ' ') }
            .filter { it.isNotBlank() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Packing List Error: ${AIProviderManager.friendlyMessage(e)}", e)
        emptyList()
    }

    // 6. 聊天（真正的多輪對話，各家 AI 都支援）
    suspend fun chat(history: List<ChatMessage>, userMessage: String): String = try {
        ensureConfigured()
        AIProviderManager.chat(
            buildMessages(history.takeLast(20), userMessage),
            system = "你是一位專業、熱情且幽默的 AI 旅遊顧問。請用繁體中文回答，簡潔有力，並適當使用 Emoji 增加親切感。"
        ).ifBlank { "抱歉，我現在無法思考，請稍後再試。" }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Chat Error", e)
        "⚠️ ${AIProviderManager.friendlyMessage(e)}"
    }

    // 7. 行程顧問模式：帶入行程內容的多輪對話（AI 可回傳修改 JSON）
    suspend fun chatWithTripContext(
        history: List<ChatMessage>,
        userMessage: String,
        trip: Trip,
        events: List<TripEvent>
    ): String = try {
        ensureConfigured()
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
        val system = """
            你是一位專業 AI 旅遊顧問，協助使用者調整現有旅遊行程。請用繁體中文回覆，適當使用 Emoji 增加親切感。

            【當前行程】
            $tripContext

            若使用者要求修改行程（新增、修改、刪除活動），請在回覆正文之後，附上以下格式的 JSON 區塊：
            ```json
            {
              "has_changes": true,
              "changes": [
                { "action": "add", "event_id": "", "day": 1, "time": "14:00", "title": "活動名稱", "description": "活動說明", "type": "ATTRACTION" }
              ]
            }
            ```
            action 只能填 add / update / remove。
            update 和 remove 時，event_id 必須填寫上面行程中括號內的 ID。
            type 只能用：ATTRACTION / FOOD / TRANSPORT / HOTEL / SHOPPING / ACTIVITY / REST / OTHER。
            若不需要修改行程，請勿輸出 JSON 區塊。
        """.trimIndent()
        AIProviderManager.chat(buildMessages(history.takeLast(10), userMessage), system)
            .ifBlank { "抱歉，目前無法回應，請稍後再試。" }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "chatWithTripContext Error", e)
        "⚠️ ${AIProviderManager.friendlyMessage(e)}"
    }

    // 8. 智慧發票掃描（各家支援圖片的模型都可用；DeepSeek / Groq 部分模型不支援圖片）
    suspend fun scanReceipt(bitmap: Bitmap): ScannedReceiptData? = try {
        ensureConfigured()
        val maxSize = 1024
        val resized = if (bitmap.width > maxSize || bitmap.height > maxSize) {
            val scale = minOf(maxSize.toFloat() / bitmap.width, maxSize.toFloat() / bitmap.height)
            Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true)
        } else bitmap
        val base64 = java.io.ByteArrayOutputStream().use { out ->
            resized.compress(Bitmap.CompressFormat.JPEG, 85, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        }
        val reply = AIProviderManager.ask(
            prompt = """
                請分析這張發票或收據圖片，只回傳 JSON（不要其他文字）：
                {
                  "title": "商店名稱或消費品項",
                  "amount": 金額數字(不含貨幣符號),
                  "currency": "貨幣代碼(TWD/JPY/USD/KRW/EUR/CNY)",
                  "category": "消費類別(餐飲/交通/購物/住宿/景點/其他)",
                  "date": "日期(yyyy/MM/dd格式，若無法辨識則留空)"
                }
                若無法辨識金額，amount 請填 0。
            """.trimIndent(),
            imageBase64 = base64,
            imageMimeType = "image/jpeg"
        )
        val obj = JSONObject(AIProviderManager.extractJson(reply))
        ScannedReceiptData(
            title = obj.optString("title", ""),
            amount = obj.optDouble("amount", 0.0).let { if (it.isNaN()) 0.0 else it },
            currency = obj.optString("currency", "TWD"),
            category = obj.optString("category", "其他"),
            date = obj.optString("date", "")
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "scanReceipt Error: ${AIProviderManager.friendlyMessage(e)}", e)
        null
    }

    /** 把 App 的聊天紀錄轉成 user / assistant 交替的訊息列表 */
    private fun buildMessages(history: List<ChatMessage>, userMessage: String): List<AIMessage> {
        val past = if (history.isNotEmpty() && history.last().fromUser && history.last().content == userMessage)
            history.dropLast(1) else history
        val messages = mutableListOf<AIMessage>()
        past.forEach { m ->
            val role = if (m.fromUser) "user" else "assistant"
            if (messages.isNotEmpty() && messages.last().role == role) {
                val last = messages.removeAt(messages.lastIndex)
                messages.add(last.copy(text = last.text + "\n" + m.content))
            } else messages.add(AIMessage(role, m.content))
        }
        while (messages.isNotEmpty() && messages.first().role != "user") messages.removeAt(0)
        if (messages.isNotEmpty() && messages.last().role == "user") {
            val last = messages.removeAt(messages.lastIndex)
            messages.add(last.copy(text = last.text + "\n" + userMessage))
        } else messages.add(AIMessage.user(userMessage))
        return messages
    }
}
