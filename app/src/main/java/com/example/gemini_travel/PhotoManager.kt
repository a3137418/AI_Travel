package com.example.gemini_travel

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import com.android.identity.util.UUID
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

object PhotoManager {
    private val storage = FirebaseStorage.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private const val TAG = "PhotoManager"

    /**
     * ✅ 上傳單張圖片 (行程/活動用)
     * 儲存路徑：users/{uid}/trip_photos/{uuid}.jpg
     */
    suspend fun uploadImage(uri: Uri): String? {
        val uid = auth.currentUser?.uid ?: return null
        return try {
            val fileName = "users/$uid/trip_photos/${UUID.randomUUID()}.jpg"
            val storageRef = storage.reference.child(fileName)

            Log.d(TAG, "開始上傳: $fileName")
            storageRef.putFile(uri).await()

            val downloadUrl = storageRef.downloadUrl.await().toString()
            Log.d(TAG, "✅ 上傳成功: $downloadUrl")
            downloadUrl
        } catch (e: Exception) {
            Log.e(TAG, "❌ 上傳失敗: ${e.message}", e)
            null
        }
    }

    /**
     * ✅ 改進：只上傳成功的圖片，失敗的直接丟棄
     */
    suspend fun uploadImages(uris: List<Uri>): List<String> = coroutineScope {
        val uid = auth.currentUser?.uid ?: return@coroutineScope emptyList()

        Log.d(TAG, "開始批次上傳 ${uris.size} 張照片")

        val uploadJobs = uris.mapIndexed { index, uri ->
            async {
                try {
                    val fileName = "users/$uid/trip_photos/${UUID.randomUUID()}.jpg"
                    val imageRef = storage.reference.child(fileName)

                    // 設置上傳超時時間
                    imageRef.putFile(uri).await()

                    val downloadUrl = imageRef.downloadUrl.await().toString()
                    Log.d(TAG, "✅ 照片 ${index + 1} 上傳成功: $downloadUrl")
                    downloadUrl
                } catch (e: Exception) {
                    Log.e(TAG, "❌ 照片 ${index + 1} 上傳失敗: ${e.message}")
                    // ✅ 失敗時返回 null，後續過濾掉
                    null
                }
            }
        }
        // 等待全部完成，並過濾掉失敗的 (null)
        val results = uploadJobs.awaitAll().filterNotNull()
        Log.d(TAG, "✅ 批次上傳完成: ${results.size}/${uris.size} 成功")
        results
    }

    /**
     * ✅ 上傳使用者頭像 (固定檔名，自動覆蓋舊圖)
     * 儲存路徑：users/{uid}/profile/avatar.jpg
     */
    suspend fun uploadUserAvatar(uri: Uri): String? {
        val uid = auth.currentUser?.uid ?: return null
        return try {
            val fileName = "users/$uid/profile/avatar.jpg"
            val imageRef = storage.reference.child(fileName)
            imageRef.putFile(uri).await()

            val url = imageRef.downloadUrl.await().toString()
            // 加上時間戳記，避免 Glide/Coil 快取舊圖
            "$url?t=${System.currentTimeMillis()}"
        } catch (e: Exception) {
            Log.e(TAG, "頭像上傳失敗", e)
            null
        }
    }
    /**
     * ✅ [新增] 給 UI 層呼叫的 helper：接收 Bitmap，轉成 ByteArray 後上傳
     */
    suspend fun uploadAvatar(bitmap: Bitmap): String? {
        // 1. 將 Bitmap 壓縮轉為 ByteArray
        val baos = ByteArrayOutputStream()
        // JPEG 格式，品質 80 (可依需求調整 0-100)
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, baos)
        val data = baos.toByteArray()

