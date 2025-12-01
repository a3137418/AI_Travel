package com.example.gemini_travel

import android.net.Uri
import android.util.Log
import com.google.firebase.ktx.Firebase
import com.google.firebase.storage.ktx.storage
import kotlinx.coroutines.tasks.await
import java.util.UUID

object ImageUploader {
    // 確保這裡有抓到 instance
    private val storage = Firebase.storage
    private val storageRef = storage.reference

    /**
     * 上傳圖片並回傳下載網址
     */
    suspend fun uploadImage(uri: Uri): String? {
        return try {
            Log.d("ImageUploader", "開始上傳: $uri")

            // 1. 產生路徑
            val fileName = "trip_covers/${UUID.randomUUID()}.jpg"
            val imageRef = storageRef.child(fileName)

            // 2. 上傳檔案
            val uploadTask = imageRef.putFile(uri).await()
            Log.d("ImageUploader", "上傳成功，Bytes: ${uploadTask.bytesTransferred}")

            // 3. 取得下載網址
            val downloadUrl = imageRef.downloadUrl.await().toString()
            Log.d("ImageUploader", "取得網址: $downloadUrl")

            downloadUrl
        } catch (e: Exception) {
            // 🔥 重點：印出錯誤訊息
            Log.e("ImageUploader", "上傳失敗: ${e.message}")
            e.printStackTrace()
            null
        }
    }
}