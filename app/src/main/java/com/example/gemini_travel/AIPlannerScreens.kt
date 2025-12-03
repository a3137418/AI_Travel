package com.example.gemini_travel

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

// 1. 輸入條件畫面
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AIPlannerInputScreen(
    onStartPlanning: (String, Int, Float, String) -> Unit,
    onBackClick: () -> Unit,
    onNavToAccount: () -> Unit // ✅ 新增參數
){
    var destination by remember { mutableStateOf("") }
    var daysStr by remember { mutableStateOf("5") }
    var budgetStr by remember { mutableStateOf("50000") }
    var extraRequirements by remember { mutableStateOf("") }
    val travelStyles = listOf("放鬆", "緊湊", "美食", "購物", "親子", "文化")
    var selectedStyles by remember { mutableStateOf(setOf<String>()) }

    val context = LocalContext.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AI 行程規劃") },
                navigationIcon = { IconButton(onBackClick) { Icon(Icons.Filled.ArrowBack, "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = JapaneseColor.Surface)
            )
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("告訴 AI 你的旅行想法", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

            OutlinedTextField(
                value = destination,
                onValueChange = { destination = it },
                label = { Text("目的地 (例如：東京、大阪)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = daysStr,
                onValueChange = { if (it.all { c -> c.isDigit() }) daysStr = it },
                label = { Text("天數") },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true
            )

            OutlinedTextField(
                value = budgetStr,
                onValueChange = { if (it.all { c -> c.isDigit() }) budgetStr = it },
                label = { Text("預算 (TWD)") },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true
            )

            OutlinedTextField(
                value = extraRequirements,
                onValueChange = { extraRequirements = it },
                label = { Text("額外需求 (例如：一定要去富士山、不吃生食...)") },
                modifier = Modifier.fillMaxWidth().height(100.dp),
                maxLines = 3
            )

            Text("旅遊風格", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                travelStyles.forEach { style ->
                    FilterChip(
                        selected = selectedStyles.contains(style),
                        onClick = { selectedStyles = if (selectedStyles.contains(style)) selectedStyles - style else selectedStyles + style },
                        label = { Text(style) }
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = {
                    // ✅ 檢查 API Key 是否存在
                    val model = MockData.selectedAIModel.value
                    val hasKey = if (model == "Gemini") MockData.userGeminiApiKey.value.isNotBlank() else MockData.userOpenAiApiKey.value.isNotBlank()

                    if (!hasKey) {
                        Toast.makeText(context, "未設定 $model API Key，請前往設定。", Toast.LENGTH_LONG).show()
                        onNavToAccount() // 跳轉
                        return@Button
                    }

                    if (destination.isNotEmpty() && daysStr.isNotEmpty()) {
                        onStartPlanning(destination, daysStr.toInt(), budgetStr.toFloatOrNull() ?: 0f, extraRequirements)
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary)
            ) {
                Icon(Icons.Filled.AutoAwesome, null)
                Spacer(Modifier.width(8.dp))
                Text("開始生成行程")
            }
        }
    }
}

// 2. Loading 畫面
@Composable
fun AIPlannerLoadingScreen(destination: String, onFinished: () -> Unit) {
    // 這裡只做一個簡單的延遲模擬轉場，實際資料獲取是在 Result 頁面做的 (或是架構上也可以改在這裡做)
    // 為了配合原本架構，這裡維持純 UI 過場
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1500) // 稍微停久一點讓使用者有準備
        onFinished()
    }
    Column(
        Modifier.fillMaxSize().background(JapaneseColor.Background),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(
            color = JapaneseColor.Accent,
            modifier = Modifier.size(64.dp),
            strokeWidth = 6.dp
        )
        Spacer(Modifier.height(24.dp))
        Text(
            text = "AI 正在為您規劃 $destination 之旅...",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = JapaneseColor.Primary
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "正在搜尋最佳景點與餐廳...",
            style = MaterialTheme.typography.bodyMedium,
            color = JapaneseColor.TextSecondary
        )
    }
}

// 3. 結果顯示畫面 (整合照片)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AIPlannerResultScreen(
    destination: String,
    days: Int,
    budget: Double,
    extraRequirements: String,
    onBackClick: () -> Unit,
    onSaveClick: (Trip) -> Unit
) {
    var aiItinerary by remember { mutableStateOf<AIItinerary?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    // 呼叫 OpenAI
    LaunchedEffect(Unit) {
        scope.launch {
            val result = UnifiedAIHelper.planTrip(destination, days, budget.toFloat(), "綜合風格", extraRequirements)
            if (result != null) {
                aiItinerary = result
            } else {
                errorMsg = "AI 生成失敗，請稍後再試。"
            }
            isLoading = false
        }
    }

    val today = SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(Date())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("規劃結果") },
                navigationIcon = { IconButton(onBackClick) { Icon(Icons.Filled.ArrowBack, "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = JapaneseColor.Surface)
            )
        },
        bottomBar = {
            // 只有載入成功才顯示儲存按鈕
            if (!isLoading && aiItinerary != null) {
                Button(
                    onClick = {
                        val tripId = UUID.randomUUID().toString()
                        val newTrip = Trip(
                            id = tripId,
                            name = aiItinerary!!.tripName,
                            dateRange = "$today 起",
                            days = days,
                            destination = destination,
                            coverEmoji = "🤖",
                            totalBudget = budget
                        )

                        // 1. 寫入行程
                        MockData.addTrip(newTrip)

                        // 2. 寫入每日活動
                        aiItinerary!!.dailyPlans.forEach { dayPlan ->
                            dayPlan.events.forEach { event ->
                                val typeEnum = try {
                                    EventType.valueOf(event.type.uppercase())
                                } catch (e: Exception) {
                                    EventType.ATTRACTION
                                }
                                MockData.addTripEvent(
                                    TripEvent(
                                        id = UUID.randomUUID().toString(),
                                        tripId = tripId,
                                        day = dayPlan.day,
                                        time = event.time,
                                        title = event.title,
                                        description = event.description,
                                        type = typeEnum
                                    )
                                )
                            }
                        }
                        // 3. 回調
                        onSaveClick(newTrip)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary)
                ) {
                    Text("儲存此行程")
                }
            }
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (isLoading) {
                // 載入中動畫
                Box(modifier = Modifier.fillMaxSize().height(400.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = JapaneseColor.Accent)
                        Spacer(Modifier.height(16.dp))
                        Text("AI 正在思考中...", color = JapaneseColor.TextSecondary)
                    }
                }
            } else if (errorMsg.isNotEmpty()) {
                // 錯誤訊息
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(errorMsg, color = Color.Red)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = onBackClick) { Text("返回") }
                }
            } else {
                // 成功顯示結果
                aiItinerary?.let { itinerary ->
                    // 1. 行程標題卡片
                    JapaneseCard {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("🎉 行程生成完畢！", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = JapaneseColor.Accent)
                            Spacer(Modifier.height(8.dp))
                            Text(itinerary.tripName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text(itinerary.description, style = MaterialTheme.typography.bodyMedium, color = JapaneseColor.TextSecondary)
                        }
                    }

                    Text("每日行程預覽", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    // 2. 每日行程列表
                    itinerary.dailyPlans.forEach { plan ->
                        Text(
                            "第 ${plan.day} 天",
                            style = MaterialTheme.typography.titleSmall,
                            color = JapaneseColor.Primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 8.dp)
                        )

                        plan.events.forEach { event ->
                            JapaneseCard {
                                Row(
                                    modifier = Modifier.height(IntrinsicSize.Min), // 讓左右高度一致
                                    verticalAlignment = Alignment.Top
                                ) {
                                    // (A) 左側：真實地點照片 (100x100)
                                    Box(
                                        modifier = Modifier
                                            .size(100.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    ) {
                                        // 呼叫我們定義好的 RealPlacePhoto 元件
                                        RealPlacePhoto(
                                            placeName = event.title,
                                            location = destination, // 傳入目的地當作輔助搜尋關鍵字
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }

                                    Spacer(Modifier.width(12.dp))

                                    // (B) 右側：文字資訊
                                    Column(
                                        modifier = Modifier.fillMaxHeight(),
                                        verticalArrangement = Arrangement.Top
                                    ) {
                                        // 時間標籤
                                        Surface(
                                            color = JapaneseColor.Primary.copy(alpha = 0.1f),
                                            shape = CircleShape
                                        ) {
                                            Text(
                                                text = event.time,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = JapaneseColor.Primary,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }

                                        Spacer(Modifier.height(4.dp))

                                        // 景點名稱
                                        Text(
                                            text = event.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )

                                        // 描述 (限制行數)
                                        if (event.description.isNotEmpty()) {
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = event.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = JapaneseColor.TextSecondary,
                                                maxLines = 2,
                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}