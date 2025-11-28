package com.example.gemini_travel

import com.google.genai.Client
import com.google.genai.types.GenerateContentConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object GeminiHelper2 {

    // 建議改成從 BuildConfig 或 local.properties 讀，不要寫死在程式碼
    private const val API_KEY = "AIzaSyAOipnHfq1qkhhpVSGBdJgVlREmT5yZa6w"

    // 新 SDK：用 Client 而不是 GenerativeModel
    private val client: Client by lazy {
        Client.builder()
            .apiKey(API_KEY)   // 使用 Gemini Developer API
            .build()
    }

    // 1. 翻譯功能
    suspend fun translate(text: String, targetLang: String = "日文"): String {
        return withContext(Dispatchers.IO) {
            try {
                val prompt = """
                    請將以下文字翻譯成$targetLang，
                    只需給出翻譯結果，不要包含發音或額外解釋：
                    
                    $text
                """.trimIndent()

                // 新 SDK 的參數設定用 GenerateContentConfig
                val config = GenerateContentConfig.builder()
                    .temperature(0.7f)      // 類似你原本的 generationConfig.temperature
                    .build()

                val response = client.models.generateContent(
                    "gemini-2.5-flash",     // 建議使用較新的模型名稱 :contentReference[oaicite:1]{index=1}
                    prompt,
                    config
                )

                val result = response.text()
                if (result.isNullOrBlank()) "翻譯失敗" else result.trim()
            } catch (e: Exception) {
                e.printStackTrace()
                "連線錯誤：${e.localizedMessage}"
            }
        }
    }

    // 2. 行程規劃功能
    suspend fun planTrip(
        destination: String,
        days: Int,
        budget: Float,
        style: String
    ): String {
        return withContext(Dispatchers.IO) {
            try {
                val prompt = """
                    請為我規劃一個 $destination 的 $days 天旅行。
                    預算約為台幣 $budget 元。
                    旅遊風格偏好：$style。
                    
                    請依照以下格式回傳（不要有 Markdown 符號）：
                    標題：[一句吸引人的行程名稱]
                    [第一天]：上午...下午...晚上...
                    [第二天]：...
                    (依此類推)
                """.trimIndent()

                val config = GenerateContentConfig.builder()
                    .temperature(0.8f)
                    .maxOutputTokens(1024)  // 控制回傳長度 :contentReference[oaicite:2]{index=2}
                    .build()

                val response = client.models.generateContent(
                    "gemini-2.5-flash",
                    prompt,
                    config
                )

                val result = response.text()
                if (result.isNullOrBlank()) "規劃失敗，AI 暫時無法回應。" else result.trim()
            } catch (e: Exception) {
                e.printStackTrace()
                "連線錯誤：${e.localizedMessage}"
            }
        }
    }
}
