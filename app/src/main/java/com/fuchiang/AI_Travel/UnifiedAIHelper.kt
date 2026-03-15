package com.fuchiang.AI_Travel

import android.graphics.Bitmap

object UnifiedAIHelper {

    suspend fun translate(text: String, sourceLang: String, targetLang: String): String {
        return if (MockData.selectedAIModel.value == "GPT-4o") OpenAIHelper.translate(text, sourceLang, targetLang)
        else GeminiHelper.translate(text, sourceLang, targetLang)
    }

    suspend fun planTrip(destination: String, days: Int, budget: Float, style: String, extraRequirements: String): AIItinerary? {
        return if (MockData.selectedAIModel.value == "GPT-4o") OpenAIHelper.planTrip(destination, days, budget, style, extraRequirements)
        else GeminiHelper.planTrip(destination, days, budget, style, extraRequirements)
    }

    suspend fun recommendPlaces(location: String, category: String, requirements: String): List<Place> {
        return if (MockData.selectedAIModel.value == "GPT-4o") OpenAIHelper.recommendPlaces(location, category, requirements)
        else GeminiHelper.recommendPlaces(location, category, requirements)
    }

    suspend fun queryTransportation(origin: String, destination: String, date: String): String {
        return if (MockData.selectedAIModel.value == "GPT-4o") OpenAIHelper.queryTransportation(origin, destination, date)
        else GeminiHelper.queryTransportation(origin, destination, date)
    }

    // ✅ 5. [新增] 統一的打包清單生成介面
    suspend fun generatePackingList(destination: String, days: Int, dateRange: String): List<String> {
        return if (MockData.selectedAIModel.value == "GPT-4o") {
            OpenAIHelper.generatePackingList(destination, days, dateRange)
        } else {
            GeminiHelper.generatePackingList(destination, days, dateRange)
        }
    }

    // 6. 聊天
    suspend fun chatWithTripContext(
        history: List<ChatMessage>,
        userMessage: String,
        trip: Trip,
        events: List<TripEvent>
    ): String = GeminiHelper.chatWithTripContext(history, userMessage, trip, events)

    suspend fun chat(history: List<ChatMessage>, userMessage: String): String {
        // OpenAI 暫時只實作單次對話，完整歷史需自行擴充
        return if (MockData.selectedAIModel.value == "GPT-4o") "OpenAI Chat 尚未完整實作"
        else GeminiHelper.chat(history, userMessage)
    }

    // 7. Feature 3: 智慧發票掃描 (僅支援 Gemini Vision)
    suspend fun scanReceipt(bitmap: Bitmap): ScannedReceiptData? {
        return GeminiHelper.scanReceipt(bitmap)
    }
}