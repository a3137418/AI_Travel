package com.fuchiang.AI_Travel

import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Person
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.Date
import androidx.compose.material.icons.automirrored.filled.ArrowForward
// ---------------------------------------------------------
//  首頁：儀表板風格
// ---------------------------------------------------------

@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun HomeScreen(
    onTripClick: (String) -> Unit,
    onAIPlanClick: () -> Unit,
    onTranslateClick: () -> Unit,
    onRecommendationClick: (String) -> Unit,
    onNavToTrips: () -> Unit,
    onNavToTickets: () -> Unit,
    onChatClick: () -> Unit
) {
    val today = Date()
    val upcomingTrip = remember(MockData.trips.size) {
        MockData.trips
            .mapNotNull { trip ->
                val startDate = trip.getStartDate()
                if (startDate != null && startDate.after(today)) trip to startDate else null
            }
            .minByOrNull { it.second }?.first
    }
    val userProfile by MockData.userProfile

    var showCurrencyDialog by remember { mutableStateOf(false) }
    var showPackingDialog by remember { mutableStateOf(false) }

    if (showCurrencyDialog) CurrencyConverterDialog { showCurrencyDialog = false }

    // ✅ 這裡呼叫 PackingListDialog，裡面已經包含 AI 生成按鈕
    if (showPackingDialog) PackingListDialog { showPackingDialog = false }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. 使用者歡迎區塊
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "${userProfile.name}，歡迎回來 👋",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFF111827),
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "準備好探索下一個目的地了嗎？",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF6B7280)
                )
            }
        }

        // 2. 一週天氣
        item { WeeklyWeatherCardWithCitySelector() }

        // 3. 最近行程
        if (upcomingTrip != null) {
            item {
                RecentTripMiniCard(
                    trip = upcomingTrip,
                    onClick = { onTripClick(upcomingTrip.id) }
                )
            }
            // ❌ 移除：這裡不再顯示 PackingListSection
        } else {
            item { NoTripCard(onClick = onAIPlanClick) }
        }

        item {
            Text(
                text = "快速導覽",
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFF374151),
                fontWeight = FontWeight.Bold
            )
        }

        // 4. 快速功能
        item {
            QuickActionsGrid(
                onTranslate = onTranslateClick,
                onCurrency = { showCurrencyDialog = true },
                onPacking = { showPackingDialog = true }, // 這裡點擊會觸發上面的 Dialog
                onRecommend = { type -> onRecommendationClick(type) },
                onChat = onChatClick
            )
        }

        // 5. 行程分享排行榜
        item { SharedTripLeaderboardSection() }

        // 6. AI 入口
        item { AiPlannerEntryCard(onClick = onAIPlanClick) }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

// ===== Feature 2: 行程分享排行榜 =====
@Composable
fun SharedTripLeaderboardSection() {
    val sharedTrips = MockData.sharedTrips
    val context = LocalContext.current
    var selectedSharedTrip by remember { mutableStateOf<SharedTrip?>(null) }

    // 深層連結自動開啟：直接依 ID 讀取該分享行程（不受排行榜前 20 名限制，遊客也能看）
    val pendingId = MockData.pendingDeepLinkTripId.value
    LaunchedEffect(pendingId) {
        if (pendingId != null) {
            MockData.fetchSharedTrip(pendingId) { target ->
                if (target != null) {
                    selectedSharedTrip = target
                } else {
                    Toast.makeText(context, "找不到這個分享行程，可能已被取消分享", Toast.LENGTH_LONG).show()
                }
                MockData.pendingDeepLinkTripId.value = null   // 消費後清除
            }
        }
    }

    // 詳細對話框
    selectedSharedTrip?.let { shared ->
        SharedTripDetailDialog(
            shared = shared,
            onDismiss = { selectedSharedTrip = null },
            onCopy = {
                if (MockData.currentUserId.isEmpty()) {
                    // 遊客可以瀏覽排行榜，但複製行程需要登入
                    Toast.makeText(context, "請先到「帳號」頁登入，才能複製行程", Toast.LENGTH_LONG).show()
                } else {
                    MockData.copySharedTrip(shared)
                    selectedSharedTrip = null
                    Toast.makeText(context, "已複製「${shared.tripName}」到您的行程！", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "🏆 行程分享排行榜",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF374151)
            )
            Text(
                text = "點擊查看詳情",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF6B7280)
            )
        }

        if (sharedTrips.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFF9FAFB),
                border = BorderStroke(1.dp, Color(0xFFE5E7EB))
            ) {
                Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("目前還沒有人分享行程，成為第一個吧！", color = Color.Gray,
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(sharedTrips.size) { index ->
                    val shared = sharedTrips[index]
                    SharedTripCard(
                        shared = shared,
                        onClick = { selectedSharedTrip = shared }
                    )
                }
            }
        }
    }
}

