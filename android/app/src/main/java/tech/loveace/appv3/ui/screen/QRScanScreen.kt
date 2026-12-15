@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package tech.loveace.appv3.ui.screen

import android.Manifest
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import tech.loveace.appv3.ui.designsystem.ExpressiveIconAction
import tech.loveace.appv3.ui.designsystem.ExpressiveStateKind
import tech.loveace.appv3.ui.designsystem.ExpressiveStateView
import tech.loveace.appv3.ui.designsystem.ExpressiveTone
import tech.loveace.appv3.ui.designsystem.ExpressiveTopAppBar
import tech.loveace.appv3.ui.designsystem.rememberReduceMotion
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import java.nio.ByteBuffer
import java.util.concurrent.Executors
import kotlin.math.min

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QRScanScreen(onBack: () -> Unit, onScanned: (String) -> Unit, title: String = "扫码签到") {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    if (hasCameraPermission) {
        var boundCamera by remember { mutableStateOf<Camera?>(null) }
        var hasFlashUnit by remember { mutableStateOf(false) }
        var torchEnabled by remember { mutableStateOf(false) }

        LaunchedEffect(boundCamera, torchEnabled) {
            boundCamera?.cameraControl?.enableTorch(torchEnabled)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            CameraPreviewWithScanner(
                onScanned = onScanned,
                onCameraReady = { camera ->
                    boundCamera = camera
                    hasFlashUnit = camera.cameraInfo.hasFlashUnit()
                },
            )

            ScanOverlay()

            // 顶部浮动 HUD（返回 + 标题胶囊 + 手电筒）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ExpressiveIconAction(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    onClick = onBack,
                    shape = ExpressiveShapeKind.CIRCLE,
                    tone = ExpressiveTone.INVERSE,
                    size = 44.dp,
                )

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.52f))
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCodeScanner,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmallEmphasized,
                        color = Color.White,
                    )
                }

                ExpressiveIconAction(
                    icon = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                    contentDescription = if (torchEnabled) "关闭手电筒" else "打开手电筒",
                    onClick = { torchEnabled = !torchEnabled },
                    shape = ExpressiveShapeKind.COOKIE_7,
                    tone = if (torchEnabled) ExpressiveTone.PRIMARY else ExpressiveTone.INVERSE,
                    filled = torchEnabled,
                    enabled = hasFlashUnit,
                    size = 44.dp,
                )
            }

            // 底部提示胶囊
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 48.dp)
                    .align(Alignment.BottomCenter),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.62f),
                    shape = CircleShape,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "请将二维码放入框内自动识别",
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    } else {
        Scaffold(
            topBar = {
                ExpressiveTopAppBar(
                    title = "扫码签到",
                    onBack = onBack,
                )
            },
            containerColor = MaterialTheme.colorScheme.surface,
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                ExpressiveStateView(
                    kind = ExpressiveStateKind.LOGIN,
                    title = "需要摄像头权限",
                    description = "扫码签到需要使用摄像头扫描活动二维码",
                    actionText = "授予权限",
                    onAction = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                )
            }
        }
    }
}

@Composable
private fun CameraPreviewWithScanner(
    onScanned: (String) -> Unit,
    onCameraReady: (Camera) -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasScanned by remember { mutableStateOf(false) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose { analysisExecutor.shutdown() }
    }

    AndroidView(
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)

            cameraProviderFuture.addListener({
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }

                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                val reader = MultiFormatReader().apply {
                    val hints = mapOf(
                        DecodeHintType.POSSIBLE_FORMATS to listOf(
                            BarcodeFormat.QR_CODE,
                            BarcodeFormat.DATA_MATRIX,
                            BarcodeFormat.CODE_128,
                            BarcodeFormat.EAN_13,
                            BarcodeFormat.EAN_8,
                        ),
                        DecodeHintType.TRY_HARDER to true,
                    )
                    setHints(hints)
                }

                imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                    if (!hasScanned) {
                        val result = decodeImageProxy(reader, imageProxy)
                        if (result != null) {
                            hasScanned = true
                            Handler(Looper.getMainLooper()).post { onScanned(result) }
                        }
                    }
                    imageProxy.close()
                }

                try {
                    cameraProvider.unbindAll()
                    val camera = cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        imageAnalysis,
                    )
                    onCameraReady(camera)
                } catch (e: Exception) {
                    Log.e("QRScan", "Camera bind failed", e)
                }
            }, ContextCompat.getMainExecutor(ctx))

            previewView
        },
        modifier = Modifier.fillMaxSize(),
    )
}

