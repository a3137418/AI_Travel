package com.example.gemini_travel

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.ActivityCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

// ✅ 修正後的圖片元件
@Composable
fun NetworkImageCard(
    keywords: String,
    uniqueId: String, // 新增：傳入地點 ID 或名稱來確保唯一性
    modifier: Modifier = Modifier,
    index: Int = 0
) {
    // 1. 使用關鍵字 (keywords) 讓圖片主題正確 (例如 "ramen")
    // 2. 使用 uniqueId.hashCode() 加上 index 確保每個位置的網址都完全不同，避免快取重複
    val randomSeed = uniqueId.hashCode() + index
    val url = "https://loremflickr.com/800/600/${keywords.replace(" ", ",")}?lock=$randomSeed"

    AsyncImage(
        model = ImageRequest.Builder(LocalContext.current)
            .data(url)
            .crossfade(true)
            // 這裡可以加入 memoryCachePolicy 來控制快取，但 loremflickr 建議用不同的 url 區分
            .build(),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.background(Color(0xFFEEEEEE))
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecommendationScreen(
    initialType: String = "spot",
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedFilter by remember { mutableStateOf(initialType) }
    var currentLocationName by remember { mutableStateOf("定位中...") }
    var recommendations by remember { mutableStateOf<List<Place>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var selectedPlace by remember { mutableStateOf<Place?>(null) }

    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }

    fun fetchRecommendations(location: String, type: String) {
        scope.launch {
            isLoading = true
            errorMessage = null
            recommendations = emptyList()

            val results = OpenAIHelper.recommendPlaces(location, type)

            if (results.isNotEmpty()) {
                recommendations = results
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
                                fetchRecommendations(fullLocation, selectedFilter)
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

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            getCurrentLocationAndFetch()
        } else {
            isLoading = false
            errorMessage = "需要定位權限才能推薦附近景點。"
        }
    }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        )
    }

    LaunchedEffect(selectedFilter) {
        if (currentLocationName != "定位中..." && !currentLocationName.contains("無法")) {
            fetchRecommendations(currentLocationName, selectedFilter)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("附近推薦")
                        Text(currentLocationName, style = MaterialTheme.typography.labelSmall, color = JapaneseColor.TextSecondary)
                    }
                },
                navigationIcon = { IconButton(onClick = onBackClick) { Icon(Icons.Filled.ArrowBack, "Back") } },
                actions = { IconButton(onClick = { getCurrentLocationAndFetch() }) { Icon(Icons.Filled.Refresh, null) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = JapaneseColor.Surface)
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize().background(JapaneseColor.Background)) {
            Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("spot" to "景點", "food" to "美食", "hotel" to "住宿").forEach { (key, label) ->
                    val isSelected = selectedFilter == key
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedFilter = key },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = JapaneseColor.Primary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            if (isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = JapaneseColor.Primary)
                        Spacer(Modifier.height(16.dp))
                        Text("AI 正在搜尋附近好去處...", color = JapaneseColor.TextSecondary)
                    }
                }
            } else if (errorMessage != null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(errorMessage!!, color = Color.Gray)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(recommendations) { place ->
                        PlaceItem(place, onClick = { selectedPlace = place })
                    }
                }
            }
        }
    }

    if (selectedPlace != null) {
        PlaceDetailDialog(place = selectedPlace!!, onDismiss = { selectedPlace = null })
    }
}

