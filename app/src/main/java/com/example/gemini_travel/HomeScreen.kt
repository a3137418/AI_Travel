package com.example.gemini_travel

import androidx.compose.foundation.background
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
import androidx.compose.ui.text.font.FontWeight // FIX: 加入這個
import androidx.compose.ui.unit.dp
import java.util.Date
import java.util.concurrent.TimeUnit

@Composable
fun HomeScreen(
    onTripClick: (String) -> Unit,
    onAIPlanClick: () -> Unit,
    onTranslateClick: () -> Unit,
    onRecommendationClick: (String) -> Unit,
    onNavToTrips: () -> Unit,
    onNavToTickets: () -> Unit
) {
    // 邏輯：找出日期在今天之後，且距離最近的行程
    val today = Date()
    val upcomingTrip = remember(MockData.trips.size) {
        MockData.trips
            .mapNotNull { trip ->
                val startDate = trip.getStartDate()
                if (startDate != null && startDate.after(today)) {
                    trip to startDate
                } else {
                    null
                }
            }
            .minByOrNull { it.second } // 找出日期最小（最近）的
            ?.first
    }

    // 計算倒數天數
    val daysUntil = remember(upcomingTrip) {
        val start = upcomingTrip?.getStartDate()
        if (start != null) {
            val diff = start.time - today.time
            TimeUnit.DAYS.convert(diff, TimeUnit.MILLISECONDS) + 1
        } else {
            0L
        }
    }

    val userProfile by MockData.userProfile

    // 控制彈窗顯示狀態
    var showCurrencyDialog by remember { mutableStateOf(false) }
    var showPackingDialog by remember { mutableStateOf(false) }

    // 顯示來自 Components.kt 的彈窗
    if (showCurrencyDialog) CurrencyConverterDialog { showCurrencyDialog = false }
    if (showPackingDialog) PackingListDialog { showPackingDialog = false }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. 歡迎標題區
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("早安，${userProfile.name}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("準備好開始新的冒險了嗎？", style = MaterialTheme.typography.bodyMedium, color = JapaneseColor.TextSecondary)
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = {}) {
                    Icon(Icons.Outlined.Notifications, contentDescription = "通知")
                }
            }
        }

        // 2. 天氣 Widget (來自 Components.kt)
        item {
            WeatherWidget()
        }

        // 3. 快速功能列
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                QuickActionItem(Icons.Filled.Translate, "翻譯助手", onClick = onTranslateClick)
                QuickActionItem(Icons.Filled.CurrencyExchange, "幣值換算", onClick = { showCurrencyDialog = true })
                QuickActionItem(Icons.Filled.Place, "景點推薦", onClick = { onRecommendationClick("spot") })
                QuickActionItem(Icons.Filled.Checklist, "打包清單", onClick = { showPackingDialog = true })
            }
        }

        // 4. 即將出發行程卡片 或 空狀態
        if (upcomingTrip != null) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("即將出發", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (daysUntil > 0) {
                        Surface(
                            color = JapaneseColor.Accent.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(
                                "倒數 $daysUntil 天",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                color = JapaneseColor.Accent,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                JapaneseCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(upcomingTrip.coverEmoji, style = MaterialTheme.typography.displayMedium)
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text(upcomingTrip.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(upcomingTrip.dateRange, style = MaterialTheme.typography.bodySmall, color = JapaneseColor.TextSecondary)
                            Spacer(Modifier.height(8.dp))
                            Row {
                                SuggestionChip(onClick = { onTripClick(upcomingTrip.id) }, label = { Text("查看詳情") })
                                Spacer(Modifier.width(8.dp))
                                SuggestionChip(
                                    onClick = onAIPlanClick,
                                    label = { Text("AI 微調") },
                                    colors = SuggestionChipDefaults.suggestionChipColors(
                                        containerColor = JapaneseColor.Primary.copy(alpha = 0.1f),
                                        labelColor = JapaneseColor.Primary
                                    )
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // 空狀態：沒有行程時顯示
            item {
                JapaneseCard(modifier = Modifier.background(JapaneseColor.SurfaceVariant, RoundedCornerShape(16.dp))) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("👋 目前沒有即將到來的行程", style = MaterialTheme.typography.bodyMedium, color = JapaneseColor.TextSecondary)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = onAIPlanClick, colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary)) {
                            Text("立刻規劃")
                        }
                    }
                }
            }
        }

        // 5. AI 規劃入口卡片
        item {
            JapaneseCard(
                modifier = Modifier.background(
                    color = JapaneseColor.Accent.copy(alpha = 0.05f),
                    shape = RoundedCornerShape(16.dp)
                )
            ) {
                Column(Modifier.padding(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = JapaneseColor.Accent)
                        Spacer(Modifier.width(8.dp))
                        Text("不知道去哪？", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("讓 AI 幫你安排完美的 5 天旅程", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onAIPlanClick,
                        colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("開始規劃")
                    }
                }
            }
        }
    }
}