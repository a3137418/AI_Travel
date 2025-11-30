package com.example.gemini_travel

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import com.google.android.gms.tasks.Task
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
    location: String,
    photoIndex: Int = 0, // 支援指定第幾張照片
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var photoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    // ⚠️ 關鍵修正：將變數直接傳入 LaunchedEffect
    // 當 placeName, location 或 photoIndex 改變時，這裡會強制重新執行
    LaunchedEffect(placeName, location, photoIndex) {
        isLoading = true
        photoBitmap = null // 🔥 修正：先清空舊圖，避免切換 Tab 時顯示錯誤的照片

        withContext(Dispatchers.IO) {
            try {
                if (!Places.isInitialized()) {
                    // 防呆：確保 Places 已初始化
                }
                val placesClient = Places.createClient(context)

                // 1. 搜尋地點 ID
                // 搜尋字串：店名 + 地區 (增加準確度)
                val query = "$placeName $location"
                val token = AutocompleteSessionToken.newInstance()
                val findRequest = FindAutocompletePredictionsRequest.builder()
                    .setSessionToken(token)
                    .setQuery(query)
                    .build()

                val findResponse = placesClient.findAutocompletePredictions(findRequest).await()

                if (findResponse.autocompletePredictions.isNotEmpty()) {
                    val placeId = findResponse.autocompletePredictions[0].placeId

                    // 2. 獲取照片 Metadata
                    val placeRequest = FetchPlaceRequest.builder(placeId, listOf(GooglePlace.Field.PHOTO_METADATAS)).build()
                    val placeResponse = placesClient.fetchPlace(placeRequest).await()

                    val metadataList = placeResponse.place.photoMetadatas

                    // 根據 index 抓取對應照片
                    val photoMetadata = if (!metadataList.isNullOrEmpty() && photoIndex < metadataList.size) {
                        metadataList[photoIndex]
                    } else {
                        null
                    }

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

    Box(
        modifier = modifier.background(Color(0xFFEEEEEE)),
        contentAlignment = Alignment.Center
    ) {
        if (photoBitmap != null) {
            Image(
                bitmap = photoBitmap!!.asImageBitmap(),
                contentDescription = placeName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // 載入中或無照片時的顯示
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.Gray, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Outlined.Image, null, tint = Color.Gray)
                }
            }
        }
    }
}

// ⚠️ 注意：如果你在 Components.kt 已經定義過 await()，請把下面這個函式刪除，避免「重複定義」錯誤。
// 如果這個檔案是獨立的且 Components.kt 沒引用它，保留著比較保險。
private suspend fun <T> Task<T>.await(): T = suspendCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
}