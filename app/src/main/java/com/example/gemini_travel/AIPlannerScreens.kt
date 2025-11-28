package com.example.gemini_travel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Color // Ensure Color is imported
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import com.example.gemini_travel.OpenAIHelper

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AIPlannerInputScreen(onStartPlanning: (String, Int, Float) -> Unit, onBackClick: () -> Unit) {
    var destination by remember { mutableStateOf("") }
    var daysStr by remember { mutableStateOf("5") }
    var budgetStr by remember { mutableStateOf("50000") }
    val travelStyles = listOf("放鬆", "緊湊", "美食", "購物", "親子", "文化")
    var selectedStyles by remember { mutableStateOf(setOf<String>()) }

    Scaffold(topBar = { TopAppBar(title = { Text("AI 行程規劃") }, navigationIcon = { IconButton(onBackClick) { Icon(Icons.Filled.ArrowBack, "Back") } }, colors = TopAppBarDefaults.topAppBarColors(containerColor = JapaneseColor.Surface)) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("告訴 AI 你的旅行想法", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            OutlinedTextField(destination, { destination = it }, label = { Text("目的地") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(daysStr, { if (it.all { c -> c.isDigit() }) daysStr = it }, label = { Text("天數") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
            OutlinedTextField(budgetStr, { if (it.all { c -> c.isDigit() }) budgetStr = it }, label = { Text("預算 (TWD)") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)

            Text("旅遊風格", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                travelStyles.forEach { style ->
                    FilterChip(selected = selectedStyles.contains(style), onClick = { selectedStyles = if (selectedStyles.contains(style)) selectedStyles - style else selectedStyles + style }, label = { Text(style) })
                }
            }
            Spacer(Modifier.height(24.dp))
            Button({ if (destination.isNotEmpty() && daysStr.isNotEmpty()) onStartPlanning(destination, daysStr.toInt(), budgetStr.toFloatOrNull() ?: 0f) }, Modifier.fillMaxWidth().height(50.dp), colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary)) {
                Icon(Icons.Filled.AutoAwesome, null); Spacer(Modifier.width(8.dp)); Text("開始生成行程")
            }
        }
    }
}

@Composable
fun AIPlannerLoadingScreen(destination: String, onFinished: () -> Unit) {
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1000)
        onFinished()
    }
    Column(Modifier.fillMaxSize().background(JapaneseColor.Background), Arrangement.Center, Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = JapaneseColor.Accent, modifier = Modifier.size(64.dp), strokeWidth = 6.dp)
        Spacer(Modifier.height(24.dp))
        Text("GPT-4o 正在為您規劃 $destination 之旅...", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = JapaneseColor.Primary)
        Spacer(Modifier.height(8.dp))
        Text("正在搜尋最佳景點與餐廳...", style = MaterialTheme.typography.bodyMedium, color = JapaneseColor.TextSecondary)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AIPlannerResultScreen(destination: String, days: Int, budget: Double, onBackClick: () -> Unit, onSaveClick: (Trip) -> Unit) {
    var aiItinerary by remember { mutableStateOf<AIItinerary?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        scope.launch {
            val result = OpenAIHelper.planTrip(destination, days, budget.toFloat(), "綜合風格")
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
        topBar = { TopAppBar(title = { Text("規劃結果") }, navigationIcon = { IconButton(onBackClick) { Icon(Icons.Filled.ArrowBack, "Back") } }, colors = TopAppBarDefaults.topAppBarColors(containerColor = JapaneseColor.Surface)) },
        bottomBar = {
            if (!isLoading && aiItinerary != null) {
                Button(
                    onClick = {
                        // 1. 建立 Trip 物件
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
                        onSaveClick(newTrip) // 儲存 Trip

                        // 2. 儲存所有 Events 到 MockData (Firestore)
                        aiItinerary!!.dailyPlans.forEach { dayPlan ->
                            dayPlan.events.forEach { event ->
                                val typeEnum = try {
                                    EventType.valueOf(event.type.uppercase())
                                } catch (e: Exception) { EventType.ATTRACTION }

                                val newEvent = TripEvent(
                                    id = UUID.randomUUID().toString(),
                                    tripId = tripId,
                                    day = dayPlan.day,
                                    time = event.time,
                                    title = event.title,
                                    description = event.description,
                                    type = typeEnum
                                )
                                MockData.addTripEvent(newEvent)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary)
                ) { Text("儲存此行程") }
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize().height(400.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = JapaneseColor.Accent)
                        Spacer(Modifier.height(16.dp))
                        Text("GPT-4o 正在思考中...", color = JapaneseColor.TextSecondary)
                    }
                }
            } else if (errorMsg.isNotEmpty()) {
                Text(errorMsg, color = Color.Red, modifier = Modifier.align(Alignment.CenterHorizontally))
                Button(onClick = onBackClick, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("返回") }
            } else {
                // 顯示 AI 產生的結果
                aiItinerary?.let { itinerary ->
                    JapaneseCard {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            Text("🎉 行程生成完畢！", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = JapaneseColor.Accent)
                            Spacer(Modifier.height(8.dp))
                            Text(itinerary.tripName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text(itinerary.description, style = MaterialTheme.typography.bodyMedium, color = JapaneseColor.TextSecondary)
                        }
                    }

                    Text("每日行程預覽", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    // 顯示每日行程列表 (因為在 Scrollable Column 中，使用 forEach 而非 LazyColumn)
                    itinerary.dailyPlans.forEach { plan ->
                        Text("第 ${plan.day} 天", style = MaterialTheme.typography.titleSmall, color = JapaneseColor.Primary, fontWeight = FontWeight.Bold)
                        plan.events.forEach { event ->
                            JapaneseCard {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(event.time, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = JapaneseColor.Primary, modifier = Modifier.width(50.dp))
                                    Column {
                                        Text(event.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                        if(event.description.isNotEmpty()) Text(event.description, style = MaterialTheme.typography.bodySmall, color = JapaneseColor.TextSecondary)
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