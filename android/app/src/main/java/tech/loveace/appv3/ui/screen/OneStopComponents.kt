package tech.loveace.appv3.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import tech.loveace.appv3.data.model.OneStopLocalRecordStatus
import tech.loveace.appv3.data.model.OneStopQuestionDetail
import tech.loveace.appv3.data.model.OneStopQuestionStatus
import tech.loveace.appv3.data.model.OneStopStatusCounts
import tech.loveace.appv3.data.model.OneStopSummaryRow
import tech.loveace.appv3.service.QqGroupManifest
import tech.loveace.appv3.service.QqGroupService
import tech.loveace.appv3.ui.components.QqGroupPopup
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveIconAction
import tech.loveace.appv3.ui.designsystem.ExpressiveLoadingIndicator
import tech.loveace.appv3.ui.designsystem.ExpressivePillTag
import tech.loveace.appv3.ui.designsystem.ExpressiveShapeBadge
import tech.loveace.appv3.ui.designsystem.ExpressiveStateKind
import tech.loveace.appv3.ui.designsystem.ExpressiveStateView
import tech.loveace.appv3.ui.designsystem.ExpressiveTone
import tech.loveace.appv3.ui.designsystem.HeroCard
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import tech.loveace.appv3.ui.theme.RibbonNumeric
import tech.loveace.appv3.ui.viewmodel.AttachmentUploadStatus
import tech.loveace.appv3.ui.viewmodel.OneStopAttachmentItem
import tech.loveace.appv3.ui.viewmodel.WithdrawFlowState

/**
 * 强边界与防误提警示卡：
 * 明确告知用户此问题提交给学校官方一站式服务大厅而非彩带开发者，彩带非学校官方项目。
 */
@Composable
internal fun OfficialSchoolNoticeCard(
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var qqGroup by remember { mutableStateOf<QqGroupManifest?>(null) }
    var showQqPopup by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        qqGroup = QqGroupService.fetch()
    }

    if (showQqPopup && qqGroup != null) {
        QqGroupPopup(manifest = qqGroup!!, onDismiss = { showQqPopup = false })
    }

    ExpressiveCard(
        modifier = modifier.fillMaxWidth(),
        tone = ExpressiveTone.WARNING,
        filled = false,
        radius = 24.dp,
        contentPadding = PaddingValues(if (compact) 14.dp else 18.dp),
    ) {
        val fg = LocalContentColor.current
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.COOKIE_7,
                size = if (compact) 38.dp else 44.dp,
                tone = ExpressiveTone.WARNING,
                filled = true,
                icon = Icons.Rounded.WarningAmber,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "提交给学校官方，而非彩带开发者",
                    style = if (compact) MaterialTheme.typography.titleSmallEmphasized else MaterialTheme.typography.titleMediumEmphasized,
                    color = fg,
                )
                Text(
                    text = if (compact) {
                        "本功能直连安财一站式服务大厅，彩带小工具不是学校官方项目，请勿在此反馈 App 软件问题。"
                    } else {
                        "本页面直连安徽财经大学一站式服务大厅，提交的问题与图片将直接发送至学校相关部门和值班老师，不会发给彩带小工具开发者。\n\n彩带小工具不是学校官方项目，请绝对不要在此反馈彩带 App 闪退、登录失败、课表显示异常等软件问题，也请勿提交测试内容。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = fg.copy(alpha = 0.88f),
                )
                if (qqGroup != null) {
                    FilledTonalButton(
                        onClick = { showQqPopup = true },
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.padding(top = 2.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "反馈彩带软件问题？加入用户交流群",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}

internal fun statusTone(status: OneStopQuestionStatus?): ExpressiveTone = when (status) {
    OneStopQuestionStatus.PENDING -> ExpressiveTone.WARNING
    OneStopQuestionStatus.PROCESSING -> ExpressiveTone.PRIMARY
    OneStopQuestionStatus.RESOLVED -> ExpressiveTone.SUCCESS
    null -> ExpressiveTone.NEUTRAL
}

internal fun localStatusTone(status: OneStopLocalRecordStatus): ExpressiveTone = when (status) {
    OneStopLocalRecordStatus.DRAFT -> ExpressiveTone.SECONDARY
    OneStopLocalRecordStatus.SUBMITTED -> ExpressiveTone.PRIMARY
    OneStopLocalRecordStatus.WITHDRAWN -> ExpressiveTone.WARNING
}

@Composable
internal fun SummaryStatsHeroCard(
    counts: OneStopStatusCounts,
    totalCount: Int,
    modifier: Modifier = Modifier,
) {
    HeroCard(
        modifier = modifier.fillMaxWidth(),
        tone = ExpressiveTone.PRIMARY,
        filled = false,
        contentPadding = PaddingValues(20.dp),
    ) {
        val fg = LocalContentColor.current
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "全校问题汇总",
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = fg,
                )
                Text(
                    text = "学校一站式服务大厅公开工单状态统计",
                    style = MaterialTheme.typography.bodySmall,
                    color = fg.copy(alpha = 0.78f),
                )
            }
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.COOKIE_9,
                size = 46.dp,
                tone = ExpressiveTone.PRIMARY,
                filled = true,
                icon = Icons.Rounded.Campaign,
            )
        }
        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = fg.copy(alpha = 0.14f))
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SummaryMetricTile(
                label = "待处理",
                value = counts.pending.toString(),
                modifier = Modifier.weight(1f),
            )
            SummaryMetricTile(
                label = "处理中",
                value = counts.processing.toString(),
                modifier = Modifier.weight(1f),
            )
            SummaryMetricTile(
                label = "已解决",
                value = counts.resolved.toString(),
                modifier = Modifier.weight(1f),
            )
            SummaryMetricTile(
                label = "当前筛选",
                value = totalCount.toString(),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SummaryMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val fg = LocalContentColor.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            style = RibbonNumeric.Medium,
            color = fg,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg.copy(alpha = 0.75f),
            maxLines = 1,
        )
    }
}

