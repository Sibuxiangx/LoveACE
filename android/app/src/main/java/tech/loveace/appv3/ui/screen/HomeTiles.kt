@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package tech.loveace.appv3.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tech.loveace.appv3.data.model.AACCreditInfo
import tech.loveace.appv3.data.model.AcademicInfo
import tech.loveace.appv3.ui.designsystem.AdaptiveTwoPane
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveCircularProgress
import tech.loveace.appv3.ui.designsystem.ExpressiveLinearProgress
import tech.loveace.appv3.ui.designsystem.ExpressivePillTag
import tech.loveace.appv3.ui.designsystem.ExpressiveSectionHeader
import tech.loveace.appv3.ui.designsystem.ExpressiveShapeBadge
import tech.loveace.appv3.ui.designsystem.ExpressiveTone
import tech.loveace.appv3.ui.designsystem.HeroAsymmetricShape
import tech.loveace.appv3.ui.designsystem.HeroCard
import tech.loveace.appv3.ui.designsystem.ShimmerPlaceholder
import tech.loveace.appv3.ui.designsystem.ShimmerScope
import tech.loveace.appv3.ui.designsystem.expressivePressMorph
import tech.loveace.appv3.ui.designsystem.rememberExpressiveHaptics
import tech.loveace.appv3.ui.navigation.ElectricityRoute
import tech.loveace.appv3.ui.navigation.ExamRoute
import tech.loveace.appv3.ui.navigation.ScheduleRoute
import tech.loveace.appv3.ui.navigation.ScoresRoute
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import tech.loveace.appv3.ui.theme.LocalExtendedColors
import tech.loveace.appv3.ui.theme.RibbonNumeric
import tech.loveace.appv3.ui.viewmodel.SemesterStatus
import tech.loveace.appv3.widget.dateText
import tech.loveace.appv3.widget.daysText

internal val HeroShape: Shape = HeroAsymmetricShape

/**
 * 通用卡片容器（兼容遗留横屏调用，底层升级为 M3E 1.5 按压变形）。
 */
