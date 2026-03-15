package com.fuchiang.AI_Travel

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun CameraReceiptScannerDialog(
    onDismiss: () -> Unit,
    onScanned: (ScannedReceiptData) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var isProcessing by remember { mutableStateOf(false) }
    val imageCapture = remember { ImageCapture.Builder().build() }

    // 掃描線動畫
    val infiniteTransition = rememberInfiniteTransition(label = "scan")
    val scanLineProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scanLine"
    )

    Dialog(
        onDismissRequest = { if (!isProcessing) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            // 相機預覽
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).also { previewView ->
                        val future = ProcessCameraProvider.getInstance(ctx)
                        future.addListener({
                            try {
                                val cameraProvider = future.get()
                                val preview = Preview.Builder().build()
                                preview.setSurfaceProvider(previewView.surfaceProvider)
                                cameraProvider.unbindAll()
                                cameraProvider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    imageCapture
                                )
                            } catch (e: Exception) {
                                Toast.makeText(ctx, "無法開啟相機：${e.message}", Toast.LENGTH_SHORT).show()
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // 掃描框 + 動畫掃描線
            if (!isProcessing) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val frameW = size.width * 0.85f
                    val frameH = frameW * 0.58f
                    val frameL = (size.width - frameW) / 2f
                    val frameT = (size.height - frameH) / 2f
                    val corner = 32.dp.toPx()
                    val sw = 3.dp.toPx()
                    val green = Color(0xFF00E676)

                    // 半透明暗化背景
                    drawRect(Color.Black.copy(alpha = 0.42f))

                    // 四角 L 型邊框
                    // 左上
                    drawLine(green, Offset(frameL, frameT + corner), Offset(frameL, frameT), sw)
                    drawLine(green, Offset(frameL, frameT), Offset(frameL + corner, frameT), sw)
                    // 右上
                    drawLine(green, Offset(frameL + frameW - corner, frameT), Offset(frameL + frameW, frameT), sw)
                    drawLine(green, Offset(frameL + frameW, frameT), Offset(frameL + frameW, frameT + corner), sw)
                    // 左下
                    drawLine(green, Offset(frameL, frameT + frameH - corner), Offset(frameL, frameT + frameH), sw)
                    drawLine(green, Offset(frameL, frameT + frameH), Offset(frameL + corner, frameT + frameH), sw)
                    // 右下
                    drawLine(green, Offset(frameL + frameW - corner, frameT + frameH), Offset(frameL + frameW, frameT + frameH), sw)
                    drawLine(green, Offset(frameL + frameW, frameT + frameH - corner), Offset(frameL + frameW, frameT + frameH), sw)

                    // 動畫掃描線
                    val margin = 10.dp.toPx()
                    val scanY = frameT + margin + (frameH - margin * 2) * scanLineProgress
                    drawLine(
                        color = green.copy(alpha = 0.8f),
                        start = Offset(frameL + margin, scanY),
                        end = Offset(frameL + frameW - margin, scanY),
                        strokeWidth = 2.dp.toPx()
                    )
                }
            }

            // 頂部關閉 + 標題
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .align(Alignment.TopStart),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { if (!isProcessing) onDismiss() },
                    enabled = !isProcessing
                ) {
                    Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.55f)) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "關閉",
                            tint = Color.White,
                            modifier = Modifier.padding(6.dp)
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                Text("掃描發票", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }

            // 框內提示文字（置於掃描框下方）
            if (!isProcessing) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.Center)
                        .padding(top = 200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "將發票對準框內，點擊拍照",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // 底部：拍照按鈕 / 辨識中狀態
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 40.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isProcessing) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(color = Color(0xFF00E676), modifier = Modifier.size(52.dp), strokeWidth = 3.dp)
                        Text("Gemini 辨識中，請稍候...", color = Color.White, fontSize = 14.sp)
                    }
                } else {
                    // 快門按鈕
                    IconButton(
                        onClick = {
                            isProcessing = true
                            val outputFile = File(
                                context.cacheDir,
                                "camera/scan_${System.currentTimeMillis()}.jpg"
                            ).also { it.parentFile?.mkdirs() }
                            val outputOptions = ImageCapture.OutputFileOptions.Builder(outputFile).build()
                            imageCapture.takePicture(
                                outputOptions,
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                                        scope.launch {
                                            try {
                                                val bitmap = BitmapFactory.decodeFile(outputFile.absolutePath)
                                                val result = UnifiedAIHelper.scanReceipt(bitmap)
                                                if (result != null) {
                                                    onScanned(result)
                                                } else {
                                                    Toast.makeText(context, "無法辨識發票，請重試", Toast.LENGTH_SHORT).show()
                                                    isProcessing = false
                                                }
                                            } catch (e: Exception) {
                                                Toast.makeText(context, "掃描失敗：${e.message}", Toast.LENGTH_SHORT).show()
                                                isProcessing = false
                                            }
                                        }
                                    }

                                    override fun onError(exc: ImageCaptureException) {
                                        Toast.makeText(context, "拍照失敗，請重試", Toast.LENGTH_SHORT).show()
                                        isProcessing = false
                                    }
                                }
                            )
                        },
                        modifier = Modifier.size(76.dp)
                    ) {
                        // 外圓（白色）
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(76.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                // 內圓（綠色）
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF00C853),
                                    modifier = Modifier.size(60.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.CameraAlt,
                                        contentDescription = "拍照",
                                        tint = Color.White,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
