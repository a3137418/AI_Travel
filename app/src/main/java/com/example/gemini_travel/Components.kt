package com.example.gemini_travel

import android.Manifest
import android.content.pm.PackageManager
import android.location.Geocoder
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import kotlin.random.Random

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

// --- 強化版 CurrencySelector (支援長按設為常用) ---
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun CurrencySelector(
    label: String,
    selectedCurrency: String,
    onCurrencySelected: (String) -> Unit,
    allCurrencies: List<String>,
    quickCurrencies: MutableList<String>
) {
    var expanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    // ✅ 根據搜尋過濾幣別
    val filteredCurrencies = remember(searchQuery, allCurrencies) {
        if (searchQuery.isBlank()) {
            allCurrencies
        } else {
            allCurrencies.filter { currency ->
                currency.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    // ✅ 使用 Box + clickable 來觸發 Dialog
    Box {
        OutlinedTextField(
            value = selectedCurrency,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = {
                Icon(
                    if (expanded) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                    contentDescription = null
                )
            },
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = JapaneseColor.Primary,
                unfocusedBorderColor = Color.LightGray
            )
        )

        // ✅ 透明的可點擊層
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable { expanded = true }
        )
    }

    // ✅ Dialog
    if (expanded) {
        Dialog(
            onDismissRequest = {
                expanded = false
                searchQuery = ""
            },
            properties = DialogProperties(
                dismissOnBackPress = true,
                dismissOnClickOutside = true,
                usePlatformDefaultWidth = false
            )
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .heightIn(max = 600.dp),
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                tonalElevation = 8.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // ✅ 標題欄
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "選擇幣別",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = JapaneseColor.Primary
                        )
                        IconButton(
                            onClick = {
                                expanded = false
                                searchQuery = ""
                            }
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "關閉")
                        }
                    }

                    HorizontalDivider()

                    // ✅ 搜尋欄位
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("搜尋幣別...") },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "清除")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = JapaneseColor.Primary,
                            unfocusedBorderColor = Color.LightGray
                        )
                    )

                    // ✅ 幣別列表
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        contentPadding = PaddingValues(bottom = 8.dp)
                    ) {
                        // 常用幣別區塊
                        if (searchQuery.isBlank() && quickCurrencies.isNotEmpty()) {
                            item {
                                Text(
                                    "常用幣別 (長按移除)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.Gray,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(
                                        horizontal = 16.dp,
                                        vertical = 8.dp
                                    )
                                )
                            }

                            items(
                                items = quickCurrencies,
                                key = { it }
                            ) { currency ->
                                CurrencyItem(
                                    currency = currency,
                                    isSelected = currency == selectedCurrency,
                                    isFavorite = true,
                                    onClick = {
                                        onCurrencySelected(currency)
                                        expanded = false
                                        searchQuery = ""
                                    },
                                    onLongClick = {
                                        quickCurrencies.remove(currency)
                                    }
                                )
                            }

                            item {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                                Text(
                                    "所有幣別 (長按加入常用)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.Gray,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(
                                        horizontal = 16.dp,
                                        vertical = 8.dp
                                    )
                                )
                            }
                        }

                        // 所有幣別
                        if (filteredCurrencies.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            Icons.Default.SearchOff,
                                            contentDescription = null,
                                            tint = Color.Gray,
                                            modifier = Modifier.size(48.dp)
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            "找不到匹配的幣別",
                                            color = Color.Gray
                                        )
                                    }
                                }
                            }
                        } else {
                            items(
                                items = filteredCurrencies,
                                key = { it }
                            ) { currency ->
                                val isFavorite = quickCurrencies.contains(currency)

                                CurrencyItem(
                                    currency = currency,
                                    isSelected = currency == selectedCurrency,
                                    isFavorite = isFavorite,
                                    onClick = {
                                        onCurrencySelected(currency)
                                        expanded = false
                                        searchQuery = ""
                                    },
                                    onLongClick = {
                                        if (isFavorite) {
                                            quickCurrencies.remove(currency)
                                        } else {
                                            if (!quickCurrencies.contains(currency)) {
                                                quickCurrencies.add(0, currency)
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ✅ 獨立的幣別項目組件
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CurrencyItem(
    currency: String,
    isSelected: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .background(
                if (isSelected)
                    JapaneseColor.Primary.copy(alpha = 0.1f)
                else
                    Color.Transparent
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 星星圖標（常用）
        if (isFavorite) {
            Icon(
                Icons.Default.Star,
                contentDescription = "常用",
                tint = Color(0xFFFFA000),
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(12.dp))
        }

        // 幣別名稱
        Text(
            currency,
            style = MaterialTheme.typography.bodyLarge,
            color = if (isSelected) JapaneseColor.Primary else Color.Black,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )

        // 選中圖標
        if (isSelected) {
            Icon(
                Icons.Default.Check,
                contentDescription = "已選",
                tint = JapaneseColor.Primary,
                modifier = Modifier.size(20.dp)
            )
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

    // [修正] 存取 .value.keys
    val allCurrencies = MockData.exchangeRates.value.keys.toList().sorted()

    AlertDialog(
        // ... (內容保持不變)
        onDismissRequest = onDismiss,
        title = { Text("新增記帳", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = JapaneseColor.Primary) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {

                // 金額輸入
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { if (it.all { c -> c.isDigit() || c == '.' }) amountStr = it },
                    label = { Text("金額") },
                    textStyle = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JapaneseColor.Primary,
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White
                    )
                )

                // 幣別選擇
                CurrencySelector("幣別", selectedCurrency, { selectedCurrency = it }, allCurrencies = allCurrencies, quickCurrencies = MockData.favoriteCurrencies)

                // ... (其餘欄位保持不變) ...

                // 項目名稱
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

                // 行程選擇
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

                // 類別選擇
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
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("取消", color = Color.Gray) } },
        containerColor = Color.White,
        shape = RoundedCornerShape(16.dp)
    )
}

// --- CurrencyConverterDialog ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurrencyConverterDialog(onDismiss: () -> Unit) {
    var amount by remember { mutableStateOf("100") }
    var fromCurrency by remember { mutableStateOf("TWD") }
    var toCurrency by remember { mutableStateOf("JPY") }

    // [修正] 這裡要取 .value
    var rates by remember { mutableStateOf(MockData.exchangeRates.value) }
    var isLive by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            try {
                val url = URL("https://api.exchangerate-api.com/v4/latest/TWD")
                val response = url.readText()
                val jsonObject = JSONObject(response)
                val apiRates = jsonObject.getJSONObject("rates")
                val newRates = mutableMapOf<String, Double>()
                val keys = apiRates.keys()
                while (keys.hasNext()) { val key = keys.next(); newRates[key] = apiRates.getDouble(key) }

                // [修正] 這裡也要取 .value
                MockData.exchangeRates.value.keys.forEach { if (!newRates.containsKey(it)) newRates[it] = MockData.exchangeRates.value[it]!! }
                rates = newRates
                isLive = true
            } catch (e: Exception) { e.printStackTrace() }
        }
    }

    val allCurrencies = rates.keys.toList().sorted()
    val fromRate = rates[fromCurrency] ?: 1.0
    val toRate = rates[toCurrency] ?: 1.0
    val inputAmount = amount.toDoubleOrNull() ?: 0.0
    val result = (inputAmount / fromRate) * toRate

    // ... (Dialog UI 保持不變) ...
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
                CurrencySelector("持有貨幣", fromCurrency, { fromCurrency = it }, allCurrencies = allCurrencies, quickCurrencies = MockData.favoriteCurrencies)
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
                        modifier = Modifier.background(Color.White, CircleShape).padding(4.dp)
                    )
                }
                CurrencySelector("目標貨幣", toCurrency, { toCurrency = it }, allCurrencies = allCurrencies, quickCurrencies = MockData.favoriteCurrencies)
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

// --- Weather Data Classes ---
// ✅ [修改] 擴充天氣資料結構
data class UiDailyWeather(
    val dateLabel: String,
    val weekdayLabel: String,
    val maxTemp: String,
    val minTemp: String,
    val description: String,
    val iconEmoji: String,
    val pop: Int = 0,           // 降雨機率
    val apparentMax: String = "", // 體感高溫
    val apparentMin: String = "", // 體感低溫
    val uvIndex: Double = 0.0,    // 紫外線指數
    val windSpeed: Double = 0.0,  // 風速 km/h
    val windDirection: String = "", // 風向
    val aqi: Int = 0              // 空氣品質 (AQI)
)

data class CitySearchResult(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val country: String
)

fun decodeWmoCode(code: Int): Triple<String, String, String> {
    return when (code) {
        0 -> Triple("晴朗", "☀️", "陽光普照，適合戶外活動。")
        1, 2, 3 -> Triple("多雲", "⛅", "雲量稍多，天氣舒適。")
        45, 48 -> Triple("霧", "🌫️", "能見度較低，請注意交通安全。")
        51, 53, 55 -> Triple("毛毛雨", "🌧️", "偶有細雨，出門建議帶傘。")
        61, 63, 65 -> Triple("降雨", "🌧️", "有明顯降雨，建議安排室內行程。")
        71, 73, 75 -> Triple("降雪", "❄️", "下雪了！請注意保暖與防滑。")
        80, 81, 82 -> Triple("陣雨", "🌦️", "天氣不穩定，隨身攜帶雨具。")
        95, 96, 99 -> Triple("雷雨", "⚡", "可能會有雷擊，請避免戶外活動。")
        else -> Triple("陰天", "☁️", "天氣陰沉，氣溫適中。")
    }
}

// 風向轉換
fun getWindDirection(degrees: Int): String {
    val directions = arrayOf("北", "東北", "東", "東南", "南", "西南", "西", "西北")
    return directions[((degrees % 360) / 45)]
}

// AQI 顏色
fun getAqiColor(aqi: Int): Color {
    return when {
        aqi <= 50 -> Color(0xFF4CAF50) // 綠
        aqi <= 100 -> Color(0xFFFFC107) // 黃
        aqi <= 150 -> Color(0xFFFF9800) // 橘
        else -> Color(0xFFF44336) // 紅
    }
}

// --- WeeklyWeatherCardWithCitySelector ---
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun WeeklyWeatherCardWithCitySelector() {
    val context = LocalContext.current
    var selectedCityName by remember { mutableStateOf("現在位置") }
    var currentLat by remember { mutableDoubleStateOf(24.99) }
    var currentLon by remember { mutableDoubleStateOf(121.30) }
    var isMenuExpanded by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var searchResults by remember { mutableStateOf<List<CitySearchResult>>(emptyList()) }
    var weatherDataList by remember { mutableStateOf<List<UiDailyWeather>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var selectedDayForDetail by remember { mutableStateOf<UiDailyWeather?>(null) }
    val scope = rememberCoroutineScope()
    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }
    val defaultCities = mapOf("台北" to Pair(25.03, 121.56), "東京" to Pair(35.69, 139.69), "大阪" to Pair(34.69, 135.50), "首爾" to Pair(37.56, 126.97))

    fun getCurrentLocation() {
        try {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            ) {
                fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                    if (location != null) {
                        currentLat = location.latitude
                        currentLon = location.longitude
                        scope.launch(Dispatchers.IO) {
                            try {
                                val geocoder = Geocoder(context, Locale.getDefault())
                                val addresses = geocoder.getFromLocation(location.latitude, location.longitude, 1)
                                if (!addresses.isNullOrEmpty()) {
                                    val address = addresses[0]
                                    val city = address.adminArea ?: address.locality ?: "未知地點"
                                    withContext(Dispatchers.Main) { selectedCityName = "現在位置 ($city)" }
                                }
                            } catch (e: Exception) { e.printStackTrace() }
                        }
                    }
                }
            }
        } catch (e: Exception) { e.printStackTrace() }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
        if (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true || permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true) { getCurrentLocation() }
    }

    fun searchCity(query: String) {
        if (query.isBlank()) return
        scope.launch {
            isSearching = true
            searchResults = emptyList()
            withContext(Dispatchers.IO) {
                try {
                    val urlStr = "https://geocoding-api.open-meteo.com/v1/search?name=$query&count=5&language=zh&format=json"
                    val jsonStr = URL(urlStr).readText()
                    val json = JSONObject(jsonStr)
                    if (json.has("results")) {
                        val resultsArray = json.getJSONArray("results")
                        val newResults = mutableListOf<CitySearchResult>()
                        for (i in 0 until resultsArray.length()) {
                            val item = resultsArray.getJSONObject(i)
                            newResults.add(CitySearchResult(item.getString("name"), item.getDouble("latitude"), item.getDouble("longitude"), item.optString("country", "")))
                        }
                        searchResults = newResults
                    }
                } catch (e: Exception) { e.printStackTrace() }
                finally { isSearching = false }
            }
        }
    }

    LaunchedEffect(Unit) { if (selectedCityName.startsWith("現在位置")) permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) }

    // ✅ [修改] 同時請求 天氣預報 與 空氣品質 API
    LaunchedEffect(currentLat, currentLon) {
        isLoading = true
        withContext(Dispatchers.IO) {
            try {
                // 1. 請求天氣數據 (Forecast)
                val weatherUrl = "https://api.open-meteo.com/v1/forecast?latitude=$currentLat&longitude=$currentLon&daily=weathercode,temperature_2m_max,temperature_2m_min,precipitation_probability_max,apparent_temperature_max,apparent_temperature_min,uv_index_max,wind_speed_10m_max,wind_direction_10m_dominant&timezone=auto"
                val weatherJsonStr = URL(weatherUrl).readText()
                val weatherJson = JSONObject(weatherJsonStr)
                val daily = weatherJson.getJSONObject("daily")

                // 2. 請求 AQI 數據 (Air Quality)
                val aqiUrl = "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=$currentLat&longitude=$currentLon&hourly=us_aqi&timezone=auto"
                val aqiJsonStr = URL(aqiUrl).readText()
                val aqiJson = JSONObject(aqiJsonStr)
                val hourlyAqiArray = aqiJson.getJSONObject("hourly").getJSONArray("us_aqi")

                val times = daily.getJSONArray("time")
                val codes = daily.getJSONArray("weathercode")
                val maxTemps = daily.getJSONArray("temperature_2m_max")
                val minTemps = daily.getJSONArray("temperature_2m_min")
                val pops = daily.optJSONArray("precipitation_probability_max")

                val appMaxs = daily.optJSONArray("apparent_temperature_max")
                val appMins = daily.optJSONArray("apparent_temperature_min")
                val uvs = daily.optJSONArray("uv_index_max")
                val winds = daily.optJSONArray("wind_speed_10m_max")
                val windDirs = daily.optJSONArray("wind_direction_10m_dominant")

                val newList = mutableListOf<UiDailyWeather>()
                val dateParser = DateTimeFormatter.ofPattern("yyyy-MM-dd")
                val displayFormatter = DateTimeFormatter.ofPattern("M/d")
                val today = LocalDate.now()

                for (i in 0 until 7) {
                    if (i >= times.length()) break
                    val dateStr = times.getString(i)
                    val date = LocalDate.parse(dateStr, dateParser)
                    val code = codes.getInt(i)
                    val max = maxTemps.getDouble(i).toInt()
                    val min = minTemps.getDouble(i).toInt()
                    val pop = pops?.optInt(i, 0) ?: 0
                    val (condition, emoji, desc) = decodeWmoCode(code)

                    val appMax = appMaxs?.optDouble(i, max.toDouble())?.toInt() ?: max
                    val appMin = appMins?.optDouble(i, min.toDouble())?.toInt() ?: min
                    val uv = uvs?.optDouble(i, 0.0) ?: 0.0
                    val wind = winds?.optDouble(i, 0.0) ?: 0.0
                    val windD = windDirs?.optInt(i, 0) ?: 0

                    // 計算當天 (24小時) 的最大 AQI
                    var maxAqiForDay = 0
                    val startHour = i * 24
                    for (h in 0 until 24) {
                        val idx = startHour + h
                        if (idx < hourlyAqiArray.length() && !hourlyAqiArray.isNull(idx)) {
                            val valAqi = hourlyAqiArray.getInt(idx)
                            if (valAqi > maxAqiForDay) maxAqiForDay = valAqi
                        }
                    }

                    val weekday = when {
                        date == today -> "今天"
                        else -> when(date.dayOfWeek.value) { 1 -> "週一"; 2 -> "週二"; 3 -> "週三"; 4 -> "週四"; 5 -> "週五"; 6 -> "週六"; 7 -> "週日"; else -> "" }
                    }

                    newList.add(UiDailyWeather(
                        date.format(displayFormatter), weekday, "$max°", "$min°", desc, emoji, pop,
                        "$appMax°", "$appMin°", uv, wind, getWindDirection(windD), maxAqiForDay
                    ))
                }
                weatherDataList = newList
            } catch (e: Exception) { e.printStackTrace() }
            finally { isLoading = false }
        }
    }

    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF6FF)), elevation = CardDefaults.cardElevation(0.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("一週天氣預報", style = MaterialTheme.typography.titleMedium, color = Color(0xFF1D4ED8), fontWeight = FontWeight.Bold)
                    Text("即時當地氣象 🌍", style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7280))
                }
                Box {
                    Row(modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { isMenuExpanded = true; searchText = "" }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.LocationOn, null, tint = JapaneseColor.Primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(text = selectedCityName, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold, color = JapaneseColor.Primary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Icon(Icons.Filled.ArrowDropDown, null, tint = JapaneseColor.Primary)
                    }
                    DropdownMenu(expanded = isMenuExpanded, onDismissRequest = { isMenuExpanded = false; searchText = "" }, modifier = Modifier.background(Color.White).heightIn(max = 300.dp).width(240.dp)) {
                        Box(Modifier.padding(8.dp)) { OutlinedTextField(value = searchText, onValueChange = { searchText = it; searchCity(it) }, placeholder = { Text("輸入城市...", fontSize = 14.sp) }, leadingIcon = { Icon(Icons.Default.Search, null, modifier = Modifier.size(16.dp)) }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.White, unfocusedContainerColor = Color.White), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)) }
                        Divider()
                        DropdownMenuItem(text = { Text("📍 回到現在位置", fontWeight = FontWeight.Bold) }, onClick = { selectedCityName = "現在位置"; getCurrentLocation(); isMenuExpanded = false })
                        Divider()
                        if (isSearching) DropdownMenuItem(text = { Text("搜尋中...") }, onClick = {}) else if (searchResults.isNotEmpty()) searchResults.forEach { city -> DropdownMenuItem(text = { Column { Text(city.name, fontWeight = FontWeight.Bold); Text(city.country, style = MaterialTheme.typography.bodySmall, color = Color.Gray) } }, onClick = { selectedCityName = city.name; currentLat = city.latitude; currentLon = city.longitude; searchText = ""; isMenuExpanded = false }) } else if (searchText.isNotEmpty()) DropdownMenuItem(text = { Text("無結果", color = Color.Gray) }, onClick = {}) else defaultCities.forEach { (name, coords) -> DropdownMenuItem(text = { Text(name) }, onClick = { selectedCityName = name; currentLat = coords.first; currentLon = coords.second; isMenuExpanded = false }) }
                    }
                }
            }
            if (isLoading) Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(modifier = Modifier.size(24.dp), color = JapaneseColor.Primary) } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    weatherDataList.take(7).forEach { day ->
                        Column(modifier = Modifier.width(44.dp).clickable { selectedDayForDetail = day }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(day.weekdayLabel, style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B7280))
                            Text(day.iconEmoji, style = MaterialTheme.typography.titleMedium)
                            Text(day.maxTemp, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFF1D4ED8))
                            Text(day.minTemp, style = MaterialTheme.typography.labelSmall, color = Color(0xFF9CA3AF))
                        }
                    }
                }
            }
        }
    }

    if (selectedDayForDetail != null) {
        val simpleName = selectedCityName.split("(").first().trim()
        WeatherDetailDialog(city = simpleName, day = selectedDayForDetail!!, onDismiss = { selectedDayForDetail = null })
    }
}

