@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package tech.loveace.appv3.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tech.loveace.appv3.ui.designsystem.ExpressiveIconAction
import tech.loveace.appv3.ui.designsystem.ExpressiveLoadingIndicator
import tech.loveace.appv3.ui.designsystem.ExpressivePillTag
import tech.loveace.appv3.ui.designsystem.ExpressiveShapeBadge
import tech.loveace.appv3.ui.designsystem.ExpressiveTone
import tech.loveace.appv3.ui.designsystem.LocalIsWideScreen
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * 裁切形状：Circle 为圆形，Custom 为自定义宽高比矩形
 */
sealed class CropShape {
    data object Circle : CropShape()

    /** @param aspectRatio 宽/高比，如 16f/9f、9f/16f、1f 等 */
    data class Custom(val aspectRatio: Float) : CropShape()

    companion object {
        val Square = Custom(1f)
        val Landscape = Custom(16f / 9f)
        val Portrait = Custom(9f / 16f)
    }
}

/**
 * M3E 1.5 图片裁切对话框
 * 裁切框固定居中，图片在框下拖动/缩放，不能拖出裁切框。
 *
 * @param imageUri 待裁切图片
 * @param cropShape 裁切形状（Circle 或 Custom(宽高比)）
 * @param onCropped 裁切完成回调
 * @param onDismiss 取消回调
 */
