package com.example.gemini_travel

import androidx.compose.ui.graphics.vector.ImageVector
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

// ... (保留原本的 Trip, Ticket, Expense 等類別，不要刪除) ...
// 請將以下 AI 相關的新模型加入到檔案末尾

data class Trip(
    val id: String = "",
    val name: String = "",
    val dateRange: String = "",
    val days: Int = 0,
    val destination: String = "",
    val coverEmoji: String = "✈️",
    val totalBudget: Double = 0.0
) {
    fun getStartDate(): Date? {
        return try {
            if (dateRange.isBlank()) return null
            val datePart = dateRange.split(" - ")[0].replace(" 起", "")
            SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).parse(datePart)
        } catch (e: Exception) {
            null
        }
    }
}

data class Ticket(
    val id: String = "",
    val tripId: String = "",
    val type: TicketType = TicketType.FLIGHT,
    val route: String = "",
    val date: String = "",
    val provider: String = "",
    val isExpired: Boolean = false,
    val seat: String = "尚未劃位"
)

enum class TicketType { FLIGHT, TRAIN, BUS }

data class Expense(
    val id: String = "",
    val tripId: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val currency: String = "TWD",
    val category: String = "其他",
    val date: String = ""
)

data class TripEvent(
    val id: String = "",
    val tripId: String = "",
    val day: Int = 1,
    val time: String = "",
    val title: String = "",
    val description: String = "",
    val type: EventType = EventType.ATTRACTION
)

enum class EventType { ATTRACTION, FOOD, TRANSPORT, HOTEL }

data class Place(
    val id: String = "",
    val name: String = "",
    val type: PlaceType = PlaceType.ATTRACTION,
    val rating: Double = 0.0,
    val location: String = "",
    val description: String = "",
    val imageEmoji: String = ""
)

enum class PlaceType { RESTAURANT, ATTRACTION }

data class WeatherInfo(
    val location: String,
    val temp: Int,
    val condition: String,
    val icon: ImageVector,
    val description: String
)

data class PackingItem(
    val id: String = UUID.randomUUID().toString(),
    var name: String = "",
    var isChecked: Boolean = false
)

data class UserProfile(
    var name: String = "Traveler",
    var email: String = ""
)

// --- 新增：AI 回傳資料結構 ---
data class AIItinerary(
    val tripName: String,
    val description: String,
    val dailyPlans: List<AIDailyPlan>
)

data class AIDailyPlan(
    val day: Int,
    val events: List<AIEvent>
)

data class AIEvent(
    val time: String,
    val title: String,
    val description: String,
    val type: String // 對應 EventType 的字串 (ATTRACTION, FOOD, TRANSPORT, HOTEL)
)