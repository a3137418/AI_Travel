package com.fuchiang.AI_Travel

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

// --- 隱私權政策內容 ---
private const val PRIVACY_POLICY_TEXT = """
AI_Travel 隱私權政策
生效日期：2026年03月30日

歡迎使用 AI_Travel:智慧旅遊規劃助手（以下簡稱「本應用程式」）。本應用程式由 [您的開發者名稱/公司名稱]（以下簡稱「我們」）開發與營運。我們非常重視您的隱私權，本隱私權政策旨在說明我們如何收集、使用、儲存及保護您的個人資訊。

1. 我們收集的資訊
為了提供完整的旅遊規劃與記錄服務，我們可能會收集或要求存取以下類型的資訊：

1.1 帳號資訊
當您使用 Google 或 Facebook 登入，或透過 Email 註冊時，我們會收集您的：

姓名（或暱稱）

電子郵件地址

個人頭像（Profile Picture）

1.2 使用者內容
我們會在 Firebase 雲端資料庫中儲存您在使用本應用程式時產生的資料，以便進行跨裝置同步：

旅遊行程規劃（地點、日期、預算）

每日活動詳情

旅遊記帳紀錄

與 AI 旅遊顧問的對話紀錄

打包清單項目

1.3 裝置權限與感測器數據
為了提供特定功能，我們需要您授權以下權限：

位置資訊 (Location)：用於「景點推薦」與「天氣查詢」功能，以提供您所在位置附近的資訊。

麥克風 (Microphone)：用於「翻譯助手」的語音輸入功能。語音資料僅用於即時辨識，不會被永久儲存。

相機與相簿 (Camera & Gallery)：用於上傳個人頭像、行程封面或活動照片。

網際網路 (Internet)：用於連線至雲端伺服器、AI 模型與地圖服務。

1.4 API 金鑰 (API Keys)
若您在設定中輸入了自己的 Google Gemini API Key 或 OpenAI API Key：

這些金鑰 僅儲存於您的裝置內部儲存空間 (SharedPreferences)。

我們 絕不會 將您的私有金鑰上傳至我們的伺服器，或分享給任何第三方。

金鑰僅用於您的裝置直接向 AI 服務供應商發送請求。

2. 資訊的使用方式
我們收集的資訊將用於以下用途：

帳號驗證：確認您的身分並同步您的雲端資料。

提供核心功能：生成 AI 行程、顯示地圖、計算匯率、儲存照片等。

AI 服務互動：將您的旅遊需求文字發送至 AI 模型（Google Gemini 或 OpenAI）以獲取回應。

3. 第三方服務與資料分享
本應用程式整合了以下第三方服務，這些服務可能會依據其隱私權政策處理您的資料：

Google Firebase：用於身分驗證 (Auth)、資料庫 (Firestore) 與檔案儲存 (Storage)。

Google Maps Platform：用於顯示地圖、地點搜尋與導航。

Google Gemini AI：用於生成行程與對話。

OpenAI：若您選擇使用 GPT 模型，資料將傳送至 OpenAI 進行處理。

Facebook SDK：用於 Facebook 帳號登入。

除上述服務運作所需外，我們不會將您的個人資訊出售、出租或分享給其他第三方。

4. 資料安全與刪除
4.1 資料保護
我們使用業界標準的加密技術（如 HTTPS）傳輸資料，並透過 Firebase 安全規則 (Security Rules) 確保只有您本人可以存取、修改或刪除您的個人資料與照片。

4.2 資料刪除
您擁有對自己資料的完全控制權：

您可以在應用程式內隨時 刪除行程、照片或聊天紀錄，系統將同步從雲端伺服器中永久移除這些檔案。

若您希望刪除整個帳號及其所有關聯資料，可在應用程式「帳號」頁面底部點選「刪除帳號」，系統將永久移除您的所有資料。您也可以透過下方聯絡方式與我們聯繫申請刪除。

5. 兒童隱私
本應用程式不適用於未滿 13 歲的兒童。我們不會故意收集兒童的個人資訊。

6. 隱私權政策的修訂
我們可能會不時更新本隱私權政策。建議您定期查看本頁面以獲取最新資訊。任何變更在發布後即刻生效。

7. 聯絡我們
如果您對本隱私權政策有任何疑問或建議，請透過以下方式聯絡我們：

開發者 Email：a3137418@gmail.com
"""

@Composable
fun AccountScreen() {
    val scope = rememberCoroutineScope()
    var isLoggedIn by remember { mutableStateOf(AuthManager.isUserLoggedIn()) }

    DisposableEffect(Unit) {
        val listener = com.google.firebase.auth.FirebaseAuth.AuthStateListener { auth ->
            val hasUser = auth.currentUser != null
            isLoggedIn = hasUser
            if (hasUser) {
                MockData.initialize()

                // ✅ 在背景執行清理，不在 Composable 中
                scope.launch {
                    MockData.cleanupOrphanedGalleryPhotos()
                }
            } else {
                MockData.clearData()
            }
        }
        com.google.firebase.auth.FirebaseAuth.getInstance().addAuthStateListener(listener)
        onDispose { com.google.firebase.auth.FirebaseAuth.getInstance().removeAuthStateListener(listener) }
    }

    if (isLoggedIn) {
        LoggedInProfileScreen(onLogout = { AuthManager.signOut() })
    } else {
        LoginScreen(onLoginSuccess = {})
    }
}

