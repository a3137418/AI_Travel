//package com.example.gemini_travel
//
//import android.util.Log
//import kotlinx.coroutines.Dispatchers
//import kotlinx.coroutines.withContext
//import org.json.JSONArray
//import org.json.JSONException
//import org.json.JSONObject
//import java.io.BufferedReader
//import java.io.InputStreamReader
//import java.io.OutputStreamWriter
//import java.net.HttpURLConnection
//import java.net.SocketTimeoutException
//import java.net.URL
//import java.net.UnknownHostException
//import java.util.UUID
//
///**
// * Azure OpenAI GPT-4o API Helper
// */
//object OpenAIHelper_self {
//
//    // ⚠️ 請將 API Key 改成從安全的地方讀取
//    // 可以使用 BuildConfig、local.properties 或環境變數
//    private const val API_KEY = BuildConfig.OPENAI_API_KEY // 替換成您的 OpenAI API Key
//
//    private const val API_URL = "https://a3137-mind70i4-swedencentral.cognitiveservices.azure.com/openai/v1/chat/completions"
//    private const val MODEL = "gpt-4o" // 使用 GPT-4o 模型
//
//    /**
//     * 通用的 OpenAI API 呼叫函數
//     */
//    private suspend fun callOpenAI(
//        prompt: String,
//        temperature: Float = 0.7f,
//        maxTokens: Int = 1000
//    ): String {
//        return withContext(Dispatchers.IO) {
//            var connection: HttpURLConnection? = null
//            try {
//                // ✅ 檢查 API Key
//                if (API_KEY == "YOUR_OPENAI_API_KEY_HERE" || API_KEY.isBlank()) {
//                    return@withContext "錯誤：請設定正確的 OpenAI API Key"
//                }
//
//                // 建立連線
//                val url = URL(API_URL)
//                connection = url.openConnection() as HttpURLConnection
//                connection.requestMethod = "POST"
//                connection.setRequestProperty("Content-Type", "application/json")
//                connection.setRequestProperty("Authorization", "Bearer $API_KEY")
//                connection.doOutput = true
//                connection.connectTimeout = 30000 // 30 秒超時
//                connection.readTimeout = 30000
//
//                // 建立請求 JSON
//                val requestBody = JSONObject().apply {
//                    put("model", MODEL)
//                    put("messages", JSONArray().apply {
//                        put(JSONObject().apply {
//                            put("role", "user")
//                            put("content", prompt)
//                        })
//                    })
//                    put("temperature", temperature)
//                    put("max_tokens", maxTokens)
//                }
//
//                // ✅ 記錄請求（調試用）
//                println("OpenAI Request: ${requestBody.toString()}")
//
//                // 發送請求
//                OutputStreamWriter(connection.outputStream).use { writer ->
//                    writer.write(requestBody.toString())
//                    writer.flush()
//                }
//
//                // 讀取回應
//                val responseCode = connection.responseCode
//                println("OpenAI Response Code: $responseCode")
//
//                if (responseCode == HttpURLConnection.HTTP_OK) {
//                    val response = BufferedReader(InputStreamReader(connection.inputStream)).use { reader ->
//                        reader.readText()
//                    }
//
//                    // ✅ 檢查回應是否為空
//                    if (response.isBlank()) {
//                        return@withContext "錯誤：API 回應為空"
//                    }
//
//                    println("OpenAI Response: $response")
//
//                    // 解析 JSON 回應
//                    try {
//                        val jsonResponse = JSONObject(response)
//                        val choices = jsonResponse.getJSONArray("choices")
//                        if (choices.length() > 0) {
//                            val message = choices.getJSONObject(0).getJSONObject("message")
//                            val content = message.getString("content").trim()
//                            if (content.isBlank()) {
//                                "錯誤：AI 回應內容為空"
//                            } else {
//                                content
//                            }
//                        } else {
//                            "錯誤：AI 沒有生成任何回應"
//                        }
//                    } catch (e: Exception) {
//                        println("JSON 解析錯誤: ${e.message}")
//                        "錯誤：無法解析 API 回應 - ${e.message}"
//                    }
//                } else {
//                    // 讀取錯誤訊息
//                    val errorStream = connection.errorStream
//                    val errorResponse = if (errorStream != null) {
//                        BufferedReader(InputStreamReader(errorStream)).use { it.readText() }
//                    } else {
//                        "無詳細錯誤訊息"
//                    }
//
//                    println("OpenAI Error Response: $errorResponse")
//
//                    // ✅ 解析常見錯誤
//                    when (responseCode) {
//                        401 -> "錯誤：API Key 無效或未授權"
//                        429 -> "錯誤：請求過於頻繁，請稍後再試"
//                        500, 502, 503 -> "錯誤：OpenAI 伺服器暫時無法回應"
//                        else -> "API 錯誤 ($responseCode): $errorResponse"
//                    }
//                }
//            } catch (e: UnknownHostException) {
//                println("網路錯誤: ${e.message}")
//                "錯誤：無法連接到 OpenAI 伺服器，請檢查網路連線"
//            } catch (e: SocketTimeoutException) {
//                println("超時錯誤: ${e.message}")
//                "錯誤：連線超時，請檢查網路狀況"
//            } catch (e: JSONException) {
//                println("JSON 錯誤: ${e.message}")
//                "錯誤：回應格式異常 - ${e.message}"
//            } catch (e: Exception) {
//                e.printStackTrace()
//                println("未知錯誤: ${e.javaClass.simpleName} - ${e.message}")
//                "連線錯誤：${e.javaClass.simpleName} - ${e.message}"
//            } finally {
//                connection?.disconnect()
//            }
//        }
//    }
//
//    // 1. 翻譯功能
//    suspend fun translate(text: String, sourceLang: String, targetLang: String): String {
//        val prompt = """
//            請將以下這段 $sourceLang 文字翻譯成 $targetLang。
//            只需要給出翻譯後的結果，不要包含發音、羅馬拼音或任何額外解釋。
//            如果原文無法識別或無意義，請回傳「無法翻譯」。
//
//            原文：$text
//        """.trimIndent()
//        // 翻譯通常不需要太高的隨機性，temperature 設低一點比較準確
//        return callOpenAI(prompt, temperature = 0.3f, maxTokens = 500)
//    }
//
//    // 2. 行程規劃功能
//    suspend fun planTrip(
//        destination: String,
//        days: Int,
//        budget: Float,
//        style: String,
//        extraRequirements: String // 新增：額外需求
//    ): AIItinerary? {
//        val prompt = """
//            你是一位資深的導遊，可以人們規劃詳細的客製化行程，
//            請為我規劃一個 $destination 的 $days 天旅行，預算約台幣 ${budget.toInt()} 元，風格：$style。
//
//            使用者有以下特別需求，請務必包含在行程中：
//            $extraRequirements
//
//            請嚴格遵守以下 JSON 格式回傳（不要包含 Markdown ```json 標記，只回傳純 JSON）：
//            {
//              "tripName": "充滿創意的行程標題",
//              "description": "約50字的行程總結與預算建議",
//              "days": [
//                {
//                  "day": 1,
//                  "events": [
//                    { "time": "09:00", "title": "活動標題", "description": "簡短說明", "type": "TRANSPORT" },
//                    { "time": "10:30", "title": "景點名稱", "description": "說明", "type": "ATTRACTION" },
//                    { "time": "12:00", "title": "餐廳名稱", "description": "說明", "type": "FOOD" },
//                    { "time": "14:00", "title": "飯店名稱", "description": "入住", "type": "HOTEL" }
//                  ]
//                }
//              ]
//            }
//            注意：type 只能是 ATTRACTION, FOOD, TRANSPORT, HOTEL 其中之一。
//        """.trimIndent()
//
//        val jsonString = callOpenAI(prompt, temperature = 0.7f, maxTokens = 3000)
//        if (jsonString.isBlank() || jsonString.startsWith("錯誤") || jsonString.startsWith("連線錯誤")) {
//            return null
//        }
//
//        return try {
//            // 清理 Markdown 標記 (有些模型會習慣加 ```json)
//            val cleanJson = jsonString.replace("```json", "").replace("```", "").trim()
//            val jsonObject = JSONObject(cleanJson)
//
//            val tripName = jsonObject.optString("tripName", "AI 推薦行程")
//            val description = jsonObject.optString("description", "")
//            val daysJson = jsonObject.optJSONArray("days")
//
//            val dailyPlans = mutableListOf<AIDailyPlan>()
//
//            if (daysJson != null) {
//                for (i in 0 until daysJson.length()) {
//                    val dayObj = daysJson.getJSONObject(i)
//                    val dayIndex = dayObj.optInt("day", i + 1)
//                    val eventsJson = dayObj.optJSONArray("events")
//
//                    val events = mutableListOf<AIEvent>()
//                    if (eventsJson != null) {
//                        for (j in 0 until eventsJson.length()) {
//                            val evObj = eventsJson.getJSONObject(j)
//                            events.add(AIEvent(
//                                time = evObj.optString("time", "00:00"),
//                                title = evObj.optString("title", "未命名活動"),
//                                description = evObj.optString("description", ""),
//                                type = evObj.optString("type", "ATTRACTION")
//                            ))
//                        }
//                    }
//                    dailyPlans.add(AIDailyPlan(dayIndex, events))
//                }
//            }
//
//            AIItinerary(tripName, description, dailyPlans)
//        } catch (e: Exception) {
//            Log.e("OpenAI", "Parsing Error: ${e.message}")
//            null
//        }
//    }
//
//    // 3. [新增] 交通查詢功能
//    suspend fun queryTransportation(origin: String, destination: String, date: String): String {
//        val prompt = """
//            我想查詢交通方式：
//            從：$origin
//            到：$destination
//            出發時間：$date (如果未填則假設為近期)
//
//            請列出 2-3 種推薦的交通方式（例如：新幹線、飛機、巴士、電車）。
//
//            每種方式請包含：
//            1. 【方式名稱】（如 JR 新幹線）
//            2. 預估時間
//            3. 預估費用（當地貨幣）
//            4. 優缺點簡評
//
//            請用繁體中文回答，格式清晰易讀，不要使用 Markdown 程式碼區塊。
//        """.trimIndent()
//
//        return callOpenAI(prompt, temperature = 0.5f, maxTokens = 1500)
//    }
//
//    // 4. [新增] 航班資訊查詢功能
//    suspend fun queryFlightInfo(airline: String, flightNumber: String): String {
//        val prompt = """
//            請幫我查詢航班資訊：
//            航空公司/路線：$airline
//            班次/航班號碼：$flightNumber
//
//            請提供以下資訊（如果無法查詢到即時動態，請提供表定的一般資訊）：
//            1. 起飛機場 與 抵達機場
//            2. 表定起飛時間 與 抵達時間
//            3. 航廈資訊 (Terminal)
//            4. 飛行時間長度
//            5. 機型 (若有資料)
//
//            請用繁體中文回答，格式清晰易讀，不要使用 Markdown 程式碼區塊。
//        """.trimIndent()
//
//        return callOpenAI(prompt, temperature = 0.5f, maxTokens = 1000)
//    }
//    /**
//     * 5. 基於地點與需求的推薦功能
//     * @param location 使用者目前的位置 (例如: "台北市信義區")
//     * @param category 推薦類別 (spot, food, hotel)
//     * @param requirements 使用者的額外需求 (例如: "有素食", "適合親子")
//     */
//    suspend fun recommendPlaces(location: String, category: String, requirements: String = ""): List<Place> {
//        val categoryText = when (category) {
//            "food" -> "美食餐廳、在地小吃"
//            "hotel" -> "住宿、飯店、民宿"
//            else -> "旅遊景點"
//        }
//
//        val typeEnumName = when (category) {
//            "food" -> "RESTAURANT"
//            "hotel" -> "HOTEL"
//            else -> "ATTRACTION"
//        }
//
//        // ✅ 根據有無需求調整 Prompt
//        val requirementPrompt = if (requirements.isNotBlank()) {
//            "使用者有以下特別需求，請務必優先推薦符合的項目：$requirements"
//        } else {
//            "無特別需求，請推薦最熱門或評價最高的項目。"
//        }
//
//        val prompt = """
//            我目前在「$location」。
//            請推薦 6 個附近的「$categoryText」。
//            $requirementPrompt
//
//            請嚴格遵守以下 JSON 格式回傳一個陣列（不要包含 Markdown 標記）：
//            [
//              {
//                "name": "地點名稱",
//                "description": "請提供約 80~100 字的詳細介紹，需包含為何符合使用者需求的理由。",
//                "rating": 4.5,
//                "location": "地址或區域",
//                "emoji": "代表該地點的 Emoji",
//                "keywords": "3個英文關鍵字，用逗號分隔，用於搜尋圖片 (例如: 'tokyo,temple,red')"
//              }
//            ]
//        """.trimIndent()
//
//        val jsonString = callOpenAI(prompt, temperature = 0.7f, maxTokens = 3000)
//
//        if (jsonString.isBlank() || jsonString.startsWith("錯誤")) {
//            return emptyList()
//        }
//
//        return try {
//            val cleanJson = jsonString.replace("```json", "").replace("```", "").trim()
//            val jsonArray = JSONArray(cleanJson)
//            val places = mutableListOf<Place>()
//
//            for (i in 0 until jsonArray.length()) {
//                val obj = jsonArray.getJSONObject(i)
//                places.add(
//                    Place(
//                        id = UUID.randomUUID().toString(),
//                        name = obj.optString("name", "未命名"),
//                        type = try { PlaceType.valueOf(typeEnumName) } catch (e: Exception) { PlaceType.ATTRACTION },
//                        rating = obj.optDouble("rating", 4.0),
//                        location = obj.optString("location", location),
//                        description = obj.optString("description", "暫無介紹"),
//                        imageEmoji = obj.optString("emoji", "📍"),
//                        photoKeywords = obj.optString("keywords", "travel,view")
//                    )
//                )
//            }
//            places
//        } catch (e: Exception) {
//            Log.e("OpenAI", "Recommend Parse Error: ${e.message}")
//            emptyList()
//        }
//    }
//}