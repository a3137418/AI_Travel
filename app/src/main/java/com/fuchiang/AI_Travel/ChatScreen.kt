package com.fuchiang.AI_Travel

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID

// ===== 行程修改資料類別 =====
private data class TripEventChange(
    val action: String,       // "add" | "update" | "remove"
    val eventId: String,
    val day: Int,
    val time: String,
    val title: String,
    val description: String,
    val type: EventType
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(onBackClick: () -> Unit, initialTripId: String? = null) {
    val messages = MockData.chatMessages
    val allTrips  = MockData.trips.filter { !it.isArchived }

    // ---- 狀態 ----
    var selectedTrip      by remember { mutableStateOf<Trip?>(allTrips.find { it.id == initialTripId }) }
    var showTripDropdown  by remember { mutableStateOf(false) }
    var inputText         by remember { mutableStateOf("") }
    var isLoading         by remember { mutableStateOf(false) }
    var pendingChanges    by remember { mutableStateOf<List<TripEventChange>>(emptyList()) }
    var applySuccess      by remember { mutableStateOf(false) }

    val listState  = rememberLazyListState()
    val scope      = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    // 初始化歡迎訊息
    LaunchedEffect(Unit) {
        if (messages.isEmpty()) {
            messages.add(ChatMessage(
                content  = "你好！我是你的 AI 旅遊顧問 🤖\n\n想去哪裡玩？或是選擇上方的行程，讓我幫你調整行程安排！",
                fromUser = false
            ))
        }
    }

    // ---- 發送訊息 ----
    fun sendMessage() {
        if (inputText.isBlank() || isLoading) return
        val currentInput = inputText
        inputText = ""
        isLoading = true
        pendingChanges = emptyList()
        applySuccess   = false
        focusManager.clearFocus()

        MockData.saveUserMessage(currentInput)
        val historySnapshot = messages.toList()
        val trip = selectedTrip

        scope.launch {
            val rawResponse = if (trip != null) {
                val events = MockData.tripEvents.filter { it.tripId == trip.id }
                UnifiedAIHelper.chatWithTripContext(historySnapshot, currentInput, trip, events)
            } else {
                UnifiedAIHelper.chat(historySnapshot, currentInput)
            }

            // 剝離 JSON 區塊後再顯示
            val jsonBlock  = extractJsonBlock(rawResponse)
            val displayText = rawResponse.replace(Regex("""```json[\s\S]*?```"""), "").trim()

            MockData.saveAiMessage(displayText)

            // 解析修改清單
            if (trip != null && jsonBlock != null) {
                pendingChanges = parseChanges(jsonBlock)
            }

            isLoading = false
            if (messages.isNotEmpty()) {
                listState.animateScrollToItem(messages.size - 1)
            }
        }
    }

    // ---- 套用修改 ----
    fun applyChanges() {
        val trip = selectedTrip ?: return
        pendingChanges.forEach { change ->
            when (change.action) {
                "add" -> MockData.addTripEvent(
                    TripEvent(
                        id          = UUID.randomUUID().toString(),
                        tripId      = trip.id,
                        day         = change.day,
                        time        = change.time,
                        title       = change.title,
                        description = change.description,
                        type        = change.type
                    )
                )
                "update" -> {
                    val existing = MockData.tripEvents.find { it.id == change.eventId }
                    if (existing != null) {
                        MockData.updateTripEvent(
                            existing.copy(
                                day         = change.day,
                                time        = change.time,
                                title       = change.title,
                                description = change.description,
                                type        = change.type
                            )
                        )
                    }
                }
                "remove" -> MockData.deleteTripEvent(change.eventId)
            }
        }
        pendingChanges = emptyList()
        applySuccess   = true
        MockData.saveAiMessage("✅ 已成功套用修改到行程「${trip.name}」！")
        scope.launch {
            if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
        }
    }

    // ===== UI =====
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AI 旅遊顧問") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        MockData.clearChatHistory()
                        pendingChanges = emptyList()
                        applySuccess   = false
                    }) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear History")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = JapaneseColor.Surface)
            )
        },
        bottomBar = {
            Column {
                // ── 待套用修改卡 ──
                AnimatedVisibility(
                    visible = pendingChanges.isNotEmpty(),
                    enter = fadeIn(), exit = fadeOut()
                ) {
                    PendingChangesCard(
                        changes    = pendingChanges,
                        tripName   = selectedTrip?.name ?: "",
                        onApply    = ::applyChanges,
                        onDismiss  = { pendingChanges = emptyList() }
                    )
                }

                // ── 輸入列 ──
                Surface(
                    color = Color.White,
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .padding(16.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = { Text("輸入問題或修改需求...") },
                            modifier = Modifier.weight(1f),
                            maxLines = 3,
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor   = JapaneseColor.Primary,
                                unfocusedBorderColor = Color.LightGray
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { sendMessage() })
                        )
                        Spacer(Modifier.width(8.dp))
                        FloatingActionButton(
                            onClick = { sendMessage() },
                            containerColor = if (inputText.isNotBlank()) JapaneseColor.Primary else Color.Gray,
                            contentColor   = Color.White,
                            shape          = CircleShape,
                            modifier       = Modifier.size(48.dp)
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier    = Modifier.size(24.dp),
                                    color       = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.AutoMirrored.Filled.Send, null, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(JapaneseColor.Background)
        ) {
            // ── 行程選擇列 ──
            TripSelectorBar(
                allTrips       = allTrips,
                selectedTrip   = selectedTrip,
                showDropdown   = showTripDropdown,
                onToggle       = { showTripDropdown = !showTripDropdown },
                onSelect       = { trip ->
                    selectedTrip     = trip
                    showTripDropdown = false
                    pendingChanges   = emptyList()
                },
                onClear        = {
                    selectedTrip     = null
                    showTripDropdown = false
                    pendingChanges   = emptyList()
                }
            )

            HorizontalDivider(color = JapaneseColor.Divider)

            // ── 訊息列表 ──
            LazyColumn(
                state           = listState,
                modifier        = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding  = PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(messages) { msg ->
                    ChatBubble(message = msg)
                }
            }
        }
    }
}