@SuppressLint("ContextCastToActivity")
@Composable
fun LoginScreen(onLoginSuccess: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalContext.current as? androidx.activity.ComponentActivity
    val scope = rememberCoroutineScope()

    var isRegisterMode by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    // ✅ 新增：控制忘記密碼 Dialog 的狀態
    var showForgotPasswordDialog by remember { mutableStateOf(false) }
    var showPrivacyPolicyDialog by remember { mutableStateOf(false) }

    // Google Login
    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result: ActivityResult ->
        Log.d("GoogleLogin", "Result Code: ${result.resultCode}, Data: ${result.data}")

        if (result.resultCode == Activity.RESULT_OK) {
            scope.launch {
                isLoading = true
                val loginResult = AuthManager.handleGoogleSignInResult(result.data)
                isLoading = false

                if (loginResult.isSuccess) {
                    Log.d("GoogleLogin", "Google 登入成功")
                    Toast.makeText(context, "Google 登入成功", Toast.LENGTH_SHORT).show()
                    onLoginSuccess()
                } else {
                    Log.e(
                        "GoogleLogin",
                        "Google 登入失敗: ${loginResult.exceptionOrNull()?.message}"
                    )
                    Toast.makeText(
                        context,
                        "Google 登入失敗: ${loginResult.exceptionOrNull()?.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        } else {
            Log.w("GoogleLogin", "使用者取消或失敗. Code: ${result.resultCode}")
        }
    }
    // ✅ 新增：忘記密碼 Dialog
    if (showForgotPasswordDialog) {
        var resetEmail by remember { mutableStateOf(email) } // 預帶入目前輸入的 Email

        AlertDialog(
            onDismissRequest = { showForgotPasswordDialog = false },
            title = { Text("重設密碼") },
            text = {
                Column {
                    Text("請輸入您的註冊 Email，我們將寄送重設密碼連結給您。", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(
                        value = resetEmail,
                        onValueChange = { resetEmail = it },
                        label = { Text("Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (resetEmail.isNotBlank()) {
                            scope.launch {
                                val result = AuthManager.sendPasswordResetEmail(resetEmail)
                                if (result.isSuccess) {
                                    Toast.makeText(context, "信件已發送，請檢查您的信箱", Toast.LENGTH_LONG).show()
                                    showForgotPasswordDialog = false
                                } else {
                                    Toast.makeText(context, "發送失敗: ${result.exceptionOrNull()?.message}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        } else {
                            Toast.makeText(context, "請輸入 Email", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) { Text("發送") }
            },
            dismissButton = {
                TextButton(onClick = { showForgotPasswordDialog = false }) { Text("取消", color = Color.Gray) }
            },
            containerColor = Color.White
        )
    }

    // 簡單驗證
    fun validate(): Boolean {
        var ok = true
        emailError = null
        passwordError = null

        if (email.isBlank()) {
            emailError = "請輸入 Email"
            ok = false
        } else if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailError = "Email 格式不正確"
            ok = false
        }

        if (password.length < 6) {
            passwordError = "密碼至少 6 碼"
            ok = false
        }
        return ok
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 上方背景
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .clip(RoundedCornerShape(bottomStart = 40.dp, bottomEnd = 40.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(JapaneseColor.Primary, Color(0xFF3F51B5))
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(40.dp))

            // App Logo & 標題
            Icon(
                Icons.Filled.TravelExplore,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(80.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "AI_Travel",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = "您的 AI 專屬旅遊管家",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f)
            )

            Spacer(Modifier.height(40.dp))

            // 主卡片
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {

                    // 標題 + 切換登入/註冊
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (isRegisterMode) "建立新帳號" else "歡迎回來",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = JapaneseColor.TextPrimary
                            )
                            Text(
                                text = if (isRegisterMode) "註冊後即可同步行程與設定" else "請先登入以同步您的旅程",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Gray
                            )
                        }

                        TextButton(
                            onClick = { isRegisterMode = !isRegisterMode },
                            enabled = !isLoading
                        ) {
                            Text(
                                text = if (isRegisterMode) "已有帳號？登入" else "還沒有帳號？註冊",
                                style = MaterialTheme.typography.labelMedium,
                                color = JapaneseColor.Primary
                            )
                        }
                    }

                    // Email
                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            if (emailError != null) emailError = null
                        },
                        label = { Text("Email") },
                        leadingIcon = { Icon(Icons.Outlined.Email, null) },
                        isError = emailError != null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        )
                    )
                    if (emailError != null) {
                        Text(
                            text = emailError!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier
                                .align(Alignment.Start)
                                .padding(start = 4.dp)
                        )
                    }

                    // Password
                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            if (passwordError != null) passwordError = null
                        },
                        label = { Text("密碼") },
                        leadingIcon = { Icon(Icons.Outlined.Lock, null) },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible)
                                        Icons.Default.VisibilityOff
                                    else
                                        Icons.Default.Visibility,
                                    contentDescription = null
                                )
                            }
                        },
                        isError = passwordError != null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        visualTransformation = if (passwordVisible)
                            VisualTransformation.None
                        else
                            PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        )
                    )
                    if (passwordError != null) {
                        Text(
                            text = passwordError!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier
                                .align(Alignment.Start)
                                .padding(start = 4.dp)
                        )
                    }
                    // ✅ 新增：忘記密碼按鈕 (放在密碼框下方，靠右)
                    if (!isRegisterMode) {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                            TextButton(
                                onClick = { showForgotPasswordDialog = true },
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text("忘記密碼？", color = JapaneseColor.TextSecondary, fontSize = 12.sp)
                            }
                        }
                    } else {
                        Spacer(Modifier.height(8.dp))
                    }
                    Spacer(Modifier.height(8.dp))

                    // Email 登入/註冊按鈕
                    Button(
                        onClick = {
                            if (!validate()) return@Button

                            scope.launch {
                                isLoading = true
                                val result = if (isRegisterMode) {
                                    AuthManager.signUpWithEmail(email, password)
                                } else {
                                    AuthManager.signInWithEmail(email, password)
                                }
                                isLoading = false

                                if (result.isSuccess) {
                                    onLoginSuccess()
                                } else {
                                    Toast.makeText(
                                        context,
                                        "失敗: ${result.exceptionOrNull()?.message}",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        enabled = !isLoading
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text(
                                text = if (isRegisterMode) "註冊並登入" else "以 Email 登入",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // 分隔線
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f))
                        Text(
                            " 或使用第三方登入 ",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f))
                    }

                    // Google Login
                    OutlinedButton(
                        onClick = {
                            if (activity != null && !isLoading) {
                                val signInIntent = AuthManager.getGoogleSignInIntent(activity)
                                googleSignInLauncher.launch(signInIntent)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFF4285F4)),
                        enabled = !isLoading
                    ) {
                        Icon(
                            painter = androidx.compose.ui.res.painterResource(id = R.drawable.ic_google_logo),
                            contentDescription = "Google Login",
                            tint = Color.Unspecified,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "使用 Google 帳號登入",
                            color = Color.Black,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Facebook Login
                    OutlinedButton(
                        onClick = {
                            if (activity != null && !isLoading) {
                                scope.launch {
                                    isLoading = true
                                    val loginJob =
                                        async { AuthManager.handleFacebookLoginResult() }
                                    AuthManager.startFacebookLogin(activity)
                                    val result = loginJob.await()
                                    isLoading = false

                                    if (result.isSuccess) {
                                        onLoginSuccess()
                                    } else {
                                        val msg = result.exceptionOrNull()?.message ?: "未知錯誤"
                                        if (msg != "使用者取消登入") {
                                            Toast.makeText(
                                                context,
                                                "FB 登入失敗: $msg",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFF1877F2)),
                        enabled = !isLoading
                    ) {
                        Icon(
                            painter = androidx.compose.ui.res.painterResource(id = R.drawable.ic_facebook_logo),
                            contentDescription = "Facebook Login",
                            tint = Color.Unspecified,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "使用 Facebook 帳號登入",
                            color = Color(0xFF1877F2),
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // 隱私權政策連結
                    TextButton(
                        onClick = { showPrivacyPolicyDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "查看隱私權政策",
                            color = Color.Gray,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            if (showPrivacyPolicyDialog) {
                PrivacyPolicyDialog(onDismiss = { showPrivacyPolicyDialog = false })
            }

            Spacer(Modifier.height(32.dp))
        }

        // 全畫面 loading 遮罩（避免重複點擊）
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
    }
    Text("Login Screen Placeholder") // 佔位
}
// ✅ [新增] 語言選擇 Dialog
@Composable
fun LanguageSelectionDialog(currentLanguage: String, onDismiss: () -> Unit, onLanguageSelected: (String) -> Unit) {
    val languages = listOf("繁體中文", "English", "日本語", "한국어")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("選擇語言") },
        text = {
            Column {
                languages.forEach { lang ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onLanguageSelected(lang) }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = (lang == currentLanguage),
                            onClick = { onLanguageSelected(lang) }
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(lang)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("取消") } },
        containerColor = Color.White
    )
}
// ✅ 新增：隱私權政策 Dialog (顯示內建文字)
@Composable
fun PrivacyPolicyDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("隱私權政策", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = PRIVACY_POLICY_TEXT,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.DarkGray,
                    lineHeight = 22.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("關閉") }
        },
        containerColor = Color.White,
        shape = RoundedCornerShape(16.dp)
    )
}
@Composable
fun LoggedInProfileScreen(onLogout: () -> Unit) {
    val userProfile by MockData.userProfile
    val tripCount = MockData.trips.size
    val totalDays = MockData.trips.sumOf { it.days }

    var newName by remember { mutableStateOf(userProfile.name) }
    var newEmail by remember { mutableStateOf(userProfile.email) }
    var newHomeCity by remember { mutableStateOf(userProfile.homeCity) }
    var newCurrency by remember { mutableStateOf(userProfile.defaultCurrency) }

    // AI 設定狀態
    var selectedModel by remember { MockData.selectedAIModel }
    // 暫存 API Key 輸入
    var tempGeminiKey by remember { mutableStateOf(MockData.userGeminiApiKey.value) }
    var tempOpenAiKey by remember { mutableStateOf(MockData.userOpenAiApiKey.value) }
    var tempMapsKey by remember { mutableStateOf(MockData.userMapsApiKey.value) }

    var showAiModelDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }

    // ✅ 一般設定狀態 (綁定 MockData)
    var isNotificationsEnabled by remember { MockData.isNotificationsEnabled }
    var currentLanguage by remember { MockData.appLanguage }
    // ✅ 隱私權 Dialog 狀態
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showGallery by remember { mutableStateOf(false) }
    var showAvatarOptions by remember { mutableStateOf(false) }
    var showAvatarCropper by remember { mutableStateOf(false) }
    var tempAvatarUri by remember { mutableStateOf<Uri?>(null) }
    var isUploadingAvatar by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) } // ✅ 語言 Dialog
    val currencyList = remember(MockData.exchangeRates.value) {
        MockData.exchangeRates.value.keys.toList().sorted()
    }
    val quickCurrencyList = remember { MockData.favoriteCurrencies.toList() }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current


    // ✅ 初始化時執行一次清理
    LaunchedEffect(Unit) {
        scope.launch {
            MockData.cleanupOrphanedGalleryPhotos()
        }
    }
    // ✅ 語言選擇 Dialog
    // 刪除帳號確認對話框
    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { if (!isDeleting) showDeleteAccountDialog = false },
            icon = { Icon(Icons.Default.DeleteForever, null, tint = Color(0xFFD32F2F)) },
            title = { Text("刪除帳號", color = Color(0xFFD32F2F)) },
            text = {
                Text(
                    "確定要刪除帳號嗎？\n\n此操作將永久刪除您的所有行程、票券、支出及個人資料，且無法復原。",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        isDeleting = true
                        scope.launch {
                            val result = AuthManager.deleteAccount()
                            isDeleting = false
                            showDeleteAccountDialog = false
                            if (result.isFailure) {
                                snackbarHostState.showSnackbar("刪除失敗：${result.exceptionOrNull()?.message}")
                            }
                        }
                    },
                    enabled = !isDeleting,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
                ) {
                    if (isDeleting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("確認刪除")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountDialog = false }, enabled = !isDeleting) {
                    Text("取消")
                }
            }
        )
    }

    if (showLanguageDialog) {
        LanguageSelectionDialog(
            currentLanguage = currentLanguage,
            onDismiss = { showLanguageDialog = false },
            onLanguageSelected = {
                MockData.setAppLanguage(it)
                showLanguageDialog = false
                scope.launch { snackbarHostState.showSnackbar("語言已切換為 $it") }
            }
        )
    }
    // ✅ [補回] 頭像選擇器
    val avatarPickerLauncher = rememberLauncherForActivityResult(contract = ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            tempAvatarUri = uri
            showAvatarOptions = false
            showAvatarCropper = true // 開啟裁切
        }
    }
    // ✅ [補回] 頭像選單 Dialog
    if (showAvatarOptions) {
        AlertDialog(onDismissRequest = { showAvatarOptions = false }, title = { Text("編輯頭像") }, text = { Column { ListItem(headlineContent = { Text("從相簿選擇") }, leadingContent = { Icon(Icons.Default.PhotoLibrary, null) }, modifier = Modifier.clickable { avatarPickerLauncher.launch("image/*") }); if (!userProfile.avatarUrl.isNullOrBlank()) { ListItem(headlineContent = { Text("移除目前頭像", color = Color.Red) }, leadingContent = { Icon(Icons.Default.Delete, null, tint = Color.Red) }, modifier = Modifier.clickable { MockData.updateUserAvatar(null); showAvatarOptions = false }) } } }, confirmButton = { TextButton(onClick = { showAvatarOptions = false }) { Text("取消") } })
    }

    // ✅ [補回] 裁切視窗
    if (showAvatarCropper && tempAvatarUri != null) {
        AvatarCropDialog(
            imageUri = tempAvatarUri!!,
            onDismiss = { showAvatarCropper = false },
            onCropConfirm = { bitmap ->
                showAvatarCropper = false
                scope.launch {
                    isUploadingAvatar = true
                    // 使用 PhotoManager.uploadAvatar (Bitmap版)
                    val url = PhotoManager.uploadAvatar(bitmap)
                    if (url != null) {
                        MockData.updateUserAvatar(url)
                        snackbarHostState.showSnackbar("頭像更新成功")
                    } else {
                        Toast.makeText(context, "上傳失敗", Toast.LENGTH_SHORT).show()
                    }
                    isUploadingAvatar = false
                }
            }
        )
    }
    LaunchedEffect(userProfile) {
        newName = userProfile.name
        newEmail = userProfile.email
        newHomeCity = userProfile.homeCity
        newCurrency = userProfile.defaultCurrency
    }

    // ==== Dialog 區 ====
    if (showGallery) {
        PhotoGalleryDialog(onDismiss = { showGallery = false })
    }
    // ✅ 隱私權 Dialog
    if (showPrivacyDialog) {
        PrivacyPolicyDialog(onDismiss = { showPrivacyDialog = false })
    }

    // ✅ AI 設定 Dialog (優化版)
    if (showAiModelDialog) {
        // 使用 remember 確保在 Dialog 開啟期間變數是獨立的，不會互相干擾
        // 但這裡我們需要用傳入的值來初始化，確保每次打開都是最新的
        var localModel by remember { mutableStateOf(selectedModel) }
        var localGeminiKey by remember { mutableStateOf(tempGeminiKey) }
        var localOpenAiKey by remember { mutableStateOf(tempOpenAiKey) }
        var localmapKey by remember { mutableStateOf(tempMapsKey) }


        AlertDialog(
            onDismissRequest = { showAiModelDialog = false },
            title = { Text("AI 模型與金鑰設定") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("選擇預設模型", style = MaterialTheme.typography.labelMedium, color = JapaneseColor.TextSecondary)
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { localModel = "Gemini" }.padding(8.dp)) {
                            RadioButton(selected = localModel == "Gemini", onClick = { localModel = "Gemini" })
                            Text("Google Gemini 2.5 Flash")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { localModel = "GPT-4o" }.padding(8.dp)) {
                            RadioButton(selected = localModel == "GPT-4o", onClick = { localModel = "GPT-4o" })
                            Text("OpenAI GPT-4o")
                        }
                    }

                    Divider()

                    // Gemini Key
                    Column {
                        Text("Gemini API Key", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = localGeminiKey,
                            onValueChange = { localGeminiKey = it },
                            placeholder = { Text("AIzaSy...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "👉 點此免費申請 Gemini Key (官方網址)",
                            style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.Underline),
                            color = JapaneseColor.Primary,
                            modifier = Modifier.clickable {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/app/apikey"))
                                context.startActivity(intent)
                            }
                        )
                    }

                    // OpenAI Key
                    Column {
                        Text("OpenAI API Key", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = localOpenAiKey,
                            onValueChange = { localOpenAiKey = it },
                            placeholder = { Text("sk-...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "👉 點此申請 OpenAI Key (官方網址)",
                            style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.Underline),
                            color = JapaneseColor.Primary,
                            modifier = Modifier.clickable {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://platform.openai.com/api-keys"))
                                context.startActivity(intent)
                            }
                        )
                    }
                    // ✅ [新增] Maps Key 輸入
                    Column {
                        Text("Google Maps API Key (圖片/推薦)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = localmapKey,
                            onValueChange = { localmapKey = it },
                            placeholder = { Text("AIzaSy...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "👉 點此申請 Maps Key (需綁定帳單)",
                            style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.Underline),
                            color = JapaneseColor.Primary,
                            modifier = Modifier.clickable {
                                // 引導到 Google Cloud Console
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://console.cloud.google.com/projectselector2/google/maps-apis/credentials"))
                                context.startActivity(intent)
                            }
                        )
                        Spacer(Modifier.height(4.dp))
                        Text("⚠️ 修改 Maps Key 後，請完全關閉並重新啟動 App 才會生效；若無設置，則將不會產生封面圖片。", color = Color.Red, fontSize = 12.sp)
                    }
                    // 免責聲明
                    Surface(
                        color = Color(0xFFFFF3E0),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "⚠️ 免責聲明：\n本平台僅將您的 API Key 暫存於您的手機記憶體中以發送請求，絕不會儲存至伺服器或挪作他用。\n建議使用官方免費提供的 Key (限制流量) 以避免產生額外費用。",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFE65100),
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        // ✅ 更新 MockData
                        MockData.saveAiSettings(localModel, localGeminiKey, localOpenAiKey,localmapKey)
                        // 更新 UI 狀態以反映變更
                        selectedModel = localModel
                        tempGeminiKey = localGeminiKey
                        tempOpenAiKey = localOpenAiKey

                        showAiModelDialog = false
                        scope.launch { snackbarHostState.showSnackbar("AI 設定已更新") }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary)
                ) { Text("儲存") }
            },
            dismissButton = {
                TextButton(onClick = { showAiModelDialog = false }) { Text("取消", color = Color.Gray) }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = Color(0xFFF8F9FA)
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
            Box(modifier = Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)).background(Brush.verticalGradient(colors = listOf(JapaneseColor.Primary, Color(0xFF3F51B5)))))
            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("個人中心", style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 48.dp))
                Spacer(Modifier.height(20.dp))
                Box(contentAlignment = Alignment.BottomEnd) {
                    Surface(modifier = Modifier.size(110.dp).clickable { showAvatarOptions = true }, shape = CircleShape, color = Color.White, shadowElevation = 8.dp, border = BorderStroke(4.dp, Color.White.copy(alpha = 0.2f))) { Box(contentAlignment = Alignment.Center) { if (isUploadingAvatar) CircularProgressIndicator(color = JapaneseColor.Primary) else if (!userProfile.avatarUrl.isNullOrBlank()) AsyncImage(model = ImageRequest.Builder(LocalContext.current).data(userProfile.avatarUrl).crossfade(true).build(), contentDescription = "Avatar", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) else Icon(Icons.Filled.Person, null, modifier = Modifier.size(64.dp), tint = JapaneseColor.Primary) } }
                    Surface(modifier = Modifier.offset(x = 4.dp, y = 4.dp).size(36.dp), shape = CircleShape, color = JapaneseColor.Accent, shadowElevation = 4.dp, border = BorderStroke(2.dp, Color.White)) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Edit, null, tint = Color.White, modifier = Modifier.size(18.dp)) } }
                }
                Spacer(Modifier.height(12.dp))
                Text(if (newName.isBlank()) "Traveler" else newName, style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.Bold)
                Text(if (newEmail.isBlank()) "guest@travelmate.com" else newEmail, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f))
                Spacer(Modifier.height(30.dp))

