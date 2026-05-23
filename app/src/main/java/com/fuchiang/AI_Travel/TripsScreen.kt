package com.fuchiang.AI_Travel

import android.app.DatePickerDialog
import android.net.Uri
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Calendar
import java.util.UUID

// 產生可分享的深層連結（Android Intent URL，Chrome 自動處理：有 App 開 App，沒有開 Play Store）
private fun buildShareLink(tripId: String): String {
    val playStore = "https://play.google.com/store/apps/details?id=com.fuchiang.AI_Travel"
    return "intent://shared/$tripId#Intent;" +
           "scheme=aitravel;" +
           "package=com.fuchiang.AI_Travel;" +
           "S.browser_fallback_url=${android.net.Uri.encode(playStore)};" +
           "end"
}

@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun TripsScreen(onTripClick: (String) -> Unit) {
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    // 控制 Dialog 狀態
    var showFormDialog by remember { mutableStateOf(false) }
    var editingTrip by remember { mutableStateOf<Trip?>(null) }
    // 已分享行程的外部分享選單
    var tripForShareMenu by remember { mutableStateOf<Trip?>(null) }

    var searchQuery by remember { mutableStateOf("") }
    val tabs = listOf("列表模式", "月曆模式", "歷史紀錄")
    var currentMonth by remember { mutableStateOf(YearMonth.now()) }

    val filteredTrips = MockData.trips.filter {
        !it.isArchived &&
        (it.name.contains(searchQuery, ignoreCase = true) ||
                it.destination.contains(searchQuery, ignoreCase = true))
    }
    val archivedTrips = MockData.trips.filter { it.isArchived }

    // 以 sharedTrips 為真實來源推導已分享的行程 ID
    val sharedTripIds = MockData.sharedTrips
        .filter { it.sharedByUid == MockData.currentUserId }
        .map { it.id }
        .toSet()

    // 已分享行程的操作選單（分享連結 / 取消分享）
    tripForShareMenu?.let { trip ->
        AlertDialog(
            onDismissRequest = { tripForShareMenu = null },
            title = { Text("「${trip.name}」已分享", fontWeight = FontWeight.Bold, color = JapaneseColor.Primary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val link = buildShareLink(trip.id)
                            val text = "✈️ 我在 AI Travel 分享了行程「${trip.name}」！\n\n點擊連結查看（請用 Chrome 開啟）：\n$link\n\n（尚未安裝？連結將引導您前往 Google Play 下載 AI Travel）"
                            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(android.content.Intent.EXTRA_TEXT, text)
                            }
                            context.startActivity(android.content.Intent.createChooser(intent, "分享行程連結"))
                            tripForShareMenu = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary)
                    ) {
                        Icon(Icons.Filled.Share, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("分享連結給朋友")
                    }
                    OutlinedButton(
                        onClick = { MockData.unshareTrip(trip.id); tripForShareMenu = null },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Filled.LinkOff, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("取消分享至排行榜")
                    }
                }
            },
            confirmButton = { TextButton({ tripForShareMenu = null }) { Text("關閉") } },
            containerColor = JapaneseColor.Surface
        )
    }

    // 顯示新增/編輯 Dialog
    if (showFormDialog) {
        TripFormDialog(
            initialTrip = editingTrip,
            onDismiss = {
                showFormDialog = false
                editingTrip = null
            },
            onConfirm = { name, dest, days, range, budget, emoji, customUrl ->
                if (editingTrip == null) {
                    // 新增模式
                    MockData.addTrip(
                        Trip(
                            id = UUID.randomUUID().toString(),
                            name = name,
                            dateRange = range,
                            days = days,
                            destination = dest,
                            coverEmoji = emoji,
                            totalBudget = budget,
                            customCoverUrl = customUrl
                        )
                    )
                } else {
                    // 編輯模式
                    MockData.updateTrip(
                        editingTrip!!.copy(
                            name = name,
                            destination = dest,
                            days = days,
                            dateRange = range,
                            totalBudget = budget,
                            coverEmoji = emoji,
                            customCoverUrl = customUrl
                        )
                    )
                }
                showFormDialog = false
                editingTrip = null
            }
        )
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

            when (selectedTab) {
                0 -> {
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
                            val isShared = trip.id in sharedTripIds
                            TripItem(
                                trip = trip.copy(isShared = isShared),
                                onClick = { onTripClick(trip.id) },
                                onEditClick = {
                                    editingTrip = trip
                                    showFormDialog = true
                                },
                                onArchiveClick = { MockData.archiveTrip(trip.id) },
                                onShareClick = {
                                    if (isShared) tripForShareMenu = trip  // 已分享→開選單
                                    else MockData.shareTrip(trip)
                                }
                            )
                        }
                    }
                }
                1 -> {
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
                            val hasTrip = MockData.trips.filter { !it.isArchived }.any { trip ->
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
                            if (trip.isArchived) return@filter false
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
                else -> {
                    // --- 歷史紀錄 ---
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 88.dp, top = 16.dp, start = 16.dp, end = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (archivedTrips.isEmpty()) {
                            item {
                                Box(
                                    Modifier.fillMaxWidth().padding(top = 48.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("尚無歷史行程", color = Color.Gray)
                                }
                            }
                        } else {
                            items(archivedTrips) { trip ->
                                val isShared = trip.id in sharedTripIds
                                TripItem(
                                    trip = trip.copy(isShared = isShared),
                                    onClick = { onTripClick(trip.id) },
                                    onEditClick = {
                                        editingTrip = trip
                                        showFormDialog = true
                                    },
                                    onArchiveClick = { MockData.unarchiveTrip(trip.id) },
                                    onShareClick = {
                                        if (isShared) tripForShareMenu = trip  // 已分享→開選單
                                        else MockData.shareTrip(trip)
                                    },
                                    isHistoryMode = true
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingTrip = null
                showFormDialog = true
            },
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
    onConfirm: (String, String, Int, String, Double, String, String?) -> Unit
) {
    var name by remember { mutableStateOf(initialTrip?.name ?: "") }
    var destination by remember { mutableStateOf(initialTrip?.destination ?: "") }
    var budgetStr by remember { mutableStateOf(initialTrip?.totalBudget?.toInt()?.toString() ?: "") }
    var selectedEmoji by remember { mutableStateOf(initialTrip?.coverEmoji ?: "✈️") }

    var customCoverUrl by remember { mutableStateOf(initialTrip?.customCoverUrl ?: "") }
    var isUploading by remember { mutableStateOf(false) }

    // ✅ 定義 emojis (避免 Unresolved reference)
    val emojis = listOf("✈️", "🚄", "🚗", "🏝️", "🏔️", "🎡", "🍜", "🛍️")

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isUploading = true
                try {
                    // ✅ 使用 PhotoManager.uploadImage（單張上傳）
                    val uploadedUrl = PhotoManager.uploadImage(uri)
                    if (uploadedUrl != null) {
                        customCoverUrl  = uploadedUrl
                        Toast.makeText(context, "封面已上傳", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "上傳失敗", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    Log.e("TripForm", "上傳錯誤: ${e.message}")
                    Toast.makeText(context, "上傳出錯", Toast.LENGTH_SHORT).show()
                }
                isUploading = false
            }
        }
    }

    val formatter = DateTimeFormatter.ofPattern("yyyy/MM/dd")
    var startDate by remember { mutableStateOf<LocalDate?>(null) }
    var endDate by remember { mutableStateOf<LocalDate?>(null) }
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
            initialTrip?.dateRange ?: ""
        }
    }

    fun showDateRangePicker() {
        DatePickerDialog(
            context,
            { _, sy, sm, sd ->
                val start = LocalDate.of(sy, sm + 1, sd)
                DatePickerDialog(
                    context,
                    { _, ey, em, ed ->
                        val end = LocalDate.of(ey, em + 1, ed)
                        if (end.isBefore(start)) { startDate = end; endDate = start } else { startDate = start; endDate = end }
                    }, sy, sm, sd).show()
            }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialTrip == null) "新增行程" else "編輯行程", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = JapaneseColor.Primary) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text("封面照片", style = MaterialTheme.typography.labelMedium, color = JapaneseColor.TextSecondary)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.LightGray)
                        .clickable { photoPickerLauncher.launch("image/*") },
                    contentAlignment = Alignment.Center
                ) {
                    if (isUploading) {
                        CircularProgressIndicator(color = Color.White)
                    } else if (customCoverUrl.isNotBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current).data(customCoverUrl).crossfade(true).build(),
                            contentDescription = "Cover",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        IconButton(
                            onClick = { customCoverUrl = "" },
                            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).background(Color.Black.copy(alpha = 0.5f), CircleShape).size(32.dp)
                        ) { Icon(Icons.Default.Close, null, tint = Color.White, modifier = Modifier.size(16.dp)) }
                    } else {
                        if (destination.isNotBlank()) {
                            RealPlacePhoto(placeName = destination, location = "", modifier = Modifier.fillMaxSize())
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.CloudUpload, null, tint = Color.White, modifier = Modifier.size(48.dp))
                                Text("點擊上傳照片", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }

                        if(destination.isNotBlank()) {
                            Surface(color = JapaneseColor.Primary.copy(alpha = 0.8f), shape = RoundedCornerShape(topStart = 12.dp, bottomEnd = 12.dp), modifier = Modifier.align(Alignment.TopStart)) {
                                Text("預設", color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                        }
                    }
                }

                // ✅ 網址輸入框 (行程封面)
                OutlinedTextField(
                    value = customCoverUrl,
                    onValueChange = { customCoverUrl = it },
                    label = { Text("或貼上圖片網址") },
                    leadingIcon = { Icon(Icons.Default.Link, null) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("https://...") }
                )

                Divider()

                OutlinedTextField(name, { name = it }, label = { Text("行程名稱") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(destination, { destination = it }, label = { Text("目的地") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(days.toString(), {}, label = { Text("天數") }, readOnly = true, modifier = Modifier.weight(0.6f))
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = dateRangeDisplay,
                        onValueChange = {},
                        label = { Text("日期範圍") },
                        readOnly = true,
                        trailingIcon = { Icon(Icons.Outlined.CalendarMonth, null) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Box(modifier = Modifier.matchParentSize().clickable { showDateRangePicker() })
                }

                OutlinedTextField(budgetStr, { if (it.all { c -> c.isDigit() }) budgetStr = it }, label = { Text("總預算") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())

                Text("代表圖示 (Icon)", style = MaterialTheme.typography.labelMedium, color = JapaneseColor.TextSecondary)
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
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotEmpty()) {
                        val finalUrl = if (customCoverUrl.isBlank()) null else customCoverUrl
                        onConfirm(name, destination, days, dateRangeDisplay, budgetStr.toDoubleOrNull() ?: 0.0, selectedEmoji, finalUrl)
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

@Composable
fun TripItem(
    trip: Trip,
    onClick: () -> Unit,
    onEditClick: () -> Unit = {},
    onArchiveClick: (() -> Unit)? = null,
    onShareClick: (() -> Unit)? = null,
    isHistoryMode: Boolean = false
) {
    JapaneseCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFEEEEEE))
            ) {
                if (!trip.customCoverUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current).data(trip.customCoverUrl).crossfade(true).build(),
                        contentDescription = trip.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    RealPlacePhoto(
                        placeName = trip.destination,
                        location = "",
                        photoIndex = 0,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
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
            }

            // 分享/取消分享按鈕（一般與歷史模式都顯示）
            onShareClick?.let { clickHandler ->
                if (trip.isShared) {
                    IconButton(onClick = clickHandler) {
                        Icon(
                            Icons.Filled.LinkOff,
                            contentDescription = "取消分享",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    IconButton(onClick = clickHandler) {
                        Icon(Icons.Outlined.Share, contentDescription = "分享", tint = Color.Gray)
                    }
                }
            }
            // 編輯按鈕（一般與歷史模式都顯示）
            IconButton(onClick = onEditClick) {
                Icon(Icons.Outlined.Edit, contentDescription = "Edit", tint = Color.Gray)
            }
            // 封存／取消保存按鈕：歷史模式顯示 Unarchive，一般模式顯示 Archive
            onArchiveClick?.let {
                if (isHistoryMode) {
                    IconButton(onClick = it) {
                        Icon(Icons.Outlined.Unarchive, contentDescription = "取消保存", tint = JapaneseColor.Primary)
                    }
                } else {
                    IconButton(onClick = it) {
                        Icon(Icons.Outlined.Archive, contentDescription = "封存", tint = Color.Gray)
                    }
                }
            }
        }
    }
}