@Composable
internal fun OneStopDetailContent(
    row: OneStopSummaryRow,
    detail: OneStopQuestionDetail?,
    isLoading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.SQUARE,
                size = 44.dp,
                tone = statusTone(detail?.status ?: row.status),
                icon = when (detail?.status ?: row.status) {
                    OneStopQuestionStatus.RESOLVED -> Icons.Rounded.CheckCircle
                    OneStopQuestionStatus.PROCESSING -> Icons.Rounded.HourglassTop
                    OneStopQuestionStatus.PENDING -> Icons.Rounded.Schedule
                    null -> Icons.Rounded.SupportAgent
                },
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = detail?.title?.takeIf { it.isNotBlank() } ?: row.title,
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ExpressivePillTag(
                        text = detail?.statusText ?: row.statusText,
                        tone = statusTone(detail?.status ?: row.status),
                        filled = true,
                    )
                    val ticket = detail?.ticketNumber?.takeIf { it.isNotBlank() } ?: row.ticketNumber
                    if (ticket.isNotBlank()) {
                        ExpressivePillTag(text = "工单 $ticket", tone = ExpressiveTone.NEUTRAL)
                    }
                    if (row.submittedDate.isNotBlank()) {
                        ExpressivePillTag(text = row.submittedDate, tone = ExpressiveTone.NEUTRAL)
                    }
                }
            }
            if (onClose != null) {
                ExpressiveIconAction(
                    icon = Icons.Rounded.Close,
                    contentDescription = "关闭详情",
                    onClick = onClose,
                    shape = ExpressiveShapeKind.CIRCLE,
                    tone = ExpressiveTone.SURFACE_HIGH,
                    size = 36.dp,
                )
            }
        }

        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ExpressiveLoadingIndicator(contained = true)
                }
            }

            error != null -> {
                ExpressiveStateView(
                    kind = ExpressiveStateKind.ERROR,
                    title = "加载工单详情失败",
                    description = error,
                    actionText = "重试",
                    onAction = onRetry,
                )
            }

            detail != null -> {
                if (detail.description.isNotBlank()) {
                    DetailSectionCard(
                        title = "问题描述",
                        body = detail.description,
                        footnote = buildList {
                            if (detail.occurredDate.isNotBlank()) add("发生日期：${detail.occurredDate}")
                            if (detail.attachmentCount > 0) add("附带 ${detail.attachmentCount} 个问题附件（可在学校门户查看原件）")
                        }.joinToString(" · ").takeIf { it.isNotBlank() },
                    )
                }

                val handlingText = detail.handlingSummary.ifBlank { row.handlingSummary }
                val dept = detail.department.ifBlank { row.department }
                val handler = detail.handler.ifBlank { row.handler }
                val handledMeta = buildList {
                    if (dept.isNotBlank()) add("处理部门：$dept")
                    if (handler.isNotBlank()) add("处理人：$handler")
                    if (row.handledDate.isNotBlank()) add("处理时间：${row.handledDate}")
                    if (detail.resolvedText.isNotBlank()) add("结果：${detail.resolvedText}")
                }.joinToString("\n")

                DetailSectionCard(
                    title = "处理进展与回复",
                    body = handlingText.ifBlank { "学校相关部门尚未填写回复内容" },
                    footnote = buildList {
                        if (handledMeta.isNotBlank()) add(handledMeta)
                        if (detail.replyAttachmentCount > 0) add("回复附带 ${detail.replyAttachmentCount} 个附件（可在学校门户查看）")
                    }.joinToString("\n").takeIf { it.isNotBlank() },
                    tone = if (detail.status == OneStopQuestionStatus.RESOLVED) ExpressiveTone.SUCCESS else ExpressiveTone.SURFACE_LOW,
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "为保护隐私，本页仅展示公开工单内容，不显示提交人个人资料；当前为只读视图。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun DetailSectionCard(
    title: String,
    body: String,
    footnote: String? = null,
    tone: ExpressiveTone = ExpressiveTone.SURFACE_LOW,
) {
    ExpressiveCard(
        modifier = Modifier.fillMaxWidth(),
        tone = tone,
        radius = 22.dp,
        contentPadding = PaddingValues(16.dp),
    ) {
        val fg = LocalContentColor.current
        Text(
            text = title,
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = fg.copy(alpha = 0.78f),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = fg,
        )
        if (!footnote.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = fg.copy(alpha = 0.12f))
            Spacer(Modifier.height(8.dp))
            Text(
                text = footnote,
                style = MaterialTheme.typography.bodySmall,
                color = fg.copy(alpha = 0.76f),
            )
        }
    }
}