// --- 詳情 Dialog ---
@Composable
fun PlaceDetailDialog(place: Place, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var coordinates by remember { mutableStateOf<LatLng?>(null) }
    val cameraPositionState = rememberCameraPositionState()

    fun startNavigation() {
        val gmmIntentUri = Uri.parse("google.navigation:q=${Uri.encode(place.name + " " + place.location)}")
        val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri)
        mapIntent.setPackage("com.google.android.apps.maps")
        try {
            context.startActivity(mapIntent)
        } catch (e: Exception) {
            val webUri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(place.name)}")
            context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
        }
    }

    LaunchedEffect(place) {
        withContext(Dispatchers.IO) {
            try {
                val geocoder = Geocoder(context, Locale.getDefault())
                val query = "${place.name} ${place.location}"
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
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(0.9f).fillMaxHeight(0.9f),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = JapaneseColor.Surface)
        ) {
            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                // 1. 地圖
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
                            Marker(state = MarkerState(position = coordinates!!), title = place.name, snippet = "點擊開始導航")
                        }
                        Surface(
                            modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                            color = JapaneseColor.Primary,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("點擊地圖導航", color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                        }
                    } else {
                        Column(
                            modifier = Modifier.align(Alignment.Center).clickable { startNavigation() },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Filled.Place, null, tint = Color.Red, modifier = Modifier.size(48.dp))
                            Spacer(Modifier.height(8.dp))
                            Text("載入地圖中...", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                        Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.8f)) {
                            Icon(Icons.Default.Close, null, modifier = Modifier.padding(4.dp))
                        }
                    }
                }

                Column(modifier = Modifier.padding(20.dp)) {
                    // 2. 標題與資訊
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(place.imageEmoji, style = MaterialTheme.typography.displaySmall)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(place.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = JapaneseColor.TextPrimary)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Star, null, tint = Color(0xFFFFC107), modifier = Modifier.size(16.dp))
                                Text(" ${place.rating}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                Text(" · ${place.location}", style = MaterialTheme.typography.bodyMedium, color = JapaneseColor.TextSecondary)
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Divider(color = JapaneseColor.Divider)
                    Spacer(Modifier.height(16.dp))

                    Text("關於此處", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = JapaneseColor.Primary)
                    Spacer(Modifier.height(8.dp))
                    Text(text = place.description, style = MaterialTheme.typography.bodyLarge, color = JapaneseColor.TextPrimary, lineHeight = 26.sp)

                    Spacer(Modifier.height(24.dp))

                    // 3. 照片牆
                    Text("精選照片", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = JapaneseColor.Primary)
                    Spacer(Modifier.height(12.dp))

                    Row(modifier = Modifier.fillMaxWidth().height(160.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // 左側大圖
                        RealPlacePhoto(
                            placeName = place.name,
                            location = place.location,
                            modifier = Modifier.weight(2f).fillMaxHeight().clip(RoundedCornerShape(12.dp))
                        )

                        // 右側兩張小圖 (目前會顯示一樣的，因為 Google 通常回傳這地點最熱門的那張)
                        // 若要進階，需修改 RealPlacePhoto 支援 index
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            RealPlacePhoto(
                                placeName = place.name,
                                location = place.location,
                                modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            )
                            Box(
                                modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFFEEEEEE)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("+更多", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text("圖片來源：Google Maps", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                }
            }
        }
    }
}

@Composable
fun PlaceItem(place: Place, onClick: () -> Unit = {}) {
    Card(
        colors = CardDefaults.cardColors(containerColor = JapaneseColor.Surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // ✅ 列表圖片也加入 uniqueId
            // ✅ [修改] 使用 RealPlacePhoto
            Box(modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(8.dp))) {
                RealPlacePhoto(
                    placeName = place.name,
                    location = place.location, // 傳入地址增加搜尋準確度
                    modifier = Modifier.fillMaxSize()
                )

                // Emoji 疊在左下角
                Box(modifier = Modifier.align(Alignment.BottomStart).padding(8.dp).background(Color.White.copy(alpha = 0.8f), CircleShape).padding(4.dp)) {
                    Text(place.imageEmoji, style = MaterialTheme.typography.titleMedium)
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(place.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Star, null, tint = JapaneseColor.Accent, modifier = Modifier.size(16.dp))
                Text(place.rating.toString(), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(4.dp))
                Text("· ${place.location}", style = MaterialTheme.typography.bodySmall, color = JapaneseColor.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(4.dp))
            Text(place.description, style = MaterialTheme.typography.bodySmall, color = JapaneseColor.TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 16.sp)
        }
    }
}