@Composable
fun SharedTripCard(shared: SharedTrip, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.width(180.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, Color(0xFFE5E7EB))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(shared.coverEmoji, style = MaterialTheme.typography.headlineMedium)
            Text(shared.tripName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                maxLines = 1)
            Text(shared.destination, style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7280),
                maxLines = 1)
            Text("${shared.days} 天", style = MaterialTheme.typography.bodySmall, color = JapaneseColor.Primary)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.ContentCopy, null, modifier = Modifier.size(12.dp), tint = Color(0xFF9CA3AF))
                Spacer(Modifier.width(4.dp))
                Text("${shared.copyCount} 人複製", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9CA3AF))
            }
            Text(
                text = "分享者：${shared.sharedByName}",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF9CA3AF)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedTripDetailDialog(shared: SharedTrip, onDismiss: () -> Unit, onCopy: () -> Unit) {
    var selectedDay by remember { mutableIntStateOf(1) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f)
                .clip(RoundedCornerShape(20.dp)),
            topBar = {
                TopAppBar(
                    title = {
                        Text(shared.tripName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, "關閉") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = JapaneseColor.Surface)
                )
            },
            bottomBar = {
                Surface(shadowElevation = 4.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // 分享者資訊
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Filled.Person, null, tint = Color.Gray, modifier = Modifier.size(14.dp))
                                Text("分享者：${shared.sharedByName}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Filled.ContentCopy, null, tint = Color.Gray, modifier = Modifier.size(14.dp))
                                Text("${shared.copyCount} 人已複製", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                            }
                        }
                        Button(
                            onClick = onCopy,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary)
                        ) {
                            Icon(Icons.Filled.ContentCopy, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("複製到我的行程")
                        }
                    }
                }
            },
            containerColor = JapaneseColor.Background
        ) { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
                // 封面區
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .background(Color(0xFFEEEEEE)),
                    contentAlignment = Alignment.Center
                ) {
                    if (!shared.customCoverUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(shared.customCoverUrl).crossfade(true).build(),
                            contentDescription = shared.tripName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        RealPlacePhoto(
                            placeName = shared.destination,
                            location = "",
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    // 資訊浮層
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.35f))
                    )
                    Column(
                        modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(shared.coverEmoji, fontSize = 32.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Filled.Place, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                Text(shared.destination, color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Filled.DateRange, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                Text("${shared.days} 天", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }

                // Day Tabs
                if (shared.days > 0) {
                    ScrollableTabRow(
                        selectedTabIndex = selectedDay - 1,
                        containerColor = JapaneseColor.Surface,
                        contentColor = JapaneseColor.Primary,
                        edgePadding = 16.dp
                    ) {
                        for (i in 1..shared.days) {
                            Tab(
                                selected = selectedDay == i,
                                onClick = { selectedDay = i },
                                text = { Text("Day $i") }
                            )
                        }
                    }
                }

                // 每日活動內容
                val dayEvents = shared.events.filter { it.day == selectedDay }.sortedBy { it.time }
                if (dayEvents.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("✈️", fontSize = 48.sp)
                            Text(
                                "Day $selectedDay 尚無活動安排",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = JapaneseColor.Primary
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(vertical = 16.dp)
                    ) {
                        item {
                            Text(
                                "Day $selectedDay 行程表",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )
                        }
                        items(dayEvents) { event ->
                            TimelineItem(
                                event = event,
                                locationContext = shared.destination,
                                onClick = {},
                                onLongClick = {}
                            )
                        }
                    }
                }
            }
        }
    }
}

