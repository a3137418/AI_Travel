package com.example.gemini_travel

import android.net.Uri
import com.google.firebase.ktx.Firebase
import com.google.firebase.storage.ktx.storage
import kotlinx.coroutines.tasks.await
import java.util.UUID

object ImageUploader {
    private val storageRef = Firebase.storage.reference

    /**
     * 上傳圖片並回傳下載網址
     */
    suspend fun uploadImage(uri: Uri): String? {
        return try {
            // 產生唯一檔名
            val fileName = "trip_covers/${UUID.randomUUID()}.jpg"
            val imageRef = storageRef.child(fileName)

            // 上傳
            imageRef.putFile(uri).await()

            // 取得下載網址
            imageRef.downloadUrl.await().toString()
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}