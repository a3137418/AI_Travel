package com.example.gemini_travel

import android.net.Uri
import android.util.Log
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await

object PhotoManager {
    private val storage = FirebaseStorage.getInstance()

    /**
     * 上傳照片到 Firebase Storage
     * @return 下載 URL，失敗返回 null
     */
    suspend fun uploadPhoto(uri: Uri, eventId: String): String? {
        return try {
            val fileName = "events/$eventId/${System.currentTimeMillis()}.jpg"
            val storageRef = storage.reference.child(fileName)

            Log.d("PhotoManager", "開始上傳: $fileName")
            storageRef.putFile(uri).await()

            val downloadUrl = storageRef.downloadUrl.await().toString()
            Log.d("PhotoManager", "上傳成功: $downloadUrl")
            downloadUrl
        } catch (e: Exception) {
            Log.e("PhotoManager", "上傳失敗: ${e.message}")
            e.printStackTrace()
            null
        }
    }

    /**
     * ✅ 從 Firebase Storage 刪除照片
     * @param photoUrl 要刪除的照片 URL
     */
    suspend fun deletePhoto(photoUrl: String): Boolean {
        return try {
            if (photoUrl.contains("firebasestorage.googleapis.com")) {
                val storageRef = storage.getReferenceFromUrl(photoUrl)
                storageRef.delete().await()
                Log.d("PhotoManager", "刪除成功: $photoUrl")
                true
            } else {
                // 非 Firebase 照片（例如 Google Maps），不需要刪除
                Log.d("PhotoManager", "略過非 Firebase 照片: $photoUrl")
                false
            }
        } catch (e: Exception) {
            Log.e("PhotoManager", "刪除失敗: ${e.message}")
            e.printStackTrace()
            false
        }
    }

    /**
     * ✅ 批量刪除照片
     */
    suspend fun deletePhotos(photoUrls: List<String>): Int {
        var deletedCount = 0
        photoUrls.forEach { url ->
            if (deletePhoto(url)) {
                deletedCount++
            }
        }
        return deletedCount
    }
}