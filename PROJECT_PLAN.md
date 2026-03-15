# 專案計劃：gemini_travel 功能擴充

**建立日期：** 2026-03-15
**專案：** gemini_travel — AI 旅遊助理 Android App
**版本：** v10.0.3+

---

## 功能總覽

| # | 功能 | 難度 | 影響範圍 |
|---|------|------|----------|
| 1 | 行程、票券、記帳歷史紀錄 | 中 | TripsScreen、TicketsScreen、ExpenseScreen、Models、MockData |
| 2 | 行程分享排行榜 | 高 | HomeScreen、TripsScreen、Models、MockData、Firestore |
| 3 | 智慧發票掃描記帳 | 高 | ExpenseScreen、GeminiHelper、AndroidManifest |
| 4 | 地點為主的推薦功能 | 低 | RecommendationScreen |

---

## Feature 1：歷史紀錄（行程、票券、記帳）

### 目標
過去已完成或封存的行程、票券、費用，移至「歷史紀錄」分區，不干擾現有進行中的資料。

### 資料模型變更 — `Models.kt`
新增三個欄位（向下相容，預設 `false`，Firestore 反序列化不受影響）：
```kotlin
data class Trip(... val isArchived: Boolean = false)
data class Ticket(... val isArchived: Boolean = false)
data class Expense(... val isArchived: Boolean = false)
```

### MockData 變更 — `MockData.kt`
新增以下函式：
```kotlin
fun archiveTrip(tripId: String)       // updateTrip with isArchived = true
fun unarchiveTrip(tripId: String)
fun archiveTicket(ticketId: String)
fun unarchiveTicket(ticketId: String)
fun archiveExpense(expenseId: String)
fun unarchiveExpense(expenseId: String)
```

### UI 變更

**TripsScreen.kt**
- `TabRow` 從 2 個 Tab 增至 3 個：`["列表模式", "月曆模式", "歷史紀錄"]`
- 列表模式與月曆模式：過濾條件加 `&& !it.isArchived`
- 歷史紀錄 Tab：顯示 `MockData.trips.filter { it.isArchived }`
- `TripItem` 新增封存 IconButton（`Icons.Outlined.Archive`），歷史紀錄中改為恢復按鈕

**TicketsScreen.kt**
- `filterState` 從 2 種改為 3 種：`"upcoming"` / `"all"` / `"archived"`
- 新增 FilterChip「歷史封存」
- 篩選邏輯：
  - upcoming = `!isExpired && !isArchived`
  - all = `!isArchived`
  - archived = `isArchived`
- `TicketItem` 新增封存按鈕

**ExpenseScreen.kt**
- 頂部新增 Tab 切換：「進行中行程」/ 「歷史行程」
- 歷史行程：唯讀顯示，不顯示 FAB

---

## Feature 2：行程分享排行榜

### 目標
首頁展示熱門分享行程排行榜；使用者可選擇分享自己的行程，他人可複製（僅限行程基本資料）。

### 資料模型變更 — `Models.kt`
```kotlin
// Trip 新增欄位
data class Trip(... val isShared: Boolean = false)

// 新增公開分享資料類別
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
    val copyCount: Int = 0
)
```

### Firestore 新增集合
- 路徑：`shared_trips/{sharedTripId}`（頂層公開集合，非 user-scoped）
- 安全規則：
  - 任何已登入使用者可讀取與建立
  - 僅 `sharedByUid` 相符者可更新與刪除

### MockData 變更 — `MockData.kt`
```kotlin
val sharedTrips = mutableStateListOf<SharedTrip>()

fun startListeningSharedTrips()        // 依 copyCount 降冪，limit(20)
fun shareTrip(trip: Trip)              // 寫入 shared_trips + trip.isShared = true
fun unshareTrip(tripId: String)        // 刪除 shared_trips 文件
fun copySharedTrip(shared: SharedTrip) // 建立新 Trip（新 UUID）至使用者 trips
fun incrementCopyCount(id: String)     // copySharedTrip 內部呼叫
```

### UI 變更

**HomeScreen.kt**
- 在「快速導覽」下方插入 `SharedTripLeaderboardSection()`
- 採橫向 `LazyRow`，每張卡片顯示：emoji、目的地、天數、分享者名稱、複製次數
- 「複製行程」按鈕呼叫 `MockData.copySharedTrip()`

**TripsScreen.kt**
- `TripItem` 新增分享 IconButton
- 已分享：`Icons.Filled.Share`（彩色）；未分享：`Icons.Outlined.Share`（灰色）
- 點擊呼叫 `MockData.shareTrip()` 並顯示 Snackbar 確認

---

## Feature 3：智慧發票掃描記帳

### 目標
記帳頁面新增拍照掃描功能，透過 Gemini Vision 自動辨識金額、日期、品項，預填費用表單。

### 新增權限 — `AndroidManifest.xml`
```xml
<uses-permission android:name="android.permission.CAMERA" />

<provider
    android:name="androidx.core.content.FileProvider"
    android:authorities="${applicationId}.fileprovider"
    android:exported="false"
    android:grantUriPermissions="true">
    <meta-data
        android:name="android.support.FILE_PROVIDER_PATHS"
        android:resource="@xml/file_paths" />
</provider>
```

新增 `res/xml/file_paths.xml`：
```xml
<paths>
    <cache-path name="camera_photos" path="camera/" />
</paths>
```

### 資料模型變更 — `Models.kt`
```kotlin
data class ScannedReceiptData(
    val title: String = "",
    val amount: Double = 0.0,
    val currency: String = "TWD",
    val category: String = "其他",
    val date: String = ""
)
```

