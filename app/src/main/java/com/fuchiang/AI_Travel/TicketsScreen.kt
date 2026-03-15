package com.fuchiang.AI_Travel

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.launch
import java.text.NumberFormat

@Composable
fun TicketsScreen() {
    var filterState by remember { mutableStateOf("upcoming") }
    val context = LocalContext.current

    // 控制 Dialog
    var showEditDialog by remember { mutableStateOf(false) }
    var editingTicket by remember { mutableStateOf<Ticket?>(null) }
    var showTransportSearchDialog by remember { mutableStateOf(false) }
    var flightQueryNumber by remember { mutableStateOf<String?>(null) }

    // 使用 derivedStateOf 確保列表即時更新
    val allTickets = MockData.tickets
    val filteredTickets by remember(allTickets.size, filterState, allTickets) {
        derivedStateOf {
            when (filterState) {
                "upcoming" -> allTickets.filter { !it.isExpired && !it.isArchived }
                "archived" -> allTickets.filter { it.isArchived }
                else -> allTickets.filter { !it.isArchived }
            }
        }
    }

    // 處理新增/編輯回調
    if (showEditDialog) {
        AddTicketDialog(
            initialTicket = editingTicket,
            onDismiss = {
                showEditDialog = false
                editingTicket = null
            },
            onConfirm = { type, route, date, provider, tripId, price, currency ->
                val newTicket = Ticket(
                    id = editingTicket?.id ?: UUID.randomUUID().toString(),
                    tripId = tripId,
                    type = type,
                    route = route,
                    date = date,
                    provider = provider,
                    isExpired = false,
                    seat = "未劃位",
                    price = price,
                    currency = currency
                )

                val expenseDate = date.substringBefore(" ")
                val newExpense = Expense(
                    id = "TICKET-${newTicket.id}",
                    tripId = tripId,
                    title = "[${type.name}] $provider $route 費用",
                    amount = price,
                    currency = currency,
                    category = "交通",
                    date = expenseDate
                )

                if (editingTicket == null) {
                    MockData.addTicket(newTicket)
                    MockData.addExpense(newExpense)
                } else {
                    MockData.updateTicket(newTicket)
                    MockData.addExpense(newExpense)
                }

                showEditDialog = false
                editingTicket = null
            }
        )
    }

    if (showTransportSearchDialog) {
        TransportSearchDialog(onDismiss = { showTransportSearchDialog = false })
    }

    if (flightQueryNumber != null) {
        TicketInfoDialog(
            onDismiss = { flightQueryNumber = null },
            flightNumber = flightQueryNumber!!
        )
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text("交通票券", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))

            // 篩選器
            Row(Modifier.fillMaxWidth()) {
                FilterChip(
                    selected = filterState == "upcoming",
                    onClick = { filterState = "upcoming" },
                    label = { Text("即將出發") },
                    leadingIcon = if (filterState == "upcoming") { { Icon(Icons.Filled.Check, null) } } else null
                )
                Spacer(Modifier.width(8.dp))
                FilterChip(
                    selected = filterState == "all",
                    onClick = { filterState = "all" },
                    label = { Text("全部票券") }
                )
                Spacer(Modifier.width(8.dp))
                FilterChip(
                    selected = filterState == "archived",
                    onClick = { filterState = "archived" },
                    label = { Text("歷史封存") },
                    leadingIcon = if (filterState == "archived") { { Icon(Icons.Filled.Archive, null) } } else null
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 列表
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                item {
                    TransportSearchEntryCard(onClick = { showTransportSearchDialog = true })
                }

                if (filteredTickets.isEmpty()) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            Text("尚無票券資料", color = Color.Gray)
                        }
                    }
                } else {
                    items(filteredTickets) { ticket ->
                        TicketItem(
                            ticket = ticket,
                            onClick = {
                                editingTicket = ticket
                                showEditDialog = true
                            },
                            onQueryFlight = { flightNum -> flightQueryNumber = flightNum },
                            onDelete = {
                                MockData.tickets.remove(ticket)
                                MockData.deleteTicket(ticket.id)
                            },
                            onArchive = {
                                if (ticket.isArchived) MockData.unarchiveTicket(ticket.id)
                                else MockData.archiveTicket(ticket.id)
                            }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                // ✅ 防呆檢查：如果沒有行程，禁止新增票券
                if (MockData.trips.isEmpty()) {
                    Toast.makeText(context, "請先到「行程」分頁建立至少一個旅程！", Toast.LENGTH_LONG).show()
                } else {
                    editingTicket = null
                    showEditDialog = true
                }
            },
            containerColor = JapaneseColor.Accent,
            contentColor = Color.White,
            modifier = Modifier.align(Alignment.BottomEnd).padding(24.dp)
        ) { Icon(Icons.Filled.Add, "Add") }
    }
}

