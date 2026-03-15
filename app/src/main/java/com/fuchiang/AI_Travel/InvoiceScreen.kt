package com.fuchiang.AI_Travel

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

// ---- OCR 狀態 ----
private enum class OcrState { IDLE, IMAGE_SELECTED, SCANNING, DONE, ERROR }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceScreen(
    preselectedTripId: String? = null,
    onBackClick: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val scope   = rememberCoroutineScope()

    // ---- 狀態 ----
    var ocrState       by remember { mutableStateOf(OcrState.IDLE) }
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var errorMsg       by remember { mutableStateOf("") }

    // ---- 辨識結果（可編輯欄位）----
    var editStoreName  by remember { mutableStateOf("") }
    var editDate       by remember { mutableStateOf("") }
    var editAmountStr  by remember { mutableStateOf("") }
    var editCurrency   by remember { mutableStateOf("TWD") }
    var editCategory   by remember { mutableStateOf("其他") }
    var editTaxStr     by remember { mutableStateOf("") }
    val editItems      = remember { mutableStateListOf<InvoiceItem>() }

    // 行程選擇
    val allTrips = MockData.trips.filter { !it.isArchived }
    var selectedTrip by remember {
        mutableStateOf(
            if (preselectedTripId != null) allTrips.find { it.id == preselectedTripId }
            else allTrips.firstOrNull()
        )
    }

    // ---- 相機 URI ----
    val cameraImageUri = remember { mutableStateOf<Uri?>(null) }

    // ---- 相機 Launcher ----
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            cameraImageUri.value?.let { uri ->
                uriToBitmap(context, uri)?.let { bmp ->
                    selectedBitmap = bmp
                    ocrState = OcrState.IMAGE_SELECTED
                }
            }
        }
    }

    // ---- 相簿 Launcher ----
    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            uriToBitmap(context, it)?.let { bmp ->
                selectedBitmap = bmp
                ocrState = OcrState.IMAGE_SELECTED
            }
        }
    }

    // ---- 相機權限 Launcher ----
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCamera(context, cameraImageUri, cameraLauncher)
        else Toast.makeText(context, "需要相機權限", Toast.LENGTH_SHORT).show()
    }

    // ---- 辨識執行函式（Gemini Vision）----
    fun runOcr() {
        val bmp = selectedBitmap ?: return
        ocrState = OcrState.SCANNING
        scope.launch {
            try {
                val result = UnifiedAIHelper.scanReceipt(bmp)
                if (result != null) {
                    editStoreName = result.title
                    editDate      = result.date
                    editAmountStr = if (result.amount > 0) InvoiceOcrHelper.formatAmount(result.amount) else ""
                    editCurrency  = result.currency
                    editCategory  = result.category
                    editTaxStr    = ""
                    editItems.clear()
                    ocrState = OcrState.DONE
                } else {
                    errorMsg = "Gemini 無法辨識此圖片，請重試"
                    ocrState = OcrState.ERROR
                }
            } catch (e: Exception) {
                errorMsg = e.message ?: "未知錯誤"
                ocrState = OcrState.ERROR
            }
        }
    }

    // ---- 儲存費用 ----
    fun saveExpense() {
        val trip   = selectedTrip ?: run {
            Toast.makeText(context, "請先選擇行程", Toast.LENGTH_SHORT).show(); return
        }
        val amount = editAmountStr.toDoubleOrNull() ?: run {
            Toast.makeText(context, "請輸入正確金額", Toast.LENGTH_SHORT).show(); return
        }
        val today  = SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(Date())
        MockData.addExpense(
            Expense(
                id       = UUID.randomUUID().toString(),
                tripId   = trip.id,
                title    = editStoreName.ifBlank { "發票費用" },
                amount   = amount,
                currency = editCurrency,
                category = editCategory,
                date     = editDate.ifBlank { today }
            )
        )
        Toast.makeText(context, "已儲存到「${trip.name}」", Toast.LENGTH_SHORT).show()
        onSaved()
    }

    // ===== UI =====
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("掃描發票", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = JapaneseColor.Surface)
            )
        },
        containerColor = JapaneseColor.Background
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ── 圖片預覽區 ──
            item {
                ImagePreviewSection(
                    bitmap = selectedBitmap,
                    onCameraClick = {
                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA)
                            == PackageManager.PERMISSION_GRANTED)
                            launchCamera(context, cameraImageUri, cameraLauncher)
                        else
                            permissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                    onGalleryClick = { galleryLauncher.launch("image/*") }
                )
            }

            // ── 辨識按鈕 / 狀態 ──
            item {
                when (ocrState) {
                    OcrState.IMAGE_SELECTED, OcrState.ERROR -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (ocrState == OcrState.ERROR) {
                                Text(
                                    "⚠️ 辨識失敗：$errorMsg",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Button(
                                onClick = ::runOcr,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary)
                            ) {
                                Icon(Icons.Filled.DocumentScanner, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Gemini 智慧辨識", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    OcrState.SCANNING -> {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = JapaneseColor.Surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp).fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(color = JapaneseColor.Primary)
                                Text("Gemini 辨識中，請稍候…", color = JapaneseColor.TextSecondary)
                            }
                        }
                    }
                    else -> Unit
                }
            }

            // ── 辨識結果：基本資訊 ──
            if (ocrState == OcrState.DONE) {
                item {
                    ResultBasicInfoCard(
                        storeName    = editStoreName,
                        date         = editDate,
                        amountStr    = editAmountStr,
                        currency     = editCurrency,
                        category     = editCategory,
                        taxStr       = editTaxStr,
                        onStoreNameChange  = { editStoreName = it },
                        onDateChange       = { editDate = it },
                        onAmountChange     = { editAmountStr = it },
                        onCurrencyChange   = { editCurrency = it },
                        onCategoryChange   = { editCategory = it },
                        onTaxChange        = { editTaxStr = it }
                    )
                }

                // ── 品項列表（唯讀，供確認）──
                if (editItems.isNotEmpty()) {
                    item {
                        ItemsPreviewCard(items = editItems)
                    }
                }

                // ── 儲存區 ──
                item {
                    SaveSection(
                        allTrips      = allTrips,
                        selectedTrip  = selectedTrip,
                        onTripSelected = { selectedTrip = it },
                        onSave         = ::saveExpense
                    )
                }
            }

            item { Spacer(Modifier.height(32.dp)) }
        }
    }
}

