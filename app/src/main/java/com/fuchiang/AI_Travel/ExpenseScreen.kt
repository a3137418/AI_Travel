package com.fuchiang.AI_Travel

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun ExpenseScreen(onTripClick: (String) -> Unit, onInvoiceScan: () -> Unit = {}) {
    var showAddDialog by remember { mutableStateOf(false) }
    var showHistoryTab by remember { mutableStateOf(false) }

    val allTrips = MockData.trips
    val displayTrips = if (showHistoryTab) allTrips.filter { it.isArchived } else allTrips.filter { !it.isArchived }

    if (showAddDialog && allTrips.isNotEmpty()) {
        AddExpenseDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { title, amount, category, currency, tripId, date ->
                MockData.addExpense(
                    Expense(
                        id = UUID.randomUUID().toString(),
                        tripId = tripId,
                        title = title,
                        amount = amount,
                        currency = currency,
                        category = category,
                        date = date
                    )
                )
                showAddDialog = false
            }
        )
    }

    Scaffold(
        floatingActionButton = {
            if (allTrips.isNotEmpty() && !showHistoryTab) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    // 掃描發票（小 FAB）
                    SmallFloatingActionButton(
                        onClick = onInvoiceScan,
                        containerColor = JapaneseColor.Surface,
                        contentColor = JapaneseColor.Primary,
                        elevation = FloatingActionButtonDefaults.elevation(4.dp)
                    ) {
                        Icon(Icons.Filled.DocumentScanner, contentDescription = "掃描發票")
                    }
                    // 手動新增費用（主 FAB）
                    FloatingActionButton(
                        onClick = { showAddDialog = true },
                        containerColor = JapaneseColor.Accent,
                        contentColor = Color.White
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "新增費用")
                    }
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

            Spacer(Modifier.height(12.dp))

            // 進行中 / 歷史行程 切換
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !showHistoryTab,
                    onClick = { showHistoryTab = false },
                    label = { Text("進行中行程") },
                    leadingIcon = if (!showHistoryTab) { { Icon(Icons.Filled.Check, null) } } else null
                )
                FilterChip(
                    selected = showHistoryTab,
                    onClick = { showHistoryTab = true },
                    label = { Text("歷史行程") },
                    leadingIcon = if (showHistoryTab) { { Icon(Icons.Filled.Archive, null) } } else null
                )
            }

            Spacer(Modifier.height(12.dp))

            if (allTrips.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(imageVector = Icons.Outlined.Savings, contentDescription = null, modifier = Modifier.size(80.dp), tint = Color.LightGray)
                        Spacer(Modifier.height(16.dp))
                        Text(text = "還沒有任何行程喔！", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.Gray)
                    }
                }
            } else if (displayTrips.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) {
                    Text(if (showHistoryTab) "尚無歷史行程" else "尚無進行中行程", color = Color.Gray)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(displayTrips) { trip ->
                        TripExpenseCard(trip = trip, onClick = { onTripClick(trip.id) })
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddExpenseDialog(
    initialExpense: Expense? = null,
    fixedTripId: String? = null,   // 從「行程記帳」進入時固定該行程，不顯示行程選擇
    onDismiss: () -> Unit,
    onConfirm: (String, Double, String, String, String, String) -> Unit
) {
    val context = LocalContext.current

    var title by remember { mutableStateOf(initialExpense?.title ?: "") }
    var amountStr by remember { mutableStateOf(initialExpense?.amount?.toString() ?: "") }
    var selectedCategory by remember { mutableStateOf(initialExpense?.category ?: "餐飲") }
    var customCategory by remember { mutableStateOf("") }
    var selectedCurrency by remember { mutableStateOf(initialExpense?.currency ?: "TWD") }
    // 可選擇的行程：只列出未封存的（固定行程時不受限制）
    val selectableTrips = MockData.trips.filter { !it.isArchived }
    var selectedTrip by remember { mutableStateOf(
        MockData.trips.find { it.id == (fixedTripId ?: initialExpense?.tripId) }
            ?: selectableTrips.firstOrNull()
    ) }

    // 📅 日期選擇器狀態
    var showDatePicker by remember { mutableStateOf(false) }
    var scannedDate by remember { mutableStateOf<String?>(null) }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialExpense?.let {
            try {
                SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).parse(it.date)?.time
            } catch (e: Exception) { null }
        } ?: System.currentTimeMillis()
    )
    val formattedDate = scannedDate ?: datePickerState.selectedDateMillis?.let {
        SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(Date(it))
    } ?: initialExpense?.date ?: SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(Date())

    // 📷 掃描發票狀態
    var showScanner by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) showScanner = true
        else Toast.makeText(context, "需要相機權限才能掃描發票", Toast.LENGTH_SHORT).show()
    }

    fun launchCamera() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            showScanner = true
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // 掃描器 Dialog（在 AlertDialog 之外層顯示）
    if (showScanner) {
        CameraReceiptScannerDialog(
            onDismiss = { showScanner = false },
            onScanned = { result ->
                showScanner = false
                if (result.title.isNotBlank()) title = result.title
                if (result.amount > 0) amountStr = result.amount.toString()
                if (result.currency.isNotBlank()) selectedCurrency = result.currency
                if (result.category.isNotBlank()) {
                    val cats = listOf("餐飲", "交通", "住宿", "購物", "景點", "其他")
                    if (result.category in cats) {
                        selectedCategory = result.category
                    } else {
                        selectedCategory = "其他"
                        customCategory = result.category
                    }
                }
                if (result.date.isNotBlank()) scannedDate = result.date
            }
        )
    }

    // 判斷初始分類
    val defaultCategories = listOf("餐飲", "交通", "住宿", "購物", "景點", "其他")
    val isCustomCategory = initialExpense?.category?.let { it !in defaultCategories } ?: false

    LaunchedEffect(Unit) {
        if (isCustomCategory && initialExpense != null) {
            selectedCategory = "其他"
            customCategory = initialExpense.category
        }
    }

    // 🔥 日曆視窗 - 放在最外層
    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    showDatePicker = false
                    scannedDate = null // 手動選擇時清除掃描日期
                }) {
                    Text("確定", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("取消")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initialExpense == null) "新增記帳" else "編輯記帳",
                fontWeight = FontWeight.Bold,
                color = JapaneseColor.Primary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 📷 掃描發票按鈕
                OutlinedButton(
                    onClick = { launchCamera() },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !showScanner,
                    border = BorderStroke(1.dp, JapaneseColor.Accent),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = JapaneseColor.Accent)
                ) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("掃描發票自動填入")
                }

                HorizontalDivider(color = Color.LightGray, thickness = 0.5.dp)

                // 1️⃣ 名稱
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("名稱") },
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) }
                )

                // 2️⃣ 金額
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = {
                        if (it.all { c -> c.isDigit() || c == '.' }) amountStr = it
                    },
                    label = { Text("金額") },
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = { Icon(Icons.Default.AttachMoney, contentDescription = null) }
                )

                // 3️⃣ 📅 日期選擇
                Text(
                    "日期",
                    style = MaterialTheme.typography.labelMedium,
                    color = JapaneseColor.TextSecondary,
                    fontWeight = FontWeight.Bold
                )

                Button(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFE8DEF8),
                        contentColor = JapaneseColor.Primary
                    ),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(
                        Icons.Default.CalendarToday,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Default.ArrowForward, contentDescription = null)
                }

                // 4️⃣ 行程選擇（從行程記帳進入時已固定行程，不顯示）
                if (fixedTripId == null && selectableTrips.isNotEmpty()) {
                    Text(
                        "選擇行程",
                        style = MaterialTheme.typography.labelMedium,
                        color = JapaneseColor.TextSecondary,
                        fontWeight = FontWeight.Bold
                    )

                    var expandedTrip by remember { mutableStateOf(false) }

                    OutlinedCard(
                        onClick = { expandedTrip = !expandedTrip },
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, if (expandedTrip) JapaneseColor.Accent else Color.LightGray)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            selectedTrip?.let {
                                Text(it.coverEmoji)
                                Spacer(Modifier.width(8.dp))
                                Text(it.name, modifier = Modifier.weight(1f))
                            }
                            Icon(
                                if (expandedTrip) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                                contentDescription = null
                            )
                        }
                    }

                    if (expandedTrip) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color.White)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                selectableTrips.forEach { trip ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                selectedTrip = trip
                                                expandedTrip = false
                                            }
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(trip.coverEmoji)
                                        Spacer(Modifier.width(8.dp))
                                        Text(trip.name)
                                    }
                                }
                            }
                        }
                    }
                }

                // 5️⃣ 分類選擇
                SimpleCategorySelector(
                    selectedCategory = selectedCategory,
                    customCategory = customCategory,
                    onCategorySelected = { category ->
                        selectedCategory = category
                        if (category != "其他") customCategory = ""
                    },
                    onCustomCategoryChanged = { customCategory = it }
                )

                // 6️⃣ 幣別選擇
                SimpleCurrencySelector(
                    selectedCurrency = selectedCurrency,
                    onCurrencySelected = { selectedCurrency = it }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: 0.0
                    val finalCategory = if (selectedCategory == "其他" && customCategory.isNotBlank()) {
                        customCategory
                    } else {
                        selectedCategory
                    }
                    if (selectedTrip != null && title.isNotBlank()) {
                        onConfirm(title, amt, finalCategory, selectedCurrency, selectedTrip!!.id, formattedDate)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary),
                modifier = Modifier.fillMaxWidth(),
                enabled = title.isNotBlank() &&
                        amountStr.toDoubleOrNull() != null &&
                        selectedTrip != null &&
                        (selectedCategory != "其他" || customCategory.isNotBlank())
            ) {
                Text("儲存", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = Color.Gray)
            }
        }
    )
}

