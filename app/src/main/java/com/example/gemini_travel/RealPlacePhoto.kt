package com.example.gemini_travel

import android.graphics.Bitmap
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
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
import com.google.android.gms.tasks.Task
import com.google.android.libraries.places.api.Places
import com.google.android.libraries.places.api.model.AutocompleteSessionToken
import com.google.android.libraries.places.api.model.Place as GooglePlace
import com.google.android.libraries.places.api.net.FetchPhotoRequest
import com.google.android.libraries.places.api.net.FetchPlaceRequest
import com.google.android.libraries.places.api.net.FindAutocompletePredictionsRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

@Composable
fun RealPlacePhoto(
    placeName: String,
    location: String,
    photoIndex: Int = 0, // 指定要拿第幾張
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var photoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    // ✅ 檢查 Places 是否已初始化 (代表是否有 Key)
    val isPlacesReady = Places.isInitialized()
    // 用來監聽變化
    LaunchedEffect(placeName, location, photoIndex) {
        if (!isPlacesReady) {
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        photoBitmap = null

        withContext(Dispatchers.IO) {
            try {
                if (!Places.isInitialized()) {
                    // 確保初始化
                }
                val placesClient = Places.createClient(context)

                // 1. 搜尋 Place ID
                // 簡單過濾掉常見的動詞，提高搜尋成功率
                val cleanName = placeName.replace("參觀", "").replace("前往", "").replace("品嚐", "").trim()
                val query = "$cleanName $location"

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

                    // 🔥 修正邏輯：嘗試取得指定 index 的照片，如果沒有，就拿第一張 (index 0) 當作備用
                    val targetIndex = if (!metadataList.isNullOrEmpty() && photoIndex < metadataList.size) photoIndex else 0

                    val photoMetadata = if (!metadataList.isNullOrEmpty()) metadataList[targetIndex] else null

                    if (photoMetadata != null) {
                        // 3. 下載真實照片
                        val photoRequest = FetchPhotoRequest.builder(photoMetadata)
                            .setMaxWidth(800)
                            .setMaxHeight(600)
                            .build()
                        val photoResponse = placesClient.fetchPhoto(photoRequest).await()
                        photoBitmap = photoResponse.bitmap
                    }
                } else {
                    Log.w("RealPlacePhoto", "找不到地點: $query")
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
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (!isPlacesReady) {
                    // ✅ 顯示提示：請設定 Key
                    Icon(Icons.Outlined.KeyOff, null, tint = Color.Gray)
                    Text("需設定 Key", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                }else if (isLoading) {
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