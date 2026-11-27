package com.fuchiang.AI_Travel

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue // FIX: 加入這個
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp // FIX: 加入這個
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.google.android.libraries.places.api.Places
import android.content.pm.PackageManager
import android.Manifest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

import android.util.Base64
import android.util.Log
import android.view.ViewGroup
import android.widget.Button
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import java.security.MessageDigest
// 1. 這是 App 的進入點
class MainActivity : ComponentActivity() {

    // ✅ 註冊權限請求 Callback
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            // 權限已取得
        }
    }
    @RequiresApi(Build.VERSION_CODES.O)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // ✅ 關鍵修改：傳入 Context (this)
        // 這樣 MockData 才能讀取手機裡的 SharedPreferences
        MockData.initialize(this)



        // 暫時：印出 Key Hash 供 Facebook 設定使用
        try {
            val info = packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
            for (signature in info.signatures ?: emptyArray()) {
                val md = MessageDigest.getInstance("SHA")
                md.update(signature.toByteArray())
                val keyHash = Base64.encodeToString(md.digest(), Base64.DEFAULT)
                Log.d("FB_KEY_HASH", "Key Hash: $keyHash")
            }
        } catch (e: Exception) {
            Log.e("FB_KEY_HASH", "Error: ${e.message}")
        }
        // ✅ 2. 決定使用哪把 Maps Key
        // 如果使用者有設定，就用使用者的；否則用 BuildConfig 的預設值
        val userMapsKey = MockData.userMapsApiKey.value
        if (userMapsKey.isNotBlank()) {
            if (!Places.isInitialized()) {
                try {
                    Places.initialize(applicationContext, userMapsKey)
                } catch (e: Exception) {
                    // Key 格式錯誤等
                    e.printStackTrace()
                }
            }
        }
        // ✅ Android 13+ 請求通知權限
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        // 處理啟動時的深層連結
        handleDeepLink(intent)

        setContent {
            TravelMateTheme {
                MainApp()
            }
        }
    }

    // App 已在執行中，從外部連結喚起時觸發
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLink(intent)
    }

    // 解析 aitravel://shared/{tripId} 或 https://grminitravel.web.app/shared/{tripId} 並存入 MockData
    private fun handleDeepLink(intent: Intent) {
        val data = intent.data ?: return
        val tripId: String? = when {
            data.scheme == "aitravel" && data.host == "shared" ->
                data.lastPathSegment?.takeIf { it.isNotBlank() }
            (data.scheme == "https" || data.scheme == "http") &&
                data.host == "grminitravel.web.app" &&
                data.pathSegments.size >= 2 && data.pathSegments[0] == "shared" ->
                data.pathSegments[1].takeIf { it.isNotBlank() }
            else -> null
        }
        if (tripId != null) {
            MockData.pendingDeepLinkTripId.value = tripId
        }
    }
}

// 2. 定義所有頁面的路由名稱
sealed class Screen(val route: String, val label: String, val icon: ImageVector, val iconSelected: ImageVector) {
    data object Home : Screen("home", "首頁", Icons.Outlined.Home, Icons.Filled.Home)
    data object Trips : Screen("trips", "行程", Icons.Outlined.Map, Icons.Filled.Map)
    data object Tickets : Screen("tickets", "票券", Icons.Outlined.ConfirmationNumber, Icons.Filled.ConfirmationNumber)
    data object Expense : Screen("expense", "記帳", Icons.Outlined.AttachMoney, Icons.Filled.AttachMoney)
    data object Account : Screen("account", "帳號", Icons.Outlined.Person, Icons.Filled.Person)
}

