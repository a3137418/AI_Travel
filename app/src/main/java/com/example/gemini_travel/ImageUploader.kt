package com.example.gemini_travel

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import com.google.firebase.auth.ktx.auth
import com.google.firebase.ktx.Firebase
import com.google.firebase.storage.ktx.storage
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import java.io.ByteArrayOutputStream
import java.util.UUID

object ImageUploader {
    private val storage = Firebase.storage
    private val storageRef = storage.reference
    private val auth = Firebase.auth

    /**
     * 上傳單張圖片 (行程/活動用)
     */
    suspend fun uploadImage(uri: Uri): String? {
        val uid = auth.currentUser?.uid ?: return null
        return try {
            val fileName = "users/$uid/trip_photos/${UUID.randomUUID()}.jpg"
            val imageRef = storageRef.child(fileName)
            imageRef.putFile(uri).await()
            imageRef.downloadUrl.await().toString()
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * 上傳使用者頭像 (固定檔名)
     */
    suspend fun uploadUserAvatar(uri: Uri): String? {
        val uid = auth.currentUser?.uid ?: return null
        return try {
            val fileName = "users/$uid/profile/avatar.jpg"
            val imageRef = storageRef.child(fileName)
            imageRef.putFile(uri).await()
            val url = imageRef.downloadUrl.await().toString()
            "$url?t=${System.currentTimeMillis()}" // 避免快取
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * 批次上傳 (相簿用)
     */
    suspend fun uploadImages(uris: List<Uri>): List<String> = coroutineScope {
        val uid = auth.currentUser?.uid ?: return@coroutineScope emptyList()

        val uploadJobs = uris.map { uri ->
            async {
                try {
                    val fileName = "users/$uid/gallery/${UUID.randomUUID()}.jpg"
                    val imageRef = storageRef.child(fileName)
                    imageRef.putFile(uri).await()
                    imageRef.downloadUrl.await().toString()
                } catch (e: Exception) {
                    e.printStackTrace()
                    null
                }
            }
        }
        uploadJobs.awaitAll().filterNotNull()
    }

    /**
     * 上傳 Bitmap (裁切後頭像用)
     */
    suspend fun uploadAvatarBitmap(bitmap: Bitmap): String? {
        val uid = auth.currentUser?.uid ?: return null
        return try {
            val fileName = "users/$uid/profile/avatar_cropped.jpg"
            val imageRef = storageRef.child(fileName)

            val baos = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, baos)
            val data = baos.toByteArray()

            imageRef.putBytes(data).await()
            val url = imageRef.downloadUrl.await().toString()
            "$url?t=${System.currentTimeMillis()}"
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}