private fun decodeImageProxy(reader: MultiFormatReader, imageProxy: ImageProxy): String? {
    val plane = imageProxy.planes[0]
    val buffer: ByteBuffer = plane.buffer
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)

    val width = imageProxy.width
    val height = imageProxy.height
    val rowStride = plane.rowStride

    val source = PlanarYUVLuminanceSource(
        bytes, rowStride, height, 0, 0, width, height, false
    )
    val binaryBitmap = BinaryBitmap(HybridBinarizer(source))

    return try {
        reader.decodeWithState(binaryBitmap).text
    } catch (_: NotFoundException) {
        null
    } catch (e: Exception) {
        Log.e("QRScan", "Decode error", e)
        null
    } finally {
        reader.reset()
    }
}

@Composable
private fun ScanOverlay() {
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val reduceMotion = rememberReduceMotion()

    val scanProgress = if (reduceMotion) {
        0.5f
    } else {
        val transition = rememberInfiniteTransition(label = "qr_scan_line")
        val value by transition.animateFloat(
            initialValue = 0.08f,
            targetValue = 0.92f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "qr_scan_line_y",
        )
        value
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
    ) {
        val scanSize = min(size.width, size.height) * 0.68f
        val left = (size.width - scanSize) / 2f
        val top = (size.height - scanSize) / 2f
        val radius = 28.dp.toPx()

        // 半透明遮罩
        drawRect(Color.Black.copy(alpha = 0.56f))

        // 圆角镂空扫描窗
        drawRoundRect(
            color = Color.Transparent,
            topLeft = Offset(left, top),
            size = Size(scanSize, scanSize),
            cornerRadius = CornerRadius(radius, radius),
            blendMode = BlendMode.Clear,
        )

        // 柔和边框
        drawRoundRect(
            color = Color.White.copy(alpha = 0.28f),
            topLeft = Offset(left, top),
            size = Size(scanSize, scanSize),
            cornerRadius = CornerRadius(radius, radius),
            style = Stroke(width = 1.5.dp.toPx()),
        )

        // 四角 M3E 粗圆弧角标
        val cornerStroke = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round)
        val arm = 24.dp.toPx()
        val right = left + scanSize
        val bottom = top + scanSize

        fun drawCornerArc(startX: Float, startY: Float, ctrlX: Float, ctrlY: Float, endX: Float, endY: Float) {
            val path = Path().apply {
                moveTo(startX, startY)
                quadraticTo(ctrlX, ctrlY, endX, endY)
            }
            drawPath(path = path, color = primaryContainer, style = cornerStroke)
        }

        // 左上
        drawCornerArc(left, top + radius + arm * 0.4f, left, top, left + radius + arm * 0.4f, top)
        // 右上
        drawCornerArc(right - radius - arm * 0.4f, top, right, top, right, top + radius + arm * 0.4f)
        // 左下
        drawCornerArc(left, bottom - radius - arm * 0.4f, left, bottom, left + radius + arm * 0.4f, bottom)
        // 右下
        drawCornerArc(right - radius - arm * 0.4f, bottom, right, bottom, right, bottom - radius - arm * 0.4f)

        // 扫描光带
        val lineY = top + scanSize * scanProgress
        val inset = 22.dp.toPx()
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, primary, primaryContainer, primary, Color.Transparent),
                startX = left + inset,
                endX = right - inset,
            ),
            start = Offset(left + inset, lineY),
            end = Offset(right - inset, lineY),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}
