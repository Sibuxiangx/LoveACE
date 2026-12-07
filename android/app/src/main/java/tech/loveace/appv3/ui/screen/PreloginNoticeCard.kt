package tech.loveace.appv3.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import tech.loveace.appv3.service.ManifestPreloginNotice
import tech.loveace.appv3.service.RemoteManifestService
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveShapeBadge
import tech.loveace.appv3.ui.designsystem.ExpressiveTone
import tech.loveace.appv3.ui.designsystem.expressiveToneColors
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind

/**
 * 登录前公告卡片：用于学校网络故障、强制改密等需要在登录前触达用户的场景。
 * 数据来自 manifest_v2 的 prelogin_notice 字段；拉取失败或未启用时静默隐藏，不影响登录。
 */
@Composable
fun PreloginNoticeCard(modifier: Modifier = Modifier) {
    var notice by remember { mutableStateOf<ManifestPreloginNotice?>(null) }

    LaunchedEffect(Unit) {
        notice = runCatching { RemoteManifestService.fetchManifestV2().preloginNotice }
            .getOrNull()
            ?.takeIf { it.enabled && (it.title.isNotBlank() || it.content.isNotBlank()) }
    }

    val current = notice ?: return
    val tone = when (current.level) {
        "critical" -> ExpressiveTone.ERROR
        "warning" -> ExpressiveTone.WARNING
        else -> ExpressiveTone.PRIMARY
    }
    val (_, contentColor) = expressiveToneColors(tone)

    ExpressiveCard(
        modifier = modifier.fillMaxWidth(),
        tone = tone,
        radius = 24.dp,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.COOKIE_7,
                size = 36.dp,
                containerColor = contentColor.copy(alpha = 0.14f),
                contentColor = contentColor,
                icon = Icons.Rounded.Campaign,
            )
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (current.title.isNotBlank()) {
                    Text(
                        text = current.title,
                        style = MaterialTheme.typography.titleSmallEmphasized,
                        color = contentColor,
                    )
                }
                if (current.content.isNotBlank()) {
                    Text(
                        text = current.content,
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor.copy(alpha = 0.9f),
                    )
                }
            }
        }
    }
}
