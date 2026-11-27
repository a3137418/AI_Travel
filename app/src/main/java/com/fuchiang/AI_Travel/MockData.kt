package com.fuchiang.AI_Travel

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import java.util.UUID
import com.google.firebase.auth.FacebookAuthProvider
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object MockData {
    // ✅ 新增：AI 模型偏好 (預設 Gemini)
    // 選項: "Gemini", "GPT-4o"
    var selectedAIModel = mutableStateOf("Gemini")
    // ✅ 兩組 API Key 分開儲存
    var userGeminiApiKey = mutableStateOf("")
    var userOpenAiApiKey = mutableStateOf("")

    // ✅ [新增] 自訂 Google Maps Key
    var userMapsApiKey = mutableStateOf("")
    // ✅ [新增] 一般設定狀態
    var isNotificationsEnabled = mutableStateOf(true)
    var appLanguage = mutableStateOf("繁體中文")
    // ✅ [新增] 設定 Keys
    private const val KEY_NOTIF = "key_notifications"
    private const val KEY_LANG = "key_language"
    // ✅ SharedPreferences 設定
    private const val PREFS_NAME = "gemini_travel_prefs"
    private const val KEY_GEMINI = "key_gemini"
    private const val KEY_OPENAI = "key_openai"
    private const val KEY_MAPS = "key_maps" // ✅ 新增 Key
    private const val KEY_MODEL = "key_model"
    private lateinit var prefs: SharedPreferences


    // UI 狀態
    val trips = mutableStateListOf<Trip>()
    val tickets = mutableStateListOf<Ticket>()
    val expenses = mutableStateListOf<Expense>()
    val tripEvents = mutableStateListOf<TripEvent>()
    val packingList = mutableStateListOf<PackingItem>()
    // ✅ [新增] 聊天記錄列表
    val chatMessages = mutableStateListOf<ChatMessage>()

    // ✅ 相簿：整合了行程、活動、以及手動上傳的照片
    val allUserPhotos = mutableStateListOf<PhotoItem>()

    var userProfile = mutableStateOf(UserProfile("載入中...", ""))
    val favoriteCurrencies = mutableStateListOf("TWD", "JPY", "USD", "KRW", "CNY", "EUR")
    // 匯率 (可擴充)
    val exchangeRates = mutableStateOf(mapOf("TWD" to 1.0, "JPY" to 4.64, "USD" to 0.031, "KRW" to 42.5, "EUR" to 0.029, "CNY" to 0.22))

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private var userId: String = ""
    val currentUserId: String get() = userId
    private const val TAG = "FirebaseRepo"

    // Feature 2: 分享排行榜
    val sharedTrips = mutableStateListOf<SharedTrip>()
    // 深層連結待處理的行程 ID（從外部連結開啟時設定，HomeScreen 消費後清除）
    val pendingDeepLinkTripId = androidx.compose.runtime.mutableStateOf<String?>(null)
    private var sharedTripsListener: com.google.firebase.firestore.ListenerRegistration? = null

    // 監聽器 (用於登出時移除)
    // 監聽器
    private var listeners = mutableListOf<com.google.firebase.firestore.ListenerRegistration>()
    private var tripListener: com.google.firebase.firestore.ListenerRegistration? = null
    private var expenseListener: com.google.firebase.firestore.ListenerRegistration? = null
    private var ticketListener: com.google.firebase.firestore.ListenerRegistration? = null
    private var eventListener: com.google.firebase.firestore.ListenerRegistration? = null
    private var packingListener: com.google.firebase.firestore.ListenerRegistration? = null
    private var profileListener: com.google.firebase.firestore.ListenerRegistration? = null
    // ✅ 新增：保存 applicationContext 以供排程使用
    private var appContext: Context? = null
    // ✅ 初始化 (需傳入 Context 以讀取設定)
    fun initialize(context: Context) {
        // 1. 讀取已儲存的 API Key
        try {
            prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            selectedAIModel.value = prefs.getString(KEY_MODEL, "Gemini") ?: "Gemini"
            userGeminiApiKey.value = prefs.getString(KEY_GEMINI, "") ?: ""
            userOpenAiApiKey.value = prefs.getString(KEY_OPENAI, "") ?: ""
            // ✅ 讀取 Maps Key
            userMapsApiKey.value = prefs.getString(KEY_MAPS, "") ?: ""
            Log.d(TAG, "✅ API Key 已讀取")
        } catch (e: Exception) {
            Log.e(TAG, "讀取設定失敗: ${e.message}")
        }

        // 2. 初始化 Firebase
        initFirebase()
    }
    // 多載：僅初始化 Firebase (給自動登入用)
    fun initialize() {
        initFirebase()
    }
    private fun initFirebase() {
        try {
            if (!::auth.isInitialized) auth = Firebase.auth
            if (!::db.isInitialized) db = Firebase.firestore
            val currentUser = auth.currentUser
            if (currentUser != null) {
                userId = currentUser.uid
                startListening()
            } else {
                // 遊客也能看到排行榜（公開集合，不需登入）
                startListeningSharedTrips()
            }
            // ✅ [新增] 讀取一般設定
            isNotificationsEnabled.value = prefs.getBoolean(KEY_NOTIF, true)
            appLanguage.value = prefs.getString(KEY_LANG, "繁體中文") ?: "繁體中文"
        } catch (e: Exception) {
            Log.e(TAG, "Firebase 初始化失敗: ${e.message}")
        }
    }
    // ✅ 儲存設定到手機
    fun saveAiSettings(model: String, geminiKey: String, openAiKey: String, mapsKey: String) {
        selectedAIModel.value = model
        userGeminiApiKey.value = geminiKey
        userOpenAiApiKey.value = openAiKey
        userMapsApiKey.value = mapsKey

        if (::prefs.isInitialized) {
            prefs.edit().apply {
                putString(KEY_MODEL, model)
                putString(KEY_GEMINI, geminiKey)
                putString(KEY_OPENAI, openAiKey)
                putString(KEY_MAPS, mapsKey)
                apply()
            }
            Log.d(TAG, "✅ API Key 已儲存")
        }
    }
    // ✅ [新增] 儲存通知設定
    fun setNotifications(enabled: Boolean) {
        isNotificationsEnabled.value = enabled
        if (::prefs.isInitialized) {
            prefs.edit().putBoolean(KEY_NOTIF, enabled).apply()
        }
    }

    // ✅ [新增] 儲存語言設定
    fun setAppLanguage(lang: String) {
        appLanguage.value = lang
        if (::prefs.isInitialized) {
            prefs.edit().putString(KEY_LANG, lang).apply()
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
        sharedTripsListener?.remove()
        // ✅ 清空聊天記錄
        chatMessages.clear()
        listeners.forEach { it.remove() }
        listeners.clear()
        userId = ""
        trips.clear(); tickets.clear(); expenses.clear(); tripEvents.clear(); packingList.clear(); allUserPhotos.clear()
        sharedTrips.clear()
        userProfile.value = UserProfile("載入中...", "")
        // 排行榜是公開資料，遊客也需要看到，登出後重新啟動監聽
        if (::db.isInitialized) startListeningSharedTrips()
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
        // 2. Expenses
        listeners.add(userRef.collection("expenses").addSnapshotListener { s, _ ->
            val list = s?.toObjects(Expense::class.java) ?: emptyList()
            expenses.clear(); expenses.addAll(list)
        })
        // 3. Tickets
        listeners.add(userRef.collection("tickets").addSnapshotListener { s, _ ->
            val list = s?.toObjects(Ticket::class.java) ?: emptyList()
            tickets.clear(); tickets.addAll(list)
        })
        // 4. Events
        listeners.add(userRef.collection("events").addSnapshotListener { s, _ ->
            val list = s?.toObjects(TripEvent::class.java) ?: emptyList()
            tripEvents.clear(); tripEvents.addAll(list); tripEvents.sortBy { it.time }
            refreshPhotoGallery()
        })

        // 5. Packing
        listeners.add(userRef.collection("packing").addSnapshotListener { s, _ ->
            val list = s?.toObjects(PackingItem::class.java) ?: emptyList()
            packingList.clear()
            if (list.isEmpty() && packingList.isEmpty()) initDefaultPackingList() else packingList.addAll(list)
        })
        // 6. Gallery
        listeners.add(userRef.collection("gallery").addSnapshotListener { s, _ ->
            refreshPhotoGallery()
        })
        // ✅ 7. Chat History (聊天記錄監聽)
        listeners.add(userRef.collection("chat_history")
            .orderBy("timestamp", Query.Direction.ASCENDING) // 依照時間排序
            .addSnapshotListener { s, _ ->
                val list = s?.toObjects(ChatMessage::class.java) ?: emptyList()
                chatMessages.clear()
                chatMessages.addAll(list)
            }
        )
        // 9. 分享排行榜 (頂層公開集合)
        startListeningSharedTrips()
        // 清除自己舊有的重複分享文件（一次性修復）
        cleanupOwnDuplicateSharedTrips()

        // 8. Profile (修改：加強同步邏輯)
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
    // ✅ [新增] 專門儲存「使用者」的訊息 (強制 isUser = true)
    fun saveUserMessage(content: String) {
        val message = ChatMessage(
            id = UUID.randomUUID().toString(),
            content = content,
            fromUser = true,  // ⬅ 使用者
            timestamp = System.currentTimeMillis()
        )
        saveChatMessageToFirestore(message)
    }

    fun saveAiMessage(content: String) {
        val message = ChatMessage(
            id = UUID.randomUUID().toString(),
            content = content,
            fromUser = false, // ⬅ AI
            timestamp = System.currentTimeMillis()
        )
        saveChatMessageToFirestore(message)
    }

    // 私有底層實作
    private fun saveChatMessageToFirestore(message: ChatMessage) {
        if (userId.isEmpty() || message.id.isBlank()) {
            Log.e(TAG, "❌ 無法儲存訊息：狀態異常")
            return
        }
        db.collection("users").document(userId)
            .collection("chat_history")
            .document(message.id)
            .set(message)
            .addOnFailureListener { e -> Log.e(TAG, "❌ 訊息儲存失敗: ${e.message}") }
    }
    // ✅ [新增] 儲存聊天訊息到 Firebase
    fun addChatMessage(message: ChatMessage) {
        if (userId.isEmpty()) {
            Log.e(TAG, "❌ 無法儲存訊息：用戶未登入")
            return
        }

        if (message.id.isBlank()) {
            Log.e(TAG, "❌ 無法儲存訊息：訊息 ID 為空")
            return
        }

        try {
            db.collection("users")
                .document(userId)
                .collection("chat_history")
                .document(message.id)  // ✅ 確保這是有效的文檔 ID
                .set(message)
                .addOnSuccessListener {
                    Log.d(TAG, "✅ 訊息已儲存: ${message.id}")
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "❌ 訊息儲存失敗: ${e.message}")
                }
        } catch (e: Exception) {
            Log.e(TAG, "❌ 儲存訊息時發生錯誤: ${e.message}", e)
        }
    }

    // ✅ [新增] 清除聊天記錄
    fun clearChatHistory() {
        if (userId.isEmpty()) return

        val chatRef = db.collection("users")
            .document(userId)
            .collection("chat_history")

        chatRef.get().addOnSuccessListener { snapshot ->
            val batch = db.batch()
            snapshot.documents.forEach { doc ->
                batch.delete(doc.reference)
            }
            batch.commit().addOnSuccessListener {
                Log.d(TAG, "✅ 聊天記錄已清除")
            }
        }
    }
    /**
     * ✅ 問題2修復：活動照片不應出現在"手動相簿"中
     * 只在相簿中顯示手動上傳的照片，活動照片另外管理
     */
    fun refreshPhotoGallery() {
        if (userId.isEmpty()) return
        val userRef = db.collection("users").document(userId)

        userRef.collection("gallery").get().addOnSuccessListener { snapshot ->
            val galleryDocs = snapshot.toObjects(GalleryDoc::class.java)

            val combined = mutableListOf<PhotoItem>()

            // ✅ 只包含手動上傳的照片
            galleryDocs.forEach { doc ->
                if (!doc.url.isNullOrBlank() && !doc.url.startsWith("data:")) {
                    combined.add(
                        PhotoItem(
                            doc.url,
                            PhotoSource.GALLERY,
                            doc.id,
                            "相簿上傳"
                        )
                    )
                }
            }

            allUserPhotos.clear()
            allUserPhotos.addAll(combined.reversed())

            Log.d("MockData", "✅ 相簿已刷新，共 ${allUserPhotos.size} 張照片")
        }
    }

    /**
     * ✅ 問題2修復：新增 PhotoItem 欄位來追蹤 Firestore 文件 ID
     */
    fun deleteGalleryPhoto(photoId: String) {
        if (userId.isEmpty()) return

        Log.d("MockData", "🗑️ 刪除相簿照片: $photoId")

        // 先找到對應的 URL
        val photoItem = allUserPhotos.find { it.id == photoId }
        if (photoItem != null) {
            // Step 1: 刪除 Firebase Storage 中的檔案
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val storageDeleted = PhotoManager.deletePhoto(photoItem.url)
                    if (storageDeleted) {
                        Log.d("MockData", "✅ Storage 檔案已刪除")
                    }
                } catch (e: Exception) {
                    Log.e("MockData", "❌ Storage 刪除失敗: ${e.message}")
                }
            }
        }

        // Step 2: 刪除 Firestore 文件
        db.collection("users").document(userId)
            .collection("gallery")
            .document(photoId)
            .delete()
            .addOnSuccessListener {
                Log.d("MockData", "✅ Firestore 文件已刪除")
                refreshPhotoGallery()
            }
            .addOnFailureListener { e ->
                Log.e("MockData", "❌ Firestore 刪除失敗: ${e.message}")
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
                // ✅ 修正：不要設置 customPhotoUrl，改為清空 photoUrls
                val event = tripEvents.find { it.id == item.id }
                if (event != null) {
                    updateTripEvent(event.copy(photoUrls = emptyList()))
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

    // ✅ 修改：addTrip 加入自動排程
    fun addTrip(t: Trip) {
        saveData("trips", t.id, t)
        // 排程通知 (如果使用者有開啟通知設定)
        if (isNotificationsEnabled.value && appContext != null) {
            NotificationScheduler.scheduleTripNotification(appContext!!, t)
        }
    }
    fun updateTrip(t: Trip) {
        val index = trips.indexOfFirst { it.id == t.id }
        if (index >= 0) trips[index] = t  // 立即更新本地狀態，不等 Firestore 回應
        saveData("trips", t.id, t)
        refreshPhotoGallery()
        // 更新時先取消舊的，再排新的
        if (isNotificationsEnabled.value && appContext != null) {
            NotificationScheduler.cancelTripNotification(appContext!!, t.id)
            NotificationScheduler.scheduleTripNotification(appContext!!, t)
        }
    }
    fun deleteTrip(tripId: String) {
        Log.d("MockData", "🗑️ 刪除行程: $tripId")
        deleteData("trips", tripId)

        // ✅ 取消通知排程
        if (appContext != null) {
            NotificationScheduler.cancelTripNotification(appContext!!, tripId)
        }
        val eventsToDelete = tripEvents.filter { it.tripId == tripId }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                eventsToDelete.forEach { event ->
                    val photos = event.photoUrls
                    if (photos.isNotEmpty()) {
                        val deletedCount = PhotoManager.deletePhotos(photos)
                        Log.d("MockData", "✅ 活動 ${event.title} 已刪除照片: $deletedCount/${photos.size}")
                    }
                    PhotoManager.deleteEventFolder(event.id)
                }
            } catch (e: Exception) {
                Log.e("MockData", "❌ 批量刪除照片失敗: ${e.message}")
            }
        }

        tripEvents.removeAll { it.tripId == tripId }
        tickets.removeAll { it.tripId == tripId }
        expenses.removeAll { it.tripId == tripId }
        trips.removeIf { it.id == tripId }

        deleteData("trips", tripId)
        Log.d("MockData", "✅ 行程已刪除")
    }
    /**
     * ✅ 問題4修復：刪除活動時不影響相簿計數
     */
    fun deleteTripEvent(eventId: String) {
        val event = tripEvents.find { it.id == eventId }
        if (event != null) {
            Log.d("MockData", "🗑️ 刪除活動: ${event.title}, 照片: ${event.photoUrls.size}")

            // 在背景刪除所有照片
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val photos = event.photoUrls
                    if (photos.isNotEmpty()) {
                        val deletedCount = PhotoManager.deletePhotos(photos)
                        Log.d("MockData", "✅ 刪除照片: $deletedCount/${photos.size}")
                    }
                    PhotoManager.deleteEventFolder(event.id)
                } catch (e: Exception) {
                    Log.e("MockData", "❌ 刪除照片失敗: ${e.message}")
                }
            }

            // 從列表和 Firestore 移除
            tripEvents.remove(event)
            deleteData("events", eventId)

            Log.d("MockData", "✅ 活動已刪除")
        }
    }

    /**
     * ✅ 問題4修復：活動照片和手動相簿分開管理
     */
    fun updateTripEvent(updatedEvent: TripEvent) {
        val index = tripEvents.indexOfFirst { it.id == updatedEvent.id }
        if (index != -1) {
            val oldEvent = tripEvents[index]

            // 找出被刪除的照片
            val oldPhotos = oldEvent.photoUrls.toSet()  // ✅ 移除 customPhotoUrl
            val newPhotos = updatedEvent.photoUrls.toSet()
            val deletedPhotos = oldPhotos - newPhotos

            Log.d("MockData", "📝 更新活動: ${updatedEvent.title}")
            Log.d("MockData", "  舊照片: ${oldPhotos.size}, 新照片: ${newPhotos.size}, 刪除: ${deletedPhotos.size}")

            // 在背景刪除舊照片
            if (deletedPhotos.isNotEmpty()) {
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val deletedCount = PhotoManager.deletePhotos(deletedPhotos.toList())
                        Log.d("MockData", "✅ 刪除舊照片: $deletedCount/${deletedPhotos.size}")
                    } catch (e: Exception) {
                        Log.e("MockData", "❌ 刪除舊照片失敗: ${e.message}")
                    }
                }
            }

            // 更新內存
            tripEvents[index] = updatedEvent

            // 同步到 Firestore
            saveData("events", updatedEvent.id, updatedEvent)
            Log.d("MockData", "✅ 活動已更新")
        }
    }
    fun getTrip(id: String) = trips.find { it.id == id }

    // ✅ [補回] Expense CRUD
    fun addExpense(expense: Expense) {
        // 行程已在歷史紀錄中 → 新增的記帳也一起歸入歷史
        val tripArchived = trips.find { it.id == expense.tripId }?.isArchived == true
        val e = if (tripArchived && !expense.isArchived) expense.copy(isArchived = true) else expense
        saveData("expenses", e.id, e)
    }
    fun deleteExpense(id: String) = deleteData("expenses", id)
    fun getExpensesForTrip(tripId: String) = expenses.filter { it.tripId == tripId }

    // ✅ [補回] Ticket CRUD
    fun addTicket(ticket: Ticket) {
        // 行程已在歷史紀錄中 → 新增的票券也一起歸入歷史
        val tripArchived = trips.find { it.id == ticket.tripId }?.isArchived == true
        val t = if (tripArchived && !ticket.isArchived) ticket.copy(isArchived = true) else ticket
        saveData("tickets", t.id, t)
        syncTicketExpense(t)
    }
    fun updateTicket(ticket: Ticket) {
        saveData("tickets", ticket.id, ticket)
        syncTicketExpense(ticket)
    }
    fun deleteTicket(ticketId: String) {
        deleteData("tickets", ticketId)
        deleteData("expenses", "TICKET-$ticketId")
    }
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
                date = expenseDate,
                isArchived = ticket.isArchived   // 票券在歷史中，對應的記帳也在歷史中
            )
            addExpense(expense)
        } else {
            deleteExpense("TICKET-${ticket.id}")
        }
    }

    // Event CRUD
    fun addTripEvent(e: TripEvent) = saveData("events", e.id, e)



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

    // ===== Feature 1: 歷史紀錄（立即更新記憶體 + 異步同步 Firestore）=====
    fun archiveTrip(tripId: String) {
        val index = trips.indexOfFirst { it.id == tripId }
        if (index == -1) return
        val updated = trips[index].copy(isArchived = true)
        trips[index] = updated
        saveData("trips", updated.id, updated)
        // 同步封存該行程的所有票券與記帳
        tickets.indices.filter { tickets[it].tripId == tripId && !tickets[it].isArchived }.forEach { i ->
            val t = tickets[i].copy(isArchived = true); tickets[i] = t; saveData("tickets", t.id, t)
        }
        expenses.indices.filter { expenses[it].tripId == tripId && !expenses[it].isArchived }.forEach { i ->
            val e = expenses[i].copy(isArchived = true); expenses[i] = e; saveData("expenses", e.id, e)
        }
    }
    fun unarchiveTrip(tripId: String) {
        val index = trips.indexOfFirst { it.id == tripId }
        if (index == -1) return
        val updated = trips[index].copy(isArchived = false)
        trips[index] = updated
        saveData("trips", updated.id, updated)
        // 同步恢復該行程的所有票券與記帳
        tickets.indices.filter { tickets[it].tripId == tripId && tickets[it].isArchived }.forEach { i ->
            val t = tickets[i].copy(isArchived = false); tickets[i] = t; saveData("tickets", t.id, t)
        }
        expenses.indices.filter { expenses[it].tripId == tripId && expenses[it].isArchived }.forEach { i ->
            val e = expenses[i].copy(isArchived = false); expenses[i] = e; saveData("expenses", e.id, e)
        }
    }
    fun archiveTicket(ticketId: String) {
        val index = tickets.indexOfFirst { it.id == ticketId }
        if (index == -1) return
        val updated = tickets[index].copy(isArchived = true)
        tickets[index] = updated
        saveData("tickets", updated.id, updated)
    }
    fun unarchiveTicket(ticketId: String) {
        val index = tickets.indexOfFirst { it.id == ticketId }
        if (index == -1) return
        val updated = tickets[index].copy(isArchived = false)
        tickets[index] = updated
        saveData("tickets", updated.id, updated)
    }
    fun archiveExpense(expenseId: String) {
        val index = expenses.indexOfFirst { it.id == expenseId }
        if (index == -1) return
        val updated = expenses[index].copy(isArchived = true)
        expenses[index] = updated
        saveData("expenses", updated.id, updated)
    }
    fun unarchiveExpense(expenseId: String) {
        val index = expenses.indexOfFirst { it.id == expenseId }
        if (index == -1) return
        val updated = expenses[index].copy(isArchived = false)
        expenses[index] = updated
        saveData("expenses", updated.id, updated)
    }

    // ===== Feature 2: 行程分享排行榜 =====
    private fun startListeningSharedTrips() {
        sharedTripsListener?.remove()
        sharedTripsListener = db.collection("shared_trips")
            .orderBy("copyCount", Query.Direction.DESCENDING)
            .limit(20)
            .addSnapshotListener { s, error ->
                if (error != null) {
                    Log.e(TAG, "排行榜讀取失敗（可能是 Firestore 規則未允許未認證讀取）: ${error.message}")
                    return@addSnapshotListener
                }
                val list = s?.toObjects(SharedTrip::class.java) ?: emptyList()
                // 同一用戶相同名稱+目的地只保留 copyCount 最高的，過濾舊有重複
                val deduplicated = list
                    .groupBy { "${it.sharedByUid}|${it.tripName}|${it.destination}" }
                    .map { (_, group) -> group.maxByOrNull { it.copyCount } !! }
                    .sortedByDescending { it.copyCount }
                sharedTrips.clear()
                sharedTrips.addAll(deduplicated)
                Log.d(TAG, "排行榜更新：原始 ${list.size} 筆，去重後 ${deduplicated.size} 筆")
            }
    }

    fun shareTrip(trip: Trip) {
        if (userId.isEmpty()) return
        val uid = auth.currentUser?.uid ?: return
        val tripEventsList = tripEvents.filter { it.tripId == trip.id }

        // 若同一用戶已有相同名稱+目的地的分享（例如複製後再分享），
        // 更新那份文件並保留 copyCount，而非建立重複文件
        val existing = sharedTrips.find { s ->
            s.sharedByUid == uid &&
            s.tripName == trip.name &&
            s.destination == trip.destination &&
            s.id != trip.id
        }
        // 若同一用戶已有重複內容的舊文件，先刪除再以 trip.id 重建，
        // 確保 unshareTrip(trip.id) 之後能正確找到並刪除
        val preservedCopyCount = if (existing != null) {
            db.collection("shared_trips").document(existing.id).delete()
            existing.copyCount
        } else 0

        val shared = SharedTrip(
            id = trip.id,
            tripName = trip.name,
            destination = trip.destination,
            days = trip.days,
            dateRange = trip.dateRange,
            coverEmoji = trip.coverEmoji,
            customCoverUrl = trip.customCoverUrl,
            sharedByName = userProfile.value.name,
            sharedByUid = uid,
            sharedAt = System.currentTimeMillis(),
            copyCount = preservedCopyCount,
            events = tripEventsList
        )
        db.collection("shared_trips").document(trip.id).set(shared)
        // 只更新本地 isShared，不寫入 trips 文件（避免觸發 snapshot 覆蓋 isArchived）
        // UI 的分享狀態由 sharedTrips 推導，無需依賴 trip.isShared
        val idx = trips.indexOfFirst { it.id == trip.id }
        if (idx >= 0) trips[idx] = trips[idx].copy(isShared = true)
    }

    fun unshareTrip(tripId: String) {
        val trip = getTrip(tripId) ?: return
        // 以 tripId 為優先，若找不到則透過名稱+目的地查詢（防止舊有 ID 不一致問題）
        val docId = if (sharedTrips.any { it.id == tripId }) {
            tripId
        } else {
            sharedTrips.find { it.sharedByUid == userId && it.tripName == trip.name && it.destination == trip.destination }?.id ?: tripId
        }
        db.collection("shared_trips").document(docId).delete()
        // 只更新本地 isShared，不寫入 trips 文件（避免觸發 snapshot 覆蓋 isArchived）
        val idx = trips.indexOfFirst { it.id == tripId }
        if (idx >= 0) trips[idx] = trips[idx].copy(isShared = false)
    }

    fun cleanupOwnDuplicateSharedTrips() {
        val uid = auth.currentUser?.uid ?: return
        db.collection("shared_trips")
            .whereEqualTo("sharedByUid", uid)
            .get()
            .addOnSuccessListener { snapshot ->
                val ownDocs = snapshot.toObjects(SharedTrip::class.java)
                // 同名稱+目的地分組，每組只留 copyCount 最高的
                ownDocs.groupBy { "${it.tripName}|${it.destination}" }
                    .filter { (_, group) -> group.size > 1 }
                    .forEach { (_, group) ->
                        val keep = group.maxByOrNull { it.copyCount }!!
                        group.filter { it.id != keep.id }.forEach { dup ->
                            db.collection("shared_trips").document(dup.id).delete()
                            Log.d(TAG, "清除重複分享：${dup.tripName} (id=${dup.id})")
                        }
                    }
            }
    }

    /** 依 ID 直接讀取單一分享行程（深層連結用；排行榜只載入前 20 名，連結的行程可能不在其中） */
    fun fetchSharedTrip(id: String, onResult: (SharedTrip?) -> Unit) {
        sharedTrips.find { it.id == id }?.let { onResult(it); return }
        if (!::db.isInitialized) db = Firebase.firestore
        db.collection("shared_trips").document(id).get()
            .addOnSuccessListener { snap -> onResult(if (snap.exists()) snap.toObject(SharedTrip::class.java) else null) }
            .addOnFailureListener { e ->
                Log.e(TAG, "讀取分享行程失敗（遊客需 Firestore 規則允許公開讀取 shared_trips）: ${e.message}")
                onResult(null)
            }
    }

    fun copySharedTrip(shared: SharedTrip) {
        if (userId.isEmpty()) return
        val newId = UUID.randomUUID().toString()
        val newTrip = Trip(
            id = newId,
            name = shared.tripName,
            dateRange = shared.dateRange,
            days = shared.days,
            destination = shared.destination,
            coverEmoji = shared.coverEmoji,
            customCoverUrl = shared.customCoverUrl,
            isShared = false,
            isArchived = false
        )
        addTrip(newTrip)
        // 複製每日行程活動（賦予新 ID 與新 tripId）
        shared.events.forEach { event ->
            addTripEvent(event.copy(id = UUID.randomUUID().toString(), tripId = newId))
        }
        incrementCopyCount(shared.id)
    }

    private fun incrementCopyCount(sharedTripId: String) {
        val docRef = db.collection("shared_trips").document(sharedTripId)
        db.runTransaction { transaction ->
            val snapshot = transaction.get(docRef)
            val current = snapshot.getLong("copyCount") ?: 0
            transaction.update(docRef, "copyCount", current + 1)
        }
    }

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
    /**
     * ✅ 問題1修復：清理懸掛的失敗上傳
     * 掃描相簿中沒有實際檔案的記錄
     */
    fun cleanupOrphanedGalleryPhotos() {
        if (userId.isEmpty()) return
        val userRef = db.collection("users").document(userId)

        userRef.collection("gallery").get().addOnSuccessListener { snapshot ->
            val galleryDocs = snapshot.toObjects(GalleryDoc::class.java)
            val invalidUrls = mutableListOf<String>()

            // 檢查每個 URL 是否有效（簡單檢查：不為空且不以 data: 開頭）
            galleryDocs.forEach { doc ->
                if (doc.url.isNullOrBlank() || doc.url.startsWith("data:")) {
                    invalidUrls.add(doc.id)
                    Log.d("MockData", "🗑️ 找到懸掛記錄: ${doc.id} - ${doc.url?.take(50)}")
                }
            }

            // 刪除所有無效記錄
            if (invalidUrls.isNotEmpty()) {
                val batch = db.batch()
                invalidUrls.forEach { id ->
                    batch.delete(userRef.collection("gallery").document(id))
                }
                batch.commit().addOnSuccessListener {
                    Log.d("MockData", "✅ 已刪除 ${invalidUrls.size} 個懸掛記錄")
                    refreshPhotoGallery()
                }
            }
        }
    }
    /**
     * ✅ 問題3修復：同步問題 - 立即從內存中移除
     */
    fun deleteGalleryPhotoImmediate(photoId: String) {
        if (userId.isEmpty()) return

        Log.d("MockData", "🗑️ 立即移除相簿照片: $photoId")

        // Step 1: 立即從內存中移除
        allUserPhotos.removeAll { it.id == photoId }
        Log.d("MockData", "✅ 內存已更新，剩餘: ${allUserPhotos.size}")

        // Step 2: 在背景執行異步刪除
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // 找到對應的 URL
                val photoItem = allUserPhotos.find { it.id == photoId }

                // 刪除 Firebase Storage
                val storageDeleted = PhotoManager.deletePhoto(photoItem?.url ?: "")

                // 刪除 Firestore 文件
                db.collection("users").document(userId)
                    .collection("gallery")
                    .document(photoId)
                    .delete()
                    .addOnSuccessListener {
                        Log.d("MockData", "✅ 後臺同步完成: $photoId")
                    }
                    .addOnFailureListener { e ->
                        Log.e("MockData", "❌ 後臺同步失敗: ${e.message}")
                        // 如果失敗，重新加入列表
                        refreshPhotoGallery()
                    }
            } catch (e: Exception) {
                Log.e("MockData", "❌ 刪除過程出錯: ${e.message}")
                refreshPhotoGallery()
            }
        }
    }

}