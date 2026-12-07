@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package tech.loveace.appv3.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveLoadingIndicator
import tech.loveace.appv3.ui.designsystem.ExpressiveSegmentedColumn
import tech.loveace.appv3.ui.designsystem.ExpressiveSegmentedRow
import tech.loveace.appv3.ui.designsystem.ExpressiveShapeBadge
import tech.loveace.appv3.ui.designsystem.ExpressiveTone
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind

private enum class ExportState { Confirm, Exporting, Success, Failed }

/**
 * M3E 1.5 导出对话框
 *
 * 使用 BasicAlertDialog + AnimatedContent 实现状态间平滑过渡，
 * 配合 32dp 圆角容器、ExpressiveShapeBadge 徽章、ExpressiveSegmentedRow 导出项与 CircleShape 主按钮。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportDialog(
    title: String,
    description: String,
    onExport: suspend () -> Result<String>,
    onDismiss: () -> Unit,
) {
    var state by remember { mutableStateOf(ExportState.Confirm) }
    var resultMessage by remember { mutableStateOf("") }

    if (state == ExportState.Exporting) {
        LaunchedEffect(Unit) {
            val result = withContext(Dispatchers.IO) { onExport() }
            result.fold(
                onSuccess = {
                    resultMessage = it
                    state = ExportState.Success
                },
                onFailure = {
                    resultMessage = it.message ?: "未知错误"
                    state = ExportState.Failed
                },
            )
        }
    }

    BasicAlertDialog(
        onDismissRequest = { if (state != ExportState.Exporting) onDismiss() },
        properties = DialogProperties(dismissOnClickOutside = state != ExportState.Exporting),
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
        ) {
            AnimatedContent(
                targetState = state,
                transitionSpec = {
                    (fadeIn(tween(260)) + scaleIn(tween(260), initialScale = 0.94f))
                        .togetherWith(fadeOut(tween(150)) + scaleOut(tween(150), targetScale = 0.94f))
                        .using(SizeTransform(clip = false))
                },
                contentAlignment = Alignment.Center,
                label = "export-dialog-content",
            ) { targetState ->
                when (targetState) {
                    ExportState.Confirm -> ConfirmContent(
                        title = title,
                        description = description,
                        onDismiss = onDismiss,
                        onConfirm = { state = ExportState.Exporting },
                    )
                    ExportState.Exporting -> ExportingContent()
                    ExportState.Success -> ResultContent(
                        isSuccess = true,
                        message = resultMessage,
                        onClose = onDismiss,
                    )
                    ExportState.Failed -> ResultContent(
                        isSuccess = false,
                        message = resultMessage,
                        onClose = onDismiss,
                    )
                }
            }
        }
    }
}

@Composable
private fun ConfirmContent(
    title: String,
    description: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val isImageExport = remember(title, description) {
        title.contains("图片") || description.contains("图片") || description.contains("相册")
    }

    Column(
        modifier = Modifier
            .padding(24.dp)
            .widthIn(min = 280.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ExpressiveShapeBadge(
            shape = ExpressiveShapeKind.COOKIE_9,
            size = 60.dp,
            tone = ExpressiveTone.PRIMARY,
            icon = Icons.Rounded.FileDownload,
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleLargeEmphasized,
            textAlign = TextAlign.Center,
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        ExpressiveSegmentedColumn(modifier = Modifier.fillMaxWidth()) {
            ExpressiveSegmentedRow(
                index = 0,
                count = 2,
                title = if (isImageExport) "高清 PNG 图片" else "标准 CSV 表格",
                overline = "导出格式",
                icon = if (isImageExport) Icons.Rounded.Image else Icons.Rounded.TableChart,
                badgeShape = ExpressiveShapeKind.SQUARE,
                badgeTone = ExpressiveTone.SECONDARY,
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                chevron = true,
                onClick = onConfirm,
            )
            ExpressiveSegmentedRow(
                index = 1,
                count = 2,
                title = if (isImageExport) "保存到系统相册" else "保存到下载目录",
                overline = "保存位置",
                icon = if (isImageExport) Icons.Rounded.PhotoLibrary else Icons.Rounded.Folder,
                badgeShape = ExpressiveShapeKind.COOKIE_6,
                badgeTone = ExpressiveTone.TERTIARY,
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            )
        }

        Spacer(Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onDismiss, shape = CircleShape) {
                Text("取消")
            }
            Button(
                onClick = onConfirm,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
            ) {
                Text("导出", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun ExportingContent() {
    Column(
        modifier = Modifier
            .padding(32.dp)
            .widthIn(min = 280.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        ExpressiveLoadingIndicator(
            modifier = Modifier.size(56.dp),
            contained = true,
        )
        Text(
            text = "正在导出...",
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "正在生成文件，请稍候",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ResultContent(
    isSuccess: Boolean,
    message: String,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .padding(24.dp)
            .widthIn(min = 280.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ExpressiveShapeBadge(
            shape = if (isSuccess) ExpressiveShapeKind.SUNNY else ExpressiveShapeKind.FLOWER,
            size = 60.dp,
            tone = if (isSuccess) ExpressiveTone.SUCCESS else ExpressiveTone.ERROR,
            icon = if (isSuccess) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
        )
        Text(
            text = if (isSuccess) "导出成功" else "导出失败",
            style = MaterialTheme.typography.titleLargeEmphasized,
            textAlign = TextAlign.Center,
        )
        ExpressiveCard(
            modifier = Modifier.fillMaxWidth(),
            tone = ExpressiveTone.SURFACE,
            radius = 20.dp,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(2.dp))
        Button(
            onClick = onClose,
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            Text("关闭", fontWeight = FontWeight.SemiBold)
        }
    }
}