// 🔥 簡化版分類選擇器
@Composable
fun SimpleCategorySelector(
    selectedCategory: String,
    customCategory: String,
    onCategorySelected: (String) -> Unit,
    onCustomCategoryChanged: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val categories = listOf("餐飲", "交通", "住宿", "購物", "景點", "其他")

    val categoryIcons = mapOf(
        "餐飲" to Icons.Default.Restaurant,
        "交通" to Icons.Default.DirectionsCar,
        "住宿" to Icons.Default.Hotel,
        "購物" to Icons.Default.ShoppingBag,
        "景點" to Icons.Default.Place,
        "其他" to Icons.Default.MoreHoriz
    )

    Column {
        Text(
            "分類",
            style = MaterialTheme.typography.labelMedium,
            color = JapaneseColor.TextSecondary,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))

        OutlinedCard(
            onClick = { expanded = !expanded },
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, if (expanded) JapaneseColor.Accent else Color.LightGray)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    categoryIcons[selectedCategory] ?: Icons.Default.MoreHoriz,
                    contentDescription = null,
                    tint = JapaneseColor.Accent
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = if (selectedCategory == "其他" && customCategory.isNotBlank())
                        customCategory
                    else
                        selectedCategory,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    if (expanded) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                    contentDescription = null
                )
            }
        }

        if (expanded) {
            Spacer(Modifier.height(4.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    categories.forEach { category ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onCategorySelected(category)
                                    if (category != "其他") {
                                        expanded = false
                                    }
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                categoryIcons[category] ?: Icons.Default.MoreHoriz,
                                contentDescription = null,
                                tint = if (selectedCategory == category) JapaneseColor.Accent else Color.Gray
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                category,
                                color = if (selectedCategory == category) JapaneseColor.Primary else Color.Black,
                                fontWeight = if (selectedCategory == category) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }

        // 自訂分類輸入
        if (selectedCategory == "其他") {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = customCategory,
                onValueChange = onCustomCategoryChanged,
                label = { Text("自訂分類") },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("例如：紀念品") }
            )
        }
    }
}

