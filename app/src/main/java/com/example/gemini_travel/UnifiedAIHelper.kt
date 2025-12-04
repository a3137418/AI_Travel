package com.example.gemini_travel

object UnifiedAIHelper {

    // 1. 翻譯 (修正：支援 sourceLang)
    suspend fun translate(text: String, sourceLang: String, targetLang: String): String {
        return if (MockData.selectedAIModel.value == "GPT-5-nano") {
            OpenAIHelper.translate(text, sourceLang, targetLang)
        } else {
            // ✅ 現在 GeminiHelper 也有 3 個參數的版本了，這裡不會報錯
            GeminiHelper.translate(text, sourceLang, targetLang)
        }
    }

    // 2. 行程規劃
    suspend fun planTrip(
        destination: String,
        days: Int,
        budget: Float,
        style: String,
        extraRequirements: String
    ): AIItinerary? {
        return if (MockData.selectedAIModel.value == "GPT-5-nano") {
            OpenAIHelper.planTrip(destination, days, budget, style, extraRequirements)
        } else {
            GeminiHelper.planTrip(destination, days, budget, style, extraRequirements)
        }
    }

    // 3. 地點推薦
    suspend fun recommendPlaces(
        location: String,
        category: String,
        requirements: String
    ): List<Place> {
        return if (MockData.selectedAIModel.value == "GPT-5-nano") {
            OpenAIHelper.recommendPlaces(location, category, requirements)
        } else {
            GeminiHelper.recommendPlaces(location, category, requirements)
        }
    }

    // 4. 交通查詢
    suspend fun queryTransportation(origin: String, destination: String, date: String): String {
        return if (MockData.selectedAIModel.value == "GPT-5-nano") {
            OpenAIHelper.queryTransportation(origin, destination, date)
        } else {
            GeminiHelper.queryTransportation(origin, destination, date)
        }
    }
    // ✅ [新增] 統一聊天介面
    suspend fun chat(history: List<ChatMessage>, userMessage: String): String {
        return if (MockData.selectedAIModel.value == "GPT-4o") {
            // OpenAI 部分若還沒實作 chat 歷史，暫時用單次問答，或您之後可補上
            // 這裡先簡單回傳 (若您有保留 OpenAIHelper，請比照 GeminiHelper 實作)
            "OpenAI 聊天功能尚未實作歷史紀錄，請先使用 Gemini。"
        } else {
            GeminiHelper.chat(history, userMessage)
        }
    }
}