// --- 新增：交通查詢入口卡片 ---
@Composable
fun TransportSearchEntryCard(onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFEEF2FF), // 淡藍色背景
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFC7D2FE))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Train, null, tint = JapaneseColor.Primary, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("交通方式查詢", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = JapaneseColor.Primary)
                    Text("不知道怎麼去？問問 AI 最佳路線", style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7280))
                }
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = JapaneseColor.Primary)
        }
    }
}

// --- 新增：交通查詢對話框 ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransportSearchDialog(onDismiss: () -> Unit) {
    var origin by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("") }

    var isLoading by remember { mutableStateOf(false) }
    var resultText by remember { mutableStateOf("") }

    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.95f).fillMaxHeight(0.85f),
        title = { Text("交通方式查詢 (AI)", fontWeight = FontWeight.Bold, color = JapaneseColor.Primary) },
        text = {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = origin, onValueChange = { origin = it },
                    label = { Text("出發地 (例如：成田機場)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = JapaneseColor.Primary, focusedContainerColor = Color.White, unfocusedContainerColor = Color.White)
                )
                OutlinedTextField(
                    value = destination, onValueChange = { destination = it },
                    label = { Text("目的地 (例如：新宿)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = JapaneseColor.Primary, focusedContainerColor = Color.White, unfocusedContainerColor = Color.White)
                )
                OutlinedTextField(
                    value = date, onValueChange = { date = it },
                    label = { Text("出發日期/時間 (可選)") },
                    placeholder = { Text("例如：明天早上10點") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = JapaneseColor.Primary, focusedContainerColor = Color.White, unfocusedContainerColor = Color.White)
                )

                Button(
                    onClick = {
                        if (origin.isNotBlank() && destination.isNotBlank()) {
                            isLoading = true
                            resultText = ""
                            scope.launch {
                                resultText = UnifiedAIHelper.queryTransportation(origin, destination, date)
                                isLoading = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary),
                    enabled = !isLoading
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("正在查詢中...")
                    } else {
                        Icon(Icons.Filled.Search, null)
                        Spacer(Modifier.width(8.dp))
                        Text("開始查詢")
                    }
                }

                Divider()

                if (resultText.isNotEmpty()) {
                    Text("建議結果：", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    JapaneseCard {
                        Text(resultText, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(8.dp))
                    }
                } else if (isLoading) {
                    Box(Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                        Text("AI 正在分析最佳路徑...", color = Color.Gray)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("關閉") }
        }
    )
}

// --- 航班資訊查詢 Dialog (點擊班次 -> 開啟瀏覽器) ---
@Composable
fun TicketInfoDialog(onDismiss: () -> Unit, flightNumber: String) {
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.FlightTakeoff, null, tint = JapaneseColor.Primary)
                Spacer(Modifier.width(8.dp))
                Text("航班資訊", fontWeight = FontWeight.Bold, color = JapaneseColor.Primary)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("查詢班次：$flightNumber", style = MaterialTheme.typography.titleMedium)

                Divider()

                Text(
                    "點擊下方按鈕前往 Google 搜尋最新的航班即時動態（起降時間、航廈、誤點資訊）。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Gray
                )

                Button(
                    onClick = {
                        val query = "$flightNumber status"
                        val encodedQuery = URLEncoder.encode(query, "UTF-8")
                        val url = "https://www.google.com/search?q=$encodedQuery"

                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                        context.startActivity(intent)

                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Accent)
                ) {
                    Icon(Icons.Default.Public, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("查詢即時動態")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
        containerColor = Color.White,
        shape = RoundedCornerShape(16.dp)
    )
}

// ... (AddTicketDialog 之前的程式碼保持不變) ...

// --- AddTicketDialog ---
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddTicketDialog(
    initialTicket: Ticket? = null,
    onDismiss: () -> Unit,
    onConfirm: (TicketType, String, String, String, String, Double, String) -> Unit
) {
    // ... (狀態變數保持不變)
    var route by remember { mutableStateOf(initialTicket?.route ?: "") }
    var provider by remember { mutableStateOf(initialTicket?.provider ?: "") }
    var dateStr by remember { mutableStateOf(initialTicket?.date ?: SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()).format(Date())) }
    var selectedType by remember { mutableStateOf(initialTicket?.type ?: TicketType.FLIGHT) }
    var priceStr by remember { mutableStateOf(initialTicket?.price?.toString() ?: "") }
    var selectedCurrency by remember { mutableStateOf(initialTicket?.currency ?: "TWD") }

    var expanded by remember { mutableStateOf(false) }
    var selectedTrip by remember {
        mutableStateOf(
            MockData.trips.find { it.id == initialTicket?.tripId }
                ?: MockData.trips.firstOrNull()
        )
    }
    val context = LocalContext.current
    val calendar = Calendar.getInstance()

    // ... (showDateTimePicker 函式保持不變) ...
    fun showDateTimePicker() {
        // ...
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                TimePickerDialog(
                    context,
                    { _, hourOfDay, minute ->
                        val formattedDate = String.format(Locale.getDefault(), "%04d/%02d/%02d %02d:%02d", year, month + 1, dayOfMonth, hourOfDay, minute)
                        dateStr = formattedDate
                    },
                    calendar.get(Calendar.HOUR_OF_DAY),
                    calendar.get(Calendar.MINUTE),
                    true
                ).show()
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    // [修正] 存取 .value.keys
    val allCurrencies = MockData.exchangeRates.value.keys.toList().sorted()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initialTicket == null) "新增票券" else "編輯票券",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = JapaneseColor.Primary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // ✅ 檢查是否有行程
                if (MockData.trips.isEmpty()) {
                    Surface(
                        color = Color(0xFFFFF3E0),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "⚠️ 請先建立行程再新增票券",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFE65100),
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // Type Chips
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TicketType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = {
                                Text(
                                    when (type) {
                                        TicketType.FLIGHT -> "飛機"
                                        TicketType.TRAIN -> "火車"
                                        else -> "巴士"
                                    }
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = JapaneseColor.Accent.copy(alpha = 0.2f),
                                selectedLabelColor = JapaneseColor.Accent
                            )
                        )
                    }
                }

                // 路線 / 班次
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = route,
                        onValueChange = { route = it },
                        label = { Text("路線 (TPE→NRT)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = provider,
                        onValueChange = { provider = it },
                        label = { Text("班次 (JX800)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // 日期時間欄位
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = dateStr,
                        onValueChange = {},
                        label = { Text("日期時間") },
                        readOnly = true,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        trailingIcon = { Icon(Icons.Outlined.CalendarToday, null) }
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable { showDateTimePicker() }
                    )
                }

                // 價格與幣別
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = priceStr,
                        onValueChange = { if (it.all { c -> c.isDigit() || c == '.' }) priceStr = it },
                        label = { Text("價格") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    Box(Modifier.weight(0.8f)) {
                        CurrencySelector(
                            "幣別",
                            selectedCurrency,
                            { selectedCurrency = it },
                            allCurrencies = allCurrencies,
                            quickCurrencies = MockData.favoriteCurrencies
                        )
                    }
                }

                // 行程選擇
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = selectedTrip?.name ?: "選擇關聯行程",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("關聯行程") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth(),
                        enabled = MockData.trips.isNotEmpty() // ✅ 沒有行程時禁用
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                        modifier = Modifier.background(Color.White)
                    ) {
                        MockData.trips.forEach { trip ->
                            DropdownMenuItem(
                                text = { Text(trip.name) },
                                onClick = {
                                    selectedTrip = trip
                                    expanded = false
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val price = priceStr.toDoubleOrNull() ?: 0.0

                    // ✅ 增強驗證邏輯
                    when {
                        route.isEmpty() -> {
                            Toast.makeText(context, "請輸入路線", Toast.LENGTH_SHORT).show()
                        }
                        provider.isEmpty() -> {
                            Toast.makeText(context, "請輸入班次", Toast.LENGTH_SHORT).show()
                        }
                        selectedTrip == null -> {
                            Toast.makeText(context, "請選擇關聯行程", Toast.LENGTH_SHORT).show()
                        }
                        else -> {
                            onConfirm(
                                selectedType,
                                route,
                                dateStr,
                                provider,
                                selectedTrip!!.id,
                                price,
                                selectedCurrency
                            )
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary),
                enabled = MockData.trips.isNotEmpty() // ✅ 沒有行程時禁用
            ) {
                Text("儲存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = Color.Gray)
            }
        },
        containerColor = Color.White,
        shape = RoundedCornerShape(20.dp)
    )
}

// TicketItem (支援編輯、刪除、查詢)
@Composable
fun TicketItem(ticket: Ticket, onClick: () -> Unit, onDelete: () -> Unit, onQueryFlight: ((String) -> Unit)? = null, onArchive: (() -> Unit)? = null) {
    val icon = when(ticket.type) { TicketType.FLIGHT -> Icons.Filled.Flight; TicketType.TRAIN -> Icons.Filled.Train; TicketType.BUS -> Icons.Filled.DirectionsBus }
    val color = if(ticket.isExpired || ticket.isArchived) Color.Gray else JapaneseColor.Primary

    JapaneseCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(icon, null, tint = color, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Text(ticket.route, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = if(ticket.isExpired || ticket.isArchived) Color.Gray else Color.Black)

                    Row {
                        // 封存/恢復按鈕
                        onArchive?.let {
                            IconButton(onClick = it, modifier = Modifier.size(24.dp)) {
                                if (ticket.isArchived)
                                    Icon(Icons.Outlined.Unarchive, contentDescription = "恢復", tint = JapaneseColor.Primary)
                                else
                                    Icon(Icons.Outlined.Archive, contentDescription = "封存", tint = Color.Gray)
                            }
                        }
                        Spacer(Modifier.width(4.dp))
                        // 刪除按鈕
                        IconButton(onClick = onDelete, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = Color.Gray)
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(ticket.date, style = MaterialTheme.typography.bodyMedium, color = JapaneseColor.TextPrimary)

                // 班次欄位 - 如果是飛機，顯示為藍色並可點擊查詢 (只查班次代號)
                if (ticket.type == TicketType.FLIGHT && onQueryFlight != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable {
                        onQueryFlight(ticket.provider) // 傳遞班次代號
                    }) {
                        Text(
                            text = ticket.provider,
                            style = MaterialTheme.typography.bodySmall.copy(
                                textDecoration = TextDecoration.Underline,
                                color = JapaneseColor.Primary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Outlined.Info, null, modifier = Modifier.size(14.dp), tint = JapaneseColor.Primary)
                    }
                } else {
                    Text(ticket.provider, style = MaterialTheme.typography.bodySmall, color = JapaneseColor.TextSecondary)
                }

                // 顯示價格
                if (ticket.price > 0) {
                    Spacer(Modifier.height(4.dp))
                    Text("${ticket.currency} ${NumberFormat.getInstance().format(ticket.price)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = JapaneseColor.Accent)
                }
            }
            if(ticket.isExpired) {
                Text("已過期", style = MaterialTheme.typography.bodySmall, color = Color.Gray, modifier = Modifier.align(Alignment.Bottom))
            }
        }
    }
}