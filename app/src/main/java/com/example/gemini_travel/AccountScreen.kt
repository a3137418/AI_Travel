package com.example.gemini_travel

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

@Composable
fun AccountScreen() {
    var isLoggedIn by remember { mutableStateOf(AuthManager.isUserLoggedIn()) }

    DisposableEffect(Unit) {
        val listener = com.google.firebase.auth.FirebaseAuth.AuthStateListener { auth ->
            // ✅ 當 Firebase 狀態改變時，這裡會自動被呼叫
            val hasUser = auth.currentUser != null
            isLoggedIn = hasUser
            if (hasUser) {
                MockData.initialize() // 登入：載入資料
            } else {
                MockData.clearData()  // 登出：清空資料 (這行很重要)
            }
        }
        com.google.firebase.auth.FirebaseAuth.getInstance().addAuthStateListener(listener)
        onDispose {
            com.google.firebase.auth.FirebaseAuth.getInstance().removeAuthStateListener(listener)
        }
    }

    if (isLoggedIn) {
        LoggedInProfileScreen(onLogout = {
            // ✅ 修改：只要呼叫 signOut，不需要手動設 isLoggedIn = false
            // Firebase listener 會偵測到登出並自動更新 UI
            AuthManager.signOut()
        })
    } else {
        LoginScreen(onLoginSuccess = {
            // 登入成功後也不用手動設 true，Listener 會處理
        })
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

// ... LoggedInProfileScreen 和其他 UI 元件保持不變 ...
@Composable
fun LoggedInProfileScreen(onLogout: () -> Unit) {
    val userProfile by MockData.userProfile
    val tripCount = MockData.trips.size
    val totalDays = MockData.trips.sumOf { it.days }

    var newName by remember { mutableStateOf(userProfile.name) }
    var newEmail by remember { mutableStateOf(userProfile.email) }
    var newHomeCity by remember { mutableStateOf(userProfile.homeCity) }
    var newCurrency by remember { mutableStateOf(userProfile.defaultCurrency) }

    val currencyList: List<String> = remember(MockData.exchangeRates.value) {
        MockData.exchangeRates.value.keys.toList().sorted()
    }
    val quickCurrencyList: List<String> = remember { MockData.favoriteCurrencies.toList() }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(userProfile) {
        newName = userProfile.name
        newEmail = userProfile.email
        newHomeCity = userProfile.homeCity
        newCurrency = userProfile.defaultCurrency
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = Color(0xFFF8F9FA)
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
            Box(
                modifier = Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                    .background(Brush.verticalGradient(colors = listOf(JapaneseColor.Primary, Color(0xFF3F51B5))))
            )
            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("個人中心", style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 48.dp))
                Spacer(Modifier.height(20.dp))
                Box(contentAlignment = Alignment.BottomEnd) {
                    Surface(modifier = Modifier.size(110.dp), shape = CircleShape, color = Color.White, shadowElevation = 8.dp) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Person, null, modifier = Modifier.size(64.dp), tint = JapaneseColor.Primary) }
                    }
                    Surface(modifier = Modifier.offset(x = 4.dp, y = 4.dp).size(36.dp), shape = CircleShape, color = JapaneseColor.Accent) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Edit, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(if (newName.isBlank()) "Traveler" else newName, style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.Bold)
                Text(if (newEmail.isBlank()) "guest@travelmate.com" else newEmail, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f))
                Spacer(Modifier.height(30.dp))
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Row(modifier = Modifier.padding(vertical = 24.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            StatItemPremium(tripCount.toString(), "規劃旅程", Icons.Outlined.Map)
                            VerticalDivider(modifier = Modifier.height(40.dp))
                            StatItemPremium(totalDays.toString(), "足跡天數", Icons.Outlined.CalendarToday)
                        }
                    }
                    SectionTitle("帳戶資訊")
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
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
                    SectionTitle("一般設定")
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column {
                            PremiumMenuItem(Icons.Outlined.Notifications, "通知設定", "開啟", Color(0xFFE3F2FD), Color(0xFF2196F3))
                            PremiumMenuItem(Icons.Outlined.Translate, "語言", "繁體中文", Color(0xFFF3E5F5), Color(0xFF9C27B0))
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp), color = Color(0xFFF5F5F5))
                            Row(modifier = Modifier.fillMaxWidth().clickable { onLogout() }.padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(36.dp).background(Color(0xFFFFEBEE), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Outlined.Logout, null, tint = Color(0xFFF44336), modifier = Modifier.size(20.dp)) }
                                Spacer(Modifier.width(16.dp))
                                Text("登出帳號", style = MaterialTheme.typography.bodyLarge, color = Color(0xFFD32F2F), fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                    Spacer(Modifier.height(40.dp))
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