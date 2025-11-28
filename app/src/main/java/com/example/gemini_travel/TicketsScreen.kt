package com.example.gemini_travel

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Composable
fun TicketsScreen() {
    var filterState by remember { mutableStateOf("upcoming") }
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedTicket by remember { mutableStateOf<Ticket?>(null) }

    if (showAddDialog) {
        AddTicketDialog({ showAddDialog = false }) { type, route, date, provider, tripId ->
            MockData.addTicket(Ticket(UUID.randomUUID().toString(), tripId, type, route, date, provider))
            showAddDialog = false
        }
    }
    if (selectedTicket != null) TicketDetailDialog(selectedTicket!!) { selectedTicket = null }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text("交通票券", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth()) {
                FilterChip(selected = filterState == "upcoming", onClick = { filterState = "upcoming" }, label = { Text("即將出發") })
                Spacer(Modifier.width(8.dp))
                FilterChip(selected = filterState == "all", onClick = { filterState = "all" }, label = { Text("全部歷史") })
            }
            Spacer(Modifier.height(16.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val filtered = if(filterState == "upcoming") MockData.tickets.filter { !it.isExpired } else MockData.tickets
                items(filtered) { ticket -> TicketItem(ticket) { selectedTicket = ticket } }
            }
        }
        FloatingActionButton({ showAddDialog = true }, containerColor = JapaneseColor.Accent, contentColor = Color.White, modifier = Modifier.align(Alignment.BottomEnd).padding(24.dp)) { Icon(Icons.Filled.Add, "Add") }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddTicketDialog(onDismiss: () -> Unit, onConfirm: (TicketType, String, String, String, String) -> Unit) {
    var route by remember { mutableStateOf("") }
    var provider by remember { mutableStateOf("") }
    var dateStr by remember { mutableStateOf(SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()).format(Date())) }
    var selectedType by remember { mutableStateOf(TicketType.FLIGHT) }
    var expanded by remember { mutableStateOf(false) }
    var selectedTrip by remember { mutableStateOf(MockData.trips.firstOrNull()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新增票券", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = JapaneseColor.Primary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TicketType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(when(type){ TicketType.FLIGHT->"飛機"; TicketType.TRAIN->"火車"; else->"巴士"}) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = JapaneseColor.Accent.copy(alpha = 0.2f), selectedLabelColor = JapaneseColor.Accent)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = route, onValueChange = { route = it },
                        label = { Text("路線 (TPE→NRT)") },
                        singleLine = true, modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = JapaneseColor.Primary,
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White
                        )
                    )
                    OutlinedTextField(
                        value = provider, onValueChange = { provider = it },
                        label = { Text("班次 (JX800)") },
                        singleLine = true, modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = JapaneseColor.Primary,
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White
                        )
                    )
                }

                OutlinedTextField(
                    value = dateStr, onValueChange = { dateStr = it },
                    label = { Text("日期時間") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                    trailingIcon = { Icon(Icons.Outlined.CalendarToday, null) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JapaneseColor.Primary,
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White
                    )
                )

                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = selectedTrip?.name ?: "選擇關聯行程", onValueChange = {},
                        readOnly = true,
                        label = { Text("關聯行程") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = JapaneseColor.Primary,
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White
                        )
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.background(Color.White)) {
                        MockData.trips.forEach { trip -> DropdownMenuItem(text = { Text(trip.name) }, onClick = { selectedTrip = trip; expanded = false }) }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (route.isNotEmpty() && provider.isNotEmpty() && selectedTrip != null) onConfirm(selectedType, route, dateStr, provider, selectedTrip!!.id) },
                colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary)
            ) { Text("儲存") }
        },
        dismissButton = { TextButton(onDismiss) { Text("取消", color = Color.Gray) } },
        containerColor = Color.White,
        shape = RoundedCornerShape(20.dp)
    )
}

@Composable
fun TicketDetailDialog(ticket: Ticket, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.ConfirmationNumber, null) },
        title = { Text(ticket.route, textAlign = TextAlign.Center) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
                Text(ticket.provider, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                Text(ticket.date, style = MaterialTheme.typography.bodyMedium)
                Box(Modifier.size(200.dp).background(Color.Black).border(4.dp, Color.White)) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawRect(Color.White, Offset(20f, 20f), Size(50f, 50f)); drawRect(Color.White, Offset(size.width - 70f, 20f), Size(50f, 50f)); drawRect(Color.White, Offset(20f, size.height - 70f), Size(50f, 50f))
                    }
                }
                Text("座位: ${ticket.seat}", style = MaterialTheme.typography.headlineSmall, color = JapaneseColor.Primary)
            }
        },
        confirmButton = { TextButton(onDismiss) { Text("關閉") } },
        containerColor = JapaneseColor.Surface
    )
}

@Composable
fun TicketItem(ticket: Ticket, onClick: () -> Unit) {
    val icon = when(ticket.type) { TicketType.FLIGHT -> Icons.Filled.Flight; TicketType.TRAIN -> Icons.Filled.Train; TicketType.BUS -> Icons.Filled.DirectionsBus }
    val color = if(ticket.isExpired) Color.Gray else JapaneseColor.Primary
    JapaneseCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(icon, null, tint = color, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Text(ticket.route, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = if(ticket.isExpired) Color.Gray else Color.Black)
                    if (ticket.isExpired) Text("已過期", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                }
                Spacer(Modifier.height(4.dp))
                Text(ticket.date, style = MaterialTheme.typography.bodyMedium, color = JapaneseColor.TextPrimary)
                Text(ticket.provider, style = MaterialTheme.typography.bodySmall, color = JapaneseColor.TextSecondary)
            }
            IconButton(onClick = onClick) { Icon(Icons.Outlined.QrCode, "QR Code") }
        }
    }
}