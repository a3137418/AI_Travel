package com.example.gemini_travel

import androidx.compose.ui.graphics.vector.ImageVector
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class Trip(
    val id: String = "",
    val name: String = "",
    val dateRange: String = "",
    val days: Int = 0,
    val destination: String = "",
    val coverEmoji: String = "✈️",
    val totalBudget: Double = 0.0,
    val customCoverUrl: String? = null // 自訂封面 (無值則抓 Google)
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
    val seat: String = "尚未劃位",
    val price: Double = 0.0,
    val currency: String = "TWD"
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
    val type: EventType = EventType.ATTRACTION,
    val customPhotoUrl: String? = null // 自訂活動照 (無值則抓 Google)
)

// ✅ 豐富活動類型 (共 8 種)
enum class EventType {
    ATTRACTION, // 景點
    FOOD,       // 美食
    TRANSPORT,  // 交通
    HOTEL,      // 住宿
    SHOPPING,   // 購物
    ACTIVITY,   // 體驗
    REST,       // 休息
    OTHER       // 其他
}

data class Place(
    val id: String = "",
    val name: String = "",
    val type: PlaceType = PlaceType.ATTRACTION,
    val rating: Double = 0.0,
    val location: String = "",
    val description: String = "",
    val imageEmoji: String = "",
    val photoKeywords: String = "travel,view"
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
    var email: String = "",
    var homeCity: String = "台北",
    var defaultCurrency: String = "TWD"
)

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
    val type: String
)