@Composable
internal fun HomeTile(
    color: Color,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    padding: PaddingValues = PaddingValues(20.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberExpressiveHaptics()
    val tileModifier = if (onClick != null) {
        modifier
            .fillMaxWidth()
            .expressivePressMorph(interactionSource = interaction, radius = 28.dp, pressedRadius = 16.dp)
            .background(color)
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
    } else {
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(color)
    }
    Column(
        modifier = tileModifier.padding(padding),
        content = content,
    )
}

/** 单卡扫光骨架占位（替代旧版空白转圈）。 */
@Composable
internal fun LoadingTile(modifier: Modifier = Modifier) {
    ShimmerScope {
        ExpressiveCard(
            modifier = modifier.fillMaxWidth(),
            tone = ExpressiveTone.SURFACE_LOW,
            radius = 28.dp,
            contentPadding = PaddingValues(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ShimmerPlaceholder(modifier = Modifier.size(40.dp), shape = CircleShape)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShimmerPlaceholder(
                        modifier = Modifier.fillMaxWidth(0.55f).height(14.dp),
                        shape = RoundedCornerShape(7.dp),
                    )
                    ShimmerPlaceholder(
                        modifier = Modifier.fillMaxWidth(0.38f).height(11.dp),
                        shape = RoundedCornerShape(6.dp),
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            ShimmerPlaceholder(
                modifier = Modifier.fillMaxWidth().height(10.dp),
                shape = RoundedCornerShape(5.dp),
            )
        }
    }
}

/** 学期状态横幅骨架。 */
@Composable
internal fun SemesterBannerSkeleton(modifier: Modifier = Modifier) {
    ShimmerScope {
        ExpressiveCard(
            modifier = modifier.fillMaxWidth(),
            tone = ExpressiveTone.SURFACE_LOW,
            radius = 28.dp,
            contentPadding = PaddingValues(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ShimmerPlaceholder(modifier = Modifier.size(48.dp), shape = CircleShape)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShimmerPlaceholder(
                        modifier = Modifier.fillMaxWidth(0.52f).height(16.dp),
                        shape = RoundedCornerShape(8.dp),
                    )
                    ShimmerPlaceholder(
                        modifier = Modifier.fillMaxWidth(0.36f).height(12.dp),
                        shape = RoundedCornerShape(6.dp),
                    )
                }
                ShimmerPlaceholder(
                    modifier = Modifier.width(56.dp).height(26.dp),
                    shape = RoundedCornerShape(10.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            ShimmerPlaceholder(
                modifier = Modifier.fillMaxWidth().height(8.dp),
                shape = RoundedCornerShape(4.dp),
            )
        }
    }
}

/** Hero 学业卡片骨架。 */
@Composable
internal fun AcademicCardSkeleton(modifier: Modifier = Modifier) {
    ShimmerScope {
        ShimmerPlaceholder(
            modifier = modifier.fillMaxWidth().height(252.dp),
            shape = HeroAsymmetricShape,
        )
    }
}

/** 半宽 Bento 卡片骨架（一卡通 / 爱安财）。 */
@Composable
internal fun HalfTileSkeleton(modifier: Modifier = Modifier) {
    ShimmerScope {
        ExpressiveCard(
            modifier = modifier,
            tone = ExpressiveTone.SURFACE_LOW,
            radius = 28.dp,
            contentPadding = PaddingValues(18.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ShimmerPlaceholder(modifier = Modifier.size(38.dp), shape = CircleShape)
                Spacer(Modifier.weight(1f))
                ShimmerPlaceholder(modifier = Modifier.width(44.dp).height(20.dp), shape = RoundedCornerShape(8.dp))
            }
            Spacer(Modifier.height(20.dp))
            ShimmerPlaceholder(modifier = Modifier.fillMaxWidth(0.48f).height(14.dp), shape = RoundedCornerShape(7.dp))
            Spacer(Modifier.height(8.dp))
            ShimmerPlaceholder(modifier = Modifier.fillMaxWidth(0.72f).height(24.dp), shape = RoundedCornerShape(8.dp))
            Spacer(Modifier.height(8.dp))
            ShimmerPlaceholder(modifier = Modifier.fillMaxWidth().height(8.dp), shape = RoundedCornerShape(4.dp))
        }
    }
}

/** 首页整体同步扫光 Bento 骨架屏。 */
@Composable
internal fun HomeBentoSkeleton(
    isWide: Boolean,
    modifier: Modifier = Modifier,
) {
    ShimmerScope {
        if (isWide) {
            AdaptiveTwoPane(
                modifier = modifier,
                leftWeight = 0.54f,
                rightWeight = 0.46f,
                isWide = true,
                first = {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        SemesterBannerSkeleton()
                        AcademicCardSkeleton()
                    }
                },
                second = {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            HalfTileSkeleton(Modifier.weight(1f))
                            HalfTileSkeleton(Modifier.weight(1f))
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ShimmerPlaceholder(
                                modifier = Modifier.weight(1f).height(88.dp),
                                shape = RoundedCornerShape(24.dp),
                            )
                            ShimmerPlaceholder(
                                modifier = Modifier.weight(1f).height(88.dp),
                                shape = RoundedCornerShape(24.dp),
                            )
                        }
                    }
                },
            )
        } else {
            Column(
                modifier = modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SemesterBannerSkeleton()
                AcademicCardSkeleton()
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HalfTileSkeleton(Modifier.weight(1f))
                    HalfTileSkeleton(Modifier.weight(1f))
                }
            }
        }
    }
}

/** 学期状态行：假期倒计时 / 在读周次 / 考试周提醒。 */
@Composable
internal fun SemesterStatusRow(status: SemesterStatus, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    when (status) {
        is SemesterStatus.Loading -> SemesterBannerSkeleton(modifier)
        is SemesterStatus.Vacation -> Row(
            modifier = modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.COOKIE_12,
                size = 48.dp,
                tone = ExpressiveTone.TERTIARY,
                icon = Icons.Rounded.BeachAccess,
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "假期中",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = colors.onSurface,
                    )
                    if (status.daysUntilStart != null) {
                        ExpressivePillTag(
                            text = "还有 ${status.daysUntilStart} 天",
                            tone = ExpressiveTone.TERTIARY,
                        )
                    }
                }
                if (status.nextSemesterName != null) {
                    Text(
                        text = "即将到来：${status.nextSemesterName} · ${status.nextStartDate} 开学",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
        is SemesterStatus.InSession -> {
            val ending = status.isEnding
            val accent = if (ending) colors.error else colors.primary
            val tone = if (ending) ExpressiveTone.ERROR else ExpressiveTone.PRIMARY
            Column(modifier = modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    ExpressiveShapeBadge(
                        shape = ExpressiveShapeKind.COOKIE_9,
                        size = 48.dp,
                        tone = tone,
                        icon = if (ending) Icons.Rounded.Timer else Icons.Rounded.School,
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = status.semesterName,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            ExpressivePillTag(
                                text = if (ending) "学期即将结束" else "第 ${status.currentWeek} 周",
                                tone = tone,
                            )
                            Text(
                                text = "共 ${status.totalWeeks} 周",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${status.currentWeek}/${status.totalWeeks}",
                        style = RibbonNumeric.Large,
                        color = accent,
                    )
                }
                Spacer(Modifier.height(14.dp))
                ExpressiveLinearProgress(
                    progress = { (status.currentWeek.toFloat() / status.totalWeeks.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(10.dp),
                    color = accent,
                    trackColor = colors.surfaceContainerHighest,
                )
            }
        }
        is SemesterStatus.ExamWeek -> Row(
            modifier = modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.COOKIE_7,
                size = 48.dp,
                tone = ExpressiveTone.ERROR,
                icon = Icons.Rounded.Quiz,
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val exam = status.nextExam
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "考试周",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = colors.onSurface,
                    )
                    val countdown = exam.daysText()
                    if (countdown.isNotEmpty()) {
                        ExpressivePillTag(
                            text = countdown,
                            tone = ExpressiveTone.ERROR,
                            filled = true,
                        )
                    }
                }
                Text(
                    text = "下一场：${exam.courseName}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = listOf(exam.dateText(), exam.timeText, exam.location)
                    .filter { it.isNotEmpty() }
                    .joinToString(" · ")
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        is SemesterStatus.Error -> Unit
    }
}

/**
 * 首页 Hero 学业卡：
 * 非对称大圆角主色卡 + RibbonNumeric.XL 绩点 + M3 1.5 波形 GPA 环 + 均分/排名块 + 课程计数条。
 */
@Composable
internal fun AcademicCard(
    info: AcademicInfo,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val gpaProgress = (info.gpa / 5.0).toFloat().coerceIn(0f, 1f)

    HeroCard(
        modifier = modifier.fillMaxWidth(),
        tone = ExpressiveTone.PRIMARY,
        filled = true,
        shape = HeroAsymmetricShape,
        contentPadding = PaddingValues(22.dp),
        onClick = onClick,
    ) {
        // 顶部：绩点 + 波形绩点环
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "绩点 / 5.0",
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    color = colors.onPrimary.copy(alpha = 0.82f),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "%.2f".format(info.gpa),
                    style = RibbonNumeric.XL,
                    color = colors.onPrimary,
                )
            }
            Box(contentAlignment = Alignment.Center) {
                ExpressiveCircularProgress(
                    progress = { gpaProgress },
                    modifier = Modifier.size(72.dp),
                    color = colors.onPrimary,
                    trackColor = colors.onPrimary.copy(alpha = 0.24f),
                )
                Text(
                    text = "${(gpaProgress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    color = colors.onPrimary,
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // 中部：均分与均分排名
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HeroMetric(
                label = "均分",
                value = if (info.averageScore > 0.0) "%.2f".format(info.averageScore) else "--",
                supporting = "百分制",
                modifier = Modifier.weight(1f),
            )
            HeroMetric(
                label = "均分排名",
                value = if (info.hasAverageRank) "#${info.averageRank}" else "--",
                supporting = if (info.hasAverageRank) "共 ${info.averageRankTotal} 人" else "暂无排名",
                modifier = Modifier.weight(1f),
            )
        }
        if (info.averageScore > 0.0 || info.hasAverageRank) {
            Spacer(Modifier.height(12.dp))
            ExpressiveLinearProgress(
                progress = {
                    if (info.hasAverageRank) info.averageRankProgress
                    else (info.averageScore / 100.0).toFloat().coerceIn(0f, 1f)
                },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = colors.onPrimary,
                trackColor = colors.onPrimary.copy(alpha = 0.24f),
            )
        }

        Spacer(Modifier.height(16.dp))

        // 底部：课程计数一条
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = colors.onPrimary.copy(alpha = 0.14f),
            contentColor = colors.onPrimary,
        ) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CourseCount(
                    label = "本学期课程",
                    value = "${info.pendingCourses}",
                    modifier = Modifier.weight(1f),
                )
                CourseCount(
                    label = "已修",
                    value = "${info.completedCourses}",
                    modifier = Modifier.weight(1f),
                )
                CourseCount(
                    label = "不及格",
                    value = "${info.failedCourses}",
                    alert = info.failedCourses > 0,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun HeroMetric(
    label: String,
    value: String,
    supporting: String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
    ) {
        Column(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = RibbonNumeric.Caption,
                color = colors.onPrimaryContainer.copy(alpha = 0.8f),
            )
            Text(
                text = value,
                style = RibbonNumeric.Medium,
                color = colors.onPrimaryContainer,
            )
            Text(
                text = supporting,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onPrimaryContainer.copy(alpha = 0.8f),
            )
        }
    }
}

@Composable
private fun CourseCount(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    alert: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLargeEmphasized,
            color = if (alert) colors.errorContainer else colors.onPrimary,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.onPrimary.copy(alpha = 0.82f),
        )
    }
}

/** 一卡通卡：多边形徽章 + 余额主数字 + 点击直达一卡通详情。 */
@Composable
internal fun YktTile(
    balanceText: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    ExpressiveCard(
        modifier = modifier,
        tone = ExpressiveTone.SURFACE_HIGH,
        radius = 28.dp,
        contentPadding = PaddingValues(18.dp),
        onClick = onClick,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.COOKIE_7,
                size = 40.dp,
                tone = ExpressiveTone.PRIMARY,
                icon = Icons.Rounded.CreditCard,
            )
            Spacer(Modifier.weight(1f))
            if (onClick != null) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "一卡通",
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = colors.onSurface,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = balanceText,
            style = RibbonNumeric.Large,
            color = colors.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "卡片余额",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
    }
}

