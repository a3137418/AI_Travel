package com.example.gemini_travel

import android.Manifest
import android.content.pm.PackageManager
import android.location.Geocoder
import android.os.Build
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
import androidx.compose.foundation.text.KeyboardActions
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
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import kotlin.math.cos
import kotlin.math.sin
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.google.android.gms.tasks.Task
import com.google.android.libraries.places.api.Places
import com.google.android.libraries.places.api.model.AutocompleteSessionToken
import com.google.android.libraries.places.api.model.Place as GooglePlace
import com.google.android.libraries.places.api.net.FetchPhotoRequest
import com.google.android.libraries.places.api.net.FetchPlaceRequest
import com.google.android.libraries.places.api.net.FindAutocompletePredictionsRequest
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine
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

// --- 強化版 CurrencySelector ---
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
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            // Dropdown TextField
            OutlinedTextField(
                value = if (!expanded && searchText.isEmpty()) selectedCurrency else searchText,
                onValueChange = {
                    searchText = it;
                    expanded = true
                },
                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier.menuAnchor().fillMaxWidth(),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = JapaneseColor.Primary,
                    unfocusedBorderColor = JapaneseColor.Divider,
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White
                )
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
                        border = InputChipDefaults.inputChipBorder(
                            borderColor = if (currency == selectedCurrency) JapaneseColor.Primary else Color.LightGray,
                            borderWidth = 0.5.dp,
                            enabled = true,
                            selected = currency == selectedCurrency
                        ),
                        trailingIcon = {
                            Icon(
                                Icons.Default.Close,
                                null,
                                Modifier.size(14.dp).clickable { quickCurrencies.remove(currency) }
                            )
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
data class UiDailyWeather(
    val dateLabel: String,
    val weekdayLabel: String,
    val maxTemp: String,
    val minTemp: String,
    val description: String,
    val iconEmoji: String,
    val pop: Int = 0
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

// --- WeeklyWeatherCardWithCitySelector (全新設計：右上角搜尋選單) ---
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun WeeklyWeatherCardWithCitySelector() {
    val context = LocalContext.current

    // UI 顯示名稱 (例: "東京", "現在位置 (桃園市)")
    var selectedCityName by remember { mutableStateOf("現在位置") }
    // 實際經緯度 (預設桃園)
    var currentLat by remember { mutableDoubleStateOf(24.99) }
    var currentLon by remember { mutableDoubleStateOf(121.30) }

    // 選單與搜尋狀態
    var isMenuExpanded by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var searchResults by remember { mutableStateOf<List<CitySearchResult>>(emptyList()) }

    // 天氣資料狀態
    var weatherDataList by remember { mutableStateOf<List<UiDailyWeather>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var selectedDayForDetail by remember { mutableStateOf<UiDailyWeather?>(null) }

    val scope = rememberCoroutineScope()
    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }

    // 預設熱門城市
    val defaultCities = mapOf(
        "台北" to Pair(25.03, 121.56),
        "東京" to Pair(35.69, 139.69),
        "大阪" to Pair(34.69, 135.50),
        "首爾" to Pair(37.56, 126.97),
        "曼谷" to Pair(13.75, 100.50),
        "倫敦" to Pair(51.50, -0.12)
    )

    // 1. 定位功能
    fun getCurrentLocation() {
        try {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            ) {
                fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                    if (location != null) {
                        currentLat = location.latitude
                        currentLon = location.longitude

                        // 反向地理編碼
                        scope.launch(Dispatchers.IO) {
                            try {
                                val geocoder = Geocoder(context, Locale.getDefault())
                                val addresses = geocoder.getFromLocation(location.latitude, location.longitude, 1)
                                if (!addresses.isNullOrEmpty()) {
                                    val address = addresses[0]
                                    val city = address.adminArea ?: address.locality ?: "未知地點"
                                    withContext(Dispatchers.Main) {
                                        selectedCityName = "現在位置 ($city)"
                                    }
                                }
                            } catch (e: Exception) { e.printStackTrace() }
                        }
                    }
                }
            }
        } catch (e: Exception) { e.printStackTrace() }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true) {
            getCurrentLocation()
        }
    }

    // 2. 搜尋城市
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
                            newResults.add(CitySearchResult(
                                name = item.getString("name"),
                                latitude = item.getDouble("latitude"),
                                longitude = item.getDouble("longitude"),
                                country = item.optString("country", "")
                            ))
                        }
                        searchResults = newResults
                    }
                } catch (e: Exception) { e.printStackTrace() }
                finally { isSearching = false }
            }
        }
    }

    // 初始定位
    LaunchedEffect(Unit) {
        if (selectedCityName.startsWith("現在位置")) {
            permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }

    // 3. 抓取天氣
    LaunchedEffect(currentLat, currentLon) {
        isLoading = true
        withContext(Dispatchers.IO) {
            try {
                val urlStr = "https://api.open-meteo.com/v1/forecast?latitude=$currentLat&longitude=$currentLon&daily=weathercode,temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto"
                val jsonStr = URL(urlStr).readText()
                val json = JSONObject(jsonStr)
                val daily = json.getJSONObject("daily")

                val times = daily.getJSONArray("time")
                val codes = daily.getJSONArray("weathercode")
                val maxTemps = daily.getJSONArray("temperature_2m_max")
                val minTemps = daily.getJSONArray("temperature_2m_min")
                val pops = daily.optJSONArray("precipitation_probability_max")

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
                    val weekday = when {
                        date == today -> "今天"
                        else -> when(date.dayOfWeek.value) {
                            1 -> "週一"; 2 -> "週二"; 3 -> "週三"; 4 -> "週四"; 5 -> "週五"; 6 -> "週六"; 7 -> "週日"; else -> ""
                        }
                    }
                    newList.add(UiDailyWeather(date.format(displayFormatter), weekday, "$max°", "$min°", desc, emoji, pop))
                }
                weatherDataList = newList
            } catch (e: Exception) { e.printStackTrace() }
            finally { isLoading = false }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF6FF)),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // 標題 + 搜尋選單
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("一週天氣預報", style = MaterialTheme.typography.titleMedium, color = Color(0xFF1D4ED8), fontWeight = FontWeight.Bold)
                    Text("即時當地氣象 🌍", style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7280))
                }

                // 右上角：顯示目前地點 + 搜尋功能 (移除城市列表方塊，改用此選單)
                Box {
                    // 1. 點擊按鈕顯示選單
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                isMenuExpanded = true
                                searchText = "" // 重置搜尋
                            }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.LocationOn, null, tint = JapaneseColor.Primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = selectedCityName,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold, color = JapaneseColor.Primary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(Icons.Filled.ArrowDropDown, null, tint = JapaneseColor.Primary)
                    }

                    // 2. 彈出的選單 (含搜尋框)
                    DropdownMenu(
                        expanded = isMenuExpanded,
                        onDismissRequest = { isMenuExpanded = false; searchText = "" },
                        modifier = Modifier.background(Color.White).heightIn(max = 300.dp).width(240.dp)
                    ) {
                        // (A) 搜尋欄 - 在選單最上方
                        Box(Modifier.padding(8.dp)) {
                            OutlinedTextField(
                                value = searchText,
                                onValueChange = {
                                    searchText = it
                                    searchCity(it)
                                },
                                placeholder = { Text("輸入城市...", fontSize = 14.sp) },
                                leadingIcon = { Icon(Icons.Default.Search, null, modifier = Modifier.size(16.dp)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color.White,
                                    unfocusedContainerColor = Color.White
                                ),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
                            )
                        }

                        Divider()

                        // (B) 回到現在位置選項
                        DropdownMenuItem(
                            text = { Text("📍 回到現在位置", fontWeight = FontWeight.Bold) },
                            onClick = {
                                selectedCityName = "現在位置"
                                getCurrentLocation()
                                isMenuExpanded = false
                            }
                        )

                        Divider()

                        // (C) 城市列表
                        if (isSearching) {
                            DropdownMenuItem(text = { Text("搜尋中...") }, onClick = {})
                        } else if (searchResults.isNotEmpty()) {
                            searchResults.forEach { city ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(city.name, fontWeight = FontWeight.Bold)
                                            Text(city.country, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                        }
                                    },
                                    onClick = {
                                        selectedCityName = city.name
                                        currentLat = city.latitude
                                        currentLon = city.longitude
                                        searchText = ""
                                        isMenuExpanded = false
                                    }
                                )
                            }
                        } else if (searchText.isNotEmpty()) {
                            DropdownMenuItem(text = { Text("無結果", color = Color.Gray) }, onClick = {})
                        } else {
                            // 顯示預設城市 (當搜尋為空時)
                            defaultCities.forEach { (name, coords) ->
                                DropdownMenuItem(
                                    text = { Text(name) },
                                    onClick = {
                                        selectedCityName = name
                                        currentLat = coords.first
                                        currentLon = coords.second
                                        isMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 天氣列表
            if (isLoading) {
                Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), color = JapaneseColor.Primary)
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    weatherDataList.take(7).forEach { day ->
                        Column(
                            modifier = Modifier.width(44.dp).clickable { selectedDayForDetail = day },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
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

@Composable
fun WeatherDetailDialog(city: String, day: UiDailyWeather, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("關閉") } },
        title = { Text("$city ${day.dateLabel}（${day.weekdayLabel}）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(day.iconEmoji, style = MaterialTheme.typography.displayMedium)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text("溫度：${day.minTemp} ~ ${day.maxTemp}", style = MaterialTheme.typography.titleMedium, color = Color(0xFF1D4ED8), fontWeight = FontWeight.Bold)
                        Text("降雨機率：${day.pop}%", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
                    }
                }
                Divider()
                Text(day.description, style = MaterialTheme.typography.bodyLarge, color = Color(0xFF374151))
                Surface(color = Color(0xFFF3F4F6), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("💡 小提醒：實際天氣請以當地即時預報為主。", style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7280), modifier = Modifier.padding(8.dp))
                }
            }
        },
        containerColor = Color.White, shape = RoundedCornerShape(20.dp)
    )
}

