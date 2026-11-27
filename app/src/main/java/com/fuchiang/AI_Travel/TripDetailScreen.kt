package com.fuchiang.AI_Travel

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.location.Geocoder
import android.util.Log
import androidx.compose.ui.unit.sp
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripDetailScreen(tripId: String?, onBackClick: () -> Unit, onChatClick: (String) -> Unit = {}) {
    val trip = MockData.getTrip(tripId ?: "") ?: return
    var selectedDay by remember { mutableIntStateOf(1) }
    val listState = rememberLazyListState()
    LaunchedEffect(selectedDay) { listState.scrollToItem(0) }

    val events = MockData.tripEvents.filter { it.tripId == trip.id && it.day == selectedDay }.sortedBy { it.time }

    // UI 狀態
    var showAddEventDialog by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showEditTripDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var eventToDelete by remember { mutableStateOf<TripEvent?>(null) }
    var selectedEventForDetail by remember { mutableStateOf<TripEvent?>(null) }
    var editingEvent by remember { mutableStateOf<TripEvent?>(null) }

    // 新增活動
    if (showAddEventDialog) {
        EventEditDialog(
            null,
            trip.destination,
            { showAddEventDialog = false }
        ) { title, time, desc, type, photoUrls -> // ✅ 改為 photoUrls
            MockData.addTripEvent(
                TripEvent(
                    UUID.randomUUID().toString(),
                    trip.id,
                    selectedDay,
                    time,
                    title,
                    desc,
                    type,
                    photoUrls = photoUrls  // ✅ 使用照片列表
                )
            )
            showAddEventDialog = false
        }
    }
    // 編輯模式下已修復：
    if (editingEvent != null) {
        EventEditDialog(
            editingEvent,  // ✅ initialEvent != null，表示編輯模式
            trip.destination,
            { editingEvent = null }
        ) { title, time, desc, type, photoUrls ->
            // ❌ 這裡的 onConfirm 回調不會被調用
            // 因為在 EventEditDialog 的保存按鈕中會直接調用 MockData.updateTripEvent
            // 所以這個回調可以移除或改為只在新增時使用
            MockData.updateTripEvent(
                editingEvent!!.copy(
                    title = title,
                    time = time,
                    description = desc,
                    type = type,
                    photoUrls = photoUrls
                )
            )
            editingEvent = null
            selectedEventForDetail = null
        }
    }
    if (showEditTripDialog) {
        TripFormDialog(trip, { showEditTripDialog = false }) { name, dest, days, range, budget, emoji, customUrl ->
            MockData.updateTrip(trip.copy(name = name, destination = dest, days = days, dateRange = range, totalBudget = budget, coverEmoji = emoji, customCoverUrl = customUrl))
            showEditTripDialog = false
        }
    }
    if (showDeleteConfirm) {
        AlertDialog(onDismissRequest = { showDeleteConfirm = false }, title = { Text("刪除行程") }, text = { Text("確定要刪除「${trip.name}」嗎？此動作無法復原。") },
            confirmButton = { TextButton(onClick = { MockData.deleteTrip(trip.id); showDeleteConfirm = false; onBackClick() }, colors = ButtonDefaults.textButtonColors(contentColor = Color.Red)) { Text("刪除") } },
            dismissButton = { TextButton({ showDeleteConfirm = false }) { Text("取消") } })
    }
    if (eventToDelete != null) {
        AlertDialog(onDismissRequest = { eventToDelete = null }, title = { Text("刪除活動") }, text = { Text("確定要刪除「${eventToDelete?.title}」嗎？") },
            confirmButton = { TextButton(onClick = { eventToDelete?.let { MockData.deleteTripEvent(it.id) }; eventToDelete = null }, colors = ButtonDefaults.textButtonColors(contentColor = Color.Red)) { Text("刪除") } },
            dismissButton = { TextButton({ eventToDelete = null }) { Text("取消") } })
    }
    if (selectedEventForDetail != null) {
        EventDetailMapDialog(selectedEventForDetail!!, trip.destination, { selectedEventForDetail = null }, { editingEvent = selectedEventForDetail; selectedEventForDetail = null })
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Column { Text(trip.name, style = MaterialTheme.typography.titleMedium); Text(trip.dateRange, style = MaterialTheme.typography.bodySmall, color = JapaneseColor.TextSecondary) } },
                navigationIcon = { IconButton(onClick = onBackClick) { Icon(Icons.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton({ showMenu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                    val context = LocalContext.current
                    DropdownMenu(showMenu, { showMenu = false }) {
                        DropdownMenuItem(text = { Text("編輯主行程") }, onClick = { showMenu = false; showEditTripDialog = true }, leadingIcon = { Icon(Icons.Outlined.Edit, null) })
                        DropdownMenuItem(
                            text = { Text("分享行程連結") },
                            onClick = {
                                showMenu = false
                                // 先確保行程已發布到 Firestore shared_trips，收到連結的人才能看到
                                MockData.shareTrip(trip)
                                val link = buildShareLink(trip.id)
                                val text = "✈️ 我在 AI Travel 分享了行程「${trip.name}」！\n\n點擊連結查看：\n$link"
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "行程分享：${trip.name}")
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "分享行程連結"))
                            },
                            leadingIcon = { Icon(Icons.Filled.Share, null) }
                        )
                        DropdownMenuItem(text = { Text("刪除行程", color = Color.Red) }, onClick = { showMenu = false; showDeleteConfirm = true }, leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = Color.Red) })
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = JapaneseColor.Surface)
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            ScrollableTabRow(selectedTabIndex = selectedDay - 1, containerColor = JapaneseColor.Surface, contentColor = JapaneseColor.Primary, edgePadding = 16.dp) {
                for (i in 1..trip.days) { Tab(selected = selectedDay == i, onClick = { selectedDay = i }, text = { Text("Day $i") }) }
            }
            // AI 顧問按鈕
            Button(
                onClick = { onChatClick(trip.id) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.SmartToy, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("AI 協助修改行程", fontWeight = FontWeight.Bold)
            }
            LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), state = listState, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                item { Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("Day $selectedDay 行程表", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold); TextButton({ showAddEventDialog = true }) { Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp)); Text("新增") } } }
                items(events) { event -> TimelineItem(event, trip.destination, { selectedEventForDetail = event }, { eventToDelete = event }) }
                item { Spacer(Modifier.height(32.dp)) }
            }
        }
    }
}