### AI 函式 — `GeminiHelper.kt`
```kotlin
suspend fun scanReceipt(bitmap: Bitmap): ScannedReceiptData?
```
- 使用現有 `getJsonModel()`（`responseMimeType = "application/json"`）
- Gemini multimodal 輸入：`content { image(bitmap); text(prompt) }`
- Prompt 要求 JSON 格式回傳 title、amount、currency、category、date

### AI 抽象層 — `UnifiedAIHelper.kt`
```kotlin
suspend fun scanReceipt(bitmap: Bitmap): ScannedReceiptData?
```
> 注意：OpenAI 路徑直接轉向 GeminiHelper（Vision 功能）

### UI 變更 — `ExpenseScreen.kt`
- FAB 改為展開式兩個按鈕（SpeedDial）：
  - `Icons.Filled.Add`（手動新增）
  - `Icons.Filled.CameraAlt`（掃描發票）
- 新增狀態：
  ```kotlin
  var expandFab by remember { mutableStateOf(false) }
  var isScanLoading by remember { mutableStateOf(false) }
  var scannedData by remember { mutableStateOf<ScannedReceiptData?>(null) }
  ```
- 流程：拍照 → Loading → Gemini 辨識 → 預填 `AddExpenseDialog`
- `AddExpenseDialog` 加入 `initialExpense: Expense? = null` 參數

---

## Feature 4：地點為主的推薦功能

### 目標
推薦頁面新增手動輸入地名，使用者可輸入地名或使用 GPS，以指定地點推薦景點、餐廳、住宿。

### UI 變更 — `RecommendationScreen.kt`（最小修改）
新增狀態：
```kotlin
var manualLocationInput by remember { mutableStateOf("") }
```

搜尋 Card 改為兩列：
- **第一列（地點）**：`OutlinedTextField`（placeholder：「輸入地點，或點擊定位」）+ `Icons.Filled.MyLocation` GPS 按鈕
- **第二列（偏好需求）**：現有搜尋欄位（不變）

邏輯修改：
```kotlin
// fetchRecommendations 優先使用手動輸入
val locationToUse = if (manualLocationInput.isNotBlank()) manualLocationInput
                    else currentLocationName

// LaunchedEffect 守衛條件
if (currentLocationName != "定位中..." || manualLocationInput.isNotBlank()) {
    fetchRecommendations(locationToUse, selectedFilter, userRequirements)
}
```

TopAppBar subtitle：
```kotlin
if (manualLocationInput.isNotBlank()) manualLocationInput else currentLocationName
```

---

## 修改檔案清單

| 檔案路徑 | 動作 | 變更摘要 |
|----------|------|----------|
| `app/.../Models.kt` | 修改 | isArchived × 3、isShared、SharedTrip、ScannedReceiptData |
| `app/.../MockData.kt` | 修改 | archive 函式 × 6、share/copy 函式 × 4、sharedTrips 監聽器 |
| `app/.../GeminiHelper.kt` | 修改 | `scanReceipt(bitmap)` multimodal 函式 |
| `app/.../UnifiedAIHelper.kt` | 修改 | `scanReceipt` 轉接 |
| `app/.../TripsScreen.kt` | 修改 | 第三 Tab（歷史）、封存按鈕、分享按鈕 |
| `app/.../TicketsScreen.kt` | 修改 | 歷史封存 FilterChip、封存按鈕 |
| `app/.../ExpenseScreen.kt` | 修改 | 歷史 Tab、SpeedDial FAB、掃描流程、AddExpenseDialog 預填 |
| `app/.../HomeScreen.kt` | 修改 | `SharedTripLeaderboardSection` 排行榜區塊 |
| `app/.../RecommendationScreen.kt` | 修改 | 手動地點輸入欄位、GPS 按鈕邏輯 |
| `app/src/main/AndroidManifest.xml` | 修改 | CAMERA 權限、FileProvider |
| `app/src/main/res/xml/file_paths.xml` | 新增 | FileProvider 路徑設定 |

---

## 實作順序

```
Phase 1 — 資料層（基礎）
  ├─ Models.kt       ← 所有新欄位與資料類別
  └─ MockData.kt     ← 所有新函式與 Firestore 監聽器

Phase 2 — AI 層
  ├─ GeminiHelper.kt    ← scanReceipt multimodal
  └─ UnifiedAIHelper.kt ← scanReceipt 轉接

Phase 3 — UI 層
  ├─ Feature 1: TripsScreen、TicketsScreen、ExpenseScreen（歷史紀錄）
  ├─ Feature 2: HomeScreen + TripsScreen（排行榜 + 分享）
  ├─ Feature 3: ExpenseScreen + AndroidManifest + file_paths.xml（掃描）
  └─ Feature 4: RecommendationScreen（地點輸入）
```

---

## 驗證方式

| 功能 | 測試步驟 |
|------|----------|
| 歷史紀錄 | 封存行程 → 消失於列表 → 出現在歷史 Tab → 恢復 → 回到列表；票券、費用同測 |
| 排行榜 | 分享行程 → Firestore `shared_trips` 出現文件 → 首頁顯示 → 另一帳號複製 → 行程出現 |
| 掃描記帳 | 拍攝發票 → Gemini 回傳資料 → AddExpenseDialog 各欄位自動填入 |
| 地點推薦 | 輸入「大阪」搜尋 → 推薦大阪相關地點；點 GPS → 切回定位模式 |