/** 爱安财卡：毕业要求总分与达标状态，底部使用 M3 1.5 波形线性进度条。 */
@Composable
internal fun AacTile(
    info: AACCreditInfo,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val success = LocalExtendedColors.current.success
    ExpressiveCard(
        modifier = modifier,
        tone = ExpressiveTone.TERTIARY,
        filled = false,
        radius = 28.dp,
        contentPadding = PaddingValues(18.dp),
        onClick = onClick,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.CLOVER_4,
                size = 40.dp,
                containerColor = colors.onTertiaryContainer.copy(alpha = 0.14f),
                contentColor = colors.onTertiaryContainer,
                icon = Icons.Rounded.VolunteerActivism,
            )
            Spacer(Modifier.weight(1f))
            ExpressivePillTag(
                text = if (info.isTypeAdopt) "已达标" else "未达标",
                tone = if (info.isTypeAdopt) ExpressiveTone.SUCCESS else ExpressiveTone.WARNING,
                icon = if (info.isTypeAdopt) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "爱安财",
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = colors.onTertiaryContainer,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "${"%.1f".format(info.totalScore)} / 10 分",
            style = RibbonNumeric.Medium,
            color = colors.onTertiaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "毕业要求总分",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onTertiaryContainer.copy(alpha = 0.8f),
        )
        Spacer(Modifier.height(12.dp))
        ExpressiveLinearProgress(
            progress = { (info.totalScore / 10.0).toFloat().coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(10.dp),
            color = if (info.isTypeAdopt) success else colors.onTertiaryContainer,
            trackColor = colors.onTertiaryContainer.copy(alpha = 0.16f),
        )
    }
}

