package com.example.gemini_travel

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Date
import java.util.concurrent.TimeUnit

// ---------------------------------------------------------
//  首頁：儀表板風格
// ---------------------------------------------------------

@Composable
fun HomeScreen(
    onTripClick: (String) -> Unit,
    onAIPlanClick: () -> Unit,
    onTranslateClick: () -> Unit,
    onRecommendationClick: (String) -> Unit,
    onNavToTrips: () -> Unit,
    onNavToTickets: () -> Unit,
    onChatClick: () -> Unit // ✅ 新增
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

        // 2. 一週天氣（可切換城市）
        item {
            WeeklyWeatherCardWithCitySelector()
        }

        // 3. 最近行程縮圖卡（如果有行程）
        if (upcomingTrip != null) {
            item {
                RecentTripMiniCard(
                    trip = upcomingTrip,
                    onClick = { onTripClick(upcomingTrip.id) }
                )
            }
        } else {
            item {
                NoTripCard(onClick = onAIPlanClick)
            }
        }

        item {
            Text(
                text = "快速導覽",
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFF374151),
                fontWeight = FontWeight.Bold
            )
        }

        // 4. 快速功能網格 (已加入餐廳與住宿)
        item {
            QuickActionsGrid(
                onTranslate = onTranslateClick,
                onCurrency = { showCurrencyDialog = true },
                onPacking = { showPackingDialog = true },
                onRecommend = { type -> onRecommendationClick(type) }, // 修改 callback 以支援不同類型
                onChat = onChatClick
            )
        }

        // 5. 底部 AI 行程卡
        item {
            AiPlannerEntryCard(onClick = onAIPlanClick)
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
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