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
import kotlinx.coroutines.async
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

/**
 * 地點照片快取（所有使用者共用）
 *
 * 查詢順序：記憶體 → Firestore `place_photo_cache` → Google Places API（要錢）
 * 從 Google 下載過的照片會上傳到 Firebase Storage 並寫入索引，
 * 之後任何使用者查同一個地點都直接讀 Firebase，不會再呼叫 Places API。
 */
object PlacePhotoCache {
    /** 找不到照片的地點也記錄下來，30 天內不再重查（避免重複付費） */
    private const val NOT_FOUND_TTL_MS = 30L * 24 * 60 * 60 * 1000

    private val memory = java.util.concurrent.ConcurrentHashMap<String, String>()        // key → url
    private val inFlight = java.util.concurrent.ConcurrentHashMap<String, kotlinx.coroutines.Deferred<Any?>>()
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)

    /** 同名地點在不同城市要分開；第 2、3 張照片也要分開存 */
    fun cacheKey(placeName: String, location: String, photoIndex: Int): String {
        val base = if (location.isBlank()) normalize(placeName) else normalize("${placeName}_$location")
        return if (photoIndex > 0) "${base}_p$photoIndex" else base
    }

    /** 只查快取（不需要 Maps Key，遊客也能用） */
    suspend fun getCachedUrl(key: String): String? {
        memory[key]?.let { return it }
        return try {
            val snap = FirebaseFirestore.getInstance().collection(CACHE_COLLECTION).document(key).get().await()
            val url = snap.getString("url")
            if (!url.isNullOrBlank()) { memory[key] = url; url } else null
        } catch (e: Exception) {
            Log.w(TAG, "讀取快取失敗 [$key]: ${e.message}")
            null
        }
    }

    private suspend fun isKnownNotFound(key: String): Boolean = try {
        val snap = FirebaseFirestore.getInstance().collection(CACHE_COLLECTION).document(key).get().await()
        snap.getBoolean("notFound") == true &&
            System.currentTimeMillis() - (snap.getLong("cachedAt") ?: 0L) < NOT_FOUND_TTL_MS
    } catch (e: Exception) { false }

    /**
     * 取得照片：回傳 String（Firebase URL）或 Bitmap（剛從 Google 下載、上傳中）或 null。
     * 同一個 key 同時被多個畫面要求時，只會呼叫一次 Places API。
     */
    suspend fun load(
        context: android.content.Context,
        placeName: String,
        location: String,
        photoIndex: Int,
        onBitmapReady: (Bitmap) -> Unit
    ): String? {
        val key = cacheKey(placeName, location, photoIndex)
        getCachedUrl(key)?.let { return it }
        // 舊版快取只用地點名稱當 key，相容讀取一次
        if (photoIndex == 0 && location.isNotBlank()) {
            getCachedUrl(normalize(placeName))?.let { memory[key] = it; return it }
        }
        if (!Places.isInitialized()) return null           // 沒有 Maps Key 就只能讀快取
        if (isKnownNotFound(key)) return null

        val job = inFlight.getOrPut(key) {
            scope.async { fetchFromGoogleAndCache(context, key, placeName, location, photoIndex, onBitmapReady) }
        }
        return try {
            job.await() as? String
        } finally {
            inFlight.remove(key, job)
        }
    }

    private suspend fun fetchFromGoogleAndCache(
        context: android.content.Context,
        key: String,
        placeName: String,
        location: String,
        photoIndex: Int,
        onBitmapReady: (Bitmap) -> Unit
    ): String? {
        val docRef = FirebaseFirestore.getInstance().collection(CACHE_COLLECTION).document(key)
        Log.d(TAG, "快取未命中，呼叫 Places API [$key]")
        val placesClient = Places.createClient(context)
        val cleanName = placeName.replace("參觀", "").replace("前往", "").replace("品嚐", "").trim()
        val query = "$cleanName $location".trim()

        val findResp = placesClient.findAutocompletePredictions(
            FindAutocompletePredictionsRequest.builder()
                .setSessionToken(AutocompleteSessionToken.newInstance())
                .setQuery(query)
                .build()
        ).await()
        if (findResp.autocompletePredictions.isEmpty()) {
            markNotFound(docRef, placeName); return null
        }

        val placeId = findResp.autocompletePredictions[0].placeId
        val place = placesClient.fetchPlace(
            FetchPlaceRequest.builder(placeId, listOf(GooglePlace.Field.PHOTO_METADATAS, GooglePlace.Field.ADDRESS_COMPONENTS)).build()
        ).await().place

        val country = extractCountry(place)
        val city = extractCity(place, location)
        val metadataList = place.photoMetadatas ?: emptyList()
        val photoMetadata = metadataList.getOrNull(photoIndex) ?: metadataList.firstOrNull()
        if (photoMetadata == null) {
            markNotFound(docRef, placeName); return null
        }

        val bitmap = placesClient.fetchPhoto(
            FetchPhotoRequest.builder(photoMetadata).setMaxWidth(800).setMaxHeight(600).build()
        ).await().bitmap
        withContext(Dispatchers.Main) { onBitmapReady(bitmap) }   // 先顯示，不等上傳

        // 上傳到 Firebase Storage（需登入；遊客上傳失敗不影響顯示）
        return try {
            val storagePath = "$STORAGE_ROOT/$country/$city/$key.jpg"
            val storageRef = FirebaseStorage.getInstance().reference.child(storagePath)
            val bytes = ByteArrayOutputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it); it.toByteArray() }
            storageRef.putBytes(bytes).await()
            val downloadUrl = storageRef.downloadUrl.await().toString()
            docRef.set(
                mapOf(
                    "url" to downloadUrl,
                    "placeName" to placeName,
                    "location" to location,
                    "photoIndex" to photoIndex,
                    "country" to country,
                    "city" to city,
                    "storagePath" to storagePath,
                    "cachedAt" to System.currentTimeMillis()
                )
            ).await()
            memory[key] = downloadUrl
            Log.d(TAG, "快取已建立 [$key] → $storagePath")
            downloadUrl
        } catch (e: Exception) {
            Log.w(TAG, "照片上傳快取失敗（未登入或 Storage 規則限制）[$key]: ${e.message}")
            null
        }
    }

    private suspend fun markNotFound(docRef: com.google.firebase.firestore.DocumentReference, placeName: String) {
        Log.w(TAG, "找不到地點照片: $placeName")
        try {
            docRef.set(mapOf("url" to "", "notFound" to true, "placeName" to placeName, "cachedAt" to System.currentTimeMillis())).await()
        } catch (_: Exception) { }
    }
}

@Composable
fun RealPlacePhoto(
    placeName: String,
    location: String,
    photoIndex: Int = 0,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var photoUrl    by remember(placeName, location, photoIndex) { mutableStateOf<String?>(null) }
    var photoBitmap by remember(placeName, location, photoIndex) { mutableStateOf<Bitmap?>(null) }
    var isLoading   by remember(placeName, location, photoIndex) { mutableStateOf(true) }
    val isPlacesReady = Places.isInitialized()

    LaunchedEffect(placeName, location, photoIndex) {
        isLoading = true
        photoUrl = null
        photoBitmap = null
        try {
            val url = PlacePhotoCache.load(context, placeName, location, photoIndex) { bmp ->
                photoBitmap = bmp
                isLoading = false
            }
            if (url != null) {
                photoUrl = url
                photoBitmap = null   // 改由 Coil 透過 URL 顯示並快取
            }
        } catch (e: Exception) {
            Log.e(TAG, "載入失敗 [$placeName]: ${e.message}")
        } finally {
            isLoading = false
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
