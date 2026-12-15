package tech.loveace.appv3.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.ViewWeek
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tech.loveace.appv3.analytics.Analytics
import tech.loveace.appv3.ui.designsystem.ExpressiveArrival
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveSectionHeader
import tech.loveace.appv3.ui.designsystem.ExpressiveShapeBadge
import tech.loveace.appv3.ui.designsystem.ExpressiveTone
import tech.loveace.appv3.ui.designsystem.ExpressiveTopAppBar
import tech.loveace.appv3.ui.designsystem.LocalIsWideScreen
import tech.loveace.appv3.ui.designsystem.ReadableContentBox
import tech.loveace.appv3.ui.designsystem.expressiveListBottomPadding
import tech.loveace.appv3.ui.navigation.AccessRecordsRoute
import tech.loveace.appv3.ui.navigation.BorrowingRoute
import tech.loveace.appv3.ui.navigation.CompetitionRoute
import tech.loveace.appv3.ui.navigation.CourseScheduleRoute
import tech.loveace.appv3.ui.navigation.ElectricityRoute
import tech.loveace.appv3.ui.navigation.ExamRoute
import tech.loveace.appv3.ui.navigation.FreeClassroomRoute
import tech.loveace.appv3.ui.navigation.LaborClubRoute
import tech.loveace.appv3.ui.navigation.OneStopRoute
import tech.loveace.appv3.ui.navigation.PlanRoute
import tech.loveace.appv3.ui.navigation.RepairRoute
import tech.loveace.appv3.ui.navigation.ScheduleRoute
import tech.loveace.appv3.ui.navigation.ScoresRoute
import tech.loveace.appv3.ui.navigation.SemesterScheduleRoute
import tech.loveace.appv3.ui.navigation.SmartScheduleRoute
import tech.loveace.appv3.ui.navigation.TeacherEvaluationRoute
import tech.loveace.appv3.ui.navigation.YKTRoute
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(onNavigateToDetail: (Any) -> Unit) {
    val isWide = LocalIsWideScreen.current
    val columns = if (isWide) 3 else 2
    val bottomPadding = expressiveListBottomPadding(hasBottomNav = true)

    Scaffold(
        topBar = {
            ExpressiveTopAppBar(
                title = "更多服务",
                subtitle = "教务 · 生活 · 素质拓展",
                flexible = false,
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { padding ->
        ReadableContentBox(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
            maxWidth = 1040.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = if (isWide) 24.dp else 16.dp,
                        end = if (isWide) 24.dp else 16.dp,
                        top = 12.dp,
                        bottom = bottomPadding,
                    ),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                SERVICE_GROUPS.forEachIndexed { groupIndex, group ->
                    ExpressiveArrival(order = groupIndex) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ExpressiveSectionHeader(
                                title = group.title,
                                prominent = true,
                            )
                            BentoFeatureGrid(
                                tiles = group.tiles,
                                columns = columns,
                                onNavigateToDetail = onNavigateToDetail,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun navigateFeature(feature: String, route: Any, onNavigateToDetail: (Any) -> Unit) {
    Analytics.trackFeature(feature)
    onNavigateToDetail(route)
}

private data class FeatureGroup(
    val title: String,
    val tiles: List<FeatureTile>,
)

private data class FeatureTile(
    val feature: String,
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val badgeTone: ExpressiveTone,
    val cardTone: ExpressiveTone,
    val shape: ExpressiveShapeKind,
    val route: Any,
)

private val ACADEMIC_TILES = listOf(
    FeatureTile(
        feature = "成绩查询",
        icon = Icons.Rounded.Grade,
        title = "成绩查询",
        subtitle = "各学期成绩与绩点",
        badgeTone = ExpressiveTone.PRIMARY,
        cardTone = ExpressiveTone.SURFACE_LOW,
        shape = ExpressiveShapeKind.COOKIE_9,
        route = ScoresRoute,
    ),
    FeatureTile(
        feature = "考试安排",
        icon = Icons.Rounded.EventNote,
        title = "考试安排",
        subtitle = "时间、地点和倒计时",
        badgeTone = ExpressiveTone.SECONDARY,
        cardTone = ExpressiveTone.SURFACE_LOW,
        shape = ExpressiveShapeKind.CLOVER_4,
        route = ExamRoute,
    ),
    FeatureTile(
        feature = "课表总览",
        icon = Icons.Rounded.CalendarMonth,
        title = "课表总览",
        subtitle = "整学期课程总览",
        badgeTone = ExpressiveTone.TERTIARY,
        cardTone = ExpressiveTone.SURFACE_LOW,
        shape = ExpressiveShapeKind.SQUARE,
        route = ScheduleRoute,
    ),
    FeatureTile(
        feature = "学期课表",
        icon = Icons.Rounded.ViewWeek,
        title = "学期课表",
        subtitle = "按周查看本学期课程",
        badgeTone = ExpressiveTone.PRIMARY,
        cardTone = ExpressiveTone.SURFACE_LOW,
        shape = ExpressiveShapeKind.COOKIE_6,
        route = SemesterScheduleRoute,
    ),
    FeatureTile(
        feature = "开课查询",
        icon = Icons.Rounded.Search,
        title = "开课查询",
        subtitle = "按学期、课程与时间查询开课",
        badgeTone = ExpressiveTone.SECONDARY,
        cardTone = ExpressiveTone.SURFACE_LOW,
        shape = ExpressiveShapeKind.SOFT_BURST,
        route = CourseScheduleRoute,
    ),
    FeatureTile(
        feature = "空闲教室",
        icon = Icons.Rounded.Place,
        title = "空闲教室",
        subtitle = "按时段找空教室，或逐楼探索",
        badgeTone = ExpressiveTone.TERTIARY,
        cardTone = ExpressiveTone.SURFACE_LOW,
        shape = ExpressiveShapeKind.FLOWER,
        route = FreeClassroomRoute,
    ),
    FeatureTile(
        feature = "培养方案",
        icon = Icons.AutoMirrored.Rounded.MenuBook,
        title = "培养方案",
        subtitle = "学分与课程完成度",
        badgeTone = ExpressiveTone.SUCCESS,
        cardTone = ExpressiveTone.SURFACE_LOW,
        shape = ExpressiveShapeKind.COOKIE_7,
        route = PlanRoute,
    ),
    FeatureTile(
        feature = "自动教师评价",
        icon = Icons.Rounded.RateReview,
        title = "自动评教",
        subtitle = "批量完成教务系统教师评价",
        badgeTone = ExpressiveTone.WARNING,
        cardTone = ExpressiveTone.SURFACE_LOW,
        shape = ExpressiveShapeKind.SUNNY,
        route = TeacherEvaluationRoute,
    ),
    FeatureTile(
        feature = "智能排课",
        icon = Icons.Rounded.AutoAwesome,
        title = "智能排课",
        subtitle = "扫码授权登录网页端智能排课",
        badgeTone = ExpressiveTone.SECONDARY,
        cardTone = ExpressiveTone.SURFACE_LOW,
        shape = ExpressiveShapeKind.COOKIE_9,
        route = SmartScheduleRoute,
    ),
)

private val CAMPUS_TILES = listOf(
    FeatureTile(
        feature = "零星维修",
        icon = Icons.Rounded.Build,
        title = "零星维修",
        subtitle = "报修和查看维修进度",
        badgeTone = ExpressiveTone.TERTIARY,
        cardTone = ExpressiveTone.SURFACE_LOW,
        shape = ExpressiveShapeKind.COOKIE_7,
        route = RepairRoute,
    ),
    FeatureTile(
        feature = "一卡通",
        icon = Icons.Rounded.CreditCard,
        title = "一卡通",
        subtitle = "余额查询和消费记录",
        badgeTone = ExpressiveTone.PRIMARY,
        cardTone = ExpressiveTone.SURFACE_LOW,
        shape = ExpressiveShapeKind.PILL,
        route = YKTRoute,
    ),
    FeatureTile(
        feature = "电费查询",
        icon = Icons.Rounded.ElectricBolt,
        title = "电费查询",
        subtitle = "宿舍电费余额和用电记录",
        badgeTone = ExpressiveTone.WARNING,
        cardTone = ExpressiveTone.SURFACE_LOW,
        shape = ExpressiveShapeKind.SUNNY,
        route = ElectricityRoute,
    ),
    FeatureTile(
        feature = "门禁查询",
        icon = Icons.Rounded.MeetingRoom,
        title = "门禁查询",
        subtitle = "宿舍与图书馆门禁记录",
        badgeTone = ExpressiveTone.SECONDARY,
        cardTone = ExpressiveTone.SURFACE_LOW,
        shape = ExpressiveShapeKind.SQUARE,
        route = AccessRecordsRoute,
    ),
    FeatureTile(
        feature = "我的借阅",
        icon = Icons.Rounded.LibraryBooks,
        title = "我的借阅",
        subtitle = "当前借阅与历史借还记录",
        badgeTone = ExpressiveTone.SUCCESS,
        cardTone = ExpressiveTone.SURFACE_LOW,
        shape = ExpressiveShapeKind.COOKIE_9,
        route = BorrowingRoute,
    ),
    FeatureTile(
        feature = "一站式服务",
        icon = Icons.Rounded.SupportAgent,
        title = "一站式服务",
        subtitle = "向学校反映校园问题与查看处理进度",
        badgeTone = ExpressiveTone.PRIMARY,
        cardTone = ExpressiveTone.SURFACE_LOW,
        shape = ExpressiveShapeKind.COOKIE_6,
        route = OneStopRoute,
    ),
)

private val QUALITY_TILES = listOf(
    FeatureTile(
        feature = "竞赛信息",
        icon = Icons.Rounded.EmojiEvents,
        title = "竞赛获奖",
        subtitle = "获奖记录与学分",
        badgeTone = ExpressiveTone.WARNING,
        cardTone = ExpressiveTone.SURFACE_LOW,
        shape = ExpressiveShapeKind.FLOWER,
        route = CompetitionRoute,
    ),
    FeatureTile(
        feature = "劳动俱乐部",
        icon = Icons.Rounded.Handshake,
        title = "劳动俱乐部",
        subtitle = "劳动教育进度",
        badgeTone = ExpressiveTone.PRIMARY,
        cardTone = ExpressiveTone.SURFACE_LOW,
        shape = ExpressiveShapeKind.CLOVER_4,
        route = LaborClubRoute,
    ),
)

private val SERVICE_GROUPS = listOf(
    FeatureGroup("教务服务", ACADEMIC_TILES),
    FeatureGroup("校园生活", CAMPUS_TILES),
    FeatureGroup("素质拓展", QUALITY_TILES),
)

@Composable
private fun BentoFeatureGrid(
    tiles: List<FeatureTile>,
    columns: Int,
    onNavigateToDetail: (Any) -> Unit,
) {
    val rows = tiles.chunked(columns.coerceAtLeast(1))
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        rows.forEach { rowTiles ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                rowTiles.forEach { tile ->
                    BentoFeatureTile(
                        tile = tile,
                        onClick = { navigateFeature(tile.feature, tile.route, onNavigateToDetail) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
                repeat(columns - rowTiles.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun BentoFeatureTile(
    tile: FeatureTile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ExpressiveCard(
        modifier = modifier,
        tone = tile.cardTone,
        radius = 26.dp,
        pressedRadius = 36.dp,
        contentPadding = PaddingValues(18.dp),
        onClick = onClick,
    ) {
        ExpressiveShapeBadge(
            shape = tile.shape,
            size = 48.dp,
            tone = tile.badgeTone,
            icon = tile.icon,
            iconFraction = 0.48f,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = tile.title,
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = tile.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
