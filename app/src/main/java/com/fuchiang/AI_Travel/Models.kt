package com.fuchiang.AI_Travel

import androidx.annotation.Keep
import androidx.compose.ui.graphics.vector.ImageVector
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
@Keep
data class Trip(
    val id: String = "",
    val name: String = "",
    val dateRange: String = "",
    val days: Int = 0,
    val destination: String = "",
    val coverEmoji: String = "✈️",
    val totalBudget: Double = 0.0,
    val customCoverUrl: String? = "", // 自訂封面 (無值則抓 Google)
    // ⚠️ 必須用 var：Firestore 讀取時要靠 setArchived()/setShared() 才能把值寫回，
    //    用 val 的話每次從雲端重新載入都會變回 false（歷史紀錄消失的原因）
    var isArchived: Boolean = false,  // 歷史封存
    var isShared: Boolean = false     // 已分享至排行榜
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
@Keep
data class Ticket(
    val id: String = "",
    val tripId: String = "",
    val type: TicketType = TicketType.FLIGHT,
    val route: String = "",
    val date: String = "",
    val provider: String = "",
    var isExpired: Boolean = false,
    val seat: String = "尚未劃位",
    val price: Double = 0.0,
    val currency: String = "TWD",
    var isArchived: Boolean = false   // 歷史封存（var：Firestore 才能正確讀回）
)

enum class TicketType { FLIGHT, TRAIN, BUS }
@Keep
data class Expense(
    val id: String = "",
    val tripId: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val currency: String = "TWD",
    val category: String = "其他",
    val date: String = "",
    var isArchived: Boolean = false   // 歷史封存（var：Firestore 才能正確讀回）
)

// ===== 1. TripEvent 數據類別修改 =====
// 移除 customPhotoUrl（舊系統），只使用 photoUrls（新系統）
// 確保 TripEvent 的定義是：
@Keep
data class TripEvent(
    val id: String = "",
    val tripId: String = "",
    val day: Int = 1,
    val time: String = "",
    val title: String = "",
    val description: String = "",
    val type: EventType = EventType.OTHER,
    val photoUrls: List<String> = emptyList(),  // ✅ 只使用這個
    // ❌ 移除或廢棄： val customPhotoUrl: String? = null
) {
    // 獲取所有照片（簡化版本）
    fun getAllPhotos(): List<String> = photoUrls
}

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
@Keep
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
@Keep
data class WeatherInfo(
    val location: String,
    val temp: Int,
    val condition: String,
    val icon: ImageVector,
    val description: String
)
@Keep
data class PackingItem(
    val id: String = UUID.randomUUID().toString(),
    var name: String = "",
    var isChecked: Boolean = false
)
@Keep
data class UserProfile(
    var name: String = "Traveler",
    var email: String = "",
    var homeCity: String = "台北",
    var defaultCurrency: String = "TWD",
    var avatarUrl: String? = null // ✅ 新增：使用者頭像網址
)

// ✅ [新增] 照片來源分類 (用於相簿管理)
enum class PhotoSource {
    GALLERY,      // 手動上傳到相簿
    TRIP_COVER,   // 行程封面（已廢棄，不再使用）
    EVENT         // 活動照片（不在相簿中顯示）
}

// ✅ [新增] 相簿顯示用的資料物件
// ===== 3. PhotoItem 數據類別修改 =====
@Keep
data class PhotoItem(
    val url: String = "",
    val source: PhotoSource = PhotoSource.GALLERY,
    val id: String = "",
    val title: String = "",
    val galleryDocId: String? = null
)

// ✅ [新增] 儲存於 Firestore "gallery" 集合的物件
@Keep
data class GalleryDoc(
    val id: String = "",
    val url: String = "",
    val date: Long = System.currentTimeMillis()
)
@Keep
data class AIItinerary(
    val tripName: String = "",
    val description: String = "",
    val dailyPlans: List<AIDailyPlan> = emptyList()
)
@Keep
data class AIDailyPlan(
    val day: Int = 0,
    val events: List<AIEvent> = emptyList()
)
@Keep
data class AIEvent(
    val time: String = "",
    val title: String = "",
    val description: String = "",
    val type: String = ""
)

// ✅ 修正：確保所有屬性都有預設值，以產生無參數建構子
@Keep
data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val content: String = "",
    val fromUser: Boolean = false,   // ⬅ 改這裡
    val timestamp: Long = System.currentTimeMillis()
)

// ===== Feature 2: 行程分享排行榜 =====
@Keep
data class SharedTrip(
    val id: String = "",
    val tripName: String = "",
    val destination: String = "",
    val days: Int = 0,
    val dateRange: String = "",
    val coverEmoji: String = "✈️",
    val customCoverUrl: String? = null,
    val sharedByName: String = "",
    val sharedByUid: String = "",
    val sharedAt: Long = 0L,
    val copyCount: Int = 0,
    val events: List<TripEvent> = emptyList()  // 每日行程活動內容
)

// ===== Feature 3: 智慧發票掃描 =====
data class ScannedReceiptData(
    val title: String = "",
    val amount: Double = 0.0,
    val currency: String = "TWD",
    val category: String = "其他",
    val date: String = ""
)

// ===== Feature: 發票 OCR 辨識 =====
data class InvoiceItem(
    val name: String = "",
    val price: Double = 0.0,
    val quantity: Int = 1
)

data class InvoiceResult(
    val storeName: String = "",
    val date: String = "",
    val totalAmount: Double = 0.0,
    val currency: String = "TWD",
    val items: List<InvoiceItem> = emptyList(),
    val taxAmount: Double = 0.0
)
