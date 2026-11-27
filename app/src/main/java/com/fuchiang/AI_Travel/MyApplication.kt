package com.fuchiang.AI_Travel

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.multidex.MultiDexApplication
import com.google.firebase.FirebaseApp

class MyApplication : MultiDexApplication() {
    override fun onCreate() {
        super.onCreate()
        // Firebase 初始化
        FirebaseApp.initializeApp(this)
        // ✅ 統一 AI 入口（自動判斷 API Key 屬於哪家 AI）
        AIProviderManager.init(this)

        // ✅ 建立通知通道
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "行程提醒"
            val descriptionText = "提醒即將到來的旅遊行程"
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel("trip_channel", name, importance).apply {
                description = descriptionText
            }
            // 註冊通道
            val notificationManager: NotificationManager =
                getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }
}