// --- UI Components for Home Screen ---

@Composable
fun QuickActionsGrid(
    onTranslate: () -> Unit,
    onCurrency: () -> Unit,
    onPacking: () -> Unit,
    onRecommend: (String) -> Unit,// 修改參數，接受類型字串
    onChat: () -> Unit
) {
    // 定義 6 個功能按鈕
    val actions = listOf(
        QuickActionData("AI 顧問", "有問必答", Icons.Filled.SmartToy, Color(0xFFE0F7FA), Color(0xFFB2EBF2), onChat),
        QuickActionData("AI翻譯助手", "即時溝通", Icons.Filled.Translate, Color(0xFFEFF4FF), Color(0xFFD3DAFF), onTranslate),
        QuickActionData("幣值換算", "即時匯率", Icons.Filled.CurrencyExchange, Color(0xFFFFF0E6), Color(0xFFFBD4B4), onCurrency),
        QuickActionData("打包清單", "出發檢查", Icons.Filled.Checklist, Color(0xFFEFF7F2), Color(0xFFD2E9DC), onPacking),
        QuickActionData("景點推薦", "熱門秘境", Icons.Filled.Place, Color(0xFFFDF2FF), Color(0xFFEBC9FF)) { onRecommend("spot") },
        QuickActionData("餐廳推薦", "在地美食", Icons.Filled.Restaurant, Color(0xFFFFF8E1), Color(0xFFFFE082)) { onRecommend("food") }, // 新增
        QuickActionData("住宿推薦", "舒適旅宿", Icons.Filled.Hotel, Color(0xFFE0F2F1), Color(0xFF80CBC4)) { onRecommend("hotel") }      // 新增
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        actions.chunked(2).forEach { rowActions ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowActions.forEach { action ->
                    QuickActionCard(
                        title = action.title,
                        subtitle = action.subtitle,
                        icon = action.icon,
                        backgroundColor = action.backgroundColor,
                        borderColor = action.borderColor,
                        onClick = action.onClick,
                        modifier = Modifier.weight(1f)
                    )
                }
                // 如果最後一行只有一個，補一個 Spacer 保持排版
                if (rowActions.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

data class QuickActionData(val title: String, val subtitle: String, val icon: ImageVector, val backgroundColor: Color, val borderColor: Color, val onClick: () -> Unit)

@Composable
fun QuickActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    backgroundColor: Color,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.height(88.dp),
        shape = RoundedCornerShape(20.dp),
        color = backgroundColor,
        border = BorderStroke(1.dp, borderColor),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.9f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = title, tint = Color(0xFF4B5563))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Text(text = title, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF111827), fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B7280), fontSize = 10.sp)
            }
        }
    }
}

@Composable
fun RecentTripMiniCard(trip: Trip, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFDFCF7)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(46.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFFE0F2FE)),
                contentAlignment = Alignment.Center
            ) {
                Text(text = trip.coverEmoji, style = MaterialTheme.typography.titleMedium)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "最近的行程", style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B7280))
                Text(text = trip.name, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF111827), fontWeight = FontWeight.SemiBold)
                Text(text = trip.dateRange, style = MaterialTheme.typography.labelSmall, color = Color(0xFF9CA3AF))
            }
            Text(text = "查看", style = MaterialTheme.typography.labelMedium, color = Color(0xFF2563EB), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun NoTripCard(onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = JapaneseColor.SurfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("👋 還沒有行程喔", style = MaterialTheme.typography.bodyMedium, color = JapaneseColor.TextSecondary)
            Spacer(Modifier.height(8.dp))
            Button(onClick = onClick, colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary)) {
                Text("立刻規劃")
            }
        }
    }
}

