package com.example.gemini_travel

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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun AccountScreen() {
    // 資料源
    val userProfile by MockData.userProfile
    val tripCount = MockData.trips.size
    val totalDays = MockData.trips.sumOf { it.days }

    // 編輯狀態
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
        containerColor = Color(0xFFF8F9FA) // 極淺灰白背景
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = padding.calculateBottomPadding()) // 避免被 BottomBar 遮擋
        ) {
            // --- 1. 頂部裝飾背景 (深藍漸層) ---
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                JapaneseColor.Primary,
                                Color(0xFF3F51B5) // 稍微亮一點的藍，增加層次
                            )
                        )
                    )
            )

            // --- 2. 主要內容捲動區 ---
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 標題
                Text(
                    text = "個人中心",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 48.dp)
                )

                Spacer(Modifier.height(20.dp))

                // 個人頭像 (懸浮在背景上)
                Box(contentAlignment = Alignment.BottomEnd) {
                    Surface(
                        modifier = Modifier.size(110.dp),
                        shape = CircleShape,
                        color = Color.White,
                        shadowElevation = 8.dp,
                        border = androidx.compose.foundation.BorderStroke(4.dp, Color.White.copy(alpha = 0.2f))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = null,
                                modifier = Modifier.size(64.dp),
                                tint = JapaneseColor.Primary
                            )
                        }
                    }
                    // 編輯 icon
                    Surface(
                        modifier = Modifier
                            .offset(x = 4.dp, y = 4.dp)
                            .size(36.dp),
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

                // 姓名 (白色文字)
                Text(
                    text = if (newName.isBlank()) "Traveler" else newName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (newEmail.isBlank()) "guest@travelmate.com" else newEmail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.8f)
                )

                Spacer(Modifier.height(30.dp))

                // --- 3. 懸浮內容卡片區 ---
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // A. 數據儀表板
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(vertical = 24.dp)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            StatItemPremium(tripCount.toString(), "規劃旅程", Icons.Outlined.Map)
                            VerticalDivider(modifier = Modifier.height(40.dp))
                            StatItemPremium(totalDays.toString(), "足跡天數", Icons.Outlined.CalendarToday)
                        }
                    }

                    // B. 基本資料設定
                    SectionTitle("帳戶資訊")
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            PremiumTextField(value = newName, onValueChange = { newName = it }, label = "暱稱", icon = Icons.Outlined.Badge)
                            PremiumTextField(value = newHomeCity, onValueChange = { newHomeCity = it }, label = "常用城市", icon = Icons.Outlined.LocationCity)

                            // 幣別選擇
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(Color(0xFFFFF8E1), RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Outlined.AttachMoney, null, tint = Color(0xFFFFA000))
                                }
                                Spacer(Modifier.width(16.dp))
                                Box(Modifier.weight(1f)) {
                                    CurrencySelector("預設幣別", newCurrency, { newCurrency = it }, currencyList, quickCurrencyList.toMutableList())
                                }
                            }

                            Spacer(Modifier.height(8.dp))

                            Button(
                                onClick = {
                                    MockData.updateUser(newName, newEmail, newHomeCity, newCurrency)
                                    scope.launch { snackbarHostState.showSnackbar("設定已儲存") }
                                },
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary)
                            ) {
                                Text("儲存變更", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // C. 更多設定
                    SectionTitle("一般設定")
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column {
                            PremiumMenuItem(icon = Icons.Outlined.Notifications, title = "通知設定", value = "開啟", iconBg = Color(0xFFE3F2FD), iconTint = Color(0xFF2196F3))
                            PremiumMenuItem(icon = Icons.Outlined.Translate, title = "語言", value = "繁體中文", iconBg = Color(0xFFF3E5F5), iconTint = Color(0xFF9C27B0))
                            PremiumMenuItem(icon = Icons.Outlined.PrivacyTip, title = "隱私權政策", iconBg = Color(0xFFE8F5E9), iconTint = Color(0xFF4CAF50))

                            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp), color = Color(0xFFF5F5F5))

                            // 登出
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { /* 登出 */ }
                                    .padding(horizontal = 20.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .background(Color(0xFFFFEBEE), RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.Logout, null, tint = Color(0xFFF44336), modifier = Modifier.size(20.dp))
                                }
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

// --- 輔助 UI 元件 ---

@Composable
fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = Color.Gray,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 8.dp, bottom = 4.dp)
    )
}

@Composable
fun StatItemPremium(value: String, label: String, icon: ImageVector) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = JapaneseColor.Accent, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(8.dp))
        Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = JapaneseColor.Primary)
        Text(label, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
    }
}

@Composable
fun PremiumTextField(value: String, onValueChange: (String) -> Unit, label: String, icon: ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(Color(0xFFF5F5F5), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = Color.Gray)
        }
        Spacer(Modifier.width(16.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = JapaneseColor.Primary,
                unfocusedBorderColor = Color(0xFFEEEEEE),
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent
            )
        )
    }
}

@Composable
fun PremiumMenuItem(
    icon: ImageVector,
    title: String,
    value: String = "",
    iconBg: Color,
    iconTint: Color,
    onClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 彩色背景圖標
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(iconBg, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = iconTint, modifier = Modifier.size(20.dp))
        }

        Spacer(Modifier.width(16.dp))

        Text(title, style = MaterialTheme.typography.bodyLarge, color = Color(0xFF333333), modifier = Modifier.weight(1f))

        if (value.isNotEmpty()) {
            Text(value, style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
            Spacer(Modifier.width(8.dp))
        }

        Icon(Icons.AutoMirrored.Filled.ArrowForwardIos, null, tint = Color(0xFFDDDDDD), modifier = Modifier.size(14.dp))
    }
}