// ===== 行程選擇列 =====
@Composable
private fun TripSelectorBar(
    allTrips: List<Trip>,
    selectedTrip: Trip?,
    showDropdown: Boolean,
    onToggle: () -> Unit,
    onSelect: (Trip) -> Unit,
    onClear: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(JapaneseColor.Surface)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Filled.Map,
            contentDescription = null,
            tint     = JapaneseColor.Primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            "行程顧問模式",
            style      = MaterialTheme.typography.labelMedium,
            color      = JapaneseColor.TextSecondary
        )
        Spacer(Modifier.width(8.dp))

        Box(modifier = Modifier.weight(1f)) {
            OutlinedButton(
                onClick       = onToggle,
                modifier      = Modifier.fillMaxWidth(),
                shape         = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = if (selectedTrip != null) JapaneseColor.Primary else JapaneseColor.TextSecondary
                )
            ) {
                Text(
                    text  = if (selectedTrip != null) "${selectedTrip.coverEmoji} ${selectedTrip.name}" else "選擇行程（可選）",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    if (showDropdown) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
            DropdownMenu(
                expanded        = showDropdown,
                onDismissRequest = onToggle,
                modifier        = Modifier.fillMaxWidth(0.85f)
            ) {
                if (selectedTrip != null) {
                    DropdownMenuItem(
                        text = { Text("不指定行程", color = MaterialTheme.colorScheme.error) },
                        onClick = onClear,
                        leadingIcon = { Icon(Icons.Filled.Close, null, tint = MaterialTheme.colorScheme.error) }
                    )
                    HorizontalDivider()
                }
                if (allTrips.isEmpty()) {
                    DropdownMenuItem(
                        text    = { Text("尚無進行中的行程", color = JapaneseColor.TextSecondary) },
                        onClick = {}
                    )
                } else {
                    allTrips.forEach { trip ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        "${trip.coverEmoji} ${trip.name}",
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        trip.dateRange,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = JapaneseColor.TextSecondary
                                    )
                                }
                            },
                            onClick       = { onSelect(trip) },
                            trailingIcon  = if (trip.id == selectedTrip?.id) {
                                { Icon(Icons.Filled.Check, null, tint = JapaneseColor.Primary) }
                            } else null
                        )
                    }
                }
            }
        }
    }
}

