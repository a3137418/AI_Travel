package com.example.gemini_travel

import android.app.DatePickerDialog
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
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
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun TripsScreen(onTripClick: (String) -> Unit) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showFormDialog by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val tabs = listOf("列表模式", "月曆模式")
    var currentMonth by remember { mutableStateOf(YearMonth.now()) }

    val filteredTrips = MockData.trips.filter {
        it.name.contains(searchQuery, ignoreCase = true) ||
                it.destination.contains(searchQuery, ignoreCase = true)
    }

    if (showFormDialog) {
        TripFormDialog(null, { showFormDialog = false }) { name, dest, days, range, budget, emoji ->
            MockData.addTrip(
                Trip(
                    id = UUID.randomUUID().toString(),
                    name = name,
                    dateRange = range,
                    days = days,
                    destination = dest,
                    coverEmoji = emoji,
                    totalBudget = budget
                )
            )
            showFormDialog = false
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = JapaneseColor.Surface,
                contentColor = JapaneseColor.Primary
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title) }
                    )
                }
            }

            if (selectedTab == 0) {
                // --- 列表模式 ---
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 88.dp, top = 16.dp, start = 16.dp, end = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        OutlinedTextField(
                            value = searchQuery, onValueChange = { searchQuery = it },
                            placeholder = { Text("搜尋行程...") },
                            leadingIcon = { Icon(Icons.Outlined.Search, null) },
                            modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White
                            )
                        )
                    }

                    items(filteredTrips) { trip ->
                        TripItem(trip, onClick = { onTripClick(trip.id) })
                    }
                }
            } else {
                // --- 月曆模式 ---
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    SimpleCalendar(
                        yearMonth = currentMonth,
                        onPreviousMonth = { currentMonth = currentMonth.minusMonths(1) },
                        onNextMonth = { currentMonth = currentMonth.plusMonths(1) }
                    ) { date ->
                        val hasTrip = MockData.trips.any { trip ->
                            val start = trip.getStartDate()
                            if (start != null) {
                                val startDate = start.toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                                val endDate = startDate.plusDays(trip.days.toLong())
                                !date.isBefore(startDate) && !date.isAfter(endDate)
                            } else false
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = date.dayOfMonth.toString(),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (date == LocalDate.now()) FontWeight.Bold else FontWeight.Normal,
                                color = if (date == LocalDate.now()) JapaneseColor.Accent else Color.Unspecified
                            )
                            if (hasTrip) {
                                Box(Modifier.size(6.dp).background(JapaneseColor.Primary, CircleShape))
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Text("本月行程", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    val tripsInMonth = MockData.trips.filter { trip ->
                        val start = trip.getStartDate()
                        if (start != null) {
                            val startDate = start.toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                            YearMonth.from(startDate) == currentMonth
                        } else false
                    }

                    if (tripsInMonth.isEmpty()) {
                        Text("本月無出發行程", color = Color.Gray, modifier = Modifier.padding(top = 8.dp))
                    } else {
                        tripsInMonth.forEach { trip ->
                            TripItem(trip, onClick = { onTripClick(trip.id) })
                        }
                    }
                    Spacer(Modifier.height(80.dp))
                }
            }
        }

        // 右下角 FAB (新增行程)
        FloatingActionButton(
            onClick = { showFormDialog = true },
            containerColor = JapaneseColor.Accent,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp)
        ) {
            Icon(Icons.Filled.Add, contentDescription = "新增行程")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TripFormDialog(
    initialTrip: Trip?,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Int, String, Double, String) -> Unit
) {
    var name by remember { mutableStateOf(initialTrip?.name ?: "") }
    var destination by remember { mutableStateOf(initialTrip?.destination ?: "") }
    var budgetStr by remember { mutableStateOf(initialTrip?.totalBudget?.toInt()?.toString() ?: "") }
    var selectedEmoji by remember { mutableStateOf(initialTrip?.coverEmoji ?: "✈️") }

    // 日期狀態 (LocalDate)
    var startDate by remember { mutableStateOf<LocalDate?>(null) }
    var endDate by remember { mutableStateOf<LocalDate?>(null) }

    val emojis = listOf("✈️", "🚄", "🚗", "🏝️", "🏔️", "🎡", "🍜", "🛍️")
    val formatter = DateTimeFormatter.ofPattern("yyyy/MM/dd")

    val context = LocalContext.current
    val calendar = Calendar.getInstance()

    LaunchedEffect(initialTrip) {
        val range = initialTrip?.dateRange
        if (!range.isNullOrBlank()) {
            val delimiters = listOf("~", "-", "－", "—", "至")
            val delim = delimiters.firstOrNull { range.contains(it) }
            if (delim != null) {
                val parts = range.split(delim).map { it.trim() }
                startDate = runCatching { LocalDate.parse(parts.getOrNull(0), formatter) }.getOrNull()
                endDate = runCatching { LocalDate.parse(parts.getOrNull(1), formatter) }.getOrNull() ?: startDate
            }
        }
    }

    val days = remember(startDate, endDate) {
        if (startDate != null && endDate != null) {
            (ChronoUnit.DAYS.between(startDate, endDate).toInt() + 1).coerceAtLeast(1)
        } else {
            initialTrip?.days ?: 1
        }
    }

    val dateRangeDisplay = remember(startDate, endDate) {
        if (startDate != null && endDate != null) {
            "${startDate!!.format(formatter)} ~ ${endDate!!.format(formatter)}"
        } else {
            ""
        }
    }

    fun showDateRangePicker() {
        DatePickerDialog(
            context,
            { _, startYear, startMonth, startDay ->
                val start = LocalDate.of(startYear, startMonth + 1, startDay)
                DatePickerDialog(
                    context,
                    { _, endYear, endMonth, endDay ->
                        val end = LocalDate.of(endYear, endMonth + 1, endDay)
                        if (end.isBefore(start)) {
                            startDate = end; endDate = start
                        } else {
                            startDate = start; endDate = end
                        }
                    },
                    startYear, startMonth, startDay
                ).show()
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialTrip == null) "新增行程" else "編輯行程", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = JapaneseColor.Primary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("選擇封面", style = MaterialTheme.typography.labelMedium, color = JapaneseColor.TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    emojis.forEach { emoji ->
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (selectedEmoji == emoji) JapaneseColor.Accent.copy(alpha = 0.2f) else Color.Transparent)
                                .border(1.dp, if (selectedEmoji == emoji) JapaneseColor.Accent else Color.Transparent, CircleShape)
                                .clickable { selectedEmoji = emoji },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(emoji, fontSize = 20.sp)
                        }
                    }
                }

                OutlinedTextField(
                    name, { name = it },
                    label = { Text("行程名稱") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = JapaneseColor.Primary, focusedContainerColor = Color.White, unfocusedContainerColor = Color.White)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        destination, { destination = it },
                        label = { Text("目的地") },
                        singleLine = true, modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = JapaneseColor.Primary, focusedContainerColor = Color.White, unfocusedContainerColor = Color.White)
                    )
                    OutlinedTextField(
                        days.toString(), {},
                        label = { Text("天數") },
                        readOnly = true, modifier = Modifier.weight(0.6f),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = JapaneseColor.Primary, focusedContainerColor = Color.White, unfocusedContainerColor = Color.White)
                    )
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = dateRangeDisplay,
                        onValueChange = {},
                        label = { Text("日期範圍") },
                        readOnly = true,
                        trailingIcon = { Icon(Icons.Outlined.CalendarMonth, null) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = JapaneseColor.Primary, focusedContainerColor = Color.White, unfocusedContainerColor = Color.White)
                    )
                    Box(modifier = Modifier.matchParentSize().clickable { showDateRangePicker() })
                }

                OutlinedTextField(
                    budgetStr,
                    { if (it.all { c -> c.isDigit() }) budgetStr = it },
                    label = { Text("總預算") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = JapaneseColor.Primary, focusedContainerColor = Color.White, unfocusedContainerColor = Color.White)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotEmpty() && dateRangeDisplay.isNotEmpty()) {
                        onConfirm(name, destination, days, dateRangeDisplay, budgetStr.toDoubleOrNull() ?: 0.0, selectedEmoji)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary)
            ) { Text("儲存") }
        },
        dismissButton = { TextButton(onDismiss) { Text("取消", color = Color.Gray) } },
        containerColor = Color.White,
        shape = RoundedCornerShape(20.dp)
    )
}

