package com.example.gemini_travel

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun ExpenseScreen(onTripClick: (String) -> Unit) {
    var showAddDialog by remember { mutableStateOf(false) }

    // 取得行程列表
    val trips = MockData.trips

    if (showAddDialog) {
        // 只有當有行程時，才允許開啟新增對話框
        if (trips.isNotEmpty()) {
            AddExpenseDialog(
                onDismiss = { showAddDialog = false },
                onConfirm = { title, amount, category, currency, tripId ->
                    val newExpense = Expense(
                        id = UUID.randomUUID().toString(),
                        tripId = tripId,
                        title = title,
                        amount = amount,
                        currency = currency,
                        category = category,
                        date = SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(Date())
                    )
                    MockData.addExpense(newExpense)
                    showAddDialog = false
                }
            )
        } else {
            // 防呆：如果沒有行程卻觸發了 dialog
            showAddDialog = false
        }
    }

    Scaffold(
        floatingActionButton = {
            // 只有有行程時才顯示「新增記帳」按鈕
            if (trips.isNotEmpty()) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = JapaneseColor.Accent,
                    contentColor = Color.White
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add Expense")
                }
            }
        },
        containerColor = JapaneseColor.Background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            Text(
                text = "記帳管理",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = JapaneseColor.Primary
            )

            Spacer(Modifier.height(16.dp))

            if (trips.isEmpty()) {
                // --- 空狀態顯示 (Empty State) ---
                Box(
                    modifier = Modifier.fillMaxSize().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Outlined.Savings,
                            contentDescription = null,
                            modifier = Modifier.size(80.dp),
                            tint = Color.LightGray
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "還沒有任何行程喔！",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.Gray
                        )
                        Text(
                            text = "請先到「行程」頁面建立一個新旅程，\n再來這裡記錄花費吧。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.Gray,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            } else {
                // --- 列表顯示 ---
                LazyColumn(
                    // ✅ 重要：使用 weight(1f) 確保佔滿剩餘空間
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(trips) { trip ->
                        TripExpenseCard(trip = trip, onClick = { onTripClick(trip.id) })
                    }
                }
            }
        }
    }
}

@Composable
fun TripExpenseCard(trip: Trip, onClick: () -> Unit) {
    // 卡片內部的幣別顯示狀態
    var displayCurrency by remember { mutableStateOf("TWD") }

    val expenses = MockData.expenses.filter { it.tripId == trip.id }

    // [修正] 取得目前的匯率 Map (.value)
    // 使用 remember 確保不會頻繁讀取，但當 value 變更時會重組
    val currentRates = MockData.exchangeRates.value

    // 取得目標幣別的匯率
    val targetRate = currentRates[displayCurrency] ?: 1.0

    // 計算預算
    val budgetInTwd = trip.totalBudget
    val convertedBudget = budgetInTwd * targetRate

    // 計算已支出
    val convertedSpent = expenses.sumOf { expense ->
        val expenseRate = currentRates[expense.currency] ?: 1.0
        // 先轉回 TWD (除以原匯率)，再轉成目標幣別 (乘以目標匯率)
        (expense.amount / expenseRate) * targetRate
    }

    val remaining = convertedBudget - convertedSpent
    val progress = if (convertedBudget > 0) (convertedSpent / convertedBudget).toFloat().coerceIn(0f, 1f) else 0f
    val remainingColor = if (remaining < 0) Color.Red else JapaneseColor.Primary

    JapaneseCard(onClick = onClick) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(trip.coverEmoji, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(trip.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    // 幣別切換按鈕
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable {
                            // 簡單切換 TWD <-> JPY
                            displayCurrency = if(displayCurrency == "TWD") "JPY" else "TWD"
                        }
                    ) {
                        Text(
                            "預算: ${formatCurrency(convertedBudget, displayCurrency)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = JapaneseColor.TextSecondary
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Filled.SwapHoriz, contentDescription = "Switch Currency", modifier = Modifier.size(16.dp), tint = JapaneseColor.TextSecondary)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            // Progress Bar
            LinearProgressIndicator(
                progress = progress,
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                color = if (progress >= 1f) Color.Red else JapaneseColor.Accent,
                trackColor = Color(0xFFEEEEEE)
            )
            Spacer(Modifier.height(12.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("已支出", style = MaterialTheme.typography.bodySmall, color = JapaneseColor.TextSecondary)
                    Text(formatCurrency(convertedSpent, displayCurrency), fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("剩餘預算", style = MaterialTheme.typography.bodySmall, color = JapaneseColor.TextSecondary)
                    Text(formatCurrency(remaining, displayCurrency), fontWeight = FontWeight.Bold, color = remainingColor)
                }
            }
        }
    }
}

// 輔助函式：格式化金額
fun formatCurrency(amount: Double, currency: String): String {
    val format = NumberFormat.getInstance()
    format.maximumFractionDigits = 0
    return "$currency ${format.format(amount)}"
}