// ===== 子 Composable =====

@Composable
private fun ImagePreviewSection(
    bitmap: Bitmap?,
    onCameraClick: () -> Unit,
    onGalleryClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 圖片框
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFFEEEEEE)),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap        = bitmap.asImageBitmap(),
                    contentDescription = "發票圖片",
                    contentScale  = ContentScale.Fit,
                    modifier      = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Outlined.Receipt,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        tint = Color.Gray
                    )
                    Text("請拍攝或選取發票圖片", color = Color.Gray, fontSize = 14.sp)
                }
            }
        }

        // 拍照 / 相簿按鈕
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = onCameraClick,
                modifier = Modifier.weight(1f),
                border = BorderStroke(1.dp, JapaneseColor.Primary),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = JapaneseColor.Primary)
            ) {
                Icon(Icons.Filled.CameraAlt, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("拍照")
            }
            OutlinedButton(
                onClick = onGalleryClick,
                modifier = Modifier.weight(1f),
                border = BorderStroke(1.dp, JapaneseColor.Primary),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = JapaneseColor.Primary)
            ) {
                Icon(Icons.Filled.PhotoLibrary, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("從相簿選取")
            }
        }
    }
}

@Composable
private fun ResultBasicInfoCard(
    storeName: String, date: String, amountStr: String,
    currency: String, category: String, taxStr: String,
    onStoreNameChange: (String) -> Unit,
    onDateChange: (String) -> Unit,
    onAmountChange: (String) -> Unit,
    onCurrencyChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onTaxChange: (String) -> Unit
) {
    val currencies  = listOf("TWD", "JPY", "USD", "EUR", "CNY", "KRW")
    val categories  = listOf("餐飲", "交通", "住宿", "購物", "景點", "其他")
    var expandCurr  by remember { mutableStateOf(false) }
    var expandCat   by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors   = CardDefaults.cardColors(containerColor = JapaneseColor.Surface),
        shape    = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("辨識結果", style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold, color = JapaneseColor.Primary)
            HorizontalDivider(color = JapaneseColor.Divider)

            // 商店名稱
            OutlinedTextField(
                value = storeName, onValueChange = onStoreNameChange,
                label = { Text("商店 / 餐廳名稱") },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { Icon(Icons.Outlined.Store, null) },
                singleLine = true
            )

            // 日期
            OutlinedTextField(
                value = date, onValueChange = onDateChange,
                label = { Text("發票日期（yyyy/MM/dd）") },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { Icon(Icons.Outlined.CalendarToday, null) },
                singleLine = true,
                placeholder = { Text("例：2024/03/15") }
            )

            // 總金額 + 幣別（同行）
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = amountStr, onValueChange = onAmountChange,
                    label = { Text("總金額") },
                    modifier = Modifier.weight(1f),
                    leadingIcon = { Icon(Icons.Outlined.AttachMoney, null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                // 幣別下拉
                Column(modifier = Modifier.width(110.dp)) {
                    OutlinedCard(
                        onClick = { expandCurr = !expandCurr },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        border = BorderStroke(1.dp, if (expandCurr) JapaneseColor.Accent else Color.LightGray)
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp).fillMaxHeight(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(currency, fontWeight = FontWeight.Bold)
                            Icon(
                                if (expandCurr) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                                null, modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    DropdownMenu(expanded = expandCurr, onDismissRequest = { expandCurr = false }) {
                        currencies.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(c) },
                                onClick = { onCurrencyChange(c); expandCurr = false },
                                trailingIcon = if (c == currency) { { Icon(Icons.Filled.Check, null, tint = JapaneseColor.Primary) } } else null
                            )
                        }
                    }
                }
            }

            // 分類
            Column {
                Text("費用分類", style = MaterialTheme.typography.labelMedium,
                    color = JapaneseColor.TextSecondary, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                OutlinedCard(
                    onClick = { expandCat = !expandCat },
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, if (expandCat) JapaneseColor.Accent else Color.LightGray)
                ) {
                    Row(
                        Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(category, modifier = Modifier.weight(1f))
                        Icon(
                            if (expandCat) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                            null
                        )
                    }
                }
                DropdownMenu(expanded = expandCat, onDismissRequest = { expandCat = false }) {
                    categories.forEach { cat ->
                        DropdownMenuItem(
                            text = { Text(cat) },
                            onClick = { onCategoryChange(cat); expandCat = false },
                            trailingIcon = if (cat == category) { { Icon(Icons.Filled.Check, null, tint = JapaneseColor.Primary) } } else null
                        )
                    }
                }
            }

            // 稅額（選填）
            OutlinedTextField(
                value = taxStr, onValueChange = onTaxChange,
                label = { Text("稅額（選填）") },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { Icon(Icons.Outlined.Receipt, null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                placeholder = { Text("0") }
            )
        }
    }
}