// --- Weather Data Classes ---
// ✅ [修改] 詳情 Dialog (移除 AQI 相關 UI)
@Composable
fun WeatherDetailDialog(city: String, day: UiDailyWeather, onDismiss: () -> Unit) {

    fun getWeatherAdvice(day: UiDailyWeather): String {
        val advices = mutableListOf<String>()
        if (day.pop > 50) advices.add("☔ 降雨機率高，出門記得帶傘。")
        if (day.uvIndex >= 7) advices.add("🧴 紫外線強，請注意防曬。")
        // 移除 AQI 判斷
        if (day.maxTemp.replace("°","").toIntOrNull() ?: 0 > 32) advices.add("🥤 天氣炎熱，多喝水預防中暑。")
        if (day.minTemp.replace("°","").toIntOrNull() ?: 0 < 15) advices.add("🧣 氣溫較低，請做好保暖。")
        if (day.windSpeed > 30) advices.add("🍃 風勢較大，請注意安全。")
        if (advices.isEmpty()) advices.add("✨ 天氣不錯，適合出遊！")
        return advices.joinToString("\n")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("關閉") } },
        title = { Text("$city ${day.dateLabel} (${day.weekdayLabel})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                    Text(day.iconEmoji, style = MaterialTheme.typography.displayLarge)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text("${day.minTemp} - ${day.maxTemp}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Color(0xFF1D4ED8))
                        Text(day.description, style = MaterialTheme.typography.bodyLarge, color = Color.Gray)
                    }
                }
                Divider()
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        DetailItem(Icons.Outlined.Thermostat, "體感", "${day.apparentMin}°~${day.apparentMax}°")
                        DetailItem(Icons.Outlined.WaterDrop, "降雨", "${day.pop}%")
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        DetailItem(Icons.Outlined.WbSunny, "紫外線", "${day.uvIndex}")
                        DetailItem(Icons.Outlined.Air, "風速", "${day.windSpeed} km/h (${day.windDirection})")
                    }
                    // 移除 AQI Row
                }
                Surface(color = Color(0xFFFFF7ED), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Lightbulb, null, tint = Color(0xFFEA580C), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("貼心提醒", style = MaterialTheme.typography.labelMedium, color = Color(0xFFEA580C), fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(getWeatherAdvice(day), style = MaterialTheme.typography.bodySmall, color = Color(0xFF9A3412))
                    }
                }
            }
        },
        containerColor = Color.White, shape = RoundedCornerShape(24.dp)
    )
}

