package com.example.gemini_travel

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TranslationScreen(onBackClick: () -> Unit) {
    var inputText by remember { mutableStateOf("") }
    var outputText by remember { mutableStateOf("") }
    var isTranslating by remember { mutableStateOf(false) }

    // 語言選擇相關狀態
    var targetLang by remember { mutableStateOf("日文") }
    var isLangDropdownExpanded by remember { mutableStateOf(false) }
    val languages = listOf("日文", "英文", "韓文", "泰文", "法文", "德文", "西班牙文")

    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    val commonPhrases = listOf("你好", "謝謝", "這個多少錢？", "廁所在哪裡？", "可以幫我拍照嗎？", "請給我菜單", "我不吃辣", "可以刷卡嗎？")

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AI 翻譯助手") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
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
            // Language Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("繁體中文", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                Icon(Icons.Filled.SwapHoriz, contentDescription = "To", tint = JapaneseColor.Primary)

                // 下拉選單區域
                Box {
                    Row(
                        modifier = Modifier
                            .clickable { isLangDropdownExpanded = true }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(targetLang, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = JapaneseColor.Primary)
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = JapaneseColor.Primary)
                    }

                    DropdownMenu(
                        expanded = isLangDropdownExpanded,
                        onDismissRequest = { isLangDropdownExpanded = false }
                    ) {
                        languages.forEach { lang ->
                            DropdownMenuItem(
                                text = { Text(lang) },
                                onClick = {
                                    targetLang = lang
                                    isLangDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // Input Area
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                label = { Text("請輸入文字") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp),
                keyboardOptions = KeyboardOptions.Default.copy(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = {
                    focusManager.clearFocus()
                    if (inputText.isNotEmpty()) {
                        isTranslating = true
                        scope.launch {
                            outputText = OpenAIHelper.translate(inputText, targetLang)
                            isTranslating = false
                        }
                    }
                })
            )

            // Action Button
            Button(
                onClick = {
                    focusManager.clearFocus()
                    if (inputText.isNotEmpty()) {
                        isTranslating = true
                        scope.launch {
                            outputText = OpenAIHelper.translate(inputText, targetLang)
                            isTranslating = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = JapaneseColor.Primary),
                enabled = !isTranslating
            ) {
                if (isTranslating) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Gemini 思考中...")
                } else {
                    Icon(Icons.Filled.Translate, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("翻譯成 $targetLang")
                }
            }

            // Output Area
            if (outputText.isNotEmpty()) {
                JapaneseCard {
                    Column(Modifier.fillMaxWidth()) {
                        Text("Gemini 翻譯結果 ($targetLang)", style = MaterialTheme.typography.labelMedium, color = JapaneseColor.TextSecondary)
                        Spacer(Modifier.height(8.dp))
                        Text(outputText, style = MaterialTheme.typography.headlineSmall, color = JapaneseColor.Primary)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            IconButton(onClick = { /* Copy Logic */ }) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy")
                            }
                        }
                    }
                }
            }

            Divider(color = JapaneseColor.Divider)

            // Quick Phrases
            Text("常用旅遊會話 (點擊帶入)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                commonPhrases.forEach { phrase ->
                    SuggestionChip(
                        onClick = { inputText = phrase },
                        label = { Text(phrase) }
                    )
                }
            }
        }
    }
}