@Composable
internal fun AttachmentItemRow(
    item: OneStopAttachmentItem,
    onRetry: () -> Unit,
    onRequestRemove: () -> Unit,
) {
    ExpressiveCard(
        modifier = Modifier.fillMaxWidth(),
        tone = ExpressiveTone.SURFACE_HIGH,
        radius = 18.dp,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (item.localUri != null) {
                AsyncImage(
                    model = item.localUri,
                    contentDescription = item.fileName,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop,
                )
            } else {
                ExpressiveShapeBadge(
                    shape = ExpressiveShapeKind.SQUARE,
                    size = 44.dp,
                    tone = ExpressiveTone.SECONDARY,
                    icon = Icons.Rounded.AttachFile,
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.fileName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                when (val st = item.status) {
                    AttachmentUploadStatus.Uploading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp)
                            Text(
                                text = "正在上传至学校文档服务…",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    is AttachmentUploadStatus.Uploaded -> {
                        val sizeText = st.file.fileSizeText.ifBlank { formatBytes(item.sizeBytes) }
                        Text(
                            text = if (sizeText.isNotBlank()) "已上传 · $sizeText" else "已上传至学校文档服务",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    is AttachmentUploadStatus.Failed -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.error,
                            )
                            Text(
                                text = st.message,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            if (item.status is AttachmentUploadStatus.Failed && item.localUri != null) {
                IconButton(onClick = onRetry) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "重试上传",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (item.status !is AttachmentUploadStatus.Uploading) {
                IconButton(onClick = onRequestRemove) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "移除附件",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
internal fun SubmitConfirmDialog(
    title: String,
    contact: String,
    attachmentCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.COOKIE_7,
                size = 48.dp,
                tone = ExpressiveTone.WARNING,
                filled = true,
                icon = Icons.Rounded.WarningAmber,
            )
        },
        title = { Text("确认提交给学校一站式服务大厅？") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "此工单将作为真实校内问题派发给学校值班老师处理，不会发送给「彩带小工具」开发者。请确认这不是彩带 App 软件反馈，也不是测试内容。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "标题：$title",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "联系方式：$contact",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "图片附件：$attachmentCount 张",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text("确认提交给学校")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("返回检查")
            }
        },
    )
}

@Composable
internal fun DeleteDraftConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.FLOWER,
                size = 44.dp,
                tone = ExpressiveTone.ERROR,
                icon = Icons.Rounded.DeleteOutline,
            )
        },
        title = { Text("删除学校服务端草稿？") },
        text = {
            Text(
                text = "确认后将调用学校流程删除接口。请注意：这是软删除，草稿会进入学校门户的「流程回收站」并保留内容，不会永久彻底清除。",
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) {
                Text("确认软删除")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
    )
}

@Composable
internal fun WithdrawFlowDialog(
    flowState: WithdrawFlowState,
    onConfirmWithdraw: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    when (flowState) {
        is WithdrawFlowState.Checking -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("正在查询撤回状态") },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(vertical = 8.dp),
                    ) {
                        ExpressiveLoadingIndicator(modifier = Modifier.size(36.dp))
                        Text("正在向学校确认工单 ${flowState.record.requestId} 当前是否允许撤回重填…")
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = onDismiss) { Text("取消") }
                },
            )
        }

        is WithdrawFlowState.NotAllowed -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                icon = {
                    ExpressiveShapeBadge(
                        shape = ExpressiveShapeKind.CIRCLE,
                        size = 44.dp,
                        tone = ExpressiveTone.NEUTRAL,
                        icon = Icons.Rounded.Info,
                    )
                },
                title = { Text("当前不可撤回重填") },
                text = { Text(flowState.reason) },
                confirmButton = {
                    Button(onClick = onDismiss) { Text("我知道了") }
                },
            )
        }

        is WithdrawFlowState.Ready -> {
            var remark by remember(flowState.record.requestId) { mutableStateOf("") }
            var confirmStep by remember(flowState.record.requestId) { mutableStateOf(false) }

            AlertDialog(
                onDismissRequest = { if (!flowState.isSubmitting) onDismiss() },
                icon = {
                    ExpressiveShapeBadge(
                        shape = ExpressiveShapeKind.COOKIE_7,
                        size = 44.dp,
                        tone = ExpressiveTone.WARNING,
                        icon = Icons.AutoMirrored.Rounded.Undo,
                    )
                },
                title = {
                    Text(
                        if (confirmStep) {
                            "确定撤回到「${flowState.settings.recallNodeName}」节点吗？"
                        } else {
                            "撤回重填"
                        },
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (confirmStep) {
                                "撤回后工单将回到可编辑态（工单不会取消或删除，也无法保证值班老师未收到过通知）。如需移除，撤回后需另行删除流程。"
                            } else {
                                "「撤回重填」会将流程从当前处理节点拉回「${flowState.settings.recallNodeName}」节点供修改后重新提交，并非取消或删除工单。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (!confirmStep) {
                            OutlinedTextField(
                                value = remark,
                                onValueChange = { remark = it },
                                label = {
                                    Text(if (flowState.settings.remarkRequired) "撤回意见（必填）" else "撤回意见（可选）")
                                },
                                placeholder = { Text("例如：信息填写有误，需补充修改") },
                                minLines = 2,
                                maxLines = 4,
                                enabled = !flowState.isSubmitting,
                                shape = OutlinedTextFieldDefaults.roundedShape,
                                colors = OutlinedTextFieldDefaults.tonalColors(),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (!flowState.error.isNullOrBlank()) {
                            Text(
                                text = flowState.error,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                },
                confirmButton = {
                    if (confirmStep) {
                        Button(
                            onClick = { onConfirmWithdraw(remark) },
                            enabled = !flowState.isSubmitting,
                        ) {
                            if (flowState.isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(if (flowState.isSubmitting) "正在撤回…" else "确认撤回")
                        }
                    } else {
                        Button(
                            onClick = { confirmStep = true },
                            enabled = !flowState.isSubmitting && (!flowState.settings.remarkRequired || remark.isNotBlank()),
                        ) {
                            Text("下一步")
                        }
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            if (confirmStep) confirmStep = false else onDismiss()
                        },
                        enabled = !flowState.isSubmitting,
                    ) {
                        Text(if (confirmStep) "返回修改意见" else "取消")
                    }
                },
            )
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return ""
    return when {
        bytes < 1024L -> "${bytes}B"
        bytes < 1024L * 1024L -> "${bytes / 1024L}KB"
        else -> "%.1fMB".format(bytes / (1024.0 * 1024.0))
    }
}