@Composable
fun ImageCropDialog(
    imageUri: Uri,
    cropShape: CropShape = CropShape.Circle,
    onCropped: (Uri) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val isWide = LocalIsWideScreen.current
    var bitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(imageUri) {
        bitmap = withContext(Dispatchers.IO) {
            loadAndDecodeBitmap(context, imageUri)?.asImageBitmap()
        }
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.72f))
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = if (isWide) 32.dp else 12.dp, vertical = if (isWide) 24.dp else 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = if (isWide) {
                    Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .fillMaxHeight(0.92f)
                } else {
                    Modifier.fillMaxSize()
                },
                shape = RoundedCornerShape(32.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                ) {
                    // 顶栏：ExpressiveShapeBadge 徽章 + 标题 + 关闭按钮
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ExpressiveShapeBadge(
                            shape = ExpressiveShapeKind.COOKIE_7,
                            size = 42.dp,
                            tone = ExpressiveTone.PRIMARY,
                            icon = Icons.Rounded.Crop,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = if (cropShape is CropShape.Circle) "裁切头像" else "裁切图片",
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "双指缩放与拖动调整裁切区域",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        ExpressivePillTag(
                            text = "${"%.1f".format(scale)}x",
                            tone = ExpressiveTone.SURFACE,
                        )
                        Spacer(Modifier.width(8.dp))
                        ExpressiveIconAction(
                            icon = Icons.Rounded.Close,
                            contentDescription = "取消",
                            onClick = onDismiss,
                            shape = ExpressiveShapeKind.CIRCLE,
                            tone = ExpressiveTone.SURFACE,
                            enabled = !isSaving,
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    // 裁切画布区域
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color(0xFF0E1014))
                            .clipToBounds()
                            .onSizeChanged { containerSize = it }
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    scale = (scale * zoom).coerceIn(1f, 5f)
                                    offset = Offset(offset.x + pan.x, offset.y + pan.y)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        val img = bitmap
                        if (img != null) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val cw = size.width
                                val ch = size.height
                                val cropRect = calcCropRect(cw, ch, cropShape)

                                // 图片 fill 裁切框的基础缩放
                                val imgW = img.width.toFloat()
                                val imgH = img.height.toFloat()
                                val baseScale = max(cropRect.width / imgW, cropRect.height / imgH)
                                val totalScale = baseScale * scale
                                val drawW = imgW * totalScale
                                val drawH = imgH * totalScale

                                // 图片中心 = 裁切框中心 + offset，约束边界
                                var drawX = cropRect.center.x + offset.x - drawW / 2f
                                var drawY = cropRect.center.y + offset.y - drawH / 2f
                                val minX = min(cropRect.right - drawW, cropRect.left)
                                val maxX = max(cropRect.right - drawW, cropRect.left)
                                val minY = min(cropRect.bottom - drawH, cropRect.top)
                                val maxY = max(cropRect.bottom - drawH, cropRect.top)
                                drawX = drawX.coerceIn(minX, maxX)
                                drawY = drawY.coerceIn(minY, maxY)

                                // 回写约束后的 offset
                                offset = Offset(
                                    drawX + drawW / 2f - cropRect.center.x,
                                    drawY + drawH / 2f - cropRect.center.y,
                                )

                                drawImage(
                                    image = img,
                                    dstOffset = IntOffset(drawX.toInt(), drawY.toInt()),
                                    dstSize = IntSize(drawW.toInt(), drawH.toInt()),
                                )
                                drawCropOverlay(cw, ch, cropRect, cropShape)
                            }
                        } else {
                            ExpressiveLoadingIndicator(
                                modifier = Modifier.size(48.dp),
                                contained = true,
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // 底部操作栏：重置 + 取消 + CircleShape 完成主按钮
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = {
                                scale = 1f
                                offset = Offset.Zero
                            },
                            enabled = !isSaving && (scale != 1f || offset != Offset.Zero),
                            shape = CircleShape,
                        ) {
                            Icon(Icons.Rounded.RestartAlt, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("重置")
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(
                            onClick = onDismiss,
                            enabled = !isSaving,
                            shape = CircleShape,
                        ) {
                            Text("取消")
                        }
                        Button(
                            onClick = { if (bitmap != null && !isSaving) isSaving = true },
                            enabled = bitmap != null && !isSaving,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
                        ) {
                            if (isSaving) {
                                ExpressiveLoadingIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Icon(Icons.Rounded.Check, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("完成", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (isSaving && bitmap != null) {
        val img = bitmap!!
        val cs = containerSize
        val s = scale
        val o = offset
        val shape = cropShape
        LaunchedEffect(Unit) {
            val resultUri = withContext(Dispatchers.IO) {
                performCrop(context, img, cs, s, o, shape)
            }
            isSaving = false
            if (resultUri != null) onCropped(resultUri)
        }
    }
}

// ── 裁切框计算：居中，最大化填充画布但保留 padding ──

private fun calcCropRect(canvasW: Float, canvasH: Float, shape: CropShape): Rect {
    val padding = 32f
    val availW = canvasW - padding * 2
    val availH = canvasH - padding * 2

    return when (shape) {
        is CropShape.Circle -> {
            val side = min(availW, availH)
            val left = (canvasW - side) / 2f
            val top = (canvasH - side) / 2f
            Rect(left, top, left + side, top + side)
        }
        is CropShape.Custom -> {
            val ratio = shape.aspectRatio // w/h
            val w: Float
            val h: Float
            if (availW / availH > ratio) {
                h = availH
                w = h * ratio
            } else {
                w = availW
                h = w / ratio
            }
            val left = (canvasW - w) / 2f
            val top = (canvasH - h) / 2f
            Rect(left, top, left + w, top + h)
        }
    }
}

// ── 遮罩 ──

private fun DrawScope.drawCropOverlay(canvasW: Float, canvasH: Float, cropRect: Rect, shape: CropShape) {
    val overlayPath = Path().apply {
        addRect(Rect(0f, 0f, canvasW, canvasH))
        when (shape) {
            is CropShape.Circle -> addOval(cropRect)
            is CropShape.Custom -> addRect(cropRect)
        }
        fillType = PathFillType.EvenOdd
    }
    drawPath(overlayPath, Color.Black.copy(alpha = 0.6f))

    when (shape) {
        is CropShape.Circle -> {
            drawOval(
                color = Color.White,
                topLeft = Offset(cropRect.left, cropRect.top),
                size = Size(cropRect.width, cropRect.height),
                style = Stroke(width = 2.5f),
            )
        }
        is CropShape.Custom -> {
            drawRect(
                color = Color.White.copy(alpha = 0.85f),
                topLeft = Offset(cropRect.left, cropRect.top),
                size = Size(cropRect.width, cropRect.height),
                style = Stroke(width = 2f),
            )
            val cornerLen = 26f
            val cornerW = 5f
            val corners = listOf(
                cropRect.topLeft,
                Offset(cropRect.right, cropRect.top),
                cropRect.bottomLeft,
                Offset(cropRect.right, cropRect.bottom),
            )
            for (c in corners) {
                val isRight = c.x > canvasW / 2
                val isBottom = c.y > canvasH / 2
                val dx = if (isRight) -cornerLen else cornerLen
                val dy = if (isBottom) -cornerLen else cornerLen
                drawLine(Color.White, c, Offset(c.x + dx, c.y), strokeWidth = cornerW, cap = StrokeCap.Round)
                drawLine(Color.White, c, Offset(c.x, c.y + dy), strokeWidth = cornerW, cap = StrokeCap.Round)
            }
        }
    }
}

// ── 图片加载 ──

private fun loadAndDecodeBitmap(context: Context, uri: Uri): Bitmap? {
    return try {
        val input = context.contentResolver.openInputStream(uri) ?: return null
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeStream(input, null, opts)
        input.close()
        val maxDim = 2048
        var sampleSize = 1
        while (opts.outWidth / sampleSize > maxDim || opts.outHeight / sampleSize > maxDim) sampleSize *= 2
        val input2 = context.contentResolver.openInputStream(uri) ?: return null
        val bmp = BitmapFactory.decodeStream(input2, null, BitmapFactory.Options().apply { inSampleSize = sampleSize })
        input2.close()
        if (bmp == null) return null
        handleExifRotation(context, uri, bmp)
    } catch (_: Exception) {
        null
    }
}

private fun handleExifRotation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
    return try {
        val input = context.contentResolver.openInputStream(uri) ?: return bitmap
        val exif = androidx.exifinterface.media.ExifInterface(input)
        val orientation = exif.getAttributeInt(
            androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION,
            androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL,
        )
        input.close()
        val rotation = when (orientation) {
            androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (rotation == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(rotation) }
        Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    } catch (_: Exception) {
        bitmap
    }
}

// ── 裁切执行 ──

private fun performCrop(
    context: Context,
    imageBitmap: ImageBitmap,
    containerSize: IntSize,
    scale: Float,
    offset: Offset,
    shape: CropShape,
): Uri? {
    val bitmap: Bitmap
    try {
        bitmap = imageBitmap.asAndroidBitmap()
    } catch (_: Exception) {
        return null
    }

    val cw = containerSize.width.toFloat()
    val ch = containerSize.height.toFloat()
    if (cw <= 0 || ch <= 0) return null

    val cropRect = calcCropRect(cw, ch, shape)
    val imgW = bitmap.width.toFloat()
    val imgH = bitmap.height.toFloat()
    val baseScale = max(cropRect.width / imgW, cropRect.height / imgH)
    val totalScale = baseScale * scale
    val drawW = imgW * totalScale
    val drawH = imgH * totalScale

    var drawX = cropRect.center.x + offset.x - drawW / 2f
    var drawY = cropRect.center.y + offset.y - drawH / 2f
    drawX = drawX.coerceIn(min(cropRect.right - drawW, cropRect.left), max(cropRect.right - drawW, cropRect.left))
    drawY = drawY.coerceIn(min(cropRect.bottom - drawH, cropRect.top), max(cropRect.bottom - drawH, cropRect.top))

    val srcLeft = ((cropRect.left - drawX) / totalScale).coerceIn(0f, imgW)
    val srcTop = ((cropRect.top - drawY) / totalScale).coerceIn(0f, imgH)
    val srcRight = ((cropRect.right - drawX) / totalScale).coerceIn(0f, imgW)
    val srcBottom = ((cropRect.bottom - drawY) / totalScale).coerceIn(0f, imgH)

    val srcX = srcLeft.toInt().coerceIn(0, bitmap.width - 1)
    val srcY = srcTop.toInt().coerceIn(0, bitmap.height - 1)
    val srcW = (srcRight - srcLeft).toInt().coerceIn(1, bitmap.width - srcX)
    val srcH = (srcBottom - srcTop).toInt().coerceIn(1, bitmap.height - srcY)

    return try {
        val cropped = Bitmap.createBitmap(bitmap, srcX, srcY, srcW, srcH)
        val result = if (shape is CropShape.Circle) {
            val side = min(cropped.width, cropped.height)
            val output = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(output)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            canvas.drawCircle(side / 2f, side / 2f, side / 2f, paint)
            paint.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(cropped, 0f, 0f, paint)
            output
        } else {
            cropped
        }

        val dir = File(context.filesDir, "cropped_images")
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, "crop_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { result.compress(Bitmap.CompressFormat.PNG, 95, it) }
        Uri.fromFile(file)
    } catch (_: Exception) {
        null
    }
}
