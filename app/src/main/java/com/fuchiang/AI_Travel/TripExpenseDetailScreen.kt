package com.fuchiang.AI_Travel

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

// --- 資料模型 ---
data class CategorySlice(
    val label: String,
    val value: Double,
    val color: Color
)

data class ConvertedExpense(
    val original: Expense,
    val convertedAmount: Double,
    val isTicket: Boolean
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TripExpenseDetailScreen(tripId: String?, onBackClick: () -> Unit) {
    val trip = MockData.getTrip(tripId ?: "")
    val context = LocalContext.current

    // UI 狀態
    var showTopMenu by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }

    // 編輯/刪除狀態
    var expenseToEdit by remember { mutableStateOf<Expense?>(null) }
    var expenseToDelete by remember { mutableStateOf<Expense?>(null) }
    var selectedExpenseForAction by remember { mutableStateOf<Expense?>(null) }

    // 防呆
    if (trip == null) {
        Scaffold(
            topBar = { TopAppBar(title = { Text("找不到行程") }, navigationIcon = { IconButton(onClick = onBackClick) { Icon(Icons.Filled.ArrowBack, "Back") } }) }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { Text("無法讀取行程資料。", color = Color.Gray) }
        }
        return
    }

    // --- Dialogs ---
    if (showAddDialog) {
        AddExpenseDialog(
            tripId = trip.id,
            onDismiss = { showAddDialog = false },
            onConfirm = { title, amount, category, currency, date ->
                val newExpense = Expense(
                    id = UUID.randomUUID().toString(),
                    tripId = trip.id,
                    title = title,
                    amount = amount,
                    currency = currency,
                    category = category,
                    date = date
                )
                MockData.addExpense(newExpense)
                showAddDialog = false
                Toast.makeText(context, "已新增", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (expenseToEdit != null) {
        EditExpenseDialog(
            expense = expenseToEdit!!,
            onDismiss = { expenseToEdit = null },
            onConfirm = { updated ->
                MockData.addExpense(updated)
                expenseToEdit = null
                Toast.makeText(context, "已更新", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (expenseToDelete != null) {
        AlertDialog(
            onDismissRequest = { expenseToDelete = null },
            title = { Text("刪除記帳", color = JapaneseColor.Primary) },
            text = { Text("確定要刪除「${expenseToDelete?.title}」嗎？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        expenseToDelete?.let { MockData.deleteExpense(it.id) }
                        expenseToDelete = null
                        Toast.makeText(context, "已刪除", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color.Red)
                ) { Text("刪除") }
            },
            dismissButton = { TextButton({ expenseToDelete = null }) { Text("取消") } },
            containerColor = Color.White
        )
    }

    if (selectedExpenseForAction != null) {
        val isTicket = selectedExpenseForAction!!.id.startsWith("TICKET-")
        AlertDialog(
            onDismissRequest = { selectedExpenseForAction = null },
            title = { Text("選擇操作", color = JapaneseColor.Primary) },
            text = {
                Column {
                    Text("針對「${selectedExpenseForAction!!.title}」：")
                    Spacer(Modifier.height(16.dp))
                    if (isTicket) {
                        Surface(color = Color(0xFFE0F7FA), shape = RoundedCornerShape(8.dp)) {
                            Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Info, null, tint = Color(0xFF006064))
                                Spacer(Modifier.width(8.dp))
                                Text("此項目由票券自動產生,請至「票券管理」進行修改。", style = MaterialTheme.typography.bodySmall, color = Color(0xFF006064))
                            }
                        }
                    } else {
                        Button(onClick = { expenseToEdit = selectedExpenseForAction; selectedExpenseForAction = null }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary)) {
                            Icon(Icons.Filled.Edit, null); Spacer(Modifier.width(8.dp)); Text("編輯")
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { expenseToDelete = selectedExpenseForAction; selectedExpenseForAction = null }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Red)) {
                            Icon(Icons.Filled.Delete, null); Spacer(Modifier.width(8.dp)); Text("刪除")
                        }
                    }
                }
            },
            confirmButton = { TextButton({ selectedExpenseForAction = null }) { Text("取消") } },
            containerColor = JapaneseColor.Surface
        )
    }

    // --- 資料準備 ---
    val expenses = MockData.getExpensesForTrip(trip.id)
    var displayCurrency by remember { mutableStateOf("TWD") }
    var currentExchangeRates by remember { mutableStateOf(MockData.exchangeRates.value) }
    var isLiveRates by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            try {
                val url = URL("https://api.exchangerate-api.com/v4/latest/TWD")
                val response = url.readText()
                val rates = JSONObject(response).getJSONObject("rates")
                val newRates = mutableMapOf<String, Double>()
                val keys = rates.keys()
                while (keys.hasNext()) { val key = keys.next(); newRates[key] = rates.getDouble(key) }
                MockData.exchangeRates.value.keys.forEach { if (!newRates.containsKey(it)) newRates[it] = MockData.exchangeRates.value[it]!! }
                currentExchangeRates = newRates
                isLiveRates = true
            } catch (e: Exception) { isLiveRates = false }
        }
    }

    val targetRate = currentExchangeRates[displayCurrency] ?: 1.0
    val convertedList = expenses.map { expense ->
        val rate = currentExchangeRates[expense.currency] ?: 1.0
        val converted = (expense.amount / rate) * targetRate
        ConvertedExpense(expense, converted, expense.id.startsWith("TICKET-"))
    }

    val totalBudget = trip.totalBudget * targetRate
    val totalSpent = convertedList.sumOf { it.convertedAmount }
    val remaining = totalBudget - totalSpent

    // --- 主畫面 (回歸 JapaneseColor) ---
    Scaffold(
        containerColor = JapaneseColor.Background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = JapaneseColor.Accent,
                contentColor = Color.White
            ) {
                Icon(Icons.Filled.Add, "Add")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // 1. 頂部導航
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onBackClick) {
                    Text("← 回到列表", color = JapaneseColor.Primary)
                }
                Spacer(Modifier.weight(1f))
                Box {
                    CurrencySelector("顯示幣別", displayCurrency, { displayCurrency = it }, currentExchangeRates.keys.toList().sorted(), MockData.favoriteCurrencies)
                }
            }

            Spacer(Modifier.height(4.dp))

            // 行程標題
            Text(
                text = trip.name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = JapaneseColor.TextPrimary
            )
            Text(
                text = trip.dateRange,
                style = MaterialTheme.typography.bodySmall,
                color = JapaneseColor.TextSecondary
            )

            Spacer(Modifier.height(16.dp))

            // 2. 預算總覽卡
            BudgetSummaryCard(totalBudget, totalSpent, remaining, displayCurrency)

            Spacer(Modifier.height(24.dp))

            // 3. 類別圓餅圖 (置中 + 互動)
            if (convertedList.isNotEmpty()) {
                Text(
                    text = "花費類別占比",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = JapaneseColor.TextPrimary
                )
                Spacer(Modifier.height(16.dp))

                val slices = buildSlices(convertedList)

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    InteractivePieChart(
                        slices = slices,
                        totalAmount = totalSpent,
                        displayCurrency = displayCurrency,
                        modifier = Modifier.size(280.dp)
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            // 4. 每日花費明細
            if (convertedList.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Outlined.Savings, null, tint = JapaneseColor.TextSecondary.copy(alpha = 0.5f), modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("目前沒有記帳紀錄", color = JapaneseColor.TextSecondary)
                    }
                }
            } else {
                Text(
                    text = "每日花費明細",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = JapaneseColor.TextPrimary
                )
                Spacer(Modifier.height(8.dp))

                val byDate = convertedList.groupBy { it.original.date.ifBlank { "未填日期" } }.toSortedMap()
                var cumulative = 0.0

                byDate.forEach { (date, list) ->
                    val dayTotal = list.sumOf { it.convertedAmount }
                    cumulative += dayTotal
                    val remainingAfterDay = if (totalBudget > 0) (totalBudget - cumulative).coerceAtLeast(0.0) else null

                    DayExpenseCard(
                        date = date,
                        dayTotal = dayTotal,
                        remainingAfterDay = remainingAfterDay,
                        items = list,
                        displayCurrency = displayCurrency,
                        onItemClick = { selectedExpenseForAction = it.original }
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }
            Spacer(Modifier.height(80.dp))
        }
    }
}

// --- UI 元件:預算總覽卡 ---
@Composable
fun BudgetSummaryCard(totalBudget: Double, totalSpent: Double, remaining: Double, currency: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = JapaneseColor.Surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = "預算總覽",
                style = MaterialTheme.typography.labelMedium,
                color = JapaneseColor.TextSecondary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.height(12.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("總預算", style = MaterialTheme.typography.labelSmall, color = JapaneseColor.TextSecondary)
                    Text(
                        if (totalBudget > 0) formatMoney(totalBudget, currency) else "未設定",
                        style = MaterialTheme.typography.titleMedium,
                        color = JapaneseColor.TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("已花費", style = MaterialTheme.typography.labelSmall, color = JapaneseColor.TextSecondary)
                    Text(
                        formatMoney(totalSpent, currency),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFD32F2F),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Divider(color = JapaneseColor.Divider, thickness = 1.dp)
            Spacer(Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("剩餘", style = MaterialTheme.typography.labelSmall, color = JapaneseColor.TextSecondary)
                Spacer(Modifier.width(8.dp))
                Text(
                    formatMoney(remaining, currency),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (remaining >= 0) JapaneseColor.Primary else Color(0xFFD32F2F),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

// --- UI 元件:互動式圓餅圖 ---
@Composable
fun InteractivePieChart(
    slices: List<CategorySlice>,
    totalAmount: Double,
    displayCurrency: String,
    modifier: Modifier = Modifier
) {
    var selectedIndex by remember { mutableIntStateOf(-1) }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(slices) {
                    detectTapGestures { offset ->
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val dx = offset.x - center.x
                        val dy = offset.y - center.y
                        val angleRad = atan2(dy.toDouble(), dx.toDouble())
                        var angleDeg = Math.toDegrees(angleRad).toFloat()
                        angleDeg = (angleDeg + 90f + 360f) % 360f

                        var currentAngle = 0f
                        var foundIndex = -1

                        for ((index, slice) in slices.withIndex()) {
                            val sweep = 360f * (slice.value / totalAmount).toFloat()
                            if (angleDeg >= currentAngle && angleDeg < currentAngle + sweep) {
                                foundIndex = index
                                break
                            }
                            currentAngle += sweep
                        }
                        selectedIndex = if (selectedIndex == foundIndex) -1 else foundIndex
                    }
                }
        ) {
            val width = size.width
            val height = size.height
            val radius = minOf(width, height) / 2f
            val strokeWidth = radius * 0.4f
            var startAngle = -90f

            slices.forEachIndexed { index, slice ->
                val sweep = 360f * (slice.value / totalAmount).toFloat()
                val isSelected = index == selectedIndex

                val offset = if (isSelected) 20f else 0f
                val middleAngleRad = Math.toRadians((startAngle + sweep / 2).toDouble())
                val translateX = (offset * cos(middleAngleRad)).toFloat()
                val translateY = (offset * sin(middleAngleRad)).toFloat()

                translate(translateX, translateY) {
                    drawArc(
                        color = slice.color,
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        style = Stroke(width = strokeWidth)
                    )
                }
                startAngle += sweep
            }
        }

        // 中心文字
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (selectedIndex != -1 && selectedIndex < slices.size) {
                val slice = slices[selectedIndex]
                val percent = (slice.value / totalAmount * 100).toInt()

                Text(slice.label, style = MaterialTheme.typography.labelMedium, color = JapaneseColor.TextSecondary)
                Text("${percent}%", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = slice.color)
                Text(formatMoney(slice.value, displayCurrency), style = MaterialTheme.typography.bodyMedium, color = JapaneseColor.TextPrimary, fontWeight = FontWeight.Bold)
            } else {
                Text("總支出", style = MaterialTheme.typography.labelMedium, color = JapaneseColor.TextSecondary)
                Text(formatMoney(totalAmount, ""), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = JapaneseColor.TextPrimary)
                Text(displayCurrency, style = MaterialTheme.typography.titleMedium, color = JapaneseColor.Primary)
            }
        }
    }
}

// --- UI 元件:每日花費卡 ---
@Composable
fun DayExpenseCard(
    date: String,
    dayTotal: Double,
    remainingAfterDay: Double?,
    items: List<ConvertedExpense>,
    displayCurrency: String,
    onItemClick: (ConvertedExpense) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = JapaneseColor.Surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text(date, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = JapaneseColor.TextPrimary)
                    Text("當日:${formatMoney(dayTotal, displayCurrency)}", style = MaterialTheme.typography.labelSmall, color = Color(0xFFD32F2F))
                }
                if (remainingAfterDay != null) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text("剩餘", style = MaterialTheme.typography.labelSmall, color = JapaneseColor.TextSecondary)
                        Text(formatMoney(remainingAfterDay, displayCurrency), style = MaterialTheme.typography.labelSmall, color = JapaneseColor.Primary, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Divider(color = JapaneseColor.SurfaceVariant)
            Spacer(Modifier.height(12.dp))

            items.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { onItemClick(item) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(36.dp).background(if(item.isTicket) JapaneseColor.SurfaceVariant else JapaneseColor.Primary.copy(alpha = 0.1f), CircleShape), contentAlignment = Alignment.Center) {
                        Icon(
                            when(item.original.category) { "住宿"->Icons.Outlined.Hotel; "餐飲"->Icons.Outlined.Restaurant; "交通"->Icons.Outlined.Train; else->Icons.Outlined.ShoppingBag },
                            null, tint = if(item.isTicket) JapaneseColor.TextSecondary else JapaneseColor.Primary, modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.original.title, style = MaterialTheme.typography.bodyMedium, color = JapaneseColor.TextPrimary)
                        Text("${if(item.isTicket) "票券 · " else ""}${item.original.category}", style = MaterialTheme.typography.labelSmall, color = JapaneseColor.TextSecondary)
                    }
                    Text(formatMoney(item.convertedAmount, displayCurrency), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = JapaneseColor.TextPrimary)
                }
            }
        }
    }
}