//                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
//                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)) { Row(modifier = Modifier.padding(vertical = 24.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) { StatItemPremium(tripCount.toString(), "規劃旅程", Icons.Outlined.Map); VerticalDivider(modifier = Modifier.height(40.dp)); StatItemPremium(totalDays.toString(), "足跡天數", Icons.Outlined.CalendarToday) } }
//                    SectionTitle("我的收藏")
//                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) { Column { PremiumMenuItem(icon = Icons.Outlined.PhotoLibrary, title = "我的旅遊相簿", value = "${MockData.allUserPhotos.size} 張照片", iconBg = Color(0xFFFFF3E0), iconTint = Color(0xFFFF9800), onClick = { showGallery = true }) } }
//                    SectionTitle("帳戶資訊")
//                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) { Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) { PremiumTextField(newName, { newName = it }, "暱稱", Icons.Outlined.Badge); PremiumTextField(newHomeCity, { newHomeCity = it }, "常用城市", Icons.Outlined.LocationCity); Row(verticalAlignment = Alignment.CenterVertically) { Box(modifier = Modifier.size(40.dp).background(Color(0xFFFFF8E1), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.AttachMoney, null, tint = Color(0xFFFFA000)) }; Spacer(Modifier.width(16.dp)); Box(Modifier.weight(1f)) { CurrencySelector("預設幣別", newCurrency, { newCurrency = it }, currencyList, quickCurrencyList.toMutableList()) } }; Button(onClick = { MockData.updateUser(newName, newEmail, newHomeCity, newCurrency); scope.launch { snackbarHostState.showSnackbar("設定已儲存") } }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary)) { Text("儲存變更", fontSize = 16.sp, fontWeight = FontWeight.Bold) } } }
//
//                    SectionTitle("一般設定")
//                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
//                        Column {
//                            // ✅ 修改：將按鈕文字也更新
//                            PremiumMenuItem(icon = Icons.Outlined.SmartToy, title = "AI 模型與金鑰", value = selectedModel, iconBg = Color(0xFFE0F2F1), iconTint = Color(0xFF009688), onClick = { showAiModelDialog = true })
//                            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp), color = Color(0xFFF5F5F5))
//                            // ✅ 通知設定 (點擊切換)
//                            PremiumMenuItem(
//                                icon = Icons.Outlined.Notifications,
//                                title = "通知設定",
//                                value = if (isNotificationsEnabled) "開啟" else "關閉",
//                                iconBg = Color(0xFFE3F2FD),
//                                iconTint = Color(0xFF2196F3),
//                                onClick = {
//                                    MockData.setNotifications(!isNotificationsEnabled)
//                                    scope.launch { snackbarHostState.showSnackbar(if(!isNotificationsEnabled) "通知已開啟，出發前一天0900通知您" else "通知已關閉") }
//                                }
//                            )
//                            // ✅ 語言設定 (點擊開啟 Dialog)
//                            PremiumMenuItem(
//                                icon = Icons.Outlined.Translate,
//                                title = "語言",
//                                value = currentLanguage,
//                                iconBg = Color(0xFFF3E5F5),
//                                iconTint = Color(0xFF9C27B0),
//                                onClick = { showLanguageDialog = true }
//                            )
//                            // 隱私權
//                            PremiumMenuItem(
//                                icon = Icons.Outlined.Info,
//                                title = "隱私權政策",
//                                value = "",
//                                iconBg = Color(0xFFE1BEE7),
//                                iconTint = Color(0xFF7B1FA2),
//                                onClick = { showPrivacyDialog = true }
//                            )
//                        }
//                    }
//                    Spacer(Modifier.height(4.dp))
//                    Button(onClick = onLogout, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFEBEE), contentColor = Color(0xFFD32F2F)), border = BorderStroke(1.dp, Color(0xFFFFCDD2))) { Icon(Icons.AutoMirrored.Outlined.Logout, null); Spacer(Modifier.width(8.dp)); Text("登出帳號", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
//                    Spacer(Modifier.height(40.dp))
//                }
            }
        }
    }

    // ==== 主畫面 ====
    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = JapaneseColor.Background
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = padding.calculateBottomPadding())
        ) {
            // 頂部漸層背景
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .clip(
                        RoundedCornerShape(
                            bottomStart = 32.dp,
                            bottomEnd = 32.dp
                        )
                    )
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                JapaneseColor.Primary,
                                JapaneseColor.Primary.copy(alpha = 0.9f),
                                JapaneseColor.PrimaryLight
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(32.dp))

                // 頂部標題列
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "個人中心",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "管理你的旅人身分與偏好",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                // ===== 頭像 ＋ 基本資訊大卡 =====
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    // 背後的主卡片
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 46.dp),
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color.White.copy(alpha = 0.96f)
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(
                                top = 56.dp,
                                start = 20.dp,
                                end = 20.dp,
                                bottom = 20.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // 名稱 + Email
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (newName.isBlank()) "Traveler" else newName,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = JapaneseColor.TextPrimary
                                )
                                Text(
                                    text = if (newEmail.isBlank()) "Traveler" else newEmail,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = JapaneseColor.TextSecondary
                                )
                                if (newHomeCity.isNotBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(top = 6.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.LocationCity,
                                            contentDescription = null,
                                            tint = JapaneseColor.PrimaryLight,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = newHomeCity,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = JapaneseColor.TextSecondary
                                        )
                                    }
                                }
                            }

                            // 旅程數／足跡天數
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.Start
                                ) {
                                    Text(
                                        text = "規劃旅程",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = JapaneseColor.TextSecondary
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Outlined.Map,
                                            contentDescription = null,
                                            tint = JapaneseColor.Accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = tripCount.toString(),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = JapaneseColor.Primary
                                        )
                                    }
                                }

                                Column(
                                    horizontalAlignment = Alignment.Start
                                ) {
                                    Text(
                                        text = "足跡天數",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = JapaneseColor.TextSecondary
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Outlined.CalendarToday,
                                            contentDescription = null,
                                            tint = JapaneseColor.Accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = totalDays.toString(),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = JapaneseColor.Primary
                                        )
                                    }
                                }
                            }

                            // 小標籤：預設幣別
                            if (newCurrency.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(JapaneseColor.SurfaceVariant)
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Outlined.AttachMoney,
                                                contentDescription = null,
                                                tint = JapaneseColor.PrimaryLight,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = "預設幣別：$newCurrency",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = JapaneseColor.TextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 中央圓形頭像（覆蓋在卡片上）
                    Surface(
                        modifier = Modifier
                            .size(96.dp)
                            .align(Alignment.TopCenter)
                            .clickable { showAvatarOptions = true },
                        shape = CircleShape,
                        color = Color.White,
                        shadowElevation = 10.dp,
                        border = BorderStroke(4.dp, Color.White.copy(alpha = 0.4f))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            when {
                                isUploadingAvatar -> {
                                    CircularProgressIndicator(color = JapaneseColor.Primary)
                                }

                                !userProfile.avatarUrl.isNullOrBlank() -> {
                                    AsyncImage(
                                        model = ImageRequest.Builder(LocalContext.current)
                                            .data(userProfile.avatarUrl)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = "Avatar",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                else -> {
                                    Icon(
                                        Icons.Filled.Person,
                                        contentDescription = null,
                                        modifier = Modifier.size(52.dp),
                                        tint = JapaneseColor.Primary
                                    )
                                }
                            }
                        }
                    }

                    // 右下角「編輯」浮動小圓
                    Surface(
                        modifier = Modifier
                            .size(32.dp)
                            .align(Alignment.TopCenter)
                            .offset(x = 42.dp, y = 66.dp),
                        shape = CircleShape,
                        color = JapaneseColor.Accent,
                        shadowElevation = 4.dp,
                        border = BorderStroke(2.dp, Color.White)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))

                // ===== 其他設定區塊 =====
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {

                    // 相簿
                    SectionTitle("我的收藏")
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                    ) {
                        Column {
                            PremiumMenuItem(
                                icon = Icons.Outlined.PhotoLibrary,
                                title = "我的旅遊相簿",
                                value = "${MockData.allUserPhotos.size} 張照片",
                                iconBg = Color(0xFFFFF3E0),
                                iconTint = Color(0xFFFF9800),
                                onClick = { showGallery = true }
                            )
                        }
                    }

                    // 帳戶資訊
                    SectionTitle("帳戶資訊")
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            PremiumTextField(
                                value = newName,
                                onValueChange = { newName = it },
                                label = "暱稱",
                                icon = Icons.Outlined.Badge
                            )
                            PremiumTextField(
                                value = newHomeCity,
                                onValueChange = { newHomeCity = it },
                                label = "常用城市",
                                icon = Icons.Outlined.LocationCity
                            )

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(
                                            Color(0xFFFFF8E1),
                                            RoundedCornerShape(10.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Outlined.AttachMoney,
                                        contentDescription = null,
                                        tint = Color(0xFFFFA000)
                                    )
                                }
                                Spacer(Modifier.width(16.dp))
                                Box(Modifier.weight(1f)) {
                                    CurrencySelector(
                                        label = "預設幣別",
                                        selectedCurrency = newCurrency,
                                        onCurrencySelected = { newCurrency = it },
                                        allCurrencies = currencyList,
                                        quickCurrencies = quickCurrencyList.toMutableList()
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    MockData.updateUser(
                                        newName,
                                        newEmail,
                                        newHomeCity,
                                        newCurrency
                                    )
                                    scope.launch {
                                        snackbarHostState.showSnackbar("設定已儲存")
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = JapaneseColor.Primary
                                )
                            ) {
                                Text(
                                    text = "儲存變更",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // 一般設定
                    SectionTitle("一般設定")
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                    ) {
                        Column {
                            PremiumMenuItem(
                                icon = Icons.Outlined.SmartToy,
                                title = "AI 模型設定",
                                value = selectedModel,
                                iconBg = Color(0xFFE0F2F1),
                                iconTint = Color(0xFF009688),
                                onClick = { showAiModelDialog = true }
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 20.dp),
                                color = Color(0xFFF5F5F5)
                            )
                            // ✅ [補回] 隱私權政策按鈕
                            PremiumMenuItem(
                                icon = Icons.Outlined.Info,
                                title = "隱私權政策",
                                value = "",
                                iconBg = Color(0xFFE1BEE7),
                                iconTint = Color(0xFF7B1FA2),
                                onClick = { showPrivacyDialog = true }
                            )
                            // ✅ 通知設定 (點擊切換)
                            PremiumMenuItem(
                                icon = Icons.Outlined.Notifications,
                                title = "通知設定",
                                value = if (isNotificationsEnabled) "開啟" else "關閉",
                                iconBg = Color(0xFFE3F2FD),
                                iconTint = Color(0xFF2196F3),
                                onClick = {
                                    // 1. 先決定新的狀態是什麼
                                    val newStatus = !isNotificationsEnabled

                                    // 2. 更新資料庫/設定
                                    MockData.setNotifications(newStatus)

                                    // 3. 根據新的狀態顯示對應訊息
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            if (newStatus) "通知已開啟，出發前一天通知" else "通知已關閉"
                                        )
                                    }
                                }
                            )
                            // ✅ 語言設定 (點擊開啟 Dialog)
                            PremiumMenuItem(
                                icon = Icons.Outlined.Translate,
                                title = "語言",
                                value = currentLanguage,
                                iconBg = Color(0xFFF3E5F5),
                                iconTint = Color(0xFF9C27B0),
                                onClick = { showLanguageDialog = true }
                            )
                        }
                    }

                    // 登出按鈕
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onLogout,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFFEBEE),
                            contentColor = Color(0xFFD32F2F)
                        ),
                        border = BorderStroke(1.dp, Color(0xFFFFCDD2))
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Logout, null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "登出帳號",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // 刪除帳號按鈕（Google Play 政策要求）
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showDeleteAccountDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = Color(0xFF9E9E9E)
                        ),
                        border = BorderStroke(1.dp, Color(0xFFE0E0E0))
                    ) {
                        Icon(Icons.Default.DeleteForever, null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "刪除帳號",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(Modifier.height(40.dp))
                }
            }
        }
    }
}

