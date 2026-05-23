package com.fuchiang.AI_Travel

import android.graphics.Bitmap
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.KeyOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.google.android.gms.tasks.Task
import com.google.android.libraries.places.api.Places
import com.google.android.libraries.places.api.model.AutocompleteSessionToken
import com.google.android.libraries.places.api.model.Place as GooglePlace
import com.google.android.libraries.places.api.net.FetchPhotoRequest
import com.google.android.libraries.places.api.net.FetchPlaceRequest
import com.google.android.libraries.places.api.net.FindAutocompletePredictionsRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

private const val TAG = "RealPlacePhoto"

// ── 快取設定 ──────────────────────────────────────────────
// Firestore 集合（平坦索引，單次讀取即可查找）
private const val CACHE_COLLECTION = "place_photo_cache"
// Storage 根路徑（實際照片依 country/city 分層存放）
private const val STORAGE_ROOT = "place_photos"

/**
 * 將地點名稱正規化為合法的 Firestore 文件 ID / Storage 路徑片段。
 * 保留中日韓文字、英文、數字，其餘取代為底線。
 */
private fun normalize(text: String): String =
    text.trim()
        .lowercase()
        .replace(Regex("[\\s/\\\\:*?\"<>|.]+"), "_")
        .replace(Regex("_+"), "_")
        .trimEnd('_')
        .take(80)
        .ifBlank { "unknown" }

/** 從 Places API AddressComponents 萃取國家名稱（英文小寫） */
private fun extractCountry(place: GooglePlace): String {
    val components = place.addressComponents?.asList() ?: return "unknown"
    return components
        .firstOrNull { it.types.contains("country") }
        ?.name
        ?.let { normalize(it) }
        ?: "unknown"
}

/** 從 AddressComponents 萃取城市（locality 或行政區） */
private fun extractCity(place: GooglePlace, fallback: String): String {
    val components = place.addressComponents?.asList() ?: return normalize(fallback)
    val city = components.firstOrNull {
        it.types.contains("locality") ||
        it.types.contains("administrative_area_level_1") ||
        it.types.contains("administrative_area_level_2")
    }?.name
    return if (!city.isNullOrBlank()) normalize(city) else normalize(fallback)
}

// ──────────────────────────────────────────────────────────

