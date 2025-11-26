package com.example.gemini_travel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AIPlannerInputScreen(
    onStartPlanning: (String, Int, Float) -> Unit, // 參數維持不變
    onBackClick: () -> Unit
) {
    var destination by remember { mutableStateOf("") }
    var daysStr by remember { mutableStateOf("5") }
    var budgetStr by remember { mutableStateOf("50000") }
    val travelStyles = listOf("放鬆", "緊湊", "美食", "購物", "親子", "文化")
    var selectedStyles by remember { mutableStateOf(setOf<String>()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AI 行程規劃") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = JapaneseColor.Surface)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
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
                label = { Text("目的地 (例: 東京, 大阪)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = daysStr,
                onValueChange = { if (it.all { char -> char.isDigit() }) daysStr = it },
                label = { Text("天數") },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true
            )

            OutlinedTextField(
                value = budgetStr,
                onValueChange = { if (it.all { char -> char.isDigit() }) budgetStr = it },
                label = { Text("預算 (TWD)") },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true
            )

            Text("旅遊風格 (可複選)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                travelStyles.forEach { style ->
                    FilterChip(
                        selected = selectedStyles.contains(style),
                        onClick = {
                            selectedStyles = if (selectedStyles.contains(style)) {
                                selectedStyles - style
                            } else {
                                selectedStyles + style
                            }
                        },
                        label = { Text(style) }
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = {
                    if (destination.isNotEmpty() && daysStr.isNotEmpty()) {
                        // 我們將 Style 也傳遞出去，這裡稍微修改一下 onStartPlanning 的用法
                        // 但為了不改動 MainActivity 的 navGraph，我們這裡還是傳遞基礎資料
                        // 實際專案中建議用 ViewModel 或更複雜的 NavArgument 傳遞 style
                        onStartPlanning(destination, daysStr.toInt(), budgetStr.toFloatOrNull() ?: 0f)
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary)
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("開始生成行程")
            }
        }
    }
}

@Composable
fun AIPlannerLoadingScreen(
    destination: String,
    onFinished: () -> Unit // 我們需要修改這裡，讓它能接收 AI 的結果字串，但 NavGraph 限制較多
    // 為了簡單起見，我們將在 Loading Screen 內部做 API call，然後把結果存到一個全域變數或 MockData 暫存
    // 這裡演示最簡單的解法：在 Result Screen 裡面做 API Call 或者在這裡做完存起來
) {
    // 注意：為了配合目前的 NavGraph 結構 (Loading -> Result)，我們這裡維持 UI
    // 實際的 API 呼叫邏輯我們會移到 ResultScreen 的 LaunchedEffect 中，或者這裡做完
    // 但因為我們無法輕易更改 NavGraph 傳遞複雜物件，我們選擇在 ResultScreen 顯示時觸發 "思考"

    // 所以這個 Loading Screen 依然只是一個過場動畫

    LaunchedEffect(Unit) {
        // 這裡只做短暫停留，真正的載入移到 ResultScreen 處理
        // 或者是修改 NavGraph 讓 Loading 頁面負責 API 呼叫
        // 為了不改動 MainActivity 太多，我們這裡快速通過
        onFinished()
    }

    Column(
        modifier = Modifier.fillMaxSize().background(JapaneseColor.Background),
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
            "正在準備 AI 環境...",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = JapaneseColor.Primary
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AIPlannerResultScreen(
    destination: String,
    days: Int,
    budget: Double,
    onBackClick: () -> Unit,
    onSaveClick: (Trip) -> Unit
) {
    // 這裡進行真正的 AI 請求
    var aiResultText by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        scope.launch {
            // 呼叫 GeminiHelper
            aiResultText = GeminiHelper.planTrip(destination, days, budget.toFloat(), "綜合風格")
            isLoading = false
        }
    }

    val generatedTripName = "AI 推薦：$destination 精選之旅"
    val today = SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(Date())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("規劃結果") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = JapaneseColor.Surface)
            )
        },
        bottomBar = {
            if (!isLoading) {
                Button(
                    onClick = {
                        val newTrip = Trip(
                            id = UUID.randomUUID().toString(),
                            name = generatedTripName,
                            dateRange = "$today 起",
                            days = days,
                            destination = destination,
                            coverEmoji = "🤖",
                            totalBudget = budget
                        )
                        onSaveClick(newTrip)
                    },
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary)
                ) {
                    Text("儲存此行程")
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (isLoading) {
                // 在結果頁顯示載入中
                Box(modifier = Modifier.fillMaxSize().height(400.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = JapaneseColor.Accent)
                        Spacer(Modifier.height(16.dp))
                        Text("Gemini 正在為您規劃 $destination 的行程...", color = JapaneseColor.TextSecondary)
                    }
                }
            } else {
                JapaneseCard {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Text("🎉 行程生成完畢！", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = JapaneseColor.Accent)
                        Spacer(Modifier.height(8.dp))
                        Text(generatedTripName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("預算 ¥${NumberFormat.getInstance().format(budget)}", style = MaterialTheme.typography.bodyMedium, color = JapaneseColor.TextSecondary)
                    }
                }

                Text("AI 建議內容", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                // 顯示 AI 回傳的原始文字 (未來可以解析成更漂亮的 UI)
                JapaneseCard {
                    Text(aiResultText, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(8.dp))
                }
            }
        }
    }
}