// --- ✅ 新增 Dialog (含日期選擇器 + 拍照掃描) ---
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddExpenseDialog(
    tripId: String,
    onDismiss: () -> Unit,
    onConfirm: (String, Double, String, String, String) -> Unit
) {
    val context = LocalContext.current

    var title by remember { mutableStateOf("") }
    var amountStr by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("餐飲") }
    var selectedCurrency by remember { mutableStateOf("TWD") }
    val categories = listOf("餐飲", "住宿", "交通", "購物", "景點", "其他")
    val allCurrencies = MockData.exchangeRates.value.keys.toList().sorted()

    // 日期（var，可被 OCR 覆寫）
    var formattedDate by remember { mutableStateOf(SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(Date())) }
    var showDatePicker by remember { mutableStateOf(false) }
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())

    // 掃描器狀態
    var showScanner by remember { mutableStateOf(false) }

    // 掃描完成後填入欄位
    if (showScanner) {
        CameraReceiptScannerDialog(
            onDismiss = { showScanner = false },
            onScanned = { result ->
                showScanner = false
                if (result.title.isNotBlank()) title = result.title
                if (result.amount > 0) amountStr = InvoiceOcrHelper.formatAmount(result.amount)
                if (result.currency.isNotBlank()) selectedCurrency = result.currency
                if (result.category.isNotBlank()) selectedCategory = result.category
                if (result.date.isNotBlank()) formattedDate = result.date
            }
        )
    }

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let {
                        formattedDate = SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(Date(it))
                    }
                    showDatePicker = false
                }) { Text("確定", fontWeight = FontWeight.Bold, color = JapaneseColor.Primary) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("取消", color = JapaneseColor.TextSecondary) }
            }
        ) { DatePicker(state = datePickerState) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新增記帳", fontWeight = FontWeight.Bold, color = JapaneseColor.Primary) },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 掃描發票按鈕
                OutlinedButton(
                    onClick = { showScanner = true },
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, JapaneseColor.Accent),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = JapaneseColor.Accent)
                ) {
                    Icon(Icons.Filled.CameraAlt, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("掃描發票自動填入")
                }

                HorizontalDivider(color = JapaneseColor.Divider)

                // 日期選擇欄位
                Text("日期", style = MaterialTheme.typography.labelMedium, color = JapaneseColor.TextSecondary)
                OutlinedCard(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.outlinedCardColors(containerColor = JapaneseColor.Surface)
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CalendarToday, contentDescription = null, tint = JapaneseColor.Primary)
                        Spacer(Modifier.width(12.dp))
                        Text(formattedDate, color = JapaneseColor.TextPrimary)
                    }
                }

                OutlinedTextField(
                    amountStr,
                    { if (it.all { c -> c.isDigit() || c == '.' }) amountStr = it },
                    label = { Text("金額") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = JapaneseColor.Primary)
                )
                CurrencySelector("幣別", selectedCurrency, { selectedCurrency = it }, allCurrencies, MockData.favoriteCurrencies)
                OutlinedTextField(title, { title = it }, label = { Text("項目名稱") }, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = JapaneseColor.Primary))
                Text("類別", style = MaterialTheme.typography.labelMedium, color = JapaneseColor.TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = JapaneseColor.Primary.copy(alpha = 0.1f), selectedLabelColor = JapaneseColor.Primary)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountStr.toDoubleOrNull()
                    if (title.isNotEmpty() && amt != null) {
                        onConfirm(title, amt, selectedCategory, selectedCurrency, formattedDate)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary)
            ) { Text("新增") }
        },
        dismissButton = { TextButton(onDismiss) { Text("取消", color = JapaneseColor.TextSecondary) } },
        containerColor = JapaneseColor.Surface
    )
}

