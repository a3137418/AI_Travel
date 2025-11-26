package com.example.gemini_travel

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun AccountScreen() {
    val userProfile by MockData.userProfile
    val tripCount = MockData.trips.size
    val totalDays = MockData.trips.sumOf { it.days }
    val countries = MockData.trips.map { it.destination }.distinct().size
    var showEditProfile by remember { mutableStateOf(false) }
    var showSettingDialog by remember { mutableStateOf<String?>(null) }

    if (showEditProfile) {
        var newName by remember { mutableStateOf(userProfile.name) }
        var newEmail by remember { mutableStateOf(userProfile.email) }
        AlertDialog(
            onDismissRequest = { showEditProfile = false },
            title = { Text("編輯個人資料") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { OutlinedTextField(newName, { newName = it }, label = { Text("名稱") }); OutlinedTextField(newEmail, { newEmail = it }, label = { Text("Email") }) } },
            confirmButton = { TextButton({ MockData.updateUser(newName, newEmail); showEditProfile = false }) { Text("儲存") } },
            dismissButton = { TextButton({ showEditProfile = false }) { Text("取消") } }
        )
    }
    if (showSettingDialog != null) {
        AlertDialog(onDismissRequest = { showSettingDialog = null }, title = { Text(showSettingDialog!!) }, text = { Text("此功能尚在開發中...") }, confirmButton = { TextButton({ showSettingDialog = null }) { Text("確定") } })
    }

    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(80.dp).clip(CircleShape).background(Color.LightGray), contentAlignment = Alignment.Center) { Icon(Icons.Filled.Person, null, modifier = Modifier.size(40.dp), tint = Color.White) }
            Spacer(Modifier.width(16.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(userProfile.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    IconButton({ showEditProfile = true }) { Icon(Icons.Outlined.Edit, null, modifier = Modifier.size(16.dp)) }
                }
                Text(userProfile.email, style = MaterialTheme.typography.bodyMedium, color = JapaneseColor.TextSecondary)
            }
        }
        Divider(color = JapaneseColor.Divider)
        Text("我的足跡", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { StatCard("國家/地區", countries.toString()); StatCard("行程總數", tripCount.toString()); StatCard("累積天數", totalDays.toString()) }
        Text("設定", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        JapaneseCard {
            Column {
                SettingItem(Icons.Outlined.Language, "語言", "繁體中文") { showSettingDialog = "語言設定" }
                Divider(color = JapaneseColor.Divider)
                SettingItem(Icons.Outlined.CurrencyExchange, "預設貨幣", "TWD") { showSettingDialog = "貨幣設定" }
                Divider(color = JapaneseColor.Divider)
                SettingItem(Icons.Outlined.Palette, "旅遊風格偏好", "美食, 自然") { showSettingDialog = "偏好設定" }
                Divider(color = JapaneseColor.Divider)
                SettingItem(Icons.Outlined.Notifications, "通知設定", "開啟") { showSettingDialog = "通知設定" }
                Divider(color = JapaneseColor.Divider)
                SettingItem(Icons.Outlined.PrivacyTip, "隱私權政策", "") { showSettingDialog = "隱私權政策" }
            }
        }
        Spacer(Modifier.height(24.dp))
        OutlinedButton(onClick = {}, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Red)) { Text("登出") }
    }
}

@Composable
fun RowScope.StatCard(label: String, value: String) {
    Card(Modifier.weight(1f).padding(4.dp), colors = CardDefaults.cardColors(containerColor = JapaneseColor.SurfaceVariant)) {
        Column(Modifier.padding(16.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = JapaneseColor.Primary)
            Text(label, style = MaterialTheme.typography.bodySmall, color = JapaneseColor.TextSecondary)
        }
    }
}

@Composable
fun SettingItem(icon: ImageVector, title: String, value: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onClick() }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = JapaneseColor.TextSecondary)
        Spacer(Modifier.width(16.dp))
        Text(title, modifier = Modifier.weight(1f))
        Text(value, color = JapaneseColor.TextSecondary, style = MaterialTheme.typography.bodyMedium)
        Icon(Icons.Filled.ChevronRight, null, tint = Color.LightGray)
    }
}