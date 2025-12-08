package com.example.gemini_travel

import android.content.Context
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

object NotificationScheduler {

    /**
     * 排程行程提醒：在出發前一天早上 09:00 發送
     */
    fun scheduleTripNotification(context: Context, trip: Trip) {
        // 1. 解析日期 (格式: 2025/04/01)
        val formatter = DateTimeFormatter.ofPattern("yyyy/MM/dd")
        val startDateStr = trip.dateRange.split(" - ")[0].replace(" 起", "").trim()

        try {
            val startDate = LocalDate.parse(startDateStr, formatter)

            // 2. 設定觸發時間：出發前一天 (minusDays 1) 的早上 9:00
            val triggerDateTime = LocalDateTime.of(startDate.minusDays(1), LocalTime.of(9, 0))

            // 3. 計算現在到觸發時間的秒數差 (Delay)
            val now = LocalDateTime.now()
            val delaySeconds = java.time.Duration.between(now, triggerDateTime).seconds

            // 如果時間已經過了，就不排程
            if (delaySeconds <= 0) return

            // 4. 準備資料
            val data = Data.Builder()
                .putString("tripName", trip.name)
                .putString("destination", trip.destination)
                .build()

            // 5. 建立請求 (設定 Tag 為 tripId，方便之後取消)
            val workRequest = OneTimeWorkRequestBuilder<TripNotificationWorker>()
                .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
                .setInputData(data)
                .addTag(trip.id) // 關鍵：綁定 ID
                .build()

            // 6. 送出排程
            WorkManager.getInstance(context).enqueue(workRequest)

        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * 取消某個行程的提醒 (當行程被刪除時)
     */
    fun cancelTripNotification(context: Context, tripId: String) {
        WorkManager.getInstance(context).cancelAllWorkByTag(tripId)
    }
}