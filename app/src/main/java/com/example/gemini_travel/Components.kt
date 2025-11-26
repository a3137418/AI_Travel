package com.example.gemini_travel

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL

// ==========================================
// 1. Core UI Components
// ==========================================

@Composable
fun JapaneseCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    @OptIn(ExperimentalFoundationApi::class)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .combinedClickable(
                enabled = onClick != null || onLongClick != null,
                onClick = { onClick?.invoke() },
                onLongClick = { onLongClick?.invoke() }
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = JapaneseColor.Surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(0.5.dp, JapaneseColor.Divider)
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun QuickActionItem(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(Color.White)
                .border(1.dp, JapaneseColor.Primary.copy(alpha = 0.2f), CircleShape)
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = JapaneseColor.Primary, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = JapaneseColor.TextPrimary, fontSize = 11.sp)
    }
}

// --- 強化版 CurrencySelector (支援搜尋與新增/刪除) ---
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CurrencySelector(
    label: String,
    selectedCurrency: String,
    onCurrencySelected: (String) -> Unit,
    allCurrencies: List<String>,
    quickCurrencies: MutableList<String> = MockData.favoriteCurrencies
) {
    var expanded by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf("") }

    val filteredCurrencies = if (searchText.isEmpty()) allCurrencies else allCurrencies.filter { it.contains(searchText, ignoreCase = true) }

    Column {
        // Dropdown
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = if (!expanded && searchText.isEmpty()) selectedCurrency else searchText,
                onValueChange = { searchText = it; expanded = true },
                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier.menuAnchor().fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = JapaneseColor.Primary,
                    unfocusedBorderColor = JapaneseColor.Divider,
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White
                ),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false; searchText = "" },
                modifier = Modifier.background(Color.White).heightIn(max = 200.dp)
            ) {
                filteredCurrencies.forEach { currency ->
                    val isFavorite = quickCurrencies.contains(currency)
                    DropdownMenuItem(
                        text = {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(currency, style = MaterialTheme.typography.bodyMedium)
                                IconButton(
                                    onClick = { if (isFavorite) quickCurrencies.remove(currency) else quickCurrencies.add(currency) },
                                    modifier = Modifier.size(20.dp)
                                ) {
                                    Icon(
                                        if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                        null,
                                        tint = if (isFavorite) JapaneseColor.Accent else Color.Gray
                                    )
                                }
                            }
                        },
                        onClick = { onCurrencySelected(currency); searchText = ""; expanded = false },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
                if (filteredCurrencies.isEmpty()) {
                    DropdownMenuItem(text = { Text("無結果", color = Color.Gray) }, onClick = {})
                }
            }
        }

        // Quick Chips
        if (quickCurrencies.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(quickCurrencies) { currency ->
                    InputChip(
                        selected = currency == selectedCurrency,
                        onClick = { onCurrencySelected(currency) },
                        label = { Text(currency, style = MaterialTheme.typography.labelSmall) },
                        enabled = true,
                        colors = InputChipDefaults.inputChipColors(
                            selectedContainerColor = JapaneseColor.Primary.copy(alpha = 0.1f),
                            selectedLabelColor = JapaneseColor.Primary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            borderColor = if (currency == selectedCurrency) JapaneseColor.Primary else Color.LightGray,
                            borderWidth = 0.5.dp,
                            enabled = true,
                            selected = currency == selectedCurrency
                        ),
                        trailingIcon = {
                            Icon(Icons.Default.Close, null, Modifier.size(14.dp).clickable { quickCurrencies.remove(currency) })
                        },
                        modifier = Modifier.height(32.dp)
                    )
                }
            }
        }
    }
}

// --- AddExpenseDialog ---
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddExpenseDialog(onDismiss: () -> Unit, onConfirm: (String, Double, String, String, String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var amountStr by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("餐飲") }
    var selectedCurrency by remember { mutableStateOf("TWD") }
    val categories = listOf("餐飲", "住宿", "交通", "購物", "景點", "其他")
    var expanded by remember { mutableStateOf(false) }
    var selectedTrip by remember { mutableStateOf(MockData.trips.firstOrNull()) }

    // 為了讓 CurrencySelector 正常運作，這裡我們也使用 MockData 的 keys
    val allCurrencies = MockData.exchangeRates.keys.toList().sorted()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新增記帳", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = JapaneseColor.Primary) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Row 1: Amount & Currency (Compact)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { if (it.all { c -> c.isDigit() || c == '.' }) amountStr = it },
                        label = { Text("金額") },
                        textStyle = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1.2f),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = JapaneseColor.Primary,
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White
                        )
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f)) {
                        CurrencySelector("幣別", selectedCurrency, { selectedCurrency = it }, allCurrencies = allCurrencies, quickCurrencies = MockData.favoriteCurrencies)
                    }
                }

                // Row 2: Title
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("項目名稱") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JapaneseColor.Primary,
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White
                    )
                )

                // Row 3: Trip Selector
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = selectedTrip?.name ?: "選擇行程",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("所屬行程") },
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

                // Row 4: Categories
                Text("類別", style = MaterialTheme.typography.labelMedium, color = JapaneseColor.TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat, style = MaterialTheme.typography.labelSmall) },
                            enabled = true,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = JapaneseColor.Accent.copy(alpha = 0.2f),
                                selectedLabelColor = JapaneseColor.Accent
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountStr.toDoubleOrNull()
                    if (title.isNotEmpty() && amt != null && selectedTrip != null) onConfirm(title, amt, selectedCategory, selectedCurrency, selectedTrip!!.id)
                },
                colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary),
                modifier = Modifier.fillMaxWidth()
            ) { Text("儲存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("取消", color = Color.Gray) }
        },
        containerColor = Color.White,
        shape = RoundedCornerShape(16.dp)
    )
}

