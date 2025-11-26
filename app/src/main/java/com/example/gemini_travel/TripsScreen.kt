package com.example.gemini_travel

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border // FIX: 已加入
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.YearMonth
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
            MockData.addTrip(Trip(UUID.randomUUID().toString(), name, range, days, dest, emoji, budget))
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
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 80.dp, top = 16.dp, start = 16.dp, end = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        OutlinedTextField(
                            value = searchQuery, onValueChange = { searchQuery = it },
                            placeholder = { Text("搜尋行程...") },
                            leadingIcon = { Icon(Icons.Outlined.Search, null) },
                            modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color.White, // FIX
                                unfocusedContainerColor = Color.White // FIX
                            )
                        )
                    }
                    item {
                        JapaneseCard(onClick = { showFormDialog = true }) {
                            Row(Modifier.fillMaxWidth(), Arrangement.Center, Alignment.CenterVertically) {
                                Icon(Icons.Filled.Add, null, tint = JapaneseColor.Primary)
                                Text(" 規劃新行程", color = JapaneseColor.Primary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    items(filteredTrips) { trip ->
                        TripItem(trip, onClick = { onTripClick(trip.id) })
                    }
                }
            } else {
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

        FloatingActionButton(
            onClick = { showFormDialog = true },
            containerColor = JapaneseColor.Accent,
            contentColor = Color.White,
            modifier = Modifier.align(Alignment.BottomEnd).padding(24.dp)
        ) {
            Icon(Icons.Filled.Add, "Add Trip")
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

    var showDatePicker by remember { mutableStateOf(false) }
    val dateRangePickerState = rememberDateRangePickerState()
    var dateRangeStr by remember { mutableStateOf(initialTrip?.dateRange ?: "") }
    var days by remember { mutableIntStateOf(initialTrip?.days ?: 1) }

    val emojis = listOf("✈️", "🚄", "🚗", "🏝️", "🏔️", "🎡", "🍜", "🛍️")

    LaunchedEffect(dateRangePickerState.selectedStartDateMillis, dateRangePickerState.selectedEndDateMillis) {
        val start = dateRangePickerState.selectedStartDateMillis
        val end = dateRangePickerState.selectedEndDateMillis
        if (start != null && end != null) {
            val formatter = SimpleDateFormat("yyyy/MM/dd", Locale.getDefault())
            dateRangeStr = "${formatter.format(Date(start))} - ${formatter.format(Date(end))}"
            val diff = end - start
            days = (diff / (1000 * 60 * 60 * 24)).toInt() + 1
        }
    }

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = { TextButton({ showDatePicker = false }) { Text("確定") } },
            dismissButton = { TextButton({ showDatePicker = false }) { Text("取消") } }
        ) {
            DateRangePicker(dateRangePickerState, title = { Text("選擇行程日期", Modifier.padding(16.dp)) })
        }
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
                                .border(1.dp, if (selectedEmoji == emoji) JapaneseColor.Accent else Color.Transparent, CircleShape) // FIX: border used here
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
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JapaneseColor.Primary,
                        focusedContainerColor = Color.White, // FIX
                        unfocusedContainerColor = Color.White // FIX
                    )
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        destination, { destination = it },
                        label = { Text("目的地") },
                        singleLine = true, modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = JapaneseColor.Primary,
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White
                        )
                    )
                    OutlinedTextField(
                        days.toString(), {},
                        label = { Text("天數") },
                        readOnly = true, modifier = Modifier.weight(0.6f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = JapaneseColor.Primary,
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White
                        )
                    )
                }

                OutlinedTextField(
                    dateRangeStr,
                    {},
                    label = { Text("日期範圍") },
                    readOnly = true,
                    trailingIcon = { Icon(Icons.Outlined.CalendarMonth, null) },
                    modifier = Modifier.fillMaxWidth().clickable { showDatePicker = true },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JapaneseColor.Primary,
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White
                    )
                )

                OutlinedTextField(
                    budgetStr,
                    { if (it.all { c -> c.isDigit() }) budgetStr = it },
                    label = { Text("總預算") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JapaneseColor.Primary,
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotEmpty() && dateRangeStr.isNotEmpty()) {
                        onConfirm(name, destination, days, dateRangeStr, budgetStr.toDoubleOrNull() ?: 0.0, selectedEmoji)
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

// ... TripItem (Keep as is) ...
@Composable
fun TripItem(trip: Trip, onClick: () -> Unit) {
    JapaneseCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFEEEEEE)),
                contentAlignment = Alignment.Center
            ) {
                Text(trip.coverEmoji, fontSize = 28.sp)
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