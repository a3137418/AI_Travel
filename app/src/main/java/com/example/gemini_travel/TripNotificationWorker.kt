package com.example.gemini_travel

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Worker
import androidx.work.WorkerParameters

class TripNotificationWorker(
    val context: Context,
    workerParams: WorkerParameters
) : Worker(context, workerParams) {

    override fun doWork(): Result {
        // 1. 從輸入資料取得行程資訊
        val tripName = inputData.getString("tripName") ?: "旅程"
        val destination = inputData.getString("destination") ?: "目的地"

        // 2. 發送通知
        showNotification(tripName, destination)

        return Result.success()
    }

    private fun showNotification(tripName: String, destination: String) {
        // 檢查權限 (Android 13+)
        if (ActivityCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return
        }

        // 點擊通知後開啟 App
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent: PendingIntent = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)

        val builder = NotificationCompat.Builder(context, "trip_channel")
            .setSmallIcon(R.drawable.ic_launcher_foreground) // 使用預設圖示，建議換成您的 App Icon
            .setContentTitle("✈️ 明天就要出發去$destination 囉！")
            .setContentText("行程「$tripName」即將開始，行李打包好了嗎？點擊查看詳細行程。")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        val notificationManager = NotificationManagerCompat.from(context)
        notificationManager.notify(System.currentTimeMillis().toInt(), builder.build())
    }
}