@Composable
private fun ItemsPreviewCard(items: List<InvoiceItem>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors   = CardDefaults.cardColors(containerColor = JapaneseColor.Surface),
        shape    = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "品項明細（${items.size} 項）",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = JapaneseColor.Primary
            )
            HorizontalDivider(color = JapaneseColor.Divider)

            // 表頭
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("品名", modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall, color = JapaneseColor.TextSecondary)
                Text("數量", modifier = Modifier.width(36.dp), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall, color = JapaneseColor.TextSecondary)
                Text("單價", modifier = Modifier.width(72.dp), textAlign = TextAlign.End,
                    style = MaterialTheme.typography.labelSmall, color = JapaneseColor.TextSecondary)
            }
            HorizontalDivider(color = JapaneseColor.Divider)

            items.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(item.name,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2
                    )
                    Text(
                        "×${item.quantity}",
                        modifier = Modifier.width(36.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodySmall,
                        color = JapaneseColor.TextSecondary
                    )
                    Text(
                        InvoiceOcrHelper.formatAmount(item.price),
                        modifier = Modifier.width(72.dp),
                        textAlign = TextAlign.End,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun SaveSection(
    allTrips: List<Trip>,
    selectedTrip: Trip?,
    onTripSelected: (Trip) -> Unit,
    onSave: () -> Unit
) {
    var expandTrip by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors   = CardDefaults.cardColors(containerColor = JapaneseColor.Surface),
        shape    = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("儲存至行程", style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold, color = JapaneseColor.Primary)
            HorizontalDivider(color = JapaneseColor.Divider)

            if (allTrips.isEmpty()) {
                Text("尚無進行中的行程，請先建立行程。",
                    color = Color.Gray, style = MaterialTheme.typography.bodySmall)
            } else {
                // 行程下拉選擇
                Column {
                    Text("選擇行程", style = MaterialTheme.typography.labelMedium,
                        color = JapaneseColor.TextSecondary, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    OutlinedCard(
                        onClick = { expandTrip = !expandTrip },
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, if (expandTrip) JapaneseColor.Accent else Color.LightGray)
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            selectedTrip?.let {
                                Text(it.coverEmoji); Spacer(Modifier.width(8.dp))
                                Text(it.name, modifier = Modifier.weight(1f))
                            } ?: Text("請選擇行程", modifier = Modifier.weight(1f), color = Color.Gray)
                            Icon(
                                if (expandTrip) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                                null
                            )
                        }
                    }
                    DropdownMenu(expanded = expandTrip, onDismissRequest = { expandTrip = false }) {
                        allTrips.forEach { trip ->
                            DropdownMenuItem(
                                text = { Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(trip.coverEmoji); Spacer(Modifier.width(8.dp)); Text(trip.name)
                                }},
                                onClick = { onTripSelected(trip); expandTrip = false },
                                trailingIcon = if (trip.id == selectedTrip?.id) { { Icon(Icons.Filled.Check, null, tint = JapaneseColor.Primary) } } else null
                            )
                        }
                    }
                }

                Button(
                    onClick = onSave,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = selectedTrip != null,
                    colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary)
                ) {
                    Icon(Icons.Filled.Save, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("儲存為費用記錄", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// ===== 輔助函式 =====

private fun launchCamera(
    context: android.content.Context,
    uriState: androidx.compose.runtime.MutableState<Uri?>,
    launcher: androidx.activity.result.ActivityResultLauncher<Uri>
) {
    val file = File(context.cacheDir, "camera/invoice_${System.currentTimeMillis()}.jpg")
        .also { it.parentFile?.mkdirs() }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    uriState.value = uri
    launcher.launch(uri)
}

@Suppress("DEPRECATION")
private fun uriToBitmap(context: android.content.Context, uri: Uri): Bitmap? {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(
                ImageDecoder.createSource(context.contentResolver, uri)
            ) { decoder, _, _ -> decoder.isMutableRequired = true }
        } else {
            BitmapFactory.decodeStream(context.contentResolver.openInputStream(uri))
        }
    } catch (e: Exception) { null }
}