// --- CurrencyConverterDialog (垂直排列版面 + 串接即時匯率 API) ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurrencyConverterDialog(onDismiss: () -> Unit) {
    var amount by remember { mutableStateOf("100") }
    var fromCurrency by remember { mutableStateOf("TWD") }
    var toCurrency by remember { mutableStateOf("JPY") }

    // 匯率狀態 (加入即時抓取)
    var rates by remember { mutableStateOf(MockData.exchangeRates) }
    var isLive by remember { mutableStateOf(false) }

    // 抓取匯率
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            try {
                val url = URL("https://api.exchangerate-api.com/v4/latest/TWD")
                val response = url.readText()
                val jsonObject = JSONObject(response)
                val apiRates = jsonObject.getJSONObject("rates")

                val newRates = mutableMapOf<String, Double>()
                val keys = apiRates.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    newRates[key] = apiRates.getDouble(key)
                }

                // 合併 MockData 確保完整性
                MockData.exchangeRates.keys.forEach { if (!newRates.containsKey(it)) newRates[it] = MockData.exchangeRates[it]!! }

                rates = newRates
                isLive = true
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    val allCurrencies = rates.keys.toList().sorted()

    val fromRate = rates[fromCurrency] ?: 1.0
    val toRate = rates[toCurrency] ?: 1.0
    val inputAmount = amount.toDoubleOrNull() ?: 0.0
    val result = (inputAmount / fromRate) * toRate

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("幣值換算", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = JapaneseColor.Primary)
                Text(if(isLive) "(即時匯率)" else "(預設匯率)", style = MaterialTheme.typography.labelSmall, color = if(isLive) Color.Green else Color.Gray)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                // 持有貨幣選擇
                CurrencySelector("持有貨幣", fromCurrency, { fromCurrency = it }, allCurrencies = allCurrencies, quickCurrencies = MockData.favoriteCurrencies)

                // 金額輸入
                OutlinedTextField(
                    value = amount,
                    onValueChange = { if (it.all { c -> c.isDigit() || c == '.' }) amount = it },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JapaneseColor.Primary,
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White
                    )
                )

                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Divider(color = JapaneseColor.Divider)
                    Icon(
                        Icons.Filled.ArrowDownward,
                        null,
                        tint = JapaneseColor.Primary,
                        modifier = Modifier
                            .background(Color.White, CircleShape)
                            .padding(4.dp)
                            .clickable {
                                val temp = fromCurrency
                                fromCurrency = toCurrency
                                toCurrency = temp
                            }
                    )
                }

                // 目標貨幣選擇
                CurrencySelector("目標貨幣", toCurrency, { toCurrency = it }, allCurrencies = allCurrencies, quickCurrencies = MockData.favoriteCurrencies)

                // 結果顯示
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.fillMaxWidth()) {
                    Text("約等於", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    Text(
                        text = "${NumberFormat.getInstance().format(result)} $toCurrency",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = JapaneseColor.Accent,
                        textAlign = TextAlign.End
                    )
                    Text("匯率基準: 1 $fromCurrency ≈ ${String.format("%.4f", toRate/fromRate)} $toCurrency", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                }
            }
        },
        confirmButton = { Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary), modifier = Modifier.fillMaxWidth()) { Text("關閉") } },
        containerColor = Color.White,
        shape = RoundedCornerShape(16.dp)
    )
}

