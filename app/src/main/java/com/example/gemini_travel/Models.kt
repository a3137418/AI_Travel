package com.example.gemini_travel

import androidx.compose.ui.graphics.vector.ImageVector
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class Trip(
    val id: String,
    val name: String,
    val dateRange: String,
    val days: Int,
    val destination: String,
    val coverEmoji: String,
    val totalBudget: Double = 0.0
) {
    fun getStartDate(): Date? {
        return try {
            val datePart = dateRange.split(" - ")[0].replace(" 起", "")
            SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).parse(datePart)
        } catch (e: Exception) {
            null
        }
    }
}

data class Ticket(
    val id: String,
    val tripId: String,
    val type: TicketType,
    val route: String,
    val date: String,
    val provider: String,
    val isExpired: Boolean = false,
    val seat: String = "尚未劃位"
)

enum class TicketType { FLIGHT, TRAIN, BUS }

data class Expense(
    val id: String,
    val tripId: String,
    val title: String,
    val amount: Double,
    val currency: String,
    val category: String,
    val date: String
)

data class TripEvent(
    val id: String,
    val tripId: String,
    val day: Int,
    val time: String,
    val title: String,
    val description: String,
    val type: EventType
)

enum class EventType { ATTRACTION, FOOD, TRANSPORT, HOTEL }

data class Place(
    val id: String,
    val name: String,
    val type: PlaceType,
    val rating: Double,
    val location: String,
    val description: String,
    val imageEmoji: String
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
    var name: String,
    var isChecked: Boolean = false
)

data class UserProfile(var name: String, var email: String)