// --- 通用：活動編輯 Dialog (含網址輸入 & 豐富類型) ---
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EventEditDialog(
    initialEvent: TripEvent?,
    locationContext: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, EventType, List<String>) -> Unit
) {
    var title by remember { mutableStateOf(initialEvent?.title ?: "") }
    var description by remember { mutableStateOf(initialEvent?.description ?: "") }
    var time by remember { mutableStateOf(initialEvent?.time ?: "09:00") }
    var selectedType by remember { mutableStateOf(initialEvent?.type ?: EventType.ATTRACTION) }

    var photoUrls by remember { mutableStateOf(initialEvent?.getAllPhotos() ?: emptyList()) }
    var isUploading by remember { mutableStateOf(false) }
    var isDeletingPhoto by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                isUploading = true
                val newUrls = PhotoManager.uploadImages(uris)
                if (newUrls.isNotEmpty()) {
                    photoUrls = photoUrls + newUrls
                    Toast.makeText(context, "已上傳 ${newUrls.size} 張照片", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "上傳失敗", Toast.LENGTH_SHORT).show()
                }
                isUploading = false
            }
        }
    }

    // ====== 同時修改刪除照片函數 ======
    fun deletePhotoAt(index: Int) {
        val urlToDelete = photoUrls[index]

        scope.launch {
            isDeletingPhoto = true

            Log.d("EventEdit", "🗑️ 準備刪除照片: $urlToDelete")

            // Step 1: 從 Firebase Storage 刪除檔案
            val deleted = PhotoManager.deletePhoto(urlToDelete)

            if (deleted) {
                // Step 2: 從 UI 列表中移除
                photoUrls = photoUrls.toMutableList().apply { removeAt(index) }
                Log.d("EventEdit", "✅ 照片已從 UI 移除，剩餘: ${photoUrls.size}")

                // ✅ Step 3: 立即同步更新 MockData（重要！）
                if (initialEvent != null) {
                    val updatedEvent = initialEvent.copy(
                        photoUrls = photoUrls
                    )
                    MockData.updateTripEvent(updatedEvent)
                    Log.d("EventEdit", "✅ MockData 已即時更新")
                }

                Toast.makeText(context, "照片已刪除", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "刪除失敗", Toast.LENGTH_SHORT).show()
                Log.e("EventEdit", "❌ 照片刪除失敗")
            }

            isDeletingPhoto = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initialEvent == null) "新增活動" else "編輯活動",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    "活動照片",
                    style = MaterialTheme.typography.labelMedium,
                    color = JapaneseColor.TextSecondary
                )

                if (photoUrls.isEmpty() && !isUploading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.LightGray)
                            .clickable { photoPickerLauncher.launch("image/*") },
                        contentAlignment = Alignment.Center
                    ) {
                        if (title.isNotBlank()) {
                            RealPlacePhoto(
                                placeName = title,
                                location = locationContext,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.CloudUpload, null, tint = Color.White)
                                Spacer(Modifier.height(4.dp))
                                Text("點撳上傳照片", color = Color.White)
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        photoUrls.chunked(3).forEach { rowPhotos ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                rowPhotos.forEachIndexed { _, photoUrl ->
                                    val photoIndex = photoUrls.indexOf(photoUrl)

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.LightGray)
                                    ) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(LocalContext.current)
                                                .data(photoUrl)
                                                .crossfade(true)
                                                .build(),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )

                                        IconButton(
                                            onClick = {
                                                Log.d("EventEdit", "🗑️ 點擊刪除按鈕: index=$photoIndex, url=$photoUrl")
                                                deletePhotoAt(photoIndex)
                                            },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(28.dp)
                                                .background(Color.Black.copy(0.6f), CircleShape),
                                            enabled = !isDeletingPhoto
                                        ) {
                                            if (isDeletingPhoto) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp,
                                                    color = Color.White
                                                )
                                            } else {
                                                Icon(
                                                    Icons.Default.Close,
                                                    "刪除照片",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                repeat(3 - rowPhotos.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = { photoPickerLauncher.launch("image/*") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isUploading && !isDeletingPhoto
                ) {
                    if (isUploading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("上傳中...")
                    } else {
                        Icon(Icons.Default.AddPhotoAlternate, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (photoUrls.isEmpty()) "上傳照片" else "新增更多照片")
                    }
                }

                Divider()

                // 其他輸入框保持不變
                OutlinedTextField(
                    title,
                    { title = it },
                    label = { Text("地點/標題") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    time,
                    { time = it },
                    label = { Text("時間") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )

                OutlinedTextField(
                    description,
                    { description = it },
                    label = { Text("介紹/備註") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )

                Text("類型", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EventType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        when (type) {
                                            EventType.ATTRACTION -> Icons.Default.PhotoCamera
                                            EventType.FOOD -> Icons.Default.Restaurant
                                            EventType.TRANSPORT -> Icons.Default.DirectionsSubway
                                            EventType.HOTEL -> Icons.Default.Hotel
                                            EventType.SHOPPING -> Icons.Default.ShoppingBag
                                            EventType.ACTIVITY -> Icons.Default.Rowing
                                            EventType.REST -> Icons.Default.Coffee
                                            EventType.OTHER -> Icons.Default.MoreHoriz
                                        },
                                        null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        when (type) {
                                            EventType.ATTRACTION -> "景點"
                                            EventType.FOOD -> "美食"
                                            EventType.TRANSPORT -> "交通"
                                            EventType.HOTEL -> "住宿"
                                            EventType.SHOPPING -> "購物"
                                            EventType.ACTIVITY -> "體驗"
                                            EventType.REST -> "休息"
                                            EventType.OTHER -> "其他"
                                        }
                                    )
                                }
                            }
                        )
                    }
                }
            }
        },
        // ✅ 修復 EventEditDialog 中的保存按鈕邏輯

        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotEmpty()) {
                        Log.d("EventEdit", "💾 保存活動，照片數量: ${photoUrls.size}")

                        // ✅ 關鍵修復：根據編輯或新增模式分別處理
                        if (initialEvent != null) {
                            // 編輯模式：直接更新 MockData
                            val updatedEvent = initialEvent.copy(
                                title = title,
                                time = time,
                                description = description,
                                type = selectedType,
                                photoUrls = photoUrls   // ✅ 使用新照片列表
                            )

                            Log.d("EventEdit", "📝 編輯模式：更新活動到 MockData")
                            MockData.updateTripEvent(updatedEvent)

                        } else {
                            // 新增模式：調用回調函數
                            Log.d("EventEdit", "➕ 新增模式：透過回調建立活動")
                            onConfirm(title, time, description, selectedType, photoUrls)
                        }

                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary),
                enabled = !isUploading && !isDeletingPhoto
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isUploading && !isDeletingPhoto
            ) {
                Text("取消", color = Color.Gray)
            }
        },
        containerColor = Color.White
    )
}