// 智慧判斷目的地並回傳對應的圖示
fun getDestinationIcon(destination: String): String {
    val lower = destination.lowercase(Locale.getDefault())
    return when {
        // 日本
        lower.contains("日") || lower.contains("jp") || lower.contains("japan") ||
                lower.contains("東京") || lower.contains("tokyo") ||
                lower.contains("大阪") || lower.contains("osaka") ||
                lower.contains("京都") || lower.contains("kyoto") ||
                lower.contains("北海道") || lower.contains("沖繩") -> "🇯🇵"

        // 台灣
        lower.contains("台") || lower.contains("tw") || lower.contains("taiwan") ||
                lower.contains("taipei") || lower.contains("kaohsiung") -> "🇹🇼"

        // 美國
        lower.contains("美") || lower.contains("us") || lower.contains("usa") ||
                lower.contains("new york") || lower.contains("ny") || lower.contains("la") -> "🇺🇸"

        // 韓國
        lower.contains("韓") || lower.contains("kr") || lower.contains("korea") ||
                lower.contains("首爾") || lower.contains("seoul") -> "🇰🇷"

        // 中國
        lower.contains("中") || lower.contains("cn") || lower.contains("china") ||
                lower.contains("上海") || lower.contains("北京") -> "🇨🇳"

        // 香港
        lower.contains("港") || lower.contains("hk") || lower.contains("hong kong") -> "🇭🇰"

        // 泰國
        lower.contains("泰") || lower.contains("th") || lower.contains("thailand") ||
                lower.contains("曼谷") || lower.contains("bangkok") -> "🇹🇭"

        // 英國
        lower.contains("英") || lower.contains("uk") || lower.contains("london") -> "🇬🇧"

        // 法國
        lower.contains("法") || lower.contains("fr") || lower.contains("france") ||
                lower.contains("paris") -> "🇫🇷"

        // 澳洲
        lower.contains("澳") || lower.contains("au") || lower.contains("australia") ||
                lower.contains("sydney") -> "🇦🇺"

        // 新加坡
        lower.contains("新") || lower.contains("sg") || lower.contains("singapore") -> "🇸🇬"

        // 越南
        lower.contains("越") || lower.contains("vn") || lower.contains("vietnam") -> "🇻🇳"

        else -> "✈️" // 預設
    }
}

@Composable
fun TripItem(trip: Trip, onClick: () -> Unit) {
    // 智慧判斷：如果目的地有對應的國旗，優先顯示國旗；否則顯示使用者選的 Emoji
    val displayIcon = remember(trip.destination, trip.coverEmoji) {
        val flag = getDestinationIcon(trip.destination)
        if (flag != "✈️") flag else trip.coverEmoji
    }

    JapaneseCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFEEEEEE)),
                contentAlignment = Alignment.Center
            ) {
                Text(displayIcon, fontSize = 28.sp)
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text(trip.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("${trip.days} 天 · ${trip.dateRange}", style = MaterialTheme.typography.bodySmall, color = JapaneseColor.TextSecondary)
                if (trip.totalBudget > 0) {
                    Text(
                        "預算: ¥${NumberFormat.getInstance().format(trip.totalBudget)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = JapaneseColor.Primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row {
                    AssistChip(
                        onClick = onClick,
                        label = { Text("行程表") },
                        leadingIcon = { Icon(Icons.Outlined.FormatListBulleted, null, modifier = Modifier.size(16.dp)) }
                    )
                }
            }
        }
    }
}