// --- WeatherWidget ---
@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun WeatherWidget() {
    var expanded by remember { mutableStateOf(false) }
    var selectedLocation by remember { mutableStateOf("現在位置") }
    val weather = MockData.weatherData[selectedLocation] ?: MockData.weatherData["東京"]!!
    val locations = MockData.weatherData.keys.toList().sortedBy { if (it == "現在位置") 0 else 1 }

    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFE3F2FD)), elevation = CardDefaults.cardElevation(0.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Box {
                    Row(modifier = Modifier.clickable { expanded = true }.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.LocationOn, null, tint = JapaneseColor.Primary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(selectedLocation, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = JapaneseColor.Primary)
                        Icon(Icons.Filled.ArrowDropDown, null, tint = JapaneseColor.Primary)
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        locations.forEach { location -> DropdownMenuItem(text = { Text(location) }, onClick = { selectedLocation = location; expanded = false }) }
                    }
                }
                Text("今日天氣", style = MaterialTheme.typography.labelMedium, color = JapaneseColor.Primary.copy(alpha = 0.7f))
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(weather.icon, null, modifier = Modifier.size(40.dp), tint = Color(0xFFF9A825))
                Spacer(Modifier.width(16.dp))
                Column {
                    Text("${weather.temp}°C", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = JapaneseColor.Primary)
                    Text(weather.condition, style = MaterialTheme.typography.bodyMedium, color = JapaneseColor.TextSecondary)
                }
                Spacer(Modifier.weight(1f))
                Text(weather.description, style = MaterialTheme.typography.bodySmall, color = JapaneseColor.TextSecondary)
            }
        }
    }
}

// --- PackingListDialog ---
@Composable
fun PackingListDialog(onDismiss: () -> Unit) {
    var newItemName by remember { mutableStateOf("") }
    var editingItem by remember { mutableStateOf<PackingItem?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("打包清單") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newItemName,
                        onValueChange = { newItemName = it },
                        placeholder = { Text("新增物品...") },
                        modifier = Modifier.weight(1f).height(50.dp),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = JapaneseColor.Primary,
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White
                        )
                    )
                    IconButton(onClick = { if (newItemName.isNotBlank()) { MockData.packingList.add(PackingItem(name = newItemName)); newItemName = "" } }) { Icon(Icons.Filled.Add, null, tint = JapaneseColor.Primary) }
                }
                Spacer(Modifier.height(16.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                    items(MockData.packingList) { item ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Checkbox(checked = item.isChecked, onCheckedChange = { isChecked -> val index = MockData.packingList.indexOf(item); if (index != -1) MockData.packingList[index] = item.copy(isChecked = isChecked) })
                            if (editingItem?.id == item.id) {
                                var editName by remember { mutableStateOf(item.name) }
                                OutlinedTextField(
                                    value = editName,
                                    onValueChange = { editName = it },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    keyboardActions = KeyboardActions(onDone = { val index = MockData.packingList.indexOf(item); if (index != -1) MockData.packingList[index] = item.copy(name = editName); editingItem = null }),
                                    trailingIcon = { IconButton(onClick = { val index = MockData.packingList.indexOf(item); if (index != -1) MockData.packingList[index] = item.copy(name = editName); editingItem = null }) { Icon(Icons.Filled.Check, null) } },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = Color.White,
                                        unfocusedContainerColor = Color.White
                                    )
                                )
                            } else {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        textDecoration = if (item.isChecked) TextDecoration.LineThrough else null,
                                        color = if (item.isChecked) Color.Gray else Color.Black
                                    ),
                                    modifier = Modifier.weight(1f).clickable { editingItem = item }
                                )
                                IconButton(onClick = { MockData.packingList.remove(item) }) { Icon(Icons.Outlined.Delete, null, tint = Color.Gray, modifier = Modifier.size(20.dp)) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("完成") } },
        containerColor = JapaneseColor.Surface
    )
}

@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun SimpleCalendar(yearMonth: YearMonth, onPreviousMonth: () -> Unit, onNextMonth: () -> Unit, dayContent: @Composable (LocalDate) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPreviousMonth) { Icon(Icons.Filled.ArrowBack, null) }
            Text(yearMonth.format(DateTimeFormatter.ofPattern("yyyy年 MM月")), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            IconButton(onClick = onNextMonth) { Icon(Icons.Filled.ArrowForward, null) }
        }
        Row(Modifier.fillMaxWidth()) {
            listOf("日", "一", "二", "三", "四", "五", "六").forEach { day ->
                Text(text = day, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, color = JapaneseColor.TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(Modifier.height(8.dp))
        val firstDayOfMonth = yearMonth.atDay(1)
        val daysInMonth = yearMonth.lengthOfMonth()
        val dayOfWeek = firstDayOfMonth.dayOfWeek.value % 7
        val totalCells = dayOfWeek + daysInMonth
        val rows = (totalCells + 6) / 7
        Column {
            for (row in 0 until rows) {
                Row(Modifier.fillMaxWidth()) {
                    for (col in 0..6) {
                        val dayIndex = row * 7 + col - dayOfWeek + 1
                        Box(modifier = Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                            if (dayIndex in 1..daysInMonth) { dayContent(yearMonth.atDay(dayIndex)) }
                        }
                    }
                }
            }
        }
    }
}