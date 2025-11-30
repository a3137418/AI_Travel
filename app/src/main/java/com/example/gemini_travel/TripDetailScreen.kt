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
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.location.Geocoder
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripDetailScreen(tripId: String?, onBackClick: () -> Unit) {
    val trip = MockData.getTrip(tripId ?: "") ?: return
    var selectedDay by remember { mutableIntStateOf(1) }
    val events = MockData.tripEvents.filter { it.tripId == trip.id && it.day == selectedDay }.sortedBy { it.time }

    // UI 狀態
    var showAddEventDialog by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var eventToDelete by remember { mutableStateOf<TripEvent?>(null) }

    // 控制詳情 Dialog 顯示
    var selectedEventForDetail by remember { mutableStateOf<TripEvent?>(null) }

    // Dialogs 邏輯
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

    // 顯示詳情 Dialog
    if (selectedEventForDetail != null) {
        EventDetailMapDialog(
            event = selectedEventForDetail!!,
            locationContext = trip.destination,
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
                        locationContext = trip.destination, // 傳入目的地
                        onClick = { selectedEventForDetail = event },
                        onLongClick = { eventToDelete = event }
                    )
                }

                item { Spacer(Modifier.height(32.dp)) }
            }
        }
    }
}

// --- 行程詳情 Dialog ---
@Composable
fun EventDetailMapDialog(
    event: TripEvent,
    locationContext: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var coordinates by remember { mutableStateOf<LatLng?>(null) }
    val cameraPositionState = rememberCameraPositionState()

    fun startNavigation() {
        val query = "${event.title} $locationContext"
        val gmmIntentUri = Uri.parse("google.navigation:q=${Uri.encode(query)}")
        val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri)
        mapIntent.setPackage("com.google.android.apps.maps")
        try {
            context.startActivity(mapIntent)
        } catch (e: Exception) {
            val webUri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(query)}")
            context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
        }
    }

    LaunchedEffect(event.title) {
        withContext(Dispatchers.IO) {
            try {
                val geocoder = Geocoder(context, Locale.getDefault())
                val query = "${event.title} $locationContext"
                val addresses = geocoder.getFromLocationName(query, 1)

                if (!addresses.isNullOrEmpty()) {
                    val lat = addresses[0].latitude
                    val lng = addresses[0].longitude
                    val latLng = LatLng(lat, lng)
                    withContext(Dispatchers.Main) {
                        coordinates = latLng
                        cameraPositionState.position = CameraPosition.fromLatLngZoom(latLng, 15f)
                    }
                }
            } catch (e: Exception) { e.printStackTrace() }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(0.9f).fillMaxHeight(0.85f),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = JapaneseColor.Surface)
        ) {
            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                // 地圖預覽
                Box(
                    modifier = Modifier.fillMaxWidth().height(250.dp).background(Color(0xFFE3F2FD))
                ) {
                    if (coordinates != null) {
                        GoogleMap(
                            modifier = Modifier.fillMaxSize(),
                            cameraPositionState = cameraPositionState,
                            uiSettings = MapUiSettings(zoomControlsEnabled = false, mapToolbarEnabled = false),
                            onMapClick = { startNavigation() }
                        ) {
                            Marker(state = MarkerState(position = coordinates!!), title = event.title, snippet = "點擊導航")
                        }
                        Surface(modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp), color = JapaneseColor.Primary, shape = RoundedCornerShape(8.dp)) {
                            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp).clickable { startNavigation() }, verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Navigation, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("導航", color = Color.White, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    } else {
                        Column(modifier = Modifier.align(Alignment.Center).clickable { startNavigation() }, horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Filled.Place, null, tint = Color.Red, modifier = Modifier.size(48.dp))
                            Text("載入地圖中...", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                        Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.8f)) { Icon(Icons.Default.Close, null, modifier = Modifier.padding(4.dp)) }
                    }
                }

                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val icon = when (event.type) {
                            EventType.ATTRACTION -> Icons.Filled.Place
                            EventType.FOOD -> Icons.Filled.Restaurant
                            EventType.TRANSPORT -> Icons.Filled.DirectionsBus
                            EventType.HOTEL -> Icons.Filled.Hotel
                        }
                        Icon(icon, null, tint = JapaneseColor.Primary, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(event.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineSmall)
                    }
                    Spacer(Modifier.height(8.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Schedule, null, modifier = Modifier.size(16.dp), tint = Color.Gray)
                        Spacer(Modifier.width(4.dp))
                        Text("時間：${event.time}", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
                    }

                    Spacer(Modifier.height(16.dp))
                    Divider(color = JapaneseColor.Divider)
                    Spacer(Modifier.height(16.dp))

                    Text("活動介紹", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = JapaneseColor.Primary)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (event.description.isNotBlank()) event.description else "暫無介紹。",
                        style = MaterialTheme.typography.bodyLarge,
                        color = JapaneseColor.TextPrimary
                    )

                    Spacer(Modifier.height(24.dp))

                    // 照片牆
                    Text("相關照片", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = JapaneseColor.Primary)
                    Spacer(Modifier.height(12.dp))

                    Row(modifier = Modifier.fillMaxWidth().height(160.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // 左大圖 (Index 0)
                        RealPlacePhoto(
                            placeName = event.title,
                            location = locationContext,
                            photoIndex = 0,
                            modifier = Modifier.weight(2f).fillMaxHeight().clip(RoundedCornerShape(12.dp))
                        )
                        // 右兩小圖 (Index 1, 2)
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            RealPlacePhoto(
                                placeName = event.title,
                                location = locationContext,
                                photoIndex = 1,
                                modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            )
                            RealPlacePhoto(
                                placeName = event.title,
                                location = locationContext,
                                photoIndex = 2,
                                modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text("照片來源：Google Maps", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                }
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

// 🔥 重點修改：列表項目也加入「多張照片」的照片牆
@Composable
fun TimelineItem(
    event: TripEvent,
    locationContext: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Row(modifier = Modifier.height(IntrinsicSize.Min)) {
        // 左側時間軸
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

        // 右側內容卡片
        Column(Modifier.weight(1f).padding(start = 12.dp, bottom = 24.dp)) {
            JapaneseCard(
                onClick = onClick,
                onLongClick = onLongClick
            ) {
                Column {
                    // 1. 標題與類型
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(32.dp).background(JapaneseColor.SurfaceVariant, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(when (event.type) {
                                EventType.ATTRACTION -> Icons.Outlined.PhotoCamera
                                EventType.FOOD -> Icons.Outlined.Restaurant
                                EventType.TRANSPORT -> Icons.Outlined.DirectionsSubway
                                EventType.HOTEL -> Icons.Outlined.Hotel
                            }, null, tint = JapaneseColor.TextSecondary, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(event.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    // 2. 描述文字
                    if (event.description.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            event.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = JapaneseColor.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    // 3. ✅ 列表卡片內的照片牆 (3張圖：1大2小)
                    Row(modifier = Modifier.fillMaxWidth().height(100.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        // 左大圖 (Index 0)
                        RealPlacePhoto(
                            placeName = event.title,
                            location = locationContext,
                            photoIndex = 0,
                            modifier = Modifier.weight(1.5f).fillMaxHeight().clip(RoundedCornerShape(8.dp))
                        )

                        // 右兩小圖 (Index 1, 2)
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            RealPlacePhoto(
                                placeName = event.title,
                                location = locationContext,
                                photoIndex = 1,
                                modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(8.dp))
                            )
                            RealPlacePhoto(
                                placeName = event.title,
                                location = locationContext,
                                photoIndex = 2,
                                modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(8.dp))
                            )
                        }
                    }
                }
            }
        }
    }
}