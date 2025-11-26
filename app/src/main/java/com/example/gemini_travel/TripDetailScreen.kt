package com.example.gemini_travel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripDetailScreen(tripId: String?, onBackClick: () -> Unit) {
    val trip = MockData.getTrip(tripId ?: "") ?: return
    var selectedDay by remember { mutableIntStateOf(1) }
    val events = MockData.tripEvents.filter { it.tripId == trip.id && it.day == selectedDay }.sortedBy { it.time }
    var showAddEventDialog by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var eventToDelete by remember { mutableStateOf<TripEvent?>(null) }

    if (showAddEventDialog) {
        AddTripEventDialog({ showAddEventDialog = false }) { title, time, desc, type ->
            MockData.addTripEvent(TripEvent(UUID.randomUUID().toString(), trip.id, selectedDay, time, title, desc, type))
            showAddEventDialog = false
        }
    }
    if (showEditDialog) {
        // FIX: 這裡補上了 emoji 參數
        TripFormDialog(trip, { showEditDialog = false }) { name, dest, days, range, budget, emoji ->
            MockData.updateTrip(trip.copy(name = name, destination = dest, days = days, dateRange = range, totalBudget = budget, coverEmoji = emoji))
            showEditDialog = false
        }
    }
    if (showDeleteConfirm) {
        AlertDialog(onDismissRequest = { showDeleteConfirm = false }, title = { Text("刪除行程") }, text = { Text("確定要刪除「${trip.name}」嗎？此動作無法復原。") }, confirmButton = { TextButton({ MockData.deleteTrip(trip.id); showDeleteConfirm = false; onBackClick() }, colors = ButtonDefaults.textButtonColors(contentColor = Color.Red)) { Text("刪除") } }, dismissButton = { TextButton({ showDeleteConfirm = false }) { Text("取消") } })
    }
    if (eventToDelete != null) {
        AlertDialog(onDismissRequest = { eventToDelete = null }, title = { Text("刪除活動") }, text = { Text("確定要刪除「${eventToDelete?.title}」嗎？") }, confirmButton = { TextButton({ eventToDelete?.let { MockData.deleteTripEvent(it.id) }; eventToDelete = null }, colors = ButtonDefaults.textButtonColors(contentColor = Color.Red)) { Text("刪除") } }, dismissButton = { TextButton({ eventToDelete = null }) { Text("取消") } })
    }

    Scaffold(topBar = { TopAppBar(title = { Column { Text(trip.name, style = MaterialTheme.typography.titleMedium); Text(trip.dateRange, style = MaterialTheme.typography.bodySmall, color = JapaneseColor.TextSecondary) } }, navigationIcon = { IconButton(onClick = onBackClick) { Icon(Icons.Filled.ArrowBack, "Back") } }, actions = { IconButton({ showMenu = true }) { Icon(Icons.Filled.MoreVert, "More") }; DropdownMenu(showMenu, { showMenu = false }) { DropdownMenuItem({ Text("編輯行程") }, { showMenu = false; showEditDialog = true }, leadingIcon = { Icon(Icons.Outlined.Edit, null) }); DropdownMenuItem({ Text("刪除行程", color = Color.Red) }, { showMenu = false; showDeleteConfirm = true }, leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = Color.Red) }) } }, colors = TopAppBarDefaults.topAppBarColors(containerColor = JapaneseColor.Surface)) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            ScrollableTabRow(selectedDay - 1, containerColor = JapaneseColor.Surface, contentColor = JapaneseColor.Primary, edgePadding = 16.dp) { for (i in 1..trip.days) Tab(selected = selectedDay == i, onClick = { selectedDay = i }, text = { Text("Day $i") }) }
            LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                item { Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("Day $selectedDay 行程表", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold); TextButton({ showAddEventDialog = true }) { Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp)); Text("新增") } } }
                items(events) { event -> TimelineItem(event) { eventToDelete = event } }
                item { Spacer(Modifier.height(32.dp)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTripEventDialog(onDismiss: () -> Unit, onConfirm: (String, String, String, EventType) -> Unit) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("09:00") }
    var selectedType by remember { mutableStateOf(EventType.ATTRACTION) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新增行程活動") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("標題") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(time, { time = it }, label = { Text("時間") }, singleLine = true, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(description, { description = it }, label = { Text("備註") }, modifier = Modifier.fillMaxWidth())
                Text("類型", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EventType.entries.forEach { type ->
                        FilterChip(selected = selectedType == type, onClick = { selectedType = type }, label = { Icon(when (type) {
                            EventType.ATTRACTION -> Icons.Default.PhotoCamera; EventType.FOOD -> Icons.Default.Restaurant
                            EventType.TRANSPORT -> Icons.Default.DirectionsSubway; EventType.HOTEL -> Icons.Default.Hotel
                        }, null, modifier = Modifier.size(16.dp)) })
                    }
                }
            }
        },
        confirmButton = { TextButton({ if (title.isNotEmpty()) onConfirm(title, time, description, selectedType) }) { Text("新增", color = JapaneseColor.Primary) } },
        dismissButton = { TextButton(onDismiss) { Text("取消", color = Color.Gray) } },
        containerColor = JapaneseColor.Surface
    )
}

@Composable
fun TimelineItem(event: TripEvent, onLongClick: () -> Unit) {
    Row(modifier = Modifier.height(IntrinsicSize.Min)) {
        // FIX: 使用 named arguments 確保 Alignment 正確傳入
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.width(50.dp).padding(end = 8.dp)
        ) {
            Text(event.time, fontWeight = FontWeight.Bold, color = JapaneseColor.Primary)
        }

        // FIX: 使用 named arguments
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(12.dp).clip(CircleShape).background(JapaneseColor.Accent))
            Box(Modifier.width(2.dp).fillMaxHeight().background(Color.LightGray.copy(alpha = 0.5f)))
        }

        Column(Modifier.weight(1f).padding(start = 12.dp, bottom = 24.dp)) {
            JapaneseCard(onLongClick = onLongClick) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(36.dp).background(JapaneseColor.SurfaceVariant, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(when (event.type) {
                            EventType.ATTRACTION -> Icons.Outlined.PhotoCamera; EventType.FOOD -> Icons.Outlined.Restaurant
                            EventType.TRANSPORT -> Icons.Outlined.DirectionsSubway; EventType.HOTEL -> Icons.Outlined.Hotel
                        }, null, tint = JapaneseColor.TextSecondary, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(event.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                        if (event.description.isNotEmpty()) Text(event.description, style = MaterialTheme.typography.bodySmall, color = JapaneseColor.TextSecondary)
                    }
                }
            }
        }
    }
}