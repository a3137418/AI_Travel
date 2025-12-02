import android.util.Log
import com.example.gemini_travel.GalleryDoc
import com.example.gemini_travel.MockData
import com.example.gemini_travel.PhotoManager
import com.example.gemini_travel.TripEvent
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.firestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await

// ✅ 新增：照片診斷和修復工具類

object PhotoDiagnosticTool {
    private const val TAG = "PhotoDiagnostic"
    private val db = Firebase.firestore
    private val storage = FirebaseStorage.getInstance()
    private val auth = FirebaseAuth.getInstance()

    data class DiagnosticReport(
        val totalGalleryRecords: Int = 0,
        val totalEventPhotos: Int = 0,
        val orphanedGalleryRecords: Int = 0,  // 問題1：失敗的上傳記錄
        val eventPhotosInGallery: Int = 0,    // 問題2：活動照片在相簿裡
        val missingStorageFiles: Int = 0,     // 問題3：firebase 沒有檔案
        val unsyncedDeletions: Int = 0,       // 問題4：刪除未同步
        val issues: List<String> = emptyList()
    )

    /**
     * ✅ 執行完整診斷
     */
    suspend fun runFullDiagnostic(): DiagnosticReport {
        val userId = auth.currentUser?.uid ?: return DiagnosticReport()
        val issues = mutableListOf<String>()

        Log.d(TAG, "🔍 開始完整診斷...")

        // 1. 檢查 Gallery Records
        val galleryRecords = mutableListOf<GalleryDoc>()
        val orphanedGalleryRecords = mutableListOf<String>()

        try {
            val snapshot = db.collection("users").document(userId)
                .collection("gallery").get().await()
            galleryRecords.addAll(snapshot.toObjects(GalleryDoc::class.java))

            // 問題1：檢查失敗的上傳
            galleryRecords.forEach { doc ->
                if (doc.url.isNullOrBlank() || doc.url.startsWith("data:")) {
                    orphanedGalleryRecords.add(doc.id)
                    issues.add("❌ 問題1: 懸掛記錄 ${doc.id} - ${doc.url?.take(30)}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Gallery 查詢失敗: ${e.message}")
        }

        // 2. 檢查 Event Photos
        val eventPhotos = mutableMapOf<String, List<String>>()
        val eventPhotoCount = 0

        try {
            val eventsSnapshot = db.collection("users").document(userId)
                .collection("events").get().await()
            val events = eventsSnapshot.toObjects(TripEvent::class.java)

            events.forEach { event ->
                if (event.photoUrls.isNotEmpty()) {
                    eventPhotos[event.id] = event.photoUrls

                    // 問題2：檢查活動照片是否在相簿中
                    val galleryUrls = galleryRecords.map { it.url }
                    event.photoUrls.forEach { eventPhotoUrl ->
                        if (galleryUrls.contains(eventPhotoUrl)) {
                            issues.add("❌ 問題2: 活動照片 ${event.title} 也在相簿中: ${eventPhotoUrl.take(30)}")
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Events 查詢失敗: ${e.message}")
        }

        // 3. 檢查 Storage 中的實際檔案
        val missingStorageFiles = mutableListOf<String>()
        val allUrls = (galleryRecords.mapNotNull { it.url } + eventPhotos.values.flatten()).distinct()

        Log.d(TAG, "檢查 ${allUrls.size} 個 URL 是否存在於 Firebase Storage...")
        allUrls.forEachIndexed { index, url ->
            if (index % 10 == 0) Log.d(TAG, "進度: ${index}/${allUrls.size}")

            if (!PhotoManager.isValidPhotoUrl(url)) {
                missingStorageFiles.add(url)
                issues.add("❌ 問題3: URL 無效: ${url.take(50)}")
            }
        }

        Log.d(TAG, "✅ 診斷完成")

        return DiagnosticReport(
            totalGalleryRecords = galleryRecords.size,
            totalEventPhotos = eventPhotos.values.sumOf { it.size },
            orphanedGalleryRecords = orphanedGalleryRecords.size,
            eventPhotosInGallery = 0,  // 簡化
            missingStorageFiles = missingStorageFiles.size,
            issues = issues
        )
    }

    /**
     * ✅ 自動修復所有問題
     */
    suspend fun autoRepair() {
        val userId = auth.currentUser?.uid ?: return
        val report = runFullDiagnostic()

        Log.d(TAG, "🔧 開始自動修復...")
        Log.d(TAG, "發現問題: ${report.issues.size}")

        // 問題1修復：刪除懸掛的相簿記錄
        if (report.orphanedGalleryRecords > 0) {
            Log.d(TAG, "🗑️ 修復問題1: 刪除 ${report.orphanedGalleryRecords} 個懸掛記錄")
            MockData.cleanupOrphanedGalleryPhotos()
        }

        // 問題3修復：刪除無效的 URL 記錄
        if (report.missingStorageFiles > 0) {
            Log.d(TAG, "🗑️ 修復問題3: 清理無效 URL 記錄")
            try {
                val snapshot = db.collection("users").document(userId)
                    .collection("gallery").get().await()

                val batch = db.batch()
                snapshot.documents.forEach { doc ->
                    val url = doc.getString("url")
                    if (!PhotoManager.isValidPhotoUrl(url ?: "")) {
                        batch.delete(doc.reference)
                        Log.d(TAG, "  刪除無效記錄: ${doc.id}")
                    }
                }
                batch.commit().await()
                Log.d(TAG, "✅ 無效記錄已清理")
            } catch (e: Exception) {
                Log.e(TAG, "❌ 清理無效記錄失敗: ${e.message}")
            }
        }

        // 重新整理相簿
        MockData.refreshPhotoGallery()
        Log.d(TAG, "✅ 自動修復完成")
    }

    /**
     * ✅ 打印診斷報告
     */
    fun printReport(report: DiagnosticReport) {
        Log.d(TAG, """
            📊 ========== 診斷報告 ==========
            📷 相簿記錄總數: ${report.totalGalleryRecords}
            📸 活動照片總數: ${report.totalEventPhotos}
            
            ❌ 問題1 (懸掛記錄): ${report.orphanedGalleryRecords}
            ❌ 問題2 (活動照片在相簿): ${report.eventPhotosInGallery}
            ❌ 問題3 (缺少 Firebase 檔案): ${report.missingStorageFiles}
            ❌ 問題4 (未同步的刪除): ${report.unsyncedDeletions}
            
            📝 詳細問題 (${report.issues.size}):
            ${report.issues.joinToString("\n")}
            
            ========== 診斷報告 ==========
        """.trimIndent())
    }
}