// --- 行程詳情 Dialog (含地圖) ---
@Composable
fun EventDetailMapDialog(event: TripEvent, locationContext: String, onDismiss: () -> Unit, onEditClick: () -> Unit) {
    val context = LocalContext.current
    var coordinates by remember { mutableStateOf<LatLng?>(null) }
    val cameraPositionState = rememberCameraPositionState()
    val allPhotos = remember(event) { event.getAllPhotos() }

    fun startNavigation() {
        val query = "${event.title} $locationContext"
        val gmmIntentUri = Uri.parse("google.navigation:q=${Uri.encode(query)}")
        val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri); mapIntent.setPackage("com.google.android.apps.maps")
        try { context.startActivity(mapIntent) } catch (e: Exception) { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(query)}"))) }
    }
    LaunchedEffect(event.title) {
        withContext(Dispatchers.IO) {
            try {
                val geocoder = Geocoder(context, Locale.getDefault())
                val addresses = geocoder.getFromLocationName("${event.title} $locationContext", 1)
                if (!addresses.isNullOrEmpty()) {
                    val latLng = LatLng(addresses[0].latitude, addresses[0].longitude)
                    withContext(Dispatchers.Main) { coordinates = latLng; cameraPositionState.position = CameraPosition.fromLatLngZoom(latLng, 15f) }
                }
            } catch (e: Exception) { e.printStackTrace() }
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Card(modifier = Modifier.fillMaxWidth(0.9f).fillMaxHeight(0.85f), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = JapaneseColor.Surface)) {
            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Box(modifier = Modifier.fillMaxWidth().height(250.dp).background(Color(0xFFE3F2FD))) {
                    if (coordinates != null) {
                        GoogleMap(modifier = Modifier.fillMaxSize(), cameraPositionState = cameraPositionState, uiSettings = MapUiSettings(zoomControlsEnabled = false, mapToolbarEnabled = false), onMapClick = { startNavigation() }) { Marker(state = MarkerState(position = coordinates!!), title = event.title) }
                        Surface(modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp), color = JapaneseColor.Primary, shape = RoundedCornerShape(8.dp)) { Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp).clickable { startNavigation() }, verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Filled.Navigation, null, tint = Color.White, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(4.dp)); Text("導航", color = Color.White, style = MaterialTheme.typography.labelSmall) } }
                    } else { Column(modifier = Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) { Icon(Icons.Filled.Place, null, tint = Color.Red); Text("載入中...", color = Color.Gray) } }
                    IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) { Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.8f)) { Icon(Icons.Default.Close, null, modifier = Modifier.padding(4.dp)) } }
                }

                // ✅ 標題列 (加入權重，避免覆蓋編輯按鈕)
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f) // ✅ 讓左側內容自適應，留空間給右側
                        ) {
                            val icon = when (event.type) {
                                EventType.ATTRACTION -> Icons.Filled.Place; EventType.FOOD -> Icons.Filled.Restaurant; EventType.TRANSPORT -> Icons.Filled.DirectionsBus; EventType.HOTEL -> Icons.Filled.Hotel; EventType.SHOPPING -> Icons.Filled.ShoppingBag; EventType.ACTIVITY -> Icons.Filled.Rowing; EventType.REST -> Icons.Filled.Coffee; EventType.OTHER -> Icons.Filled.MoreHoriz
                            }
                            Icon(icon, null, tint = JapaneseColor.Primary, modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(8.dp))

                            // ✅ 標題加上 TextOverflow 處理
                            Text(
                                text = event.title,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.headlineSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // 編輯按鈕 (固定大小)
                        IconButton(onClick = onEditClick) {
                            Icon(Icons.Outlined.Edit, null, tint = JapaneseColor.Primary)
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Outlined.Schedule, null, modifier = Modifier.size(16.dp), tint = Color.Gray); Spacer(Modifier.width(4.dp)); Text("時間：${event.time}", style = MaterialTheme.typography.bodyMedium, color = Color.Gray) }
                    Spacer(Modifier.height(16.dp)); Divider(color = JapaneseColor.Divider); Spacer(Modifier.height(16.dp))
                    Text("活動介紹", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = JapaneseColor.Primary); Spacer(Modifier.height(8.dp))
                    Text(text = if (event.description.isNotBlank()) event.description else "暫無介紹。", style = MaterialTheme.typography.bodyLarge, color = JapaneseColor.TextPrimary, lineHeight = 24.sp)

                    Spacer(Modifier.height(24.dp))
                    Text("照片", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = JapaneseColor.Primary); Spacer(Modifier.height(12.dp))

                    if (allPhotos.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            allPhotos.chunked(2).forEach { rowPhotos ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    rowPhotos.forEach { photoUrl ->
                                        AsyncImage(
                                            model = ImageRequest.Builder(LocalContext.current)
                                                .data(photoUrl)
                                                .crossfade(true)
                                                .build(),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(150.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                        )
                                    }
                                    if (rowPhotos.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        // 沒有照片時顯示預設圖片
                        Row(modifier = Modifier.fillMaxWidth().height(160.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.weight(2f).fillMaxHeight().clip(RoundedCornerShape(12.dp))) {
                                RealPlacePhoto(
                                    placeName = event.title,
                                    location = locationContext,
                                    photoIndex = 0,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp))) {
                                    RealPlacePhoto(
                                        placeName = event.title,
                                        location = locationContext,
                                        photoIndex = 1,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp))) {
                                    RealPlacePhoto(
                                        placeName = event.title,
                                        location = locationContext,
                                        photoIndex = 2,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("照片來源：Google Maps", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    }
                }
            }
        }
    }
}

// 列表卡片
@Composable
fun TimelineItem(event: TripEvent, locationContext: String, onClick: () -> Unit, onLongClick: () -> Unit) {
    Row(modifier = Modifier.height(IntrinsicSize.Min)) {
        Column(horizontalAlignment = Alignment.End, modifier = Modifier.width(56.dp).padding(end = 8.dp)) { Text(event.time, fontWeight = FontWeight.Bold, color = JapaneseColor.Primary, maxLines = 1) }
        Column(horizontalAlignment = Alignment.CenterHorizontally) { Box(Modifier.size(12.dp).clip(CircleShape).background(JapaneseColor.Accent)); Box(Modifier.width(2.dp).fillMaxHeight().background(Color.LightGray.copy(alpha = 0.5f))) }
        Column(Modifier.weight(1f).padding(start = 12.dp, bottom = 24.dp)) {
            JapaneseCard(onClick = onClick, onLongClick = onLongClick) {
                Row(modifier = Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.Top) {
                    Box(modifier = Modifier.width(80.dp).height(80.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFFEEEEEE))) {
                        if (event.photoUrls.isNotEmpty()) {
                            // 顯示第一張照片
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(event.photoUrls[0])
                                    .crossfade(true)
                                    .build(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            // 沒有照片時顯示預設圖
                            RealPlacePhoto(
                                placeName = event.title,
                                location = locationContext,
                                photoIndex = 0,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                        // ✅ 更新列表 Icon
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(24.dp).background(JapaneseColor.SurfaceVariant, CircleShape), contentAlignment = Alignment.Center) {
                                Icon(when (event.type) {
                                    EventType.ATTRACTION -> Icons.Outlined.PhotoCamera
                                    EventType.FOOD -> Icons.Outlined.Restaurant
                                    EventType.TRANSPORT -> Icons.Outlined.DirectionsSubway
                                    EventType.HOTEL -> Icons.Outlined.Hotel
                                    EventType.SHOPPING -> Icons.Outlined.ShoppingBag
                                    EventType.ACTIVITY -> Icons.Outlined.Rowing
                                    EventType.REST -> Icons.Outlined.Coffee
                                    EventType.OTHER -> Icons.Outlined.MoreHoriz
                                }, null, tint = JapaneseColor.TextSecondary, modifier = Modifier.size(14.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(event.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        if (event.description.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text(event.description, style = MaterialTheme.typography.bodySmall, color = JapaneseColor.TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}