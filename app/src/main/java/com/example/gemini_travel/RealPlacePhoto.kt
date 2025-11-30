package com.example.gemini_travel

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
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
import com.google.android.gms.tasks.Task // ✅ Google Task
import com.google.android.libraries.places.api.Places
import com.google.android.libraries.places.api.model.AutocompleteSessionToken
import com.google.android.libraries.places.api.model.Place as GooglePlace
import com.google.android.libraries.places.api.net.FetchPhotoRequest
import com.google.android.libraries.places.api.net.FetchPlaceRequest
import com.google.android.libraries.places.api.net.FindAutocompletePredictionsRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

@Composable
fun RealPlacePhoto(
    placeName: String,
    location: String, // 輔助搜尋，例如 "信義區"
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var photoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    // 用來避免重複請求
    val currentKey = remember { "$placeName $location" }

    LaunchedEffect(currentKey) {
        isLoading = true
        photoBitmap = null // 重置

        withContext(Dispatchers.IO) {
            try {
                // 初始化 Places Client
                val placesClient = Places.createClient(context)

                // 1. 搜尋地點 ID
                val query = "$placeName $location"
                val token = AutocompleteSessionToken.newInstance()

                val findRequest = FindAutocompletePredictionsRequest.builder()
                    .setSessionToken(token)
                    .setQuery(query)
                    .build()

                // 使用下方自定義的 await()
                val findResponse = placesClient.findAutocompletePredictions(findRequest).await()

                if (findResponse.autocompletePredictions.isNotEmpty()) {
                    val placeId = findResponse.autocompletePredictions[0].placeId

                    // 2. 獲取地點詳情 (只拿照片 Metadata)
                    val placeRequest = FetchPlaceRequest.builder(placeId, listOf(GooglePlace.Field.PHOTO_METADATAS)).build()
                    val placeResponse = placesClient.fetchPlace(placeRequest).await()
                    val photoMetadata = placeResponse.place.photoMetadatas?.firstOrNull()

                    if (photoMetadata != null) {
                        // 3. 下載真實照片
                        val photoRequest = FetchPhotoRequest.builder(photoMetadata)
                            .setMaxWidth(800)
                            .setMaxHeight(600)
                            .build()

                        val photoResponse = placesClient.fetchPhoto(photoRequest).await()
                        photoBitmap = photoResponse.bitmap
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                isLoading = false
            }
        }
    }

    // --- UI 顯示邏輯 ---
    Box(
        modifier = modifier.background(Color(0xFFEEEEEE)),
        contentAlignment = Alignment.Center
    ) {
        if (photoBitmap != null) {
            // 顯示真實照片
            Image(
                bitmap = photoBitmap!!.asImageBitmap(), // 使用 asImageBitmap
                contentDescription = placeName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // 顯示佔位符
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.Gray, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Outlined.Image, null, tint = Color.Gray)
                    Spacer(Modifier.height(4.dp))
                    Text("暫無照片", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                }
            }
        }
    }
}

// -------------------------------------------------------------
// ✅ 手動實作 await 擴充函式
// 這樣就不需要額外引入 kotlinx-coroutines-play-services 函式庫了
// -------------------------------------------------------------
suspend fun <T> Task<T>.await(): T = suspendCoroutine { continuation ->
    addOnSuccessListener { result ->
        continuation.resume(result)
    }
    addOnFailureListener { exception ->
        continuation.resumeWithException(exception)
    }
}