@Composable
fun AiPlannerEntryCard(onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFFEEF2FF),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "AI", style = MaterialTheme.typography.titleSmall, color = Color(0xFF4F46E5), fontWeight = FontWeight.Bold)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "讓 AI 幫你安排下一趟旅程", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF111827), fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = "輸入地點・天數・預算，生成行程表。", style = MaterialTheme.typography.bodySmall, color = Color(0xFF4B5563))
            }
            Text(text = "開始", style = MaterialTheme.typography.labelMedium, color = Color(0xFF4F46E5), fontWeight = FontWeight.Bold)
        }
    }
}
// 在 PackingListSection 中添加 AI 生成按鈕
@Composable
fun PackingListSection(tripId: String?, onNavigateToPacking: () -> Unit) {
    val trip = tripId?.let { MockData.getTrip(it) }
    var isGenerating by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "打包清單",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // ✅ AI 生成按鈕
                if (trip != null) {
                    IconButton(
                        onClick = {
                            scope.launch {
                                isGenerating = true
                                try {
                                    val items = UnifiedAIHelper.generatePackingList(
                                        destination = trip.destination,
                                        days = trip.days,
                                        dateRange = trip.dateRange
                                    )

                                    if (items.isNotEmpty()) {
                                        items.forEach { itemName ->
                                            MockData.addPackingItem(
                                                PackingItem(name = itemName)
                                            )
                                        }
                                        Toast.makeText(
                                            context,
                                            "已生成 ${items.size} 項打包清單",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        Toast.makeText(
                                            context,
                                            "生成失敗，請重試",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                } catch (e: Exception) {
                                    Log.e("PackingList", "AI 生成失敗: ${e.message}")
                                    Toast.makeText(
                                        context,
                                        "生成失敗：${e.message}",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                                isGenerating = false
                            }
                        },
                        enabled = !isGenerating
                    ) {
                        if (isGenerating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = JapaneseColor.Accent
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "AI 生成",
                                tint = JapaneseColor.Accent
                            )
                        }
                    }
                }

                // ✅ 使用 AutoMirrored.Filled.ArrowForward
                IconButton(onClick = onNavigateToPacking) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "查看全部"
                    )
                }
            }
        }

        // 顯示打包清單項目
        val packingItems = MockData.packingList

        if (packingItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("還沒有打包項目", color = Color.Gray)
            }
        } else {
            packingItems.take(5).forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = item.isChecked,
                        onCheckedChange = {
                            val updated = item.copy(isChecked = it)
                            MockData.updatePackingItem(updated)
                        }
                    )
                    Text(
                        item.name,
                        modifier = Modifier.padding(start = 8.dp),
                        style = if (item.isChecked) {
                            MaterialTheme.typography.bodyMedium.copy(
                                textDecoration = TextDecoration.LineThrough,
                                color = Color.Gray
                            )
                        } else {
                            MaterialTheme.typography.bodyMedium
                        }
                    )
                }
            }

            // 如果有更多項目，顯示提示
            if (packingItems.size > 5) {
                Text(
                    "還有 ${packingItems.size - 5} 項...",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )
            }
        }
    }
}
@Composable
fun UpcomingTripHero(title: String, dateRange: String, onOpenTrip: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(brush = Brush.verticalGradient(colors = listOf(Color(0xFF4C7F5A), Color(0xFF7FB77E))))
            .clickable { onOpenTrip() }
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxSize()) {
            Text(text = "NEXT TRIP", color = Color(0xFFFDE68A), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Column {
                Text(text = title, style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = dateRange, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFE5E7EB))
            }
            Text(text = "點擊查看詳情", style = MaterialTheme.typography.labelSmall, color = Color(0xFFE5E7EB))
        }
    }
}