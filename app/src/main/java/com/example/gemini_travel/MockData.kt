package com.example.gemini_travel

import android.util.Log
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.ktx.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import java.util.UUID

object MockData {
    // UI 狀態
    val trips = mutableStateListOf<Trip>()
    val tickets = mutableStateListOf<Ticket>()
    val expenses = mutableStateListOf<Expense>()
    val tripEvents = mutableStateListOf<TripEvent>()
    val packingList = mutableStateListOf<PackingItem>()

    var userProfile = mutableStateOf(UserProfile("載入中...", ""))
    val favoriteCurrencies = mutableStateListOf("TWD", "JPY", "USD", "KRW", "CNY", "EUR")

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private var userId: String = ""
    private const val TAG = "FirebaseRepo"
    // ✅ 新增：監聽器參考，用來在登出時移除監聽
    private var tripListener: com.google.firebase.firestore.ListenerRegistration? = null
    // --- 初始化 ---
    fun initialize() {
        try {
            auth = Firebase.auth
            db = Firebase.firestore
            signInAnonymously()
        } catch (e: Exception) {
            Log.e(TAG, "Firebase 初始化失敗: ${e.message}")
        }
    }

    private fun signInAnonymously() {
        val currentUser = auth.currentUser
        if (currentUser != null) {
            userId = currentUser.uid
            Log.d(TAG, "已登入使用者: $userId")
            startListening()
        } else {
            auth.signInAnonymously()
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        userId = auth.currentUser?.uid ?: ""
                        Log.d(TAG, "匿名登入成功: $userId")
                        startListening()
                    } else {
                        Log.e(TAG, "匿名登入失敗", task.exception)
                    }
                }
        }
    }

    private fun startListening() {
        if (userId.isEmpty()) return
        val userRef = db.collection("users").document(userId)

        // Listeners...
        userRef.collection("trips").addSnapshotListener { snapshot, e ->
            if (e != null) return@addSnapshotListener
            val list = snapshot?.toObjects(Trip::class.java) ?: emptyList()
            trips.clear(); trips.addAll(list)
        }
        userRef.collection("expenses").addSnapshotListener { snapshot, e ->
            if (e != null) return@addSnapshotListener
            val list = snapshot?.toObjects(Expense::class.java) ?: emptyList()
            expenses.clear(); expenses.addAll(list)
        }
        userRef.collection("tickets").addSnapshotListener { snapshot, e ->
            if (e != null) return@addSnapshotListener
            val list = snapshot?.toObjects(Ticket::class.java) ?: emptyList()
            tickets.clear(); tickets.addAll(list)
        }
        userRef.collection("events").addSnapshotListener { snapshot, e ->
            if (e != null) return@addSnapshotListener
            val list = snapshot?.toObjects(TripEvent::class.java) ?: emptyList()
            tripEvents.clear(); tripEvents.addAll(list); tripEvents.sortBy { it.time }
        }
        userRef.collection("packing").addSnapshotListener { snapshot, e ->
            if (e != null) return@addSnapshotListener
            val list = snapshot?.toObjects(PackingItem::class.java) ?: emptyList()
            packingList.clear()
            if (list.isEmpty() && packingList.isEmpty()) initDefaultPackingList() else packingList.addAll(list)
        }
        userRef.collection("profile").document("me").addSnapshotListener { snapshot, e ->
            if (snapshot != null && snapshot.exists()) {
                snapshot.toObject(UserProfile::class.java)?.let { userProfile.value = it }
            } else {
                updateUser("Traveler", "guest@travelmate.com", "台北", "TWD")
            }
        }



        // ✅ 修改：將 listener 存起來
        tripListener = userRef.collection("trips").addSnapshotListener { s, _ ->
            val list = s?.toObjects(Trip::class.java) ?: emptyList()
            trips.clear(); trips.addAll(list.sortedBy { it.getStartDate() })
        }



    }

    private fun initDefaultPackingList() {
        val defaults = listOf(PackingItem(name = "護照"), PackingItem(name = "機票/車票"), PackingItem(name = "外幣/信用卡"), PackingItem(name = "行動電源"))
        defaults.forEach { addPackingItem(it) }
    }

    // --- CRUD Helpers ---
    private fun saveData(collection: String, id: String, data: Any) {
        if (userId.isEmpty()) return
        db.collection("users").document(userId).collection(collection).document(id).set(data)
    }
    private fun deleteData(collection: String, id: String) {
        if (userId.isEmpty()) return
        db.collection("users").document(userId).collection(collection).document(id).delete()
    }

    fun addTrip(trip: Trip) = saveData("trips", trip.id, trip)
    fun updateTrip(trip: Trip) = saveData("trips", trip.id, trip)
    fun deleteTrip(tripId: String) {
        deleteData("trips", tripId)
        expenses.filter { it.tripId == tripId }.forEach { deleteData("expenses", it.id) }
        tickets.filter { it.tripId == tripId }.forEach { deleteData("tickets", it.id) }
        tripEvents.filter { it.tripId == tripId }.forEach { deleteData("events", it.id) }
    }
    fun getTrip(id: String): Trip? = trips.find { it.id == id }

    fun addExpense(expense: Expense) = saveData("expenses", expense.id, expense)
    fun deleteExpense(id: String) = deleteData("expenses", id)
    fun getExpensesForTrip(tripId: String) = expenses.filter { it.tripId == tripId }

    fun addTicket(ticket: Ticket) {
        saveData("tickets", ticket.id, ticket)
        syncTicketExpense(ticket)
    }
    fun updateTicket(ticket: Ticket) {
        saveData("tickets", ticket.id, ticket)
        syncTicketExpense(ticket)
    }
    fun deleteTicket(ticketId: String) {
        deleteData("tickets", ticketId)
        deleteData("expenses", "TICKET-$ticketId")
    }
    fun getTicketsForTrip(tripId: String) = tickets.filter { it.tripId == tripId }

    private fun syncTicketExpense(ticket: Ticket) {
        if (ticket.price > 0) {
            val expenseDate = ticket.date.substringBefore(" ")
            val expense = Expense(
                id = "TICKET-${ticket.id}",
                tripId = ticket.tripId,
                title = "[${ticket.type.name}] ${ticket.provider} ${ticket.route}",
                amount = ticket.price,
                currency = ticket.currency,
                category = "交通",
                date = expenseDate
            )
            addExpense(expense)
        } else {
            deleteExpense("TICKET-${ticket.id}")
        }
    }

    fun addTripEvent(event: TripEvent) = saveData("events", event.id, event)
    fun deleteTripEvent(eventId: String) = deleteData("events", eventId)
    fun getTripEventsForDay(tripId: String, day: Int) = tripEvents.filter { it.tripId == tripId && it.day == day }.sortedBy { it.time }

    // [修改] 更新使用者資料 (支援更多欄位)
    fun updateUser(name: String, email: String, homeCity: String, defaultCurrency: String) {
        val profile = UserProfile(name, email, homeCity, defaultCurrency)
        db.collection("users").document(userId).collection("profile").document("me").set(profile)
    }

    fun addPackingItem(item: PackingItem) = saveData("packing", item.id, item)
    fun removePackingItem(item: PackingItem) = deleteData("packing", item.id)
    fun updatePackingItem(item: PackingItem) = saveData("packing", item.id, item)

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

    // 在 MockData object 內
    // ✅ 正確寫法：使用 mutableStateOf 包裹 Map
    val exchangeRates = mutableStateOf(mapOf("TWD" to 1.0, "JPY" to 4.64, "USD" to 0.031, "KRW" to 42.5, "EUR" to 0.029, "CNY" to 0.22))
    // ✅ 新增：登出時呼叫此函式
    fun clearData() {
        userId = "" // 清空 UserID
        tripListener?.remove() // 移除監聽

        // 清空所有 UI 狀態
        trips.clear()
        tickets.clear()
        expenses.clear()
        tripEvents.clear()
        packingList.clear()
        userProfile.value = UserProfile("載入中...", "")
    }
}