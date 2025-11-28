package com.example.gemini_travel

import androidx.compose.ui.graphics.vector.ImageVector
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

// 給所有欄位加上預設值，以符合 Firestore 序列化要求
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

// 以下為本地使用的輔助模型，不需要存入資料庫，維持原樣即可，但為了統一也加上預設值比較保險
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