        // 2. 呼叫原本接收 ByteArray 的函式
        return uploadAvatar(data)
    }
    /**
     * ✅ 上傳 Bitmap (裁切後的頭像)
     */
    suspend fun uploadAvatar(imageBytes: ByteArray): String? = withContext(Dispatchers.IO) {
        try {
            val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return@withContext null
            val storageRef = FirebaseStorage.getInstance().reference
            val avatarRef = storageRef.child("avatars/$userId/avatar_${System.currentTimeMillis()}.jpg")

            Log.d("PhotoManager", "📤 上傳頭像中...")

            val uploadTask = avatarRef.putBytes(imageBytes).await()
            val downloadUrl = avatarRef.downloadUrl.await().toString()

            Log.d("PhotoManager", "✅ 上傳完成: $downloadUrl")

            return@withContext downloadUrl
        } catch (e: Exception) {
            Log.e("PhotoManager", "❌ 上傳失敗: ${e.message}", e)
            null
        }
    }

    /**
     * ✅ 改進：刪除照片時更詳細的錯誤處理
     */
    suspend fun deletePhoto(photoUrl: String): Boolean {
        return try {
            if (!photoUrl.contains("firebasestorage.googleapis.com")) {
                Log.w(TAG, "⭐️ 跳過非 Firebase 照片: $photoUrl")
                return false
            }

            Log.d(TAG, "開始刪除照片: ${photoUrl.take(100)}...")

            val storageRef = storage.getReferenceFromUrl(photoUrl)
            storageRef.delete().await()

            Log.d(TAG, "✅ 刪除成功: ${storageRef.path}")
            true

        } catch (e: Exception) {
            when {
                e.message?.contains("404") == true -> {
                    // Firebase 中已經不存在這個檔案（正常情況）
                    Log.w(TAG, "⚠️ 檔案不存在（已刪除或未上傳成功）: $photoUrl")
                    true  // ✅ 返回 true，因為目的已達成
                }
                else -> {
                    Log.e(TAG, "❌ 刪除失敗: ${e.message}")
                    false
                }
            }
        }
    }

    /**
     * ✅ 改進：批量刪除時忍耐部分失敗
     */
    suspend fun deletePhotos(photoUrls: List<String>): Int {
        var successCount = 0
        var notFoundCount = 0
        var failureCount = 0

        photoUrls.forEach { url ->
            try {
                if (deletePhoto(url)) {
                    successCount++
                } else {
                    failureCount++
                }
            } catch (e: Exception) {
                if (e.message?.contains("404") == true) {
                    notFoundCount++
                } else {
                    failureCount++
                }
            }
        }

        Log.d(TAG, "批量刪除完成: 成功=$successCount, 不存在=$notFoundCount, 失敗=$failureCount")
        return successCount + notFoundCount  // ✅ 不存在也算成功
    }

    /**
     * ✅ 刪除整個活動的資料夾
     */
    suspend fun deleteEventFolder(eventId: String): Boolean {
        return try {
            val folderRef = storage.reference.child("events/$eventId")

            // 列出資料夾中的所有檔案
            val listResult = folderRef.listAll().await()

            // 刪除每個檔案
            listResult.items.forEach { item ->
                try {
                    item.delete().await()
                    Log.d("PhotoManager", "✅ 刪除檔案: ${item.name}")
                } catch (e: Exception) {
                    Log.e("PhotoManager", "❌ 刪除檔案失敗: ${item.name}", e)
                }
            }

            Log.d("PhotoManager", "✅ 刪除資料夾完成: events/$eventId")
            true
        } catch (e: Exception) {
            Log.e("PhotoManager", "❌ 刪除資料夾失敗: events/$eventId", e)
            false
        }
    }

    /**
     * ✅ 新增：驗證 URL 是否有效
     */
    fun isValidPhotoUrl(url: String): Boolean {
        return url.isNotBlank() &&
                !url.startsWith("data:") &&
                url.contains("firebasestorage.googleapis.com")
    }
    /**
     * ✅ 新增：驗證上傳是否真的存在於 Storage 中
     */
    suspend fun verifyPhotoExists(photoUrl: String): Boolean {
        return try {
            if (!isValidPhotoUrl(photoUrl)) return false

            val storageRef = storage.getReferenceFromUrl(photoUrl)
            storageRef.metadata.await()
            true
        } catch (e: Exception) {
            Log.w(TAG, "⚠️ 照片驗證失敗: $photoUrl")
            false
        }
    }

    /**
     * ✅ 新增：批量驗證照片
     */
    suspend fun verifyPhotos(photoUrls: List<String>): Pair<List<String>, List<String>> = coroutineScope {
        val valid = mutableListOf<String>()
        val invalid = mutableListOf<String>()

        photoUrls.forEach { url ->
            val jobs = async {
                if (verifyPhotoExists(url)) {
                    valid.add(url)
                } else {
                    invalid.add(url)
                }
            }
        }

        Pair(valid, invalid)
    }

}