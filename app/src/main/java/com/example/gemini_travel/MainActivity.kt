package com.example.gemini_travel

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

// 1. 這是 App 的進入點
class MainActivity : ComponentActivity() {
    @RequiresApi(Build.VERSION_CODES.O)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // [新增] 初始化 Firebase (重要！)
        MockData.initialize()

        setContent {
            // 套用 Theme.kt 中的主題
            TravelMateTheme {
                MainApp()
            }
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
                    }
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
                    onTripClick = { tripId -> navController.navigate("expense_detail/$tripId") }
                )
            }

            // 帳號頁面 (位於 AccountScreen.kt)
            composable(Screen.Account.route) { AccountScreen() }

            // --- 功能子頁面 ---

            // 翻譯助手 (位於 TranslationScreen.kt)
            composable("translation") {
                TranslationScreen(onBackClick = { navController.popBackStack() })
            }

            // 推薦頁面 (位於 RecommendationScreen.kt)
            composable(
                route = "recommendations/{type}",
                arguments = listOf(navArgument("type") { type = NavType.StringType })
            ) { backStackEntry ->
                val type = backStackEntry.arguments?.getString("type") ?: "all"
                RecommendationScreen(
                    initialType = type,
                    onBackClick = { navController.popBackStack() }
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
                    onBackClick = { navController.popBackStack() }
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

            // --- AI 規劃流程 (位於 AIPlannerScreens.kt) ---

            composable("ai_planner_input") {
                AIPlannerInputScreen(
                    onStartPlanning = { dest, days, budget ->
                        navController.navigate("ai_planner_loading/$dest/$days/$budget")
                    },
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable(
                route = "ai_planner_loading/{destination}/{days}/{budget}",
                arguments = listOf(
                    navArgument("destination") { type = NavType.StringType },
                    navArgument("days") { type = NavType.IntType },
                    navArgument("budget") { type = NavType.FloatType }
                )
            ) { backStackEntry ->
                val dest = backStackEntry.arguments?.getString("destination") ?: ""
                val days = backStackEntry.arguments?.getInt("days") ?: 3
                val budget = backStackEntry.arguments?.getFloat("budget") ?: 0f

                AIPlannerLoadingScreen(
                    destination = dest,
                    onFinished = {
                        navController.navigate("ai_planner_result/$dest/$days/$budget") {
                            popUpTo("ai_planner_input") { inclusive = true }
                        }
                    }
                )
            }

            composable(
                route = "ai_planner_result/{destination}/{days}/{budget}",
                arguments = listOf(
                    navArgument("destination") { type = NavType.StringType },
                    navArgument("days") { type = NavType.IntType },
                    navArgument("budget") { type = NavType.FloatType }
                )
            ) { backStackEntry ->
                val dest = backStackEntry.arguments?.getString("destination") ?: ""
                val days = backStackEntry.arguments?.getInt("days") ?: 3
                val budget = backStackEntry.arguments?.getFloat("budget") ?: 0f

                AIPlannerResultScreen(
                    destination = dest,
                    days = days,
                    budget = budget.toDouble(),
                    onBackClick = { navController.popBackStack() },
                    onSaveClick = { newTrip ->
                        MockData.addTrip(newTrip)
                        // 儲存後清理堆疊並回到首頁
                        navController.navigate(Screen.Home.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                inclusive = false
                            }
                            launchSingleTop = true
                        }
                    }
                )
            }
        }
    }
}