// ✅ 頭像裁切 Dialog (簡易版：移動+縮放)
@Composable
fun AvatarCropDialog(
    imageUri: Uri,
    onDismiss: () -> Unit,
    onCropConfirm: (Bitmap) -> Unit
) {
    val context = LocalContext.current

    // ✅ 載入原始 Bitmap 並確保是軟體模式
    val bitmap = remember(imageUri) {
        val original = if (Build.VERSION.SDK_INT < 28) {
            MediaStore.Images.Media.getBitmap(context.contentResolver, imageUri)
        } else {
            val source = ImageDecoder.createSource(context.contentResolver, imageUri)
            ImageDecoder.decodeBitmap(source)
        }

        // 將 Hardware Bitmap 轉換為軟體 Bitmap
        original.copy(Bitmap.Config.ARGB_8888, true)
    }

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .systemBarsPadding()
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "調整頭像",
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(16.dp)
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .onGloballyPositioned { coordinates ->
                            containerSize = coordinates.size
                        }
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                scale = (scale * zoom).coerceIn(0.5f, 5f)
                                offset += pan
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    // ✅ 1. 底層：完整的圖片（黑色背景）
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offset.x,
                                    translationY = offset.y
                                ),
                            contentScale = ContentScale.Fit
                        )
                    }

                    // ✅ 2. 頂層：只有遮罩和圓框（使用 graphicsLayer 實現透明）
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(alpha = 0.99f) // ✅ 啟用圖層合成
                    ) {
                        val circleRadius = 300.dp.toPx() / 2
                        val circleCenter = center

                        // ✅ 使用 clipPath 方式：畫整個半透明矩形，但排除圓形區域
                        drawIntoCanvas { canvas ->
                            val path = Path().apply {
                                // 添加整個畫布的矩形
                                addRect(Rect(0f, 0f, size.width, size.height))
                                // 減去圓形區域
                                addOval(
                                    Rect(
                                        circleCenter.x - circleRadius,
                                        circleCenter.y - circleRadius,
                                        circleCenter.x + circleRadius,
                                        circleCenter.y + circleRadius
                                    )
                                )
                            }

                            // 設置填充規則為 EvenOdd，這樣圓形區域會被"挖空"
                            path.fillType = PathFillType.EvenOdd

                            // 畫半透明黑色，圓形區域會是透明的
                            canvas.drawPath(
                                path,
                                Paint().apply {
                                    color = Color.Black.copy(alpha = 0.6f)
                                }
                            )
                        }

                        // ✅ 畫白色圓框
                        drawCircle(
                            color = Color.White,
                            radius = circleRadius,
                            center = circleCenter,
                            style = Stroke(width = 3.dp.toPx())
                        )
                    }
                }

                Text(
                    text = "雙指縮放、拖曳調整位置",
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(vertical = 8.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = Color.White
                        ),
                        border = BorderStroke(1.dp, Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("取消", fontSize = 16.sp)
                    }

                    Spacer(Modifier.width(16.dp))

                    Button(
                        onClick = {
                            try {
                                val croppedBitmap = cropCircularBitmap(
                                    bitmap = bitmap,
                                    scale = scale,
                                    offset = offset,
                                    containerSize = containerSize,
                                    circleDiameter = 300.dp.value * context.resources.displayMetrics.density
                                )
                                onCropConfirm(croppedBitmap)
                            } catch (e: Exception) {
                                Log.e("AvatarCrop", "裁切失敗: ${e.message}", e)
                                Toast.makeText(context, "裁切失敗，請重試", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = JapaneseColor.Primary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("確認使用", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// cropCircularBitmap 函數保持不變
private fun cropCircularBitmap(
    bitmap: Bitmap,
    scale: Float,
    offset: Offset,
    containerSize: IntSize,
    circleDiameter: Float
): Bitmap {
    val containerCenterX = containerSize.width / 2f
    val containerCenterY = containerSize.height / 2f

    val bitmapAspectRatio = bitmap.width.toFloat() / bitmap.height.toFloat()
    val containerAspectRatio = containerSize.width.toFloat() / containerSize.height.toFloat()

    val (displayWidth, displayHeight) = if (bitmapAspectRatio > containerAspectRatio) {
        containerSize.height * bitmapAspectRatio to containerSize.height.toFloat()
    } else {
        containerSize.width.toFloat() to containerSize.width / bitmapAspectRatio
    }

    val scaledWidth = displayWidth * scale
    val scaledHeight = displayHeight * scale

    val imageLeft = containerCenterX - scaledWidth / 2 + offset.x
    val imageTop = containerCenterY - scaledHeight / 2 + offset.y

    val circleRadius = circleDiameter / 2
    val circleCenterInImage = Offset(
        x = (containerCenterX - imageLeft) / scaledWidth * bitmap.width,
        y = (containerCenterY - imageTop) / scaledHeight * bitmap.height
    )
    val circleRadiusInImage = (circleRadius / scaledWidth) * bitmap.width

    val cropSize = (circleRadiusInImage * 2).toInt()
        .coerceAtMost(bitmap.width)
        .coerceAtMost(bitmap.height)
        .coerceAtLeast(1)

    val left = (circleCenterInImage.x - circleRadiusInImage).toInt()
        .coerceIn(0, bitmap.width - cropSize)
    val top = (circleCenterInImage.y - circleRadiusInImage).toInt()
        .coerceIn(0, bitmap.height - cropSize)

    // ✅ Step 1: 裁切正方形區域
    val croppedSquare = Bitmap.createBitmap(bitmap, left, top, cropSize, cropSize)
        .copy(Bitmap.Config.ARGB_8888, true)

    // ✅ Step 2: 創建圓形 Bitmap
    val output = Bitmap.createBitmap(cropSize, cropSize, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(output)

    // ✅ 關鍵：先畫圓形區域，再用 SRC_IN 模式畫圖片
    val paint = android.graphics.Paint().apply {
        isAntiAlias = true
        isFilterBitmap = true
    }

    // 先畫一個圓形路徑
    val path = android.graphics.Path().apply {
        addCircle(cropSize / 2f, cropSize / 2f, cropSize / 2f, android.graphics.Path.Direction.CW)
    }
    canvas.clipPath(path)

    // 然後畫圖片
    canvas.drawBitmap(croppedSquare, 0f, 0f, paint)

    // ✅ 記得釋放
    croppedSquare.recycle()

    Log.d("AvatarCrop", "✅ 裁切完成: ${output.width}x${output.height}, hasAlpha=${output.hasAlpha()}")

    return output
}
// ✅ 相簿 Dialog (支援多選上傳)
// ✅ 修復 AccountScreen.kt 中的 PhotoGalleryDialog

@Composable
fun PhotoGalleryDialog(onDismiss: () -> Unit) {
    val photos = MockData.allUserPhotos
    var selectedPhoto by remember { mutableStateOf<PhotoItem?>(null) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isUploading by remember { mutableStateOf(false) }
    var isDeletingId by remember { mutableStateOf<String?>(null) }

    val multiPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            scope.launch {
                isUploading = true
                try {
                    val downloadUrls = PhotoManager.uploadImages(uris)
                    if (downloadUrls.isNotEmpty()) {
                        MockData.addGalleryPhotos(downloadUrls)
                        Toast.makeText(context, "已上傳 ${downloadUrls.size} 張", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "上傳失敗", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    Log.e("PhotoGallery", "上傳出錯: ${e.message}")
                    Toast.makeText(context, "上傳出錯", Toast.LENGTH_SHORT).show()
                }
                isUploading = false
            }
        }
    }

    // ✅ 修改：完整的刪除邏輯（包含 Firebase Storage 刪除）
    fun deletePhoto(photoItem: PhotoItem) {
        scope.launch {
            isDeletingId = photoItem.id
            Log.d("PhotoGallery", "🗑️ 準備刪除照片: ${photoItem.url}")

            // Step 1: 從 Firebase Storage 刪除檔案
            val deleted = PhotoManager.deletePhoto(photoItem.url)

            if (deleted) {
                // Step 2: 從 MockData 中移除
                MockData.deleteGalleryPhotoImmediate(photoItem.id)
                Log.d("PhotoGallery", "✅ 照片已從資料中移除")

                // Step 3: 關閉詳情視圖
                selectedPhoto = null

                Toast.makeText(context, "照片已刪除", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "刪除失敗", Toast.LENGTH_SHORT).show()
                Log.e("PhotoGallery", "❌ 照片刪除失敗")
            }

            isDeletingId = null
        }
    }


    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            Column(Modifier.fillMaxSize()) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "我的相簿 (${photos.size})",
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row {
                        IconButton(
                            onClick = { multiPhotoPickerLauncher.launch("image/*") },
                            enabled = !isUploading
                        ) {
                            if (isUploading) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                            } else {
                                Icon(Icons.Default.Add, null, tint = Color.White)
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, null, tint = Color.White)
                        }
                    }
                }

                if (photos.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Outlined.PhotoLibrary, null, tint = Color.Gray, modifier = Modifier.size(64.dp))
                            Spacer(Modifier.height(16.dp))
                            Text("還沒有照片", color = Color.Gray)
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(2.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(photos) { item ->
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(item.url)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .padding(1.dp)
                                    .clickable { selectedPhoto = item }
                            )
                        }
                    }
                }
            }

            // 照片詳情和刪除
            if (selectedPhoto != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.9f))
                        .clickable { selectedPhoto = null },
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = selectedPhoto!!.url,
                        contentDescription = null,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(selectedPhoto!!.title, color = Color.White, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(16.dp))

                        Button(
                            onClick = { deletePhoto(selectedPhoto!!) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Red),
                            enabled = isDeletingId != selectedPhoto!!.id
                        ) {
                            if (isDeletingId == selectedPhoto!!.id) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                                Spacer(Modifier.width(8.dp))
                                Text("刪除中...")
                            } else {
                                Icon(Icons.Default.Delete, null)
                                Spacer(Modifier.width(8.dp))
                                Text("刪除照片")
                            }
                        }
                    }
                }
            }
        }
    }
}

