package com.fuchiang.AI_Travel

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.ActivityCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale



@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecommendationScreen(
    initialType: String = "spot",
    onBackClick: () -> Unit,
    onNavToAccount: () -> Unit // ✅ 新增：跳轉回調
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var selectedFilter by remember { mutableStateOf(initialType) }
    var currentLocationName by remember { mutableStateOf("定位中...") }
    var manualLocationInput by remember { mutableStateOf("") }
    var recommendations by remember { mutableStateOf<List<Place>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var userRequirements by remember { mutableStateOf("") }
    var selectedPlace by remember { mutableStateOf<Place?>(null) }

    // ✅ 新增：地圖標記狀態 (Place + LatLng)
    var mapMarkers by remember { mutableStateOf<List<Pair<Place, LatLng>>>(emptyList()) }
    val cameraPositionState = rememberCameraPositionState()

    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }


    fun geocodePlaces(places: List<Place>, region: String) {
        scope.launch(Dispatchers.IO) {
            val newMarkers = mutableListOf<Pair<Place, LatLng>>()
            val geocoder = Geocoder(context, Locale.getDefault())

            places.forEach { place ->
                try {
                    // 組合搜尋字串：地點 + 區域 (提高準確度)
                    val query = "${place.name} $region"
                    val addresses = geocoder.getFromLocationName(query, 1)
                    if (!addresses.isNullOrEmpty()) {
                        val latLng = LatLng(addresses[0].latitude, addresses[0].longitude)
                        newMarkers.add(place to latLng)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            withContext(Dispatchers.Main) {
                mapMarkers = newMarkers
                // 如果有找到座標，移動鏡頭到第一個點
                if (newMarkers.isNotEmpty()) {
                    cameraPositionState.animate(
                        CameraUpdateFactory.newLatLngZoom(newMarkers.first().second, 12f)
                    )
                }
            }
        }
    }


    fun fetchRecommendations(location: String, type: String, requirements: String) {
        val model = MockData.selectedAIModel.value
        val hasKey = if (model == "Gemini") MockData.userGeminiApiKey.value.isNotBlank() else MockData.userOpenAiApiKey.value.isNotBlank()

        if (!hasKey) {
            Toast.makeText(context, "未設定 $model API Key，請前往設定。", Toast.LENGTH_LONG).show()
            onNavToAccount()
            return
        }

        scope.launch {
            isLoading = true
            errorMessage = null
            recommendations = emptyList()
            mapMarkers = emptyList()

            val results = UnifiedAIHelper.recommendPlaces(location, type, requirements)

            if (results.isNotEmpty()) {
                recommendations = results
                // 取得結果後，開始轉換座標
                geocodePlaces(results, location)
            } else {
                errorMessage = "AI 暫時無法提供推薦，請稍後再試。"
            }
            isLoading = false
        }
    }

    @SuppressLint("MissingPermission")
    fun getCurrentLocationAndFetch() {
        isLoading = true
        errorMessage = null
        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED
        ) {
            errorMessage = "無定位權限，無法取得附近推薦。"
            isLoading = false
            return
        }

        fusedLocationClient.lastLocation.addOnSuccessListener { location ->
            if (location != null) {
                scope.launch(Dispatchers.IO) {
                    try {
                        val geocoder = Geocoder(context, Locale.getDefault())
                        val addresses = geocoder.getFromLocation(location.latitude, location.longitude, 1)
                        if (!addresses.isNullOrEmpty()) {
                            val addressObj = addresses[0]
                            val area = addressObj.subAdminArea ?: addressObj.locality ?: addressObj.adminArea ?: "未知地點"
                            val fullLocation = area
                            withContext(Dispatchers.Main) {
                                currentLocationName = fullLocation
                                fetchRecommendations(fullLocation, selectedFilter, userRequirements)
                            }
                        } else {
                            withContext(Dispatchers.Main) {
                                errorMessage = "無法辨識目前位置。"
                                isLoading = false
                            }
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                        withContext(Dispatchers.Main) {
                            errorMessage = "定位轉換失敗：${e.localizedMessage}"
                            isLoading = false
                        }
                    }
                }
            } else {
                isLoading = false
                errorMessage = "無法取得位置資訊，請確認 GPS 已開啟。"
            }
        }.addOnFailureListener {
            isLoading = false
            errorMessage = "定位失敗：${it.message}"
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
        if (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true || permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true) {
            getCurrentLocationAndFetch()
        } else {
            isLoading = false
            errorMessage = "需要定位權限才能推薦附近景點。"
        }
    }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    LaunchedEffect(selectedFilter) {
        val locationToUse = if (manualLocationInput.isNotBlank()) manualLocationInput else currentLocationName
        if (locationToUse != "定位中..." && !locationToUse.contains("無法") || manualLocationInput.isNotBlank()) {
            fetchRecommendations(locationToUse, selectedFilter, userRequirements)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("附近推薦")
                        Text(
                            if (manualLocationInput.isNotBlank()) manualLocationInput else currentLocationName,
                            style = MaterialTheme.typography.labelSmall,
                            color = JapaneseColor.TextSecondary
                        )
                    }
                },
                navigationIcon = { IconButton(onClick = onBackClick) { Icon(Icons.Filled.ArrowBack, "Back") } },
                actions = { IconButton(onClick = { manualLocationInput = ""; getCurrentLocationAndFetch() }) { Icon(Icons.Filled.Refresh, null) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = JapaneseColor.Surface)
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize().background(JapaneseColor.Background)) {
            // 搜尋欄
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                    // 第一列：地點輸入
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.LocationOn, null, tint = JapaneseColor.Primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        OutlinedTextField(
                            value = manualLocationInput,
                            onValueChange = { manualLocationInput = it },
                            placeholder = { Text("輸入地點，或點擊定位") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                focusManager.clearFocus()
                                val loc = if (manualLocationInput.isNotBlank()) manualLocationInput else currentLocationName
                                fetchRecommendations(loc, selectedFilter, userRequirements)
                            })
                        )
                        // GPS 定位按鈕
                        IconButton(onClick = { manualLocationInput = ""; getCurrentLocationAndFetch() }) {
                            Icon(Icons.Filled.MyLocation, null, tint = JapaneseColor.Primary)
                        }
                    }
                    Divider(color = Color(0xFFE5E7EB), thickness = 0.5.dp)
                    // 第二列：需求輸入
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Search, null, tint = JapaneseColor.TextSecondary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        OutlinedTextField(
                            value = userRequirements,
                            onValueChange = { userRequirements = it },
                            placeholder = { Text("輸入需求 (例: 適合親子、素食...)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                focusManager.clearFocus()
                                val loc = if (manualLocationInput.isNotBlank()) manualLocationInput else currentLocationName
                                fetchRecommendations(loc, selectedFilter, userRequirements)
                            })
                        )
                        IconButton(
                            onClick = {
                                focusManager.clearFocus()
                                val loc = if (manualLocationInput.isNotBlank()) manualLocationInput else currentLocationName
                                fetchRecommendations(loc, selectedFilter, userRequirements)
                            },
                            modifier = Modifier.background(JapaneseColor.Primary, CircleShape).size(36.dp)
                        ) {
                            Icon(Icons.Default.ArrowForward, null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            // Filter Chips
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("spot" to "景點", "food" to "美食", "hotel" to "住宿").forEach { (key, label) ->
                    val isSelected = selectedFilter == key
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedFilter = key },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = JapaneseColor.Primary, selectedLabelColor = Color.White)
                    )
                }
            }

            if (isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Column(horizontalAlignment = Alignment.CenterHorizontally) { CircularProgressIndicator(color = JapaneseColor.Primary); Spacer(Modifier.height(16.dp)); Text("AI 正在搜尋並比對真實照片...", color = JapaneseColor.TextSecondary) } }
            } else if (errorMessage != null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(errorMessage!!, color = Color.Gray) }
            } else {
                // ✅ 切割畫面：上方列表，下方地圖
                Column(Modifier.fillMaxSize()) {
                    // 上方列表 (權重 1f)
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.weight(1f) // 佔用剩餘空間
                    ) {
                        items(recommendations) { place ->
                            PlaceItem(place, locationContext = currentLocationName, onClick = { selectedPlace = place })
                        }
                    }

                    // ✅ 下方地圖預覽 (固定高度 250dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                            .border(BorderStroke(1.dp, Color.LightGray))
                    ) {
                        GoogleMap(
                            modifier = Modifier.fillMaxSize(),
                            cameraPositionState = cameraPositionState,
                            uiSettings = MapUiSettings(zoomControlsEnabled = true)
                        ) {
                            // 繪製所有推薦地點的標記
                            mapMarkers.forEach { (place, latLng) ->
                                Marker(
                                    state = MarkerState(position = latLng),
                                    title = place.name,
                                    snippet = place.type.name, // 顯示類型
                                    onClick = {
                                        selectedPlace = place // 點擊 Marker 打開詳情
                                        true
                                    }
                                )
                            }
                        }

                        // 地圖上的標籤
                        Surface(
                            modifier = Modifier.align(Alignment.TopCenter).padding(8.dp),
                            color = JapaneseColor.Primary.copy(alpha = 0.8f),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(
                                "地圖預覽 (${mapMarkers.size} 個地點)",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (selectedPlace != null) {
        PlaceDetailDialog(place = selectedPlace!!, locationContext = currentLocationName, onDismiss = { selectedPlace = null })
    }
}

// --- 詳情 Dialog ---
@Composable
fun PlaceDetailDialog(place: Place, locationContext: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var coordinates by remember { mutableStateOf<LatLng?>(null) }
    val cameraPositionState = rememberCameraPositionState()

    fun startNavigation() {
        val query = "${place.name} $locationContext"
        val gmmIntentUri = Uri.parse("google.navigation:q=${Uri.encode(query)}")
        val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri)
        mapIntent.setPackage("com.google.android.apps.maps")
        try { context.startActivity(mapIntent) }
        catch (e: Exception) { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(query)}"))) }
    }

    LaunchedEffect(place) {
        withContext(Dispatchers.IO) {
            try {
                val geocoder = Geocoder(context, Locale.getDefault())
                val query = "${place.name} $locationContext"
                val addresses = geocoder.getFromLocationName(query, 1)
                if (!addresses.isNullOrEmpty()) {
                    val latLng = LatLng(addresses[0].latitude, addresses[0].longitude)
                    withContext(Dispatchers.Main) {
                        coordinates = latLng
                        cameraPositionState.position = CameraPosition.fromLatLngZoom(latLng, 15f)
                    }
                }
            } catch (e: Exception) { e.printStackTrace() }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Card(modifier = Modifier.fillMaxWidth(0.9f).fillMaxHeight(0.9f), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = JapaneseColor.Surface)) {
            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                // 地圖
                Box(modifier = Modifier.fillMaxWidth().height(250.dp).background(Color(0xFFE3F2FD))) {
                    if (coordinates != null) {
                        GoogleMap(
                            modifier = Modifier.fillMaxSize(),
                            cameraPositionState = cameraPositionState,
                            uiSettings = MapUiSettings(zoomControlsEnabled = false, mapToolbarEnabled = false),
                            onMapClick = { startNavigation() }
                        ) {
                            Marker(state = MarkerState(position = coordinates!!), title = place.name, snippet = "點擊導航")
                        }
                        Surface(modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp), color = JapaneseColor.Primary, shape = RoundedCornerShape(8.dp)) {
                            Text("點擊地圖導航", color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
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
                        Text(place.imageEmoji, style = MaterialTheme.typography.displaySmall)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(place.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = JapaneseColor.TextPrimary)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Star, null, tint = Color(0xFFFFC107), modifier = Modifier.size(16.dp))
                                Text(" ${place.rating} · ${place.location}", style = MaterialTheme.typography.bodyMedium, color = JapaneseColor.TextSecondary)
                            }
                        }
                    }
                    Divider(modifier = Modifier.padding(vertical = 16.dp), color = JapaneseColor.Divider)
                    Text("關於此處", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = JapaneseColor.Primary)
                    Spacer(Modifier.height(8.dp))
                    Text(text = place.description, style = MaterialTheme.typography.bodyLarge, color = JapaneseColor.TextPrimary, lineHeight = 26.sp)

                    Spacer(Modifier.height(24.dp))

                    Text("照片集錦", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = JapaneseColor.Primary)
                    Spacer(Modifier.height(12.dp))

                    Row(modifier = Modifier.fillMaxWidth().height(160.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(2f).fillMaxHeight().clip(RoundedCornerShape(12.dp))) {
                            // ✅ 指定 photoIndex = 0
                            RealPlacePhoto(placeName = place.name, location = locationContext, photoIndex = 0, modifier = Modifier.fillMaxSize())
                        }
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp))) {
                                // ✅ 指定 photoIndex = 1
                                RealPlacePhoto(placeName = place.name, location = locationContext, photoIndex = 1, modifier = Modifier.fillMaxSize())
                            }
                            Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp))) {
                                // ✅ 指定 photoIndex = 2
                                RealPlacePhoto(placeName = place.name, location = locationContext, photoIndex = 2, modifier = Modifier.fillMaxSize())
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

// 列表卡片
@Composable
fun PlaceItem(place: Place, locationContext: String, onClick: () -> Unit = {}) {
    Card(
        colors = CardDefaults.cardColors(containerColor = JapaneseColor.Surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(8.dp))) {
                RealPlacePhoto(
                    placeName = place.name,
                    location = locationContext,
                    photoIndex = 0, // 列表只顯示第 1 張
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                        .background(Color.White.copy(alpha = 0.8f), CircleShape).padding(4.dp)
                ) {
                    Text(place.imageEmoji, style = MaterialTheme.typography.titleMedium)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                place.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Star,
                    null,
                    tint = JapaneseColor.Accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    place.rating.toString(),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    "· ${place.location}",
                    style = MaterialTheme.typography.bodySmall,
                    color = JapaneseColor.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                place.description,
                style = MaterialTheme.typography.bodySmall,
                color = JapaneseColor.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 16.sp
            )
        }
    }
}