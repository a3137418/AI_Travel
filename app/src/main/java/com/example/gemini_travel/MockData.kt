package com.example.gemini_travel

import android.util.Log
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.ktx.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import java.util.UUID
import com.google.firebase.auth.FacebookAuthProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object MockData {
    // ✅ 新增：AI 模型偏好 (預設 Gemini)
    // 選項: "Gemini", "GPT-4o"
    var selectedAIModel = mutableStateOf("Gemini")
    // UI 狀態
    val trips = mutableStateListOf<Trip>()
    val tickets = mutableStateListOf<Ticket>()
    val expenses = mutableStateListOf<Expense>()
    val tripEvents = mutableStateListOf<TripEvent>()
    val packingList = mutableStateListOf<PackingItem>()
    // ✅ 相簿：整合了行程、活動、以及手動上傳的照片
    val allUserPhotos = mutableStateListOf<PhotoItem>()

    var userProfile = mutableStateOf(UserProfile("載入中...", ""))
    val favoriteCurrencies = mutableStateListOf("TWD", "JPY", "USD", "KRW", "CNY", "EUR")
    // 匯率 (可擴充)
    val exchangeRates = mutableStateOf(mapOf("TWD" to 1.0, "JPY" to 4.64, "USD" to 0.031, "KRW" to 42.5, "EUR" to 0.029, "CNY" to 0.22))

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private var userId: String = ""
    private const val TAG = "FirebaseRepo"

    // 監聽器 (用於登出時移除)
    // 監聽器
    private var listeners = mutableListOf<com.google.firebase.firestore.ListenerRegistration>()
    private var tripListener: com.google.firebase.firestore.ListenerRegistration? = null
    private var expenseListener: com.google.firebase.firestore.ListenerRegistration? = null
    private var ticketListener: com.google.firebase.firestore.ListenerRegistration? = null
    private var eventListener: com.google.firebase.firestore.ListenerRegistration? = null
    private var packingListener: com.google.firebase.firestore.ListenerRegistration? = null
    private var profileListener: com.google.firebase.firestore.ListenerRegistration? = null

    // --- 初始化 ---
    fun initialize() {
        try {
            auth = Firebase.auth
            db = Firebase.firestore
            val currentUser = auth.currentUser
            if (currentUser != null) {
                userId = currentUser.uid
                startListening()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Firebase 初始化失敗: ${e.message}")
        }
    }

    fun clearData() {
        userId = ""
        // 移除監聽
        tripListener?.remove()
        expenseListener?.remove()
        ticketListener?.remove()
        eventListener?.remove()
        packingListener?.remove()
        profileListener?.remove()

        // 清空狀態
        trips.clear(); tickets.clear(); expenses.clear(); tripEvents.clear(); packingList.clear(); allUserPhotos.clear()
        userProfile.value = UserProfile("載入中...", "")
    }

    private fun startListening() {
        if (userId.isEmpty()) return
        val userRef = db.collection("users").document(userId)

        // 1. Trips (更新時同步刷新相簿)
        listeners.add(userRef.collection("trips").addSnapshotListener { s, _ ->
            val list = s?.toObjects(Trip::class.java) ?: emptyList()
            trips.clear(); trips.addAll(list)
            refreshPhotoGallery()
        })

        // 2. Events (更新時同步刷新相簿)
        listeners.add(userRef.collection("events").addSnapshotListener { s, _ ->
            val list = s?.toObjects(TripEvent::class.java) ?: emptyList()
            tripEvents.clear(); tripEvents.addAll(list); tripEvents.sortBy { it.time }
            refreshPhotoGallery()
        })

        // 3. Gallery (手動上傳的照片)
        listeners.add(userRef.collection("gallery").addSnapshotListener { s, _ ->
            // 這裡我們不直接存在 UI List，而是透過 refreshPhotoGallery 統一整合
            refreshPhotoGallery()
        })

        // 4. Profile (修改：加強同步邏輯)
        listeners.add(userRef.collection("profile").document("me").addSnapshotListener { s, _ ->
            if (s != null && s.exists()) {
                val profile = s.toObject(UserProfile::class.java) ?: UserProfile()
                userProfile.value = profile

                // ✅ 自動同步邏輯：如果資料庫沒頭像，但 Auth 有，就同步過去
                // 特別針對 Facebook 處理
                if (profile.avatarUrl.isNullOrBlank()) {
                    val currentUser = auth.currentUser
                    if (currentUser != null) {
                        var photoUrl = currentUser.photoUrl?.toString()

                        // 如果是 FB 登入，手動組高畫質圖網址
                        val isFb = currentUser.providerData.any { it.providerId == FacebookAuthProvider.PROVIDER_ID }
                        if (isFb) {
                            // 取得 Facebook User ID (從 providerData 找)
                            val fbUid = currentUser.providerData.find { it.providerId == FacebookAuthProvider.PROVIDER_ID }?.uid
                            if (fbUid != null) {
                                photoUrl = "https://graph.facebook.com/$fbUid/picture?type=large&access_token=${com.facebook.AccessToken.getCurrentAccessToken()?.token}"
                            }
                        }

                        if (!photoUrl.isNullOrBlank()) {
                            updateUserAvatar(photoUrl)
                        }
                    }
                }
            } else {
                // 初始化新用戶
                val currentUser = auth.currentUser
                val initialName = currentUser?.displayName ?: "Traveler"
                val initialEmail = currentUser?.email ?: ""
                // 這裡不設初始頭像，讓上面的同步邏輯去抓，確保能抓到 FB 高畫質圖
                updateUser(initialName, initialEmail, "台北", "TWD", null)
            }
        })
    }

    // 整合相簿
    // ✅ 整合所有照片來源
    private fun refreshPhotoGallery() {
        if (userId.isEmpty()) return
        val userRef = db.collection("users").document(userId)

        // 必須非同步讀取 gallery，這裡簡化流程，直接在 listener 觸發時重新抓取
        userRef.collection("gallery").get().addOnSuccessListener { snapshot ->
            val galleryDocs = snapshot.toObjects(GalleryDoc::class.java)

            val combined = mutableListOf<PhotoItem>()

            // 1. 手動上傳的
            galleryDocs.forEach { doc ->
                combined.add(PhotoItem(doc.url, PhotoSource.GALLERY, doc.id, "相簿上傳"))
            }

            // 2. 行程封面
            trips.forEach { trip ->
                if (!trip.customCoverUrl.isNullOrBlank()) {
                    combined.add(PhotoItem(trip.customCoverUrl, PhotoSource.TRIP_COVER, trip.id, trip.name))
                }
            }

            // 3. 活動照片
            tripEvents.forEach { event ->
                if (!event.customPhotoUrl.isNullOrBlank()) {
                    combined.add(PhotoItem(event.customPhotoUrl, PhotoSource.EVENT, event.id, event.title))
                }
            }

            allUserPhotos.clear()
            allUserPhotos.addAll(combined.reversed()) // 新的在前面 (簡單排序)
        }
    }

    // ✅ 新增照片到相簿 (手動上傳)
    fun addGalleryPhoto(url: String) {
        val id = UUID.randomUUID().toString()
        val doc = GalleryDoc(id, url)
        db.collection("users").document(userId).collection("gallery").document(id).set(doc)
    }
    // ✅ 新增：批次寫入相簿
    fun addGalleryPhotos(urls: List<String>) {
        if (userId.isEmpty()) return
        val galleryRef = db.collection("users").document(userId).collection("gallery")

        val batch = db.batch()
        urls.forEach { url ->
            val id = UUID.randomUUID().toString()
            val docRef = galleryRef.document(id)
            batch.set(docRef, GalleryDoc(id, url))
        }
        batch.commit()
    }
    // ✅ 刪除照片 (根據來源決定怎麼刪)
    fun deletePhoto(item: PhotoItem) {
        val userRef = db.collection("users").document(userId)
        when (item.source) {
            PhotoSource.GALLERY -> {
                // 刪除 gallery 文件
                userRef.collection("gallery").document(item.id).delete()
            }
            PhotoSource.TRIP_COVER -> {
                // 清空 Trip 的 customCoverUrl
                val trip = trips.find { it.id == item.id }
                if (trip != null) {
                    updateTrip(trip.copy(customCoverUrl = null))
                }
            }
            PhotoSource.EVENT -> {
                // 清空 Event 的 customPhotoUrl
                val event = tripEvents.find { it.id == item.id }
                if (event != null) {
                    addTripEvent(event.copy(customPhotoUrl = null)) // addTripEvent = set (update)
                }
            }
        }
    }

    private fun initDefaultPackingList() {
        val defaults = listOf(PackingItem(name = "護照"), PackingItem(name = "機票/車票"), PackingItem(name = "外幣/信用卡"), PackingItem(name = "行動電源"))
        defaults.forEach { addPackingItem(it) }
    }

    // --- CRUD Helpers ---
    private fun saveData(col: String, id: String, data: Any) {
        if (userId.isNotEmpty()) db.collection("users").document(userId).collection(col).document(id).set(data)
    }
    private fun deleteData(col: String, id: String) {
        if (userId.isNotEmpty()) db.collection("users").document(userId).collection(col).document(id).delete()
    }

    // Trip CRUD
    fun addTrip(t: Trip) = saveData("trips", t.id, t)
    fun updateTrip(t: Trip) = saveData("trips", t.id, t)
    // ✅ 新增：刪除行程時清理所有照片
    fun deleteTrip(tripId: String) {
        // 刪除該行程的所有活動照片
        val eventsToDelete = tripEvents.filter { it.tripId == tripId }
        CoroutineScope(Dispatchers.IO).launch {
            eventsToDelete.forEach { event ->
                event.getAllPhotos().forEach { photoUrl ->
                    PhotoManager.deletePhoto(photoUrl)
                }
            }
        }

        // 刪除行程和相關數據
        tripEvents.removeAll { it.tripId == tripId }
        tickets.removeAll { it.tripId == tripId }
        expenses.removeAll { it.tripId == tripId }
        trips.removeIf { it.id == tripId }
    }
    fun getTrip(id: String) = trips.find { it.id == id }

    // ✅ [補回] Expense CRUD
    fun addExpense(expense: Expense) = saveData("expenses", expense.id, expense)
    fun deleteExpense(id: String) = deleteData("expenses", id)
    fun getExpensesForTrip(tripId: String) = expenses.filter { it.tripId == tripId }

    // ✅ [補回] Ticket CRUD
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

    // 自動同步票券到記帳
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

    // Event CRUD
    fun addTripEvent(e: TripEvent) = saveData("events", e.id, e)
    // ✅ 修改刪除活動邏輯
    fun deleteTripEvent(eventId: String) {
        val event = tripEvents.find { it.id == eventId }
        if (event != null) {
            // 刪除所有相關照片
            CoroutineScope(Dispatchers.IO).launch {
                event.getAllPhotos().forEach { photoUrl ->
                    PhotoManager.deletePhoto(photoUrl)
                }
            }
            tripEvents.remove(event)
        }
    }
    fun getTripEventsForDay(tripId: String, day: Int) = tripEvents.filter { it.tripId == tripId && it.day == day }.sortedBy { it.time }

    // User CRUD
    fun updateUser(name: String, email: String, homeCity: String, defaultCurrency: String, avatarUrl: String? = null) {
        val currentProfile = userProfile.value
        // 如果 avatarUrl 傳入 null，代表「不變更」；如果要刪除，需傳入空字串 (這裡邏輯稍微調整)
        // 為了支援「刪除頭像」，我們約定：傳入 "" 代表刪除，傳入 null 代表不變，傳入 url 代表更新
        val finalAvatar = if (avatarUrl == "") null else (avatarUrl ?: currentProfile.avatarUrl)

        val profile = UserProfile(name, email, homeCity, defaultCurrency, finalAvatar)
        db.collection("users").document(userId).collection("profile").document("me").set(profile)
    }

    fun updateUserAvatar(url: String?) {
        // url 為 null 代表刪除
        val current = userProfile.value
        val profile = current.copy(avatarUrl = url)
        db.collection("users").document(userId).collection("profile").document("me").set(profile)
    }

    // Packing CRUD
    fun addPackingItem(item: PackingItem) = saveData("packing", item.id, item)
    fun removePackingItem(item: PackingItem) = deleteData("packing", item.id)
    fun updatePackingItem(item: PackingItem) = saveData("packing", item.id, item)

    // Mock Data (for Recommendation)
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
}