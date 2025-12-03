package com.example.gemini_travel

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranslationScreen(
    onBackClick: () -> Unit,
    onNavToAccount: () -> Unit) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    // --- 狀態變數 ---
    var inputText by remember { mutableStateOf("") }
    var outputText by remember { mutableStateOf("") }
    var isTranslating by remember { mutableStateOf(false) }

    // 語言設定
    // ✅ 1. 增加 sourceLang 狀態
    var sourceLang by remember { mutableStateOf("繁體中文") }
    var targetLang by remember { mutableStateOf("日文") }

    // ✅ 2. 更新語言列表 (加入繁體中文)
    val languages = listOf("繁體中文", "日文", "英文", "韓文", "泰文", "法文", "德文", "西班牙文")

    // --- 語音輸入 (Speech-to-Text) ---
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            val results = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            if (!results.isNullOrEmpty()) {
                inputText = results[0]
            }
        }
    }

    fun startSpeechToText() {
        // ✅ 檢查 API Key (語音輸入不需要 Key，但後續翻譯需要)
        // 這裡可以不擋，讓使用者先輸入，翻譯時再擋
        val langCode = when(sourceLang) {
            "繁體中文" -> "zh-TW"
            "英文" -> "en-US"
            "日文" -> "ja-JP"
            "韓文" -> "ko-KR"
            else -> Locale.getDefault().toString()
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, langCode)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "請開始說話...")
        }
        try {
            speechLauncher.launch(intent)
        } catch (e: Exception) {
            Toast.makeText(context, "您的裝置不支援語音輸入", Toast.LENGTH_SHORT).show()
        }
    }

    // --- 語音朗讀 (Text-to-Speech) ---
    var tts: TextToSpeech? by remember { mutableStateOf(null) }

    DisposableEffect(context) {
        val ttsInstance = TextToSpeech(context) { status ->
            if (status != TextToSpeech.SUCCESS) { /* Init failed */ }
        }
        tts = ttsInstance
        onDispose {
            ttsInstance.stop()
            ttsInstance.shutdown()
        }
    }

    fun speakOut(text: String, languageName: String) {
        if (text.isBlank()) return

        val locale = when (languageName) {
            "繁體中文" -> Locale.TRADITIONAL_CHINESE
            "日文" -> Locale.JAPAN
            "英文" -> Locale.ENGLISH
            "韓文" -> Locale.KOREAN
            "法文" -> Locale.FRANCE
            "德文" -> Locale.GERMANY
            "泰文" -> Locale("th")
            "西班牙文" -> Locale("es")
            else -> Locale.US
        }

        tts?.let {
            val result = it.setLanguage(locale)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                Toast.makeText(context, "此語言不支援語音朗讀", Toast.LENGTH_SHORT).show()
            } else {
                it.speak(text, TextToSpeech.QUEUE_FLUSH, null, "")
            }
        }
    }

    fun copyToClipboard(text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("Translation", text)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(context, "已複製", Toast.LENGTH_SHORT).show()
    }

    // 執行翻譯
    fun performTranslation() {
        focusManager.clearFocus()

        // ✅ 檢查 API Key
        val model = MockData.selectedAIModel.value
        val hasKey = if (model == "Gemini") MockData.userGeminiApiKey.value.isNotBlank() else MockData.userOpenAiApiKey.value.isNotBlank()

        if (!hasKey) {
            Toast.makeText(context, "未設定 $model API Key，請前往設定。", Toast.LENGTH_LONG).show()
            onNavToAccount() // 跳轉
            return
        }

        if (inputText.isNotEmpty()) {
            isTranslating = true
            scope.launch {
                outputText = UnifiedAIHelper.translate(inputText, sourceLang, targetLang)
                isTranslating = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AI 翻譯助手") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) { Icon(Icons.Filled.ArrowBack, "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = JapaneseColor.Surface)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // --- 語言選擇區 (雙向) ---
            JapaneseCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 1. 來源語言選單
                    LanguageSelector(
                        currentLang = sourceLang,
                        onLangChange = { sourceLang = it },
                        languages = languages,
                        modifier = Modifier.weight(1f)
                    )

                    // 2. 互換按鈕
                    IconButton(
                        onClick = {
                            val temp = sourceLang
                            sourceLang = targetLang
                            targetLang = temp

                            // 如果有翻譯結果，順便也把文字互換並重翻
                            if (outputText.isNotEmpty()) {
                                inputText = outputText
                                outputText = ""
                                // performTranslation() // 可選：自動重翻
                            }
                        }
                    ) {
                        Icon(Icons.Filled.SwapHoriz, contentDescription = "Swap", tint = JapaneseColor.Primary)
                    }

                    // 3. 目標語言選單
                    LanguageSelector(
                        currentLang = targetLang,
                        onLangChange = { targetLang = it },
                        languages = languages,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // --- 輸入區 ---
            Text("輸入內容 ($sourceLang)", style = MaterialTheme.typography.labelLarge, color = JapaneseColor.TextSecondary)

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                modifier = Modifier.fillMaxWidth().height(150.dp),
                placeholder = { Text("請輸入或語音輸入...") },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = JapaneseColor.Primary,
                    unfocusedBorderColor = Color.LightGray
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { performTranslation() }),
                trailingIcon = {
                    // 語音輸入按鈕
                    IconButton(onClick = { startSpeechToText() }) {
                        Icon(Icons.Outlined.Mic, "語音輸入", tint = JapaneseColor.Primary)
                    }
                }
            )

            // --- 翻譯按鈕 ---
            Button(
                onClick = { performTranslation() },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary),
                enabled = !isTranslating
            ) {
                if (isTranslating) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("翻譯中...")
                } else {
                    Icon(Icons.Filled.Translate, null)
                    Spacer(Modifier.width(8.dp))
                    Text("開始翻譯")
                }
            }

            // --- 結果顯示區 ---
            if (outputText.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("翻譯結果 ($targetLang)", style = MaterialTheme.typography.labelLarge, color = JapaneseColor.TextSecondary)

                JapaneseCard {
                    Column(Modifier.fillMaxWidth()) {
                        Text(
                            text = outputText,
                            style = MaterialTheme.typography.headlineSmall,
                            color = JapaneseColor.TextPrimary
                        )

                        Spacer(Modifier.height(16.dp))
                        Divider(color = JapaneseColor.Divider.copy(alpha = 0.5f))
                        Spacer(Modifier.height(8.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { speakOut(outputText, targetLang) }) {
                                Icon(Icons.Outlined.VolumeUp, null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("朗讀")
                            }
                            TextButton(onClick = { copyToClipboard(outputText) }) {
                                Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("複製")
                            }
                        }
                    }
                }
            }

            // --- 常用會話 ---
            Spacer(Modifier.height(16.dp))
            Text("常用旅遊會話 (自動帶入)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val phrases = listOf("你好", "謝謝", "這個多少錢？", "廁所在哪裡？", "請給我菜單", "我不吃辣", "可以刷卡嗎？", "請幫我結帳")
                phrases.forEach { phrase ->
                    SuggestionChip(
                        onClick = { inputText = phrase },
                        label = { Text(phrase) },
                        colors = SuggestionChipDefaults.suggestionChipColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, Color.LightGray)
                    )
                }
            }
        }
    }
}

// --- 抽取出來的語言選擇選單元件 ---
@Composable
fun LanguageSelector(
    currentLang: String,
    onLangChange: (String) -> Unit,
    languages: List<String>,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { expanded = true }
                .padding(8.dp)
                .fillMaxWidth(), // 讓點擊區域填滿
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center // 文字置中
        ) {
            // 語言圓圈
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(JapaneseColor.Primary.copy(alpha = 0.1f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = currentLang.take(1),
                    fontWeight = FontWeight.Bold,
                    color = JapaneseColor.Primary
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = currentLang,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = JapaneseColor.Primary,
                maxLines = 1 // 避免文字過長換行
            )
            Icon(Icons.Filled.ArrowDropDown, null, tint = JapaneseColor.Primary)
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            languages.forEach { lang ->
                DropdownMenuItem(
                    text = { Text(lang) },
                    onClick = {
                        onLangChange(lang)
                        expanded = false
                    }
                )
            }
        }
    }
}