// 🔥 簡化版幣別選擇器
@Composable
fun SimpleCurrencySelector(
    selectedCurrency: String,
    onCurrencySelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val currencies = listOf("TWD", "JPY", "USD", "EUR", "CNY", "KRW")

    Column {
        Text(
            "幣別",
            style = MaterialTheme.typography.labelMedium,
            color = JapaneseColor.TextSecondary,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))

        OutlinedCard(
            onClick = { expanded = !expanded },
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, if (expanded) JapaneseColor.Accent else Color.LightGray)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.AttachMoney, contentDescription = null, tint = JapaneseColor.Accent)
                Spacer(Modifier.width(12.dp))
                Text(
                    text = selectedCurrency,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    if (expanded) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                    contentDescription = null
                )
            }
        }

        if (expanded) {
            Spacer(Modifier.height(4.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    currencies.forEach { currency ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onCurrencySelected(currency)
                                    expanded = false
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                currency,
                                color = if (selectedCurrency == currency) JapaneseColor.Primary else Color.Black,
                                fontWeight = if (selectedCurrency == currency) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TripExpenseCard(trip: Trip, onClick: () -> Unit) {
    var displayCurrency by remember { mutableStateOf("TWD") }

    val expenses = MockData.expenses.filter { it.tripId == trip.id }
    val currentRates = MockData.exchangeRates.value
    val targetRate = currentRates[displayCurrency] ?: 1.0

    val budgetInTwd = trip.totalBudget
    val convertedBudget = budgetInTwd * targetRate

    val convertedSpent = expenses.sumOf { expense ->
        val expenseRate = currentRates[expense.currency] ?: 1.0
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

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable {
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

fun formatCurrency(amount: Double, currency: String): String {
    val format = NumberFormat.getInstance()
    format.maximumFractionDigits = 0
    return "$currency ${format.format(amount)}"
}