// 輔助 UI
@Composable
fun SectionTitle(title: String) { Text(text = title, style = MaterialTheme.typography.labelLarge, color = Color.Gray, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp, bottom = 4.dp)) }
@Composable
fun StatItemPremium(value: String, label: String, icon: ImageVector) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Icon(icon, null, tint = JapaneseColor.Accent, modifier = Modifier.size(28.dp)); Spacer(Modifier.height(8.dp)); Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = JapaneseColor.Primary); Text(label, style = MaterialTheme.typography.bodySmall, color = Color.Gray) } }
@Composable
fun PremiumTextField(value: String, onValueChange: (String) -> Unit, label: String, icon: ImageVector) { Row(verticalAlignment = Alignment.CenterVertically) { Box(modifier = Modifier.size(40.dp).background(Color(0xFFF5F5F5), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = Color.Gray) }; Spacer(Modifier.width(16.dp)); OutlinedTextField(value = value, onValueChange = onValueChange, label = { Text(label) }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = JapaneseColor.Primary, unfocusedBorderColor = Color(0xFFEEEEEE))) } }
@Composable
fun PremiumMenuItem(icon: ImageVector, title: String, value: String = "", iconBg: Color, iconTint: Color, onClick: () -> Unit = {}) { Row(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) { Box(modifier = Modifier.size(36.dp).background(iconBg, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = iconTint, modifier = Modifier.size(20.dp)) }; Spacer(Modifier.width(16.dp)); Text(title, style = MaterialTheme.typography.bodyLarge, color = Color(0xFF333333), modifier = Modifier.weight(1f)); if (value.isNotEmpty()) { Text(value, style = MaterialTheme.typography.bodyMedium, color = Color.Gray); Spacer(Modifier.width(8.dp)) }; Icon(Icons.AutoMirrored.Filled.ArrowForwardIos, null, tint = Color(0xFFDDDDDD), modifier = Modifier.size(14.dp)) } }