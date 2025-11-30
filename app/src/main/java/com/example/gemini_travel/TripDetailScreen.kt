package com.example.gemini_travel

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.platform.LocalContext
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

    // 控制詳情 Dialog 顯示
    var selectedEventForDetail by remember { mutableStateOf<TripEvent?>(null) }

    if (showAddEventDialog) {
        AddTripEventDialog({ showAddEventDialog = false }) { title, time, desc, type ->
            MockData.addTripEvent(TripEvent(UUID.randomUUID().toString(), trip.id, selectedDay, time, title, desc, type))
            showAddEventDialog = false
        }
    }

    if (showEditDialog) {
        TripFormDialog(trip, { showEditDialog = false }) { name, dest, days, range, budget, emoji ->
            MockData.updateTrip(trip.copy(name = name, destination = dest, days = days, dateRange = range, totalBudget = budget, coverEmoji = emoji))
            showEditDialog = false
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("刪除行程") },
            text = { Text("確定要刪除「${trip.name}」嗎？此動作無法復原。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        MockData.deleteTrip(trip.id)
                        showDeleteConfirm = false
                        onBackClick()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color.Red)
                ) { Text("刪除") }
            },
            dismissButton = { TextButton({ showDeleteConfirm = false }) { Text("取消") } }
        )
    }

    if (eventToDelete != null) {
        AlertDialog(
            onDismissRequest = { eventToDelete = null },
            title = { Text("刪除活動") },
            text = { Text("確定要刪除「${eventToDelete?.title}」嗎？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        eventToDelete?.let { MockData.deleteTripEvent(it.id) }
                        eventToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color.Red)
                ) { Text("刪除") }
            },
            dismissButton = { TextButton({ eventToDelete = null }) { Text("取消") } }
        )
    }

    // 顯示景點詳情 Dialog
    if (selectedEventForDetail != null) {
        EventDetailDialog(
            event = selectedEventForDetail!!,
            onDismiss = { selectedEventForDetail = null }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(trip.name, style = MaterialTheme.typography.titleMedium)
                        Text(trip.dateRange, style = MaterialTheme.typography.bodySmall, color = JapaneseColor.TextSecondary)
                    }
                },
                navigationIcon = { IconButton(onClick = onBackClick) { Icon(Icons.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton({ showMenu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                    DropdownMenu(showMenu, { showMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("編輯行程") },
                            onClick = { showMenu = false; showEditDialog = true },
                            leadingIcon = { Icon(Icons.Outlined.Edit, null) }
                        )
                        DropdownMenuItem(
                            text = { Text("刪除行程", color = Color.Red) },
                            onClick = { showMenu = false; showDeleteConfirm = true },
                            leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = Color.Red) }
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = JapaneseColor.Surface)
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            ScrollableTabRow(
                selectedTabIndex = selectedDay - 1,
                containerColor = JapaneseColor.Surface,
                contentColor = JapaneseColor.Primary,
                edgePadding = 16.dp
            ) {
                for (i in 1..trip.days) {
                    Tab(
                        selected = selectedDay == i,
                        onClick = { selectedDay = i },
                        text = { Text("Day $i") }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("Day $selectedDay 行程表", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        TextButton({ showAddEventDialog = true }) {
                            Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp))
                            Text("新增")
                        }
                    }
                }

                items(events) { event ->
                    TimelineItem(
                        event = event,
                        onClick = { selectedEventForDetail = event }, // 點擊查看詳情
                        onLongClick = { eventToDelete = event }       // 長按刪除
                    )
                }

                item { Spacer(Modifier.height(32.dp)) }
            }
        }
    }
}

// --- 新增：景點詳情 Dialog (含地圖導覽與介紹) ---
@Composable
fun EventDetailDialog(event: TripEvent, onDismiss: () -> Unit) {
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val icon = when (event.type) {
                    EventType.ATTRACTION -> Icons.Filled.Place
                    EventType.FOOD -> Icons.Filled.Restaurant
                    EventType.TRANSPORT -> Icons.Filled.DirectionsBus
                    EventType.HOTEL -> Icons.Filled.Hotel
                }
                Icon(icon, null, tint = JapaneseColor.Primary)
                Spacer(Modifier.width(8.dp))
                Text(event.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineSmall)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // 時間資訊
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Schedule, null, modifier = Modifier.size(16.dp), tint = Color.Gray)
                    Spacer(Modifier.width(4.dp))
                    Text("預計時間：${event.time}", style = MaterialTheme.typography.bodyMedium)
                }

                Divider()

                // 介紹內容
                Text("介紹：", fontWeight = FontWeight.Bold, color = JapaneseColor.Primary)
                Text(
                    text = if (event.description.isNotBlank()) event.description else "此景點暫無詳細介紹。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.DarkGray
                )

                Spacer(Modifier.height(8.dp))

                // 模擬相關照片區
                Text("相關照片：", fontWeight = FontWeight.Bold, color = JapaneseColor.Primary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // 這裡用 Icon 模擬照片，實際開發可換成 AsyncImage (Coil)
                    repeat(3) {
                        Box(
                            modifier = Modifier
                                .size(80.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.LightGray),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Image, null, tint = Color.White)
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // 地圖導覽按鈕
                Button(
                    onClick = {
                        // 使用 Intent 開啟 Google Maps
                        // geo:0,0?q=Query 格式會自動搜尋並標記地點
                        val gmmIntentUri = Uri.parse("geo:0,0?q=${Uri.encode(event.title)}")
                        val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri)
                        mapIntent.setPackage("com.google.android.apps.maps")

                        // 檢查是否有安裝 Google Maps，若無則開啟瀏覽器版
                        if (mapIntent.resolveActivity(context.packageManager) != null) {
                            context.startActivity(mapIntent)
                        } else {
                            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode(event.title)}"))
                            context.startActivity(browserIntent)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary)
                ) {
                    Icon(Icons.Filled.Map, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Google 地圖導航")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("關閉") }
        },
        containerColor = Color.White,
        shape = RoundedCornerShape(16.dp)
    )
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
fun TimelineItem(
    event: TripEvent,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Row(modifier = Modifier.height(IntrinsicSize.Min)) {
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.width(50.dp).padding(end = 8.dp)
        ) {
            Text(event.time, fontWeight = FontWeight.Bold, color = JapaneseColor.Primary)
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(12.dp).clip(CircleShape).background(JapaneseColor.Accent))
            Box(Modifier.width(2.dp).fillMaxHeight().background(Color.LightGray.copy(alpha = 0.5f)))
        }

        Column(Modifier.weight(1f).padding(start = 12.dp, bottom = 24.dp)) {
            JapaneseCard(
                onClick = onClick,
                onLongClick = onLongClick
            ) {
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
                        if (event.description.isNotEmpty()) {
                            Text(
                                event.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = JapaneseColor.TextSecondary,
                                maxLines = 2,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}