// 3. 主導航架構 (Scaffold + BottomBar + NavHost)
@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun MainApp() {
    val navController = rememberNavController()
    val bottomNavItems = listOf(Screen.Home, Screen.Trips, Screen.Tickets, Screen.Expense, Screen.Account)

    // 收到深層連結時，自動跳至首頁（排行榜所在處）
    val pendingTripId = MockData.pendingDeepLinkTripId.value
    LaunchedEffect(pendingTripId) {
        if (pendingTripId != null) {
            navController.navigate(Screen.Home.route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
            }
        }
    }

    // ⚠️ 測試用，確認 Crashlytics 後請刪除
    androidx.compose.foundation.layout.Box(modifier = androidx.compose.ui.Modifier.fillMaxSize()) {
        Scaffold(
        bottomBar = {
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route
            // 只有在主要頁面顯示底部導航
            val showBottomBar = bottomNavItems.any { it.route == currentRoute }

            if (showBottomBar) {
                NavigationBar(
                    containerColor = JapaneseColor.Surface,
                    tonalElevation = 8.dp
                ) {
                    val currentDestination = navBackStackEntry?.destination
                    bottomNavItems.forEach { screen ->
                        val isSelected = currentDestination?.hierarchy?.any { it.route == screen.route } == true
                        NavigationBarItem(
                            icon = { Icon(if (isSelected) screen.iconSelected else screen.icon, contentDescription = null) },
                            label = { Text(screen.label) },
                            selected = isSelected,
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = JapaneseColor.Primary,
                                selectedTextColor = JapaneseColor.Primary,
                                indicatorColor = JapaneseColor.Primary.copy(alpha = 0.1f)
                            ),
                            onClick = {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        // 4. 設定導航主機，這裡會呼叫其他檔案中的 Composable
        NavHost(
            navController = navController,
            startDestination = Screen.Home.route,
            modifier = Modifier
                .padding(innerPadding)
                .background(JapaneseColor.Background)
        ) {
            // --- 主要分頁 ---

            // 首頁 (位於 HomeScreen.kt)
            composable(Screen.Home.route) {
                HomeScreen(
                    onTripClick = { tripId -> navController.navigate("trip_detail/$tripId") },
                    onAIPlanClick = { navController.navigate("ai_planner_input") },
                    onTranslateClick = { navController.navigate("translation") },
                    onRecommendationClick = { type -> navController.navigate("recommendations/$type") },
                    onNavToTrips = {
                        navController.navigate(Screen.Trips.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onNavToTickets = {
                        navController.navigate(Screen.Tickets.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onChatClick = { navController.navigate("chat") }
                )
            }

            // 行程列表 (位於 TripsScreen.kt)
            composable(Screen.Trips.route) {
                TripsScreen(
                    onTripClick = { tripId -> navController.navigate("trip_detail/$tripId") }
                )
            }

            // 票券列表 (位於 TicketsScreen.kt)
            composable(Screen.Tickets.route) { TicketsScreen() }

            // 記帳列表 (位於 ExpenseScreen.kt)
            composable(Screen.Expense.route) {
                ExpenseScreen(
                    onTripClick    = { tripId -> navController.navigate("expense_detail/$tripId") },
                    onInvoiceScan  = { navController.navigate("invoice") }
                )
            }

            // 帳號頁面 (位於 AccountScreen.kt)
            composable(Screen.Account.route) { AccountScreen() }

            // --- 功能子頁面 ---

            // 翻譯助手 (位於 TranslationScreen.kt)
            composable("translation") {
                // ✅ 傳入跳轉帳號頁面的 callback
                TranslationScreen(
                    onBackClick = { navController.popBackStack() },
                    onNavToAccount = {
                        navController.navigate(Screen.Account.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                        }
                    }
                )
            }

            // 推薦頁面 (位於 RecommendationScreen.kt)
            composable(
                route = "recommendations/{type}",
                arguments = listOf(navArgument("type") { type = NavType.StringType })
            ) { backStackEntry ->
                val type = backStackEntry.arguments?.getString("type") ?: "all"
                RecommendationScreen(
                    initialType = type,
                    onBackClick = { navController.popBackStack() },
                    // ✅ 傳入跳轉到帳號頁面的 callback
                    onNavToAccount = {
                        navController.navigate(Screen.Account.route) {
                            // 避免堆疊過深，可選擇性清除 back stack
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                        }
                    }
                )
            }

            // 行程詳情 (位於 TripDetailScreen.kt)
            composable(
                route = "trip_detail/{tripId}",
                arguments = listOf(navArgument("tripId") { type = NavType.StringType })
            ) { backStackEntry ->
                val tripId = backStackEntry.arguments?.getString("tripId")
                TripDetailScreen(
                    tripId = tripId,
                    onBackClick = { navController.popBackStack() },
                    onChatClick = { id -> navController.navigate("chat/$id") }
                )
            }

            // 記帳詳情 (位於 TripExpenseDetailScreen.kt)
            composable(
                route = "expense_detail/{tripId}",
                arguments = listOf(navArgument("tripId") { type = NavType.StringType })
            ) { backStackEntry ->
                val tripId = backStackEntry.arguments?.getString("tripId")
                TripExpenseDetailScreen(
                    tripId = tripId,
                    onBackClick = { navController.popBackStack() }
                )
            }

            // --- AI 規劃流程 ---
            // AI 規劃流程
            composable("ai_planner_input") {
                AIPlannerInputScreen(
                    onStartPlanning = { dest, days, budget, extra ->
                        val encodedExtra = java.net.URLEncoder.encode(extra, "UTF-8")
                        navController.navigate("ai_planner_loading/$dest/$days/$budget?extra=$encodedExtra")
                    },
                    onBackClick = { navController.popBackStack() },
                    // ✅ 傳入跳轉帳號頁面的 callback
                    onNavToAccount = {
                        navController.navigate(Screen.Account.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(
                // [修正] 增加 extra 參數 (Optional)
                route = "ai_planner_loading/{destination}/{days}/{budget}?extra={extra}",
                arguments = listOf(
                    navArgument("destination") { type = NavType.StringType },
                    navArgument("days") { type = NavType.IntType },
                    navArgument("budget") { type = NavType.FloatType },
                    navArgument("extra") { type = NavType.StringType; defaultValue = "" }
                )
            ) { backStackEntry ->
                val dest = backStackEntry.arguments?.getString("destination") ?: ""
                val days = backStackEntry.arguments?.getInt("days") ?: 3
                val budget = backStackEntry.arguments?.getFloat("budget") ?: 0f
                val extra = backStackEntry.arguments?.getString("extra") ?: ""
                AIPlannerLoadingScreen(
                    destination = dest,
                    onFinished = {
                        // 傳遞 extra 到 result screen
                        val encodedExtra = java.net.URLEncoder.encode(extra, "UTF-8")
                        navController.navigate("ai_planner_result/$dest/$days/$budget?extra=$encodedExtra") {
                            popUpTo("ai_planner_input") { inclusive = true }
                        }
                    }
                )
            }

            composable(
                // [修正] 增加 extra 參數
                route = "ai_planner_result/{destination}/{days}/{budget}?extra={extra}",
                arguments = listOf(
                    navArgument("destination") { type = NavType.StringType },
                    navArgument("days") { type = NavType.IntType },
                    navArgument("budget") { type = NavType.FloatType },
                    navArgument("extra") { type = NavType.StringType; defaultValue = "" }
                )
            ) { backStackEntry ->
                val dest = backStackEntry.arguments?.getString("destination") ?: ""
                val days = backStackEntry.arguments?.getInt("days") ?: 3
                val budget = backStackEntry.arguments?.getFloat("budget") ?: 0f
                val extra = backStackEntry.arguments?.getString("extra") ?: ""
                AIPlannerResultScreen(
                    destination = dest,
                    days = days,
                    budget = budget.toDouble(),
                    extraRequirements = extra, // 傳入 AI
                    onBackClick = { navController.popBackStack() },
                    onSaveClick = { newTrip ->
                        MockData.addTrip(newTrip)
                        navController.navigate(Screen.Home.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                inclusive = false
                            }
                            launchSingleTop = true
                        }
                    }
                )
            }
            // ✅ 新增：聊天室路由
            composable("chat") {
                ChatScreen(onBackClick = { navController.popBackStack() })
            }
            composable(
                route = "chat/{tripId}",
                arguments = listOf(navArgument("tripId") { type = NavType.StringType })
            ) { backStackEntry ->
                val tripId = backStackEntry.arguments?.getString("tripId")
                ChatScreen(
                    onBackClick = { navController.popBackStack() },
                    initialTripId = tripId
                )
            }

            // 發票 OCR 掃描 (位於 InvoiceScreen.kt)
            composable(
                route = "invoice?tripId={tripId}",
                arguments = listOf(
                    navArgument("tripId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { backStackEntry ->
                val tripId = backStackEntry.arguments?.getString("tripId")
                InvoiceScreen(
                    preselectedTripId = tripId,
                    onBackClick = { navController.popBackStack() },
                    onSaved     = { navController.popBackStack() }
                )
            }

            // 快捷路由（不帶 tripId）
            composable("invoice") {
                InvoiceScreen(
                    preselectedTripId = null,
                    onBackClick = { navController.popBackStack() },
                    onSaved     = { navController.popBackStack() }
                )
            }

        }
    }
}
}