@Composable
fun RealPlacePhoto(
    placeName: String,
    location: String,
    photoIndex: Int = 0,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var photoUrl    by remember(placeName, location) { mutableStateOf<String?>(null) }
    var photoBitmap by remember(placeName, location) { mutableStateOf<Bitmap?>(null) }
    var isLoading   by remember(placeName, location) { mutableStateOf(true) }
    val isPlacesReady = Places.isInitialized()

    LaunchedEffect(placeName, location, photoIndex) {
        if (!isPlacesReady) { isLoading = false; return@LaunchedEffect }
        isLoading   = true
        photoUrl    = null
        photoBitmap = null

        withContext(Dispatchers.IO) {
            try {
                val cacheKey = normalize(placeName)   // Firestore 文件 ID
                val db       = FirebaseFirestore.getInstance()
                val docRef   = db.collection(CACHE_COLLECTION).document(cacheKey)

                // ── 步驟 1：查詢 Firestore 快取 ──────────────────────
                val snap = docRef.get().await()
                val cachedUrl = snap.getString("url")
                if (!cachedUrl.isNullOrBlank()) {
                    Log.d(TAG, "快取命中 [$cacheKey] country=${snap.getString("country")} city=${snap.getString("city")}")
                    photoUrl  = cachedUrl
                    isLoading = false
                    return@withContext
                }

                // ── 步驟 2：Places API 搜尋 Place ID ─────────────────
                Log.d(TAG, "快取未命中，呼叫 Places API [$cacheKey]")
                val placesClient = Places.createClient(context)
                val cleanName    = placeName
                    .replace("參觀", "").replace("前往", "").replace("品嚐", "").trim()
                val query = "$cleanName $location".trim()

                val findResp = placesClient.findAutocompletePredictions(
                    FindAutocompletePredictionsRequest.builder()
                        .setSessionToken(AutocompleteSessionToken.newInstance())
                        .setQuery(query)
                        .build()
                ).await()

                if (findResp.autocompletePredictions.isEmpty()) {
                    Log.w(TAG, "找不到地點: $query")
                    isLoading = false
                    return@withContext
                }

                // ── 步驟 3：取得照片 Metadata + 地址組件 ─────────────
                val placeId = findResp.autocompletePredictions[0].placeId
                val placeResp = placesClient.fetchPlace(
                    FetchPlaceRequest.builder(
                        placeId,
                        listOf(
                            GooglePlace.Field.PHOTO_METADATAS,
                            GooglePlace.Field.ADDRESS_COMPONENTS  // 用於萃取國家/城市
                        )
                    ).build()
                ).await()

                val place        = placeResp.place
                val country      = extractCountry(place)            // e.g. "japan"
                val city         = extractCity(place, location)     // e.g. "tokyo"
                val metadataList = place.photoMetadatas

                val targetIndex   = if (!metadataList.isNullOrEmpty() && photoIndex < metadataList.size) photoIndex else 0
                val photoMetadata = metadataList?.getOrNull(targetIndex)
                    ?: run { Log.w(TAG, "無照片 Metadata: $query"); isLoading = false; return@withContext }

                // ── 步驟 4：下載 Bitmap ───────────────────────────────
                val photoResp = placesClient.fetchPhoto(
                    FetchPhotoRequest.builder(photoMetadata)
                        .setMaxWidth(800).setMaxHeight(600).build()
                ).await()
                val bitmap = photoResp.bitmap

                // 立即顯示 bitmap，不等上傳完成
                photoBitmap = bitmap
                isLoading   = false

                // ── 步驟 5：上傳至 Firebase Storage（依國家/城市分層）──
                // 路徑格式：place_photos/{country}/{city}/{place_key}.jpg
                val storagePath = "$STORAGE_ROOT/$country/$city/$cacheKey.jpg"
                val storage     = FirebaseStorage.getInstance()
                val storageRef  = storage.reference.child(storagePath)

                val baos = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, baos)
                storageRef.putBytes(baos.toByteArray()).await()
                val downloadUrl = storageRef.downloadUrl.await().toString()

                Log.d(TAG, "已上傳 $storagePath")

                // ── 步驟 6：寫入 Firestore 快取索引 ──────────────────
                docRef.set(
                    mapOf(
                        "url"         to downloadUrl,
                        "placeName"   to placeName,
                        "country"     to country,
                        "city"        to city,
                        "storagePath" to storagePath,
                        "cachedAt"    to System.currentTimeMillis()
                    )
                ).await()

                Log.d(TAG, "快取已建立 [$cacheKey] → $country/$city")
                photoUrl    = downloadUrl
                photoBitmap = null   // 釋放記憶體，改由 Coil 透過 URL 顯示

            } catch (e: Exception) {
                Log.e(TAG, "載入失敗 [$placeName]: ${e.message}")
                isLoading = false
            }
        }
    }

    Box(
        modifier = modifier.background(Color(0xFFEEEEEE)),
        contentAlignment = Alignment.Center
    ) {
        when {
            photoUrl != null -> AsyncImage(
                model              = photoUrl,
                contentDescription = placeName,
                contentScale       = ContentScale.Crop,
                modifier           = Modifier.fillMaxSize()
            )
            photoBitmap != null -> Image(
                bitmap             = photoBitmap!!.asImageBitmap(),
                contentDescription = placeName,
                contentScale       = ContentScale.Crop,
                modifier           = Modifier.fillMaxSize()
            )
            else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (!isPlacesReady) {
                    Icon(Icons.Outlined.KeyOff, null, tint = Color.Gray)
                    Text("需設定 Key", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                } else if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.Gray, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Outlined.Image, null, tint = Color.Gray)
                }
            }
        }
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
}
