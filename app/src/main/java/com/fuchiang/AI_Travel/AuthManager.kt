package com.fuchiang.AI_Travel

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.activity.ComponentActivity
import com.facebook.CallbackManager
import com.facebook.FacebookCallback
import com.facebook.FacebookException
import com.facebook.login.LoginManager
import com.facebook.login.LoginResult
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FacebookAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.resume

object AuthManager {
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private var googleSignInClient: GoogleSignInClient? = null

    // Facebook Callback Manager
    val facebookCallbackManager: CallbackManager = CallbackManager.Factory.create()

    fun getCurrentUserId(): String? = auth.currentUser?.uid

    fun isUserLoggedIn(): Boolean = auth.currentUser != null

    /**
     * Email 註冊
     */
    suspend fun signUpWithEmail(email: String, password: String): Result<String> {
        return try {
            auth.createUserWithEmailAndPassword(email, password).await()
            Log.d("AuthManager", "Email 註冊成功: $email")
            Result.success("註冊成功")
        } catch (e: Exception) {
            Log.e("AuthManager", "Email 註冊失敗: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Email 登入
     */
    suspend fun signInWithEmail(email: String, password: String): Result<String> {
        return try {
            auth.signInWithEmailAndPassword(email, password).await()
            Log.d("AuthManager", "Email 登入成功: $email")
            Result.success("登入成功")
        } catch (e: Exception) {
            Log.e("AuthManager", "Email 登入失敗: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * 取得 Google 登入 Intent
     */
    fun getGoogleSignInIntent(context: Context): Intent {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(context.getString(R.string.default_web_client_id))
            .requestEmail()
            .build()

        googleSignInClient = GoogleSignIn.getClient(context, gso)
        return googleSignInClient!!.signInIntent
    }

    /**
     * 處理 Google 登入結果
     */
    suspend fun handleGoogleSignInResult(data: Intent?): Result<String> {
        return try {
            Log.d("AuthManager", "開始處理 Google 登入結果")

            if (data == null) {
                Log.e("AuthManager", "Google 登入 Intent 為空")
                return Result.failure(Exception("登入數據為空"))
            }

            // 從 Intent 中取得 GoogleSignInAccount
            val task: Task<GoogleSignInAccount> = GoogleSignIn.getSignedInAccountFromIntent(data)
            val account = task.getResult(ApiException::class.java)

            if (account == null) {
                Log.e("AuthManager", "無法取得 Google 帳號")
                return Result.failure(Exception("無法取得 Google 帳號"))
            }

            Log.d("AuthManager", "Google 帳號: ${account.email}")

            // 取得 ID Token
            val idToken = account.idToken
            if (idToken == null) {
                Log.e("AuthManager", "無法取得 ID Token")
                return Result.failure(Exception("無法取得 Google Token"))
            }

            // 使用 Google Token 登入 Firebase
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            auth.signInWithCredential(credential).await()

            Log.d("AuthManager", "Google 登入 Firebase 成功")
            Result.success("Google 登入成功")

        } catch (e: ApiException) {
            Log.e("AuthManager", "Google 登入失敗 (ApiException): ${e.statusCode} - ${e.message}")
            Result.failure(Exception("Google 登入失敗: ${e.message}"))
        } catch (e: Exception) {
            Log.e("AuthManager", "Google 登入失敗: ${e.message}")
            e.printStackTrace()
            Result.failure(e)
        }
    }

    /**
     * Facebook 登入（一次完成：先註冊回呼 → 再開啟登入畫面 → 等結果 → 登入 Firebase）
     *
     * 修正重點：
     *  1. 先 logOut() 清掉手機上殘留 / 過期的 FB token（常見「登入後沒反應」或「使用者不符」）
     *  2. 回呼一定在開啟登入畫面「之前」註冊，避免結果回來時沒人接
     *  3. 同一個 Email 已用 Google / Email 註冊過時，給明確的中文提示
     */
    suspend fun loginWithFacebook(activity: ComponentActivity): Result<String> =
        suspendCancellableCoroutine { cont ->
            val loginManager = LoginManager.getInstance()
            try { loginManager.logOut() } catch (_: Exception) { }

            loginManager.registerCallback(
                facebookCallbackManager,
                object : FacebookCallback<LoginResult> {
                    override fun onSuccess(result: LoginResult) {
                        Log.d("AuthManager", "Facebook 登入回調成功，開始登入 Firebase")
                        val credential = FacebookAuthProvider.getCredential(result.accessToken.token)
                        auth.signInWithCredential(credential)
                            .addOnSuccessListener {
                                Log.d("AuthManager", "Facebook 登入 Firebase 成功")
                                if (cont.isActive) cont.resume(Result.success("Facebook 登入成功"))
                            }
                            .addOnFailureListener { e ->
                                Log.e("AuthManager", "Facebook 登入 Firebase 失敗: ${e.javaClass.simpleName} ${e.message}")
                                val friendly = when (e) {
                                    is FirebaseAuthUserCollisionException ->
                                        "這個 Facebook 的 Email 已經用 Google 或 Email 註冊過，請改用原本的方式登入"
                                    else -> e.message ?: "Firebase 驗證失敗"
                                }
                                loginManager.logOut()
                                if (cont.isActive) cont.resume(Result.failure(Exception(friendly)))
                            }
                    }

                    override fun onCancel() {
                        Log.w("AuthManager", "使用者取消 Facebook 登入")
                        if (cont.isActive) cont.resume(Result.failure(Exception("使用者取消登入")))
                    }

                    override fun onError(error: FacebookException) {
                        Log.e("AuthManager", "Facebook 登入錯誤: ${error.message}")
                        val msg = error.message ?: "未知錯誤"
                        val friendly = when {
                            msg.contains("key hash", ignoreCase = true) ->
                                "Facebook 金鑰雜湊不符：請到 Facebook 開發者後台加入此版本的 Key Hash（$msg）"
                            msg.contains("CONNECTION_FAILURE", ignoreCase = true) -> "網路連線失敗，請稍後再試"
                            else -> msg
                        }
                        if (cont.isActive) cont.resume(Result.failure(Exception(friendly)))
                    }
                }
            )
            cont.invokeOnCancellation { loginManager.unregisterCallback(facebookCallbackManager) }

            Log.d("AuthManager", "啟動 Facebook 登入")
            loginManager.logIn(activity, facebookCallbackManager, listOf("email", "public_profile"))
        }

    /** 舊介面：保留相容 */
    fun startFacebookLogin(activity: ComponentActivity) {
        LoginManager.getInstance().logIn(activity, facebookCallbackManager, listOf("email", "public_profile"))
    }

    /**
     * 登出
     */
    fun signOut() {
        try {
            Log.d("AuthManager", "開始登出")

            // 1. Firebase 登出
            auth.signOut()

            // 2. Google 登出
            try {
                googleSignInClient?.signOut()
            } catch (e: Exception) {
                Log.e("AuthManager", "Google 登出失敗: ${e.message}")
            }

            // 3. Facebook 登出
            try {
                LoginManager.getInstance().logOut()
            } catch (e: Exception) {
                Log.e("AuthManager", "Facebook 登出失敗: ${e.message}")
            }

            // 4. 清除資料
            MockData.clearData()

            Log.d("AuthManager", "登出完成")
        } catch (e: Exception) {
            Log.e("AuthManager", "登出錯誤: ${e.message}")
        }
    }
    /**
     * 刪除帳號及所有關聯資料（符合 Google Play 政策要求）
     */
    suspend fun deleteAccount(): Result<String> {
        val userId = auth.currentUser?.uid
            ?: return Result.failure(Exception("未登入"))
        return try {
            val db = FirebaseFirestore.getInstance()
            // 刪除 Firestore 中所有使用者資料
            // 與 MockData 實際使用的集合名稱一致（原本名稱寫錯，資料不會被刪）
            val collections = listOf("trips", "tickets", "expenses", "events",
                "packing", "chat_history", "profile", "gallery")
            for (col in collections) {
                val docs = db.collection("users").document(userId)
                    .collection(col).get().await()
                for (doc in docs) doc.reference.delete().await()
            }
            db.collection("users").document(userId).delete().await()
            // 刪除公開分享的行程
            val sharedTrips = db.collection("shared_trips")
                .whereEqualTo("sharedByUid", userId).get().await()
            for (doc in sharedTrips) doc.reference.delete().await()
            // 刪除 Firebase Auth 帳號
            auth.currentUser?.delete()?.await()
            // 登出所有第三方
            googleSignInClient?.signOut()
            LoginManager.getInstance().logOut()
            MockData.clearData()
            Log.d("AuthManager", "帳號刪除完成")
            Result.success("帳號已成功刪除")
        } catch (e: Exception) {
            Log.e("AuthManager", "帳號刪除失敗: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * ✅ 發送重設密碼信件
     */
    suspend fun sendPasswordResetEmail(email: String): Result<String> {
        return try {
            auth.sendPasswordResetEmail(email).await()
            Result.success("重設密碼信件已發送至 $email")
        } catch (e: Exception) {
            Log.e("AuthManager", "重設密碼失敗: ${e.message}")
            Result.failure(e)
        }
    }
}