package com.example.gemini_travel

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import java.util.UUID

object MockData {
    var userProfile = mutableStateOf(UserProfile("Traveler Andy", "andy@travelmate.com"))

    // 新增：全域的常用幣別清單 (支援新增刪除)
    val favoriteCurrencies = mutableStateListOf("TWD", "JPY", "USD", "KRW", "CNY", "EUR")

    val trips = mutableStateListOf(
        Trip("1", "東京春季賞櫻", "2025/03/25 - 2025/03/30", 5, "JP", "🌸", 150000.0),
        Trip("2", "京都古都巡禮", "2024/11/10 - 2024/11/15", 6, "JP", "🍁", 120000.0),
        Trip("3", "台北週末小旅行", "2025/05/10 - 2025/05/12", 3, "TW", "🥟", 15000.0)
    )

    // ... (保留原本的 tickets, expenses, tripEvents, places, weatherData, exchangeRates, packingList) ...
    // 為節省篇幅，以下資料保持不變，請保留您原本檔案中的內容
    val tickets = mutableStateListOf(
        Ticket("t1", "1", TicketType.FLIGHT, "TPE → NRT", "2025/03/25 09:00", "星宇航空 JX800", false, "12A"),
        Ticket("t2", "1", TicketType.TRAIN, "成田 → 上野", "2025/03/25 14:00", "Skyliner", false, "5車 3B"),
        Ticket("t3", "2", TicketType.FLIGHT, "KIX → TPE", "2024/11/15 10:00", "長榮航空 BR131", true, "45H")
    )

    val expenses = mutableStateListOf(
        Expense("e1", "1", "新宿格拉斯麗飯店", 25000.0, "JPY", "住宿", "2025/03/25"),
        Expense("e2", "1", "一蘭拉麵", 980.0, "JPY", "餐飲", "2025/03/25"),
        Expense("e3", "1", "Skyliner 車票", 2570.0, "JPY", "交通", "2025/03/25"),
        Expense("e4", "1", "迪士尼門票", 8900.0, "JPY", "景點", "2025/03/26"),
        Expense("e5", "1", "藥妝店採購", 12000.0, "JPY", "購物", "2025/03/27"),
        Expense("e6", "3", "鼎泰豐", 1500.0, "TWD", "餐飲", "2025/05/10")
    )

    val tripEvents = mutableStateListOf(
        TripEvent("ev1", "1", 1, "09:00", "抵達東京成田機場", "辦理入境手續、領取 JR Pass", EventType.TRANSPORT),
        TripEvent("ev2", "1", 1, "11:30", "搭乘 Skyliner 前往市區", "車程約 40 分鐘", EventType.TRANSPORT),
        TripEvent("ev3", "1", 1, "13:00", "飯店 Check-in", "新宿格拉斯麗飯店", EventType.HOTEL),
        TripEvent("ev4", "1", 1, "14:30", "新宿御苑賞櫻", "日本櫻花百選之一", EventType.ATTRACTION),
        TripEvent("ev5", "1", 1, "18:00", "歌舞伎町晚餐", "燒肉或居酒屋體驗", EventType.FOOD),
        TripEvent("ev6", "1", 2, "08:30", "前往迪士尼樂園", "搭乘 JR 線前往舞濱站", EventType.TRANSPORT),
        TripEvent("ev7", "1", 2, "09:30", "東京迪士尼樂園", "全日遊玩", EventType.ATTRACTION),
        TripEvent("ev8", "1", 2, "20:30", "夜間遊行與煙火", "城堡前廣場", EventType.ATTRACTION)
    )

    val places = listOf(
        Place("p1", "一蘭拉麵", PlaceType.RESTAURANT, 4.8, "東京", "日本人氣第一的豚骨拉麵", "🍜"),
        Place("p2", "晴空塔", PlaceType.ATTRACTION, 4.7, "東京", "東京必去地標，俯瞰全市美景", "🗼"),
        Place("p3", "淺草寺", PlaceType.ATTRACTION, 4.9, "東京", "體驗傳統江戶風情與雷門", "⛩️"),
        Place("p4", "築地市場", PlaceType.RESTAURANT, 4.6, "東京", "新鮮壽司與海鮮丼飯", "🍣"),
        Place("p5", "鼎泰豐", PlaceType.RESTAURANT, 4.9, "台北", "世界知名的黃金18摺小籠包", "🥟"),
        Place("p6", "台北101", PlaceType.ATTRACTION, 4.8, "台北", "曾經的世界最高樓", "🏢"),
        Place("p7", "清水寺", PlaceType.ATTRACTION, 4.9, "京都", "歷史悠久的木造寺院", "🏯"),
        Place("p8", "湯豆腐", PlaceType.RESTAURANT, 4.5, "京都", "京都特色精緻料理", "🍲")
    )

    val weatherData = mapOf(
        "現在位置" to WeatherInfo("桃園市", 23, "多雲", Icons.Outlined.Cloud, "天氣舒適，適合戶外活動"),
        "東京" to WeatherInfo("東京", 18, "晴時多雲", Icons.Outlined.WbSunny, "適合散步的好天氣"),
        "大阪" to WeatherInfo("大阪", 20, "晴天", Icons.Outlined.WbSunny, "陽光充足，注意防曬"),
        "台北" to WeatherInfo("台北", 25, "多雲短暫雨", Icons.Outlined.Cloud, "記得攜帶雨具"),
        "首爾" to WeatherInfo("首爾", 12, "陰天", Icons.Outlined.CloudQueue, "天氣稍涼，建議穿著外套"),
        "京都" to WeatherInfo("京都", 17, "多雲", Icons.Outlined.Cloud, "舒適的古都漫遊天氣")
    )

    val exchangeRates = mapOf("TWD" to 1.0, "JPY" to 4.64, "USD" to 0.031, "KRW" to 42.5, "EUR" to 0.029, "CNY" to 0.22, "GBP" to 0.025, "AUD" to 0.048, "CAD" to 0.043, "CHF" to 0.028)

    val packingList = mutableStateListOf(
        PackingItem(name = "護照"), PackingItem(name = "機票/車票"),
        PackingItem(name = "外幣/信用卡"), PackingItem(name = "行動電源"),
        PackingItem(name = "轉接頭"), PackingItem(name = "常備藥品"),
        PackingItem(name = "盥洗用品"), PackingItem(name = "衣物")
    )

    // ... (Helper Functions 保持不變) ...
    fun getTripEventsForDay(tripId: String, day: Int) = tripEvents.filter { it.tripId == tripId && it.day == day }.sortedBy { it.time }
    fun addTripEvent(event: TripEvent) { tripEvents.add(event); tripEvents.sortBy { it.time } }
    fun deleteTripEvent(eventId: String) { tripEvents.removeAll { it.id == eventId } }
    fun getTrip(id: String) = trips.find { it.id == id }
    fun addTrip(trip: Trip) { trips.add(0, trip) }
    fun updateTrip(updatedTrip: Trip) { val index = trips.indexOfFirst { it.id == updatedTrip.id }; if (index != -1) trips[index] = updatedTrip }
    fun deleteTrip(tripId: String) { trips.removeAll { it.id == tripId }; expenses.removeAll { it.tripId == tripId }; tickets.removeAll { it.tripId == tripId }; tripEvents.removeAll { it.tripId == tripId } }
    fun addExpense(expense: Expense) { expenses.add(0, expense) }
    fun addTicket(ticket: Ticket) { tickets.add(0, ticket) }
    fun getExpensesForTrip(tripId: String) = expenses.filter { it.tripId == tripId }
    fun updateUser(name: String, email: String) { userProfile.value = UserProfile(name, email) }
}