@Composable
fun DetailItem(icon: ImageVector, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.width(130.dp)) {
        Icon(icon, null, tint = Color.Gray, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
            Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
        }
    }
}

// --- WeatherWidget (舊版轉接) ---
@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun WeatherWidget() {
    WeeklyWeatherCardWithCitySelector()
}

// ✅ [修改] 打包清單 Dialog (整合 AI 生成 & 行程選擇)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PackingListDialog(onDismiss: () -> Unit) {
    var newItemName by remember { mutableStateOf("") }
    var isGenerating by remember { mutableStateOf(false) }

    // 行程選擇器狀態
    var expanded by remember { mutableStateOf(false) }
    var selectedTrip by remember { mutableStateOf<Trip?>(null) }

    // 如果有行程，預設選第一個
    LaunchedEffect(Unit) {
        if (MockData.trips.isNotEmpty()) {
            selectedTrip = MockData.trips.first()
        }
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("打包清單", fontWeight = FontWeight.Bold, color = JapaneseColor.Primary)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. 行程選擇 (用於 AI 生成上下文)
                if (MockData.trips.isNotEmpty()) {
                    ExposedDropdownMenuBox(
                        expanded = expanded,
                        onExpandedChange = { expanded = !expanded },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = selectedTrip?.name ?: "選擇行程 (AI 生成用)",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("目標行程") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White
                            )
                        )
                        ExposedDropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false },
                            modifier = Modifier.background(Color.White)
                        ) {
                            MockData.trips.forEach { trip ->
                                DropdownMenuItem(
                                    text = { Text(trip.name) },
                                    onClick = {
                                        selectedTrip = trip
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }
                } else {
                    Text("💡 建立行程後，可使用 AI 自動生成建議清單喔！", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                }

                // 2. AI 生成按鈕 (有選行程才顯示)
                if (selectedTrip != null) {
                    Button(
                        onClick = {
                            scope.launch {
                                isGenerating = true
                                try {
                                    val items = UnifiedAIHelper.generatePackingList(
                                        destination = selectedTrip!!.destination,
                                        days = selectedTrip!!.days,
                                        dateRange = selectedTrip!!.dateRange
                                    )
                                    if (items.isNotEmpty()) {
                                        items.forEach { MockData.addPackingItem(PackingItem(name = it)) }
                                        Toast.makeText(context, "已新增 ${items.size} 項建議", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "生成失敗，請確認 AI 設定", Toast.LENGTH_SHORT).show()
                                    }
                                } catch (e: Exception) {
                                    Toast.makeText(context, "錯誤: ${e.message}", Toast.LENGTH_SHORT).show()
                                }
                                isGenerating = false
                            }
                        },
                        enabled = !isGenerating,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Accent)
                    ) {
                        if (isGenerating) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("AI 思考中...")
                        } else {
                            Icon(Icons.Default.AutoAwesome, null)
                            Spacer(Modifier.width(8.dp))
                            Text("AI 智慧生成建議")
                        }
                    }
                }

                Divider()

                // 3. 手動新增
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
                    IconButton(onClick = {
                        if (newItemName.isNotBlank()) {
                            MockData.addPackingItem(PackingItem(name = newItemName))
                            newItemName = ""
                        }
                    }) {
                        Icon(Icons.Filled.Add, null, tint = JapaneseColor.Primary)
                    }
                }

                // 4. 清單列表
                LazyColumn(modifier = Modifier.heightIn(max = 250.dp)) {
                    items(MockData.packingList) { item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Checkbox(
                                checked = item.isChecked,
                                onCheckedChange = { isChecked ->
                                    val index = MockData.packingList.indexOf(item)
                                    if (index != -1) MockData.packingList[index] = item.copy(isChecked = isChecked)
                                    MockData.updatePackingItem(item.copy(isChecked = isChecked))
                                }
                            )
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    textDecoration = if (item.isChecked) TextDecoration.LineThrough else null,
                                    color = if (item.isChecked) Color.Gray else Color.Black
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { MockData.removePackingItem(item) }) {
                                Icon(Icons.Outlined.Delete, null, tint = Color.Gray, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                    if (MockData.packingList.isEmpty()) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                Text("清單是空的", color = Color.LightGray)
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
        Row(Modifier.fillMaxWidth()) { listOf("日", "一", "二", "三", "四", "五", "六").forEach { day -> Text(text = day, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, color = JapaneseColor.TextSecondary, style = MaterialTheme.typography.bodySmall) } }
        Spacer(Modifier.height(8.dp))
        val firstDayOfMonth = yearMonth.atDay(1); val daysInMonth = yearMonth.lengthOfMonth(); val dayOfWeek = firstDayOfMonth.dayOfWeek.value % 7; val totalCells = dayOfWeek + daysInMonth; val rows = (totalCells + 6) / 7
        Column {
            for (row in 0 until rows) {
                Row(Modifier.fillMaxWidth()) {
                    for (col in 0..6) {
                        val dayIndex = row * 7 + col - dayOfWeek + 1
                        Box(modifier = Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) { if (dayIndex in 1..daysInMonth) { dayContent(yearMonth.atDay(dayIndex)) } }
                    }
                }
            }
        }
    }
}