// --- ✅ 編輯 Dialog (含日期選擇器) ---
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditExpenseDialog(expense: Expense, onDismiss: () -> Unit, onConfirm: (Expense) -> Unit) {
    var title by remember { mutableStateOf(expense.title) }
    var amountStr by remember { mutableStateOf(expense.amount.toString()) }
    var selectedCategory by remember { mutableStateOf(expense.category) }
    var selectedCurrency by remember { mutableStateOf(expense.currency) }
    val categories = listOf("餐飲", "住宿", "交通", "購物", "景點", "其他")
    val allCurrencies = MockData.exchangeRates.value.keys.toList().sorted()

    // ✅ 日期選擇器狀態
    var showDatePicker by remember { mutableStateOf(false) }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = try {
            SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).parse(expense.date)?.time
        } catch (e: Exception) {
            System.currentTimeMillis()
        }
    )
    val formattedDate = datePickerState.selectedDateMillis?.let {
        SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(Date(it))
    } ?: expense.date

    // ✅ 日期選擇器 Dialog
    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("確定", fontWeight = FontWeight.Bold, color = JapaneseColor.Primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("取消", color = JapaneseColor.TextSecondary)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("編輯記帳", fontWeight = FontWeight.Bold, color = JapaneseColor.Primary) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {

                // ✅ 日期選擇欄位
                Text("日期", style = MaterialTheme.typography.labelMedium, color = JapaneseColor.TextSecondary)
                OutlinedCard(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.outlinedCardColors(containerColor = JapaneseColor.Surface)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CalendarToday, contentDescription = null, tint = JapaneseColor.Primary)
                        Spacer(Modifier.width(12.dp))
                        Text(formattedDate, color = JapaneseColor.TextPrimary)
                    }
                }

                OutlinedTextField(
                    amountStr,
                    { if (it.all { c -> c.isDigit() || c == '.' }) amountStr = it },
                    label = { Text("金額") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = JapaneseColor.Primary)
                )
                CurrencySelector("幣別", selectedCurrency, { selectedCurrency = it }, allCurrencies, MockData.favoriteCurrencies)
                OutlinedTextField(title, { title = it }, label = { Text("項目名稱") }, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = JapaneseColor.Primary))
                Text("類別", style = MaterialTheme.typography.labelMedium, color = JapaneseColor.TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = JapaneseColor.Primary.copy(alpha = 0.1f), selectedLabelColor = JapaneseColor.Primary)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountStr.toDoubleOrNull()
                    if (title.isNotEmpty() && amt != null) {
                        onConfirm(expense.copy(
                            title = title,
                            amount = amt,
                            category = selectedCategory,
                            currency = selectedCurrency,
                            date = formattedDate
                        ))
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary)
            ) { Text("儲存") }
        },
        dismissButton = { TextButton(onDismiss) { Text("取消", color = JapaneseColor.TextSecondary) } },
        containerColor = JapaneseColor.Surface
    )
}

// 輔助函式
fun formatMoney(amount: Double, currency: String): String {
    val format = NumberFormat.getInstance()
    format.maximumFractionDigits = 0
    return "$currency ${format.format(amount)}".trim()
}

fun buildSlices(items: List<ConvertedExpense>): List<CategorySlice> {
    val byCategory = items.groupBy { it.original.category.ifBlank { "其他" } }
    val palette = JapaneseColor.ChartColors
    return byCategory.entries.mapIndexed { index, entry ->
        CategorySlice(
            label = entry.key,
            value = entry.value.sumOf { it.convertedAmount },
            color = palette[index % palette.size]
        )
    }.sortedByDescending { it.value }
}