private data class HomeQuickEntry(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val shape: ExpressiveShapeKind,
    val tone: ExpressiveTone,
    val route: Any,
)

private val HomeQuickEntries = listOf(
    HomeQuickEntry(
        title = "课表",
        subtitle = "每日课程安排",
        icon = Icons.Rounded.CalendarMonth,
        shape = ExpressiveShapeKind.COOKIE_9,
        tone = ExpressiveTone.PRIMARY,
        route = ScheduleRoute,
    ),
    HomeQuickEntry(
        title = "成绩",
        subtitle = "学期绩点明细",
        icon = Icons.Rounded.Grade,
        shape = ExpressiveShapeKind.FLOWER,
        tone = ExpressiveTone.SECONDARY,
        route = ScoresRoute,
    ),
    HomeQuickEntry(
        title = "考试",
        subtitle = "考场与倒计时",
        icon = Icons.Rounded.EventNote,
        shape = ExpressiveShapeKind.ARCH,
        tone = ExpressiveTone.TERTIARY,
        route = ExamRoute,
    ),
    HomeQuickEntry(
        title = "电费",
        subtitle = "宿舍余额查询",
        icon = Icons.Rounded.ElectricBolt,
        shape = ExpressiveShapeKind.SUNNY,
        tone = ExpressiveTone.WARNING,
        route = ElectricityRoute,
    ),
)

/** 快捷入口 2×2 Bento 卡片组（课表、成绩、考试、电费）。 */
@Composable
internal fun HomeQuickAccessGrid(
    onNavigateToDetail: (Any) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ExpressiveSectionHeader(title = "快捷入口")
        HomeQuickEntries.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                pair.forEach { entry ->
                    ExpressiveCard(
                        modifier = Modifier.weight(1f),
                        tone = ExpressiveTone.SURFACE_LOW,
                        radius = 24.dp,
                        contentPadding = PaddingValues(16.dp),
                        onClick = { onNavigateToDetail(entry.route) },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ExpressiveShapeBadge(
                                shape = entry.shape,
                                size = 40.dp,
                                tone = entry.tone,
                                icon = entry.icon,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.titleMediumEmphasized,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = entry.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
