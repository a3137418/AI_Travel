package com.fuchiang.AI_Travel

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// 🔥 最精簡版本 - 只測試日期選擇器
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddExpenseDialog_Minimal(
    initialExpense: Expense? = null,
    onDismiss: () -> Unit,
    onConfirm: (String, Double, String, String, String, String) -> Unit
) {
    var title by remember { mutableStateOf(initialExpense?.title ?: "") }
    var amountStr by remember { mutableStateOf(initialExpense?.amount?.toString() ?: "") }

    // 📅 日期選擇器狀態
    var showDatePicker by remember { mutableStateOf(false) }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = System.currentTimeMillis()
    )
    val formattedDate = datePickerState.selectedDateMillis?.let {
        SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(Date(it))
    } ?: SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(Date())

    // 🔥 日曆對話框 - 一定要在最外層
    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("確定")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("取消")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initialExpense == null) "新增記帳" else "編輯記帳",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 名稱
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("名稱") },
                    modifier = Modifier.fillMaxWidth()
                )

                // 金額
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = {
                        if (it.all { c -> c.isDigit() || c == '.' }) amountStr = it
                    },
                    label = { Text("金額") },
                    modifier = Modifier.fillMaxWidth()
                )

                // 📅 日期選擇 - 精簡版
                Text("日期", fontWeight = FontWeight.Bold)

                Button(
                    onClick = {
                        println("🔥 日期按鈕被點擊")
                        showDatePicker = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF6750A4)
                    )
                ) {
                    Icon(Icons.Default.CalendarToday, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(formattedDate, fontWeight = FontWeight.Bold)
                }

                Text(
                    "點擊上方按鈕選擇日期",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: 0.0
                    if (title.isNotBlank()) {
                        onConfirm(title, amt, "餐飲", "TWD", "trip1", formattedDate)
                    }
                },
                enabled = title.isNotBlank() && amountStr.toDoubleOrNull() != null
            ) {
                Text("儲存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

// 🔥 測試用：在 ExpenseScreen 中使用
@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun ExpenseScreen_Test(onTripClick: (String) -> Unit) {
    var showAddDialog by remember { mutableStateOf(false) }

    if (showAddDialog) {
        AddExpenseDialog_Minimal(
            onDismiss = { showAddDialog = false },
            onConfirm = { title, amount, category, currency, tripId, date ->
                println("✅ 儲存: $title, $amount, $date")
                showAddDialog = false
            }
        )
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    println("🔥 FAB 被點擊")
                    showAddDialog = true
                }
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add")
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center
        ) {
            Text("點擊右下角 + 號測試日期選擇器")
        }
    }
}
