package com.example.gemini_travel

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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.async
import kotlinx.coroutines.launch


@Composable
fun AccountScreen() {
    var isLoggedIn by remember { mutableStateOf(AuthManager.isUserLoggedIn()) }

    DisposableEffect(Unit) {
        val listener = com.google.firebase.auth.FirebaseAuth.AuthStateListener { auth ->
            val hasUser = auth.currentUser != null
            isLoggedIn = hasUser
            if (hasUser) MockData.initialize() else MockData.clearData()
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
    var isRegisterMode by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val activity = LocalContext.current as? Activity
    val scope = rememberCoroutineScope()

    // ✅ 修正：明確指定 result 的型別為 ActivityResult，解決推斷錯誤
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
                    // ✅ 修正：成功的 Log 應該在這裡
                    Log.d("GoogleLogin", "Google 登入成功")
                    Toast.makeText(context, "Google 登入成功", Toast.LENGTH_SHORT).show()
                    onLoginSuccess()
                } else {
                    // ❌ 失敗的 Log 在這裡
                    Log.e("GoogleLogin", "Google 登入失敗: ${loginResult.exceptionOrNull()?.message}")
                    Toast.makeText(
                        context,
                        "Google 登入失敗: ${loginResult.exceptionOrNull()?.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        } else {
            // 使用者取消
            Log.w("GoogleLogin", "使用者取消或失敗. Code: ${result.resultCode}")
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .background(Brush.verticalGradient(colors = listOf(JapaneseColor.Primary, Color(0xFF3F51B5))))
                .clip(RoundedCornerShape(bottomStart = 60.dp, bottomEnd = 60.dp))
        )

        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(40.dp))
            Icon(Icons.Filled.TravelExplore, null, tint = Color.White, modifier = Modifier.size(80.dp))
            Spacer(Modifier.height(16.dp))
            Text("Gemini Travel", style = MaterialTheme.typography.displaySmall, color = Color.White, fontWeight = FontWeight.Bold)
            Text("您的 AI 專屬旅遊管家", style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.8f))

            Spacer(Modifier.height(60.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (isRegisterMode) "註冊帳號" else "歡迎回來",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = JapaneseColor.TextPrimary
                    )

                    OutlinedTextField(
                        value = email, onValueChange = { email = it },
                        label = { Text("Email") },
                        leadingIcon = { Icon(Icons.Outlined.Email, null) },
                        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = password, onValueChange = { password = it },
                        label = { Text("密碼") },
                        leadingIcon = { Icon(Icons.Outlined.Lock, null) },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(Modifier.height(8.dp))

                    Button(
                        onClick = {
                            if (email.isNotBlank() && password.isNotBlank()) {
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
                                        Toast.makeText(context, "失敗: ${result.exceptionOrNull()?.message}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            } else {
                                Toast.makeText(context, "請輸入帳號密碼", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary),
                        enabled = !isLoading
                    ) {
                        if (isLoading) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                        else Text(if (isRegisterMode) "立即註冊" else "登入", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }

                    TextButton(onClick = { isRegisterMode = !isRegisterMode }) {
                        Text(if (isRegisterMode) "已有帳號？點此登入" else "還沒帳號？點此註冊", color = JapaneseColor.TextSecondary)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HorizontalDivider(modifier = Modifier.weight(1f))
                        Text(" 或 ", color = Color.Gray, modifier = Modifier.padding(horizontal = 8.dp))
                        HorizontalDivider(modifier = Modifier.weight(1f))
                    }

                    // Google Login
                    OutlinedButton(
                        onClick = {
                            try {
                                val intent = AuthManager.getGoogleSignInIntent(context)
                                googleSignInLauncher.launch(intent)
                            } catch (e: Exception) {
                                Toast.makeText(context, "Google 登入啟動失敗: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.LightGray),
                        enabled = !isLoading
                    ) {
                        Icon(Icons.Default.Public, null, tint = Color.Unspecified, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("使用 Google 帳號登入", color = Color.Black, fontWeight = FontWeight.Medium)
                    }

                    // Facebook Login
                    OutlinedButton(
                        onClick = {
                            if (activity != null) {
                                scope.launch {
                                    isLoading = true
                                    val loginJob = async { AuthManager.handleFacebookLoginResult() }
                                    AuthManager.startFacebookLogin(activity)
                                    val result = loginJob.await()
                                    isLoading = false

                                    if (result.isSuccess) {
                                        onLoginSuccess()
                                    } else {
                                        val msg = result.exceptionOrNull()?.message ?: "未知錯誤"
                                        if (msg != "使用者取消登入") {
                                            Toast.makeText(context, "FB 登入失敗: $msg", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF1877F2)),
                        enabled = !isLoading
                    ) {
                        Icon(Icons.Default.Share, null, tint = Color(0xFF1877F2), modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("使用 Facebook 帳號登入", color = Color(0xFF1877F2), fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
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

    var showGallery by remember { mutableStateOf(false) }
    var showAvatarOptions by remember { mutableStateOf(false) } // 頭像選單
    var showAvatarCropper by remember { mutableStateOf(false) } // 裁切視窗
    var tempAvatarUri by remember { mutableStateOf<Uri?>(null) } // 暫存選取的頭像 URI

    val currencyList = remember(MockData.exchangeRates.value) { MockData.exchangeRates.value.keys.toList().sorted() }
    val quickCurrencyList = remember { MockData.favoriteCurrencies.toList() }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // 頭像選擇器 (單選)
    val avatarPickerLauncher = rememberLauncherForActivityResult(contract = ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            tempAvatarUri = uri
            showAvatarCropper = true // 開啟裁切
            showAvatarOptions = false
        }
    }

    LaunchedEffect(userProfile) {
        newName = userProfile.name
        newEmail = userProfile.email
        newHomeCity = userProfile.homeCity
        newCurrency = userProfile.defaultCurrency
    }

    // Dialogs
    if (showGallery) PhotoGalleryDialog(onDismiss = { showGallery = false })

    if (showAvatarOptions) {
        AlertDialog(
            onDismissRequest = { showAvatarOptions = false },
            title = { Text("編輯頭像") },
            text = {
                Column {
                    ListItem(
                        headlineContent = { Text("從相簿選擇") },
                        leadingContent = { Icon(Icons.Default.PhotoLibrary, null) },
                        modifier = Modifier.clickable { avatarPickerLauncher.launch("image/*") }
                    )
                    if (!userProfile.avatarUrl.isNullOrBlank()) {
                        ListItem(
                            headlineContent = { Text("移除目前頭像", color = Color.Red) },
                            leadingContent = { Icon(Icons.Default.Delete, null, tint = Color.Red) },
                            modifier = Modifier.clickable {
                                MockData.updateUserAvatar(null)
                                showAvatarOptions = false
                            }
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAvatarOptions = false }) { Text("取消") } }
        )
    }

    if (showAvatarCropper && tempAvatarUri != null) {
        AvatarCropDialog(
            imageUri = tempAvatarUri!!,
            onDismiss = { showAvatarCropper = false },
            onCropConfirm = { bitmap ->
                showAvatarCropper = false
                scope.launch {
                    val url = ImageUploader.uploadAvatarBitmap(bitmap)
                    if (url != null) {
                        MockData.updateUserAvatar(url)
                        snackbarHostState.showSnackbar("頭像更新成功")
                    } else {
                        Toast.makeText(context, "上傳失敗", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = Color(0xFFF8F9FA)
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                    .background(Brush.verticalGradient(colors = listOf(JapaneseColor.Primary, Color(0xFF3F51B5))))
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("個人中心", style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 48.dp))

                Spacer(Modifier.height(20.dp))

                // ✅ 頭像區塊 (統一用編輯按鈕)
                Box(contentAlignment = Alignment.BottomEnd) {
                    Surface(
                        modifier = Modifier.size(110.dp),
                        shape = CircleShape,
                        color = Color.White,
                        shadowElevation = 8.dp,
                        border = androidx.compose.foundation.BorderStroke(4.dp, Color.White.copy(alpha = 0.2f))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (!userProfile.avatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(LocalContext.current).data(userProfile.avatarUrl).crossfade(true).build(),
                                    contentDescription = "Avatar",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(Icons.Filled.Person, null, modifier = Modifier.size(64.dp), tint = JapaneseColor.Primary)
                            }
                        }
                    }
                    // 統一的編輯 Icon (筆)
                    Surface(
                        modifier = Modifier
                            .offset(x = 4.dp, y = 4.dp)
                            .size(36.dp)
                            .clickable { showAvatarOptions = true }, // 點擊打開選單
                        shape = CircleShape,
                        color = JapaneseColor.Accent,
                        shadowElevation = 4.dp,
                        border = androidx.compose.foundation.BorderStroke(2.dp, Color.White)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Edit, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(if (newName.isBlank()) "Traveler" else newName, style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.Bold)
                Text(if (newEmail.isBlank()) "guest@travelmate.com" else newEmail, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f))

                Spacer(Modifier.height(30.dp))

                // ... (下方內容保持不變) ...
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    // 數據卡
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)) {
                        Row(modifier = Modifier.padding(vertical = 24.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            StatItemPremium(tripCount.toString(), "規劃旅程", Icons.Outlined.Map)
                            VerticalDivider(modifier = Modifier.height(40.dp))
                            StatItemPremium(totalDays.toString(), "足跡天數", Icons.Outlined.CalendarToday)
                        }
                    }

                    // 相簿入口
                    SectionTitle("我的收藏")
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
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
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
                        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            PremiumTextField(newName, { newName = it }, "暱稱", Icons.Outlined.Badge)
                            PremiumTextField(newHomeCity, { newHomeCity = it }, "常用城市", Icons.Outlined.LocationCity)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(40.dp).background(Color(0xFFFFF8E1), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.AttachMoney, null, tint = Color(0xFFFFA000)) }
                                Spacer(Modifier.width(16.dp))
                                Box(Modifier.weight(1f)) { CurrencySelector("預設幣別", newCurrency, { newCurrency = it }, currencyList, quickCurrencyList.toMutableList()) }
                            }
                            Button(onClick = { MockData.updateUser(newName, newEmail, newHomeCity, newCurrency); scope.launch { snackbarHostState.showSnackbar("設定已儲存") } }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary)) { Text("儲存變更", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                        }
                    }

                    // 一般設定
                    SectionTitle("一般設定")
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column {
                            // ✅ 新增：AI 模型切換
                            var showModelDialog by remember { mutableStateOf(false) }

                            PremiumMenuItem(
                                icon = Icons.Outlined.SmartToy, // 使用 SmartToy 圖示
                                title = "AI 模型",
                                value = MockData.selectedAIModel.value,
                                iconBg = Color(0xFFE0F2F1),
                                iconTint = Color(0xFF009688),
                                onClick = { showModelDialog = true }
                            )

                            if (showModelDialog) {
                                AlertDialog(
                                    onDismissRequest = { showModelDialog = false },
                                    title = { Text("選擇 AI 模型") },
                                    text = {
                                        Column {
                                            listOf("Gemini", "GPT-4o").forEach { model ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            MockData.selectedAIModel.value = model
                                                            showModelDialog = false
                                                        }
                                                        .padding(12.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    RadioButton(
                                                        selected = (model == MockData.selectedAIModel.value),
                                                        onClick = {
                                                            MockData.selectedAIModel.value = model
                                                            showModelDialog = false
                                                        }
                                                    )
                                                    Spacer(Modifier.width(8.dp))
                                                    Text(model)
                                                }
                                            }
                                        }
                                    },
                                    confirmButton = {
                                        TextButton(onClick = { showModelDialog = false }) { Text("取消") }
                                    }
                                )
                            }

                            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp), color = Color(0xFFF5F5F5))

                            // ... (原本的通知、語言設定)
                            PremiumMenuItem(Icons.Outlined.Notifications, "通知設定", "開啟", Color(0xFFE3F2FD), Color(0xFF2196F3))
                            // ...
                        }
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
    // 載入原始 Bitmap
    val bitmap = remember(imageUri) {
        if (Build.VERSION.SDK_INT < 28) {
            MediaStore.Images.Media.getBitmap(context.contentResolver, imageUri)
        } else {
            val source = ImageDecoder.createSource(context.contentResolver, imageUri)
            ImageDecoder.decodeBitmap(source)
        }
    }

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier.fillMaxSize().background(Color.Black),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RectangleShape)
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(0.5f, 5f)
                            offset += pan
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                // 1. 顯示圖片 (可移動縮放)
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

                // 2. 遮罩 (圓形中間透明，四周半透明黑)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val circleRadius = 300.dp.toPx() / 2
                    val circleCenter = center

                    // 畫半透明背景
                    drawRect(Color.Black.copy(alpha = 0.6f))

                    // 挖洞 (利用 BlendMode.Clear)
                    drawCircle(
                        color = Color.Transparent,
                        radius = circleRadius,
                        center = circleCenter,
                        blendMode = BlendMode.Clear
                    )

                    // 畫白圈框
                    drawCircle(
                        color = Color.White,
                        radius = circleRadius,
                        center = circleCenter,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }

            // 底部按鈕
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = onDismiss) { Text("取消", color = Color.White) }
                Button(
                    onClick = {
                        // 裁切邏輯：這裡簡化為直接縮放原圖，實際裁切需要 Canvas 操作
                        // 為求穩定，這裡我們上傳原圖的縮放版，或直接回傳原圖
                        // 進階裁切建議使用 library，這裡回傳原圖以示範流程
                        onCropConfirm(bitmap)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary)
                ) { Text("確認使用") }
            }
        }
    }
}
// ✅ 相簿 Dialog (支援多選上傳)
@Composable
fun PhotoGalleryDialog(onDismiss: () -> Unit) {
    val photos = MockData.allUserPhotos
    var selectedPhoto by remember { mutableStateOf<PhotoItem?>(null) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isUploading by remember { mutableStateOf(false) }

    // 多選照片
    val multiPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            scope.launch {
                isUploading = true
                val downloadUrls = ImageUploader.uploadImages(uris)
                if (downloadUrls.isNotEmpty()) {
                    MockData.addGalleryPhotos(downloadUrls)
                }
                isUploading = false
            }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            Column(Modifier.fillMaxSize()) {
                // Top Bar
                Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("我的相簿 (${photos.size})", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Row {
                        IconButton(onClick = { multiPhotoPickerLauncher.launch("image/*") }) {
                            if (isUploading) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                            else Icon(Icons.Default.Add, null, tint = Color.White)
                        }
                        Spacer(Modifier.width(8.dp))
                        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, null, tint = Color.White) }
                    }
                }

                if (photos.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Outlined.PhotoLibrary, null, tint = Color.Gray, modifier = Modifier.size(64.dp))
                            Spacer(Modifier.height(16.dp))
                            Text("還沒有照片", color = Color.Gray)
                            Text("點擊右上角「+」批次上傳", color = Color.Gray, fontSize = 12.sp)
                        }
                    }
                } else {
                    LazyVerticalGrid(columns = GridCells.Fixed(3), contentPadding = PaddingValues(2.dp), modifier = Modifier.weight(1f)) {
                        items(photos) { item ->
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current).data(item.url).crossfade(true).build(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.aspectRatio(1f).padding(1.dp).clickable { selectedPhoto = item }
                            )
                        }
                    }
                }
            }

            if (selectedPhoto != null) {
                Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.9f)).clickable { selectedPhoto = null }, contentAlignment = Alignment.Center) {
                    AsyncImage(model = selectedPhoto!!.url, contentDescription = null, modifier = Modifier.fillMaxWidth())
                    Column(modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(selectedPhoto!!.title, color = Color.White, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = { MockData.deletePhoto(selectedPhoto!!); selectedPhoto = null }, colors = ButtonDefaults.buttonColors(containerColor = Color.Red)) { Icon(Icons.Default.Delete, null); Spacer(Modifier.width(8.dp)); Text("刪除照片") }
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