// ===== 待套用修改卡 =====
@Composable
private fun PendingChangesCard(
    changes: List<TripEventChange>,
    tripName: String,
    onApply: () -> Unit,
    onDismiss: () -> Unit
) {
    val actionLabel = mapOf("add" to "➕ 新增", "update" to "✏️ 修改", "remove" to "🗑️ 刪除")

    Surface(
        color          = JapaneseColor.Primary.copy(alpha = 0.08f),
        shadowElevation = 4.dp,
        modifier       = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.EditCalendar,
                    contentDescription = null,
                    tint     = JapaneseColor.Primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "AI 建議修改行程「$tripName」（${changes.size} 項）",
                    style      = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color      = JapaneseColor.Primary,
                    modifier   = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Filled.Close, null, tint = JapaneseColor.TextSecondary, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(6.dp))

            changes.take(4).forEach { change ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        actionLabel[change.action] ?: change.action,
                        style    = MaterialTheme.typography.labelSmall,
                        color    = JapaneseColor.TextSecondary,
                        modifier = Modifier.width(52.dp)
                    )
                    Text(
                        "DAY${change.day} ${change.time}  ${change.title}",
                        style  = MaterialTheme.typography.bodySmall,
                        color  = JapaneseColor.TextPrimary,
                        maxLines = 1
                    )
                }
            }
            if (changes.size > 4) {
                Text(
                    "…還有 ${changes.size - 4} 項",
                    style = MaterialTheme.typography.labelSmall,
                    color = JapaneseColor.TextSecondary
                )
            }

            Spacer(Modifier.height(8.dp))
            Button(
                onClick  = onApply,
                modifier = Modifier.fillMaxWidth(),
                colors   = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary)
            ) {
                Icon(Icons.Filled.CheckCircle, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("套用修改建議", fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ===== 聊天氣泡 =====
@Composable
fun ChatBubble(message: ChatMessage) {
    val isUser = message.fromUser
    val bgColor   = if (isUser) JapaneseColor.Primary else Color.White
    val textColor = if (isUser) Color.White else Color.Black
    val shape = if (isUser)
        RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomStart = 16.dp, bottomEnd = 16.dp)
    else
        RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 16.dp)

    Row(
        modifier            = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment   = Alignment.Top
    ) {
        if (!isUser) {
            Surface(
                shape    = CircleShape,
                color    = JapaneseColor.Accent.copy(alpha = 0.1f),
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Filled.SmartToy,
                        contentDescription = null,
                        tint     = JapaneseColor.Accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
        }

        Surface(
            color           = bgColor,
            shape           = shape,
            shadowElevation = 1.dp,
            modifier        = Modifier.widthIn(max = 280.dp)
        ) {
            Text(
                text     = message.content,
                modifier = Modifier.padding(12.dp),
                color    = textColor,
                fontSize = 16.sp,
                lineHeight = 22.sp
            )
        }
    }
}

// ===== 輔助函式 =====

private fun extractJsonBlock(text: String): String? {
    val match = Regex("""```json\s*([\s\S]*?)\s*```""").find(text) ?: return null
    return match.groupValues[1]
}

private fun parseChanges(jsonStr: String): List<TripEventChange> {
    return try {
        val obj = JSONObject(jsonStr)
        if (!obj.optBoolean("has_changes", false)) return emptyList()
        val arr = obj.optJSONArray("changes") ?: return emptyList()
        (0 until arr.length()).mapNotNull { i ->
            val c = arr.getJSONObject(i)
            val typeStr = c.optString("type", "OTHER")
            val eventType = try { EventType.valueOf(typeStr) } catch (_: Exception) { EventType.OTHER }
            TripEventChange(
                action      = c.optString("action", "add"),
                eventId     = c.optString("event_id", ""),
                day         = c.optInt("day", 1),
                time        = c.optString("time", ""),
                title       = c.optString("title", ""),
                description = c.optString("description", ""),
                type        = eventType
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}
