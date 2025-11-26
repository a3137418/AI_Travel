package com.example.gemini_travel

import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Hotel
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Train
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import java.text.NumberFormat

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TripExpenseDetailScreen(tripId: String?, onBackClick: () -> Unit) {
    val trip = MockData.getTrip(tripId ?: "") ?: return
    val expenses = MockData.getExpensesForTrip(trip.id)

    var displayCurrency by remember { mutableStateOf("TWD") }
    var currentExchangeRates by remember { mutableStateOf(MockData.exchangeRates) }
    var isLiveRates by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // 抓取匯率邏輯 (同前)
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            try {
                val url = URL("https://api.exchangerate-api.com/v4/latest/TWD")
                val response = url.readText()
                val jsonObject = JSONObject(response)
                val rates = jsonObject.getJSONObject("rates")
                val newRates = mutableMapOf<String, Double>()
                val keys = rates.keys()
                while (keys.hasNext()) { val key = keys.next(); newRates[key] = rates.getDouble(key) }
                MockData.exchangeRates.keys.forEach { if (!newRates.containsKey(it)) newRates[it] = MockData.exchangeRates[it]!! }
                currentExchangeRates = newRates
                isLiveRates = true
                errorMessage = null
            } catch (e: Exception) {
                e.printStackTrace()
                isLiveRates = false
                errorMessage = "匯率更新失敗，使用預設值"
            }
        }
    }

    val targetRate = currentExchangeRates[displayCurrency] ?: 1.0
    val convertedExpenses = expenses.map { expense ->
        val expenseRate = currentExchangeRates[expense.currency] ?: 1.0
        val convertedAmount = (expense.amount / expenseRate) * targetRate
        expense to convertedAmount
    }
    val totalSpent = convertedExpenses.sumOf { it.second }
    val categoryTotals = convertedExpenses.groupBy { it.first.category }.mapValues { entry -> entry.value.sumOf { it.second } }

    // 使用 Components.kt 定義的 CurrencySelector 來支援新增刪除
    val allCurrencies = currentExchangeRates.keys.toList().sorted()
    // 注意：這裡直接使用 MockData.favoriteCurrencies，讓喜好全域同步

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("${trip.name} 花費") },
                navigationIcon = { IconButton(onClick = onBackClick) { Icon(Icons.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton(onClick = { }) {
                        Icon(Icons.Filled.Refresh, null, tint = if (isLiveRates) Color.Green else Color.Gray)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = JapaneseColor.Surface)
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                item {
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                        // 使用 CurrencySelector
                        Box(Modifier.fillMaxWidth()) {
                            CurrencySelector(
                                label = "顯示幣別 (${if (isLiveRates) "即時" else "預設"})",
                                selectedCurrency = displayCurrency,
                                onCurrencySelected = { displayCurrency = it },
                                allCurrencies = allCurrencies,
                                quickCurrencies = MockData.favoriteCurrencies
                            )
                        }
                        if (errorMessage != null) Text(errorMessage!!, style = MaterialTheme.typography.labelSmall, color = Color.Red)
                    }
                }

                item {
                    JapaneseCard {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            Text("消費類別占比 ($displayCurrency)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(16.dp))
                            if (totalSpent > 0) PieChart(categoryTotals, totalSpent) else Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) { Text("尚無消費記錄", color = Color.Gray) }
                            Spacer(Modifier.height(16.dp))
                            Text("總支出: $displayCurrency ${NumberFormat.getInstance().format(totalSpent)}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = JapaneseColor.Primary)
                            Spacer(Modifier.height(16.dp))
                            FlowRow(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                                categoryTotals.keys.forEachIndexed { index, category ->
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(4.dp)) {
                                        Box(Modifier.size(10.dp).background(JapaneseColor.ChartColors.getOrElse(index % 6) { Color.Gray }, CircleShape))
                                        Spacer(Modifier.width(4.dp))
                                        Text(category, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }

                item { Text("支出明細", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }

                items(convertedExpenses) { (expense, convertedAmount) ->
                    JapaneseCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(40.dp).background(JapaneseColor.Primary.copy(alpha = 0.1f), CircleShape), contentAlignment = Alignment.Center) {
                                Icon(when (expense.category) { "住宿" -> Icons.Outlined.Hotel; "餐飲" -> Icons.Outlined.Restaurant; "交通" -> Icons.Outlined.Train; else -> Icons.Outlined.ShoppingBag }, null, tint = JapaneseColor.Primary, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text(expense.title, style = MaterialTheme.typography.bodyLarge)
                                Text("原價: ${expense.currency} ${NumberFormat.getInstance().format(expense.amount)} · ${expense.category}", style = MaterialTheme.typography.bodySmall, color = JapaneseColor.TextSecondary)
                            }
                            Text("$displayCurrency ${NumberFormat.getInstance().format(convertedAmount)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PieChart(data: Map<String, Double>, total: Double) {
    val categories = listOf("餐飲", "住宿", "交通", "購物", "景點", "其他")
    Canvas(modifier = Modifier.size(200.dp)) {
        var startAngle = -90f
        val strokeWidth = 30.dp.toPx()
        data.forEach { (category, amount) ->
            val sweepAngle = (amount / total * 360).toFloat()
            val colorIndex = categories.indexOf(category).takeIf { it != -1 } ?: 5
            val color = JapaneseColor.ChartColors.getOrElse(colorIndex) { Color.Gray }
            drawArc(color, startAngle, sweepAngle, false, style = Stroke(width = strokeWidth))
            startAngle += sweepAngle
        }
    }
}