// --- WeatherWidget (舊版轉接) ---
@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun WeatherWidget() {
    WeeklyWeatherCardWithCitySelector()
}

// --- PackingListDialog ---
@Composable
fun PackingListDialog(onDismiss: () -> Unit) {
    var newItemName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("打包清單") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = newItemName, onValueChange = { newItemName = it }, placeholder = { Text("新增物品...") }, modifier = Modifier.weight(1f).height(50.dp), singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = JapaneseColor.Primary, focusedContainerColor = Color.White, unfocusedContainerColor = Color.White))
                    IconButton(onClick = { if (newItemName.isNotBlank()) { MockData.packingList.add(PackingItem(name = newItemName)); newItemName = "" } }) { Icon(Icons.Filled.Add, null, tint = JapaneseColor.Primary) }
                }
                Spacer(Modifier.height(16.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                    items(MockData.packingList) { item ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Checkbox(checked = item.isChecked, onCheckedChange = { isChecked -> val index = MockData.packingList.indexOf(item); if (index != -1) MockData.packingList[index] = item.copy(isChecked = isChecked) })
                            Text(text = item.name, style = MaterialTheme.typography.bodyLarge.copy(textDecoration = if (item.isChecked) TextDecoration.LineThrough else null, color = if (item.isChecked) Color.Gray else Color.Black), modifier = Modifier.weight(1f).clickable { MockData.packingList.remove(item) })
                            IconButton(onClick = { MockData.packingList.remove(item) }) { Icon(Icons.Outlined.Delete, null, tint = Color.Gray, modifier = Modifier.size(20.dp)) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("完成") } }, containerColor = JapaneseColor.Surface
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