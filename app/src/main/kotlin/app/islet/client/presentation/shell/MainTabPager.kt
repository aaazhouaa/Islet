package app.islet.client
import app.islet.client.navigateToWatchLater
import app.islet.client.navigateToVideo
import app.islet.client.navigateToSpace
import app.islet.client.navigateToSettings
import app.islet.client.navigateToMySent
import app.islet.client.navigateToLogin
import app.islet.client.navigateToLibrary
import app.islet.client.navigateToHistory
import app.islet.client.navigateToFeed
import app.islet.client.navigateToCache
import com.aritxonly.teak.common.navigation.TeakPageSwitchSpec
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.Modifier
import app.islet.client.core.model.user.UserProfile
import app.islet.client.feature.settings.presentation.SettingsBindings
import app.islet.client.ui.FeedScreen
import app.islet.client.ui.MineScreen
import app.islet.client.ui.homeTopBarHeight

@androidx.compose.runtime.Stable
internal data class DynamicTabPagerBindings(
    val tab: String = "all",
    /** 顶部分段点击计数：点当前项也要能退出 UP 模式。 */
    val clickTick: Int = 0,
    val onTabChange: (String) -> Unit = {},
    val onPositionChange: (Float) -> Unit = {},
)

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun MainTabPager(
    pager: androidx.compose.foundation.pager.PagerState,
    homeFeed: app.islet.client.feature.home.presentation.HomeFeedState,
    session: UserProfile?, settings: SettingsBindings, dynamicRefreshTick: Int,
    mineList: androidx.compose.foundation.lazy.LazyListState,
    homeSection: androidx.compose.runtime.State<Int>,
    onHomeSectionChange: (Int) -> Unit = {},
    onHomeSectionPositionChange: (Float) -> Unit = {},
    dynamic: DynamicTabPagerBindings = DynamicTabPagerBindings(),
    /** UP 页一镜到底进度：主壳顶部动态分段和页面内容共用同一条时间线。 */
    onDynamicUpProgress: (Float) -> Unit = {},
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val homeAutoPlay = remember(settings.homeLargeAutoPlay, settings.homeLargeAutoPlayMuted, settings.homeLargeAutoPlayQuality) {
        app.islet.client.feature.home.presentation.HomeLargeCardAutoPlay(
            enabled = settings.homeLargeAutoPlay,
            muted = settings.homeLargeAutoPlayMuted,
            quality = settings.homeLargeAutoPlayQuality,
            onToggleMuted = { settings.homeLargeAutoPlayMuted = !settings.homeLargeAutoPlayMuted },
        )
    }
    val topBarHeight = homeTopBarHeight(settings.interfaceStyle)
    // 主 pager 的横滑已由 userScrollEnabled = false 关掉，不需要再包一层更严格的触摸阈值；
    // 那层阈值会一并漏给内层分段 pager（首页分段 / 动态分类），手指要先拖过 1.7 倍 touchSlop
    // 才开始跟手，快速连滑的起手就会明显发迟。
    HorizontalPager(
        state = pager,
        modifier = Modifier.fillMaxSize(),
        // 3 个主 tab（首页/动态/我的）全部保活：从首页直接跳到「我的」时，
        // 相邻侧页面只剩 1 页会 dispose 首页整屏列表、再首次组合我的页，
        // 造成明显掉帧；把跨越距离设为 2（=页数-1）后任意两个 tab 之间切换
        // 都不销毁/重建整屏页面，这是消除底栏切换延迟的关键。
        beyondViewportPageCount = 2,
        // 主 tab（首页/动态/我的）只由底栏点击切换；左右滑动留给首页内部的
        // 推荐/直播/番剧分段，避免一次横划同时牵动两套分页。
        userScrollEnabled = false,
        // 到头/到尾再滑不出现任何回弹动画
        overscrollEffect = null,
    ) { page ->
        when (page) {
            0 -> androidx.compose.runtime.key(settings.homeChannels, settings.homeChannelOrder) { HomeSectionPager(
                homeSection = homeSection,
                onSectionChange = onHomeSectionChange,
                onSectionPositionChange = onHomeSectionPositionChange,
                homeFeed = homeFeed,
                session = session,
                settings = settings,
                topBarHeight = topBarHeight,
                context = context,
                homeAutoPlay = homeAutoPlay,
            ) }

            1 -> FeedScreen(
                loggedIn = session != null,
                onNeedLogin = { navigateToLogin(context) },
                onOpenVideo = { navigateToVideo(context, it) },
                onOpenFeed = { navigateToFeed(context, it) },
                refreshTick = dynamicRefreshTick,
                initialTab = dynamic.tab,
                tabClickTick = dynamic.clickTick,
                onTabChange = dynamic.onTabChange,
                onTabPositionChange = dynamic.onPositionChange,
                onUpProgress = onDynamicUpProgress,
            )

            else -> MainMineTab(session, settings, mineList)
        }
    }
}

/**
 * 首页五段：推荐 / 直播 / 番剧 / 热门 / 影视。
 *
 * 和底栏主 tab 一样用 HorizontalPager，但这里才是手指左右划动切换的地方；
 * 顶部胶囊点选与滑动共用同一个 pager 状态，两边的选中态不会打架。
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun HomeSectionPager(
    homeSection: androidx.compose.runtime.State<Int>,
    onSectionChange: (Int) -> Unit,
    onSectionPositionChange: (Float) -> Unit,
    homeFeed: app.islet.client.feature.home.presentation.HomeFeedState,
    session: UserProfile?,
    settings: SettingsBindings,
    topBarHeight: androidx.compose.ui.unit.Dp,
    context: android.content.Context,
    homeAutoPlay: app.islet.client.feature.home.presentation.HomeLargeCardAutoPlay,
) {
    val channels = app.islet.client.core.domain.HomeChannelPolicy.ordered(
    settings.homeChannels, settings.homeChannelOrder,
)
    val latestOnSectionChange by androidx.compose.runtime.rememberUpdatedState(onSectionChange)
    val latestOnPositionChange by androidx.compose.runtime.rememberUpdatedState(onSectionPositionChange)
    val initialSection = remember { homeSection.value }
    val sectionPager = rememberPagerState(
        initialPage = channels.indexOfFirst { it.ordinal == initialSection }.coerceAtLeast(0),
        pageCount = { channels.size },
    )
    // 顶栏点选触发的滚动期间，不要把手滑经过的中间页当成用户选择同步回去。
    var programmatic by remember { mutableStateOf(false) }
    // shell 的选中态有一部分是从 pager 落页回写的。那份回写会再次触发下面这个
    // snapshotFlow，如果拿它反向驱动 pager，落页那一刻就会和手指/回弹抢同一个
    // scroll 会话，快速连续横滑会被打断。记下最后一次由 pager 回写的值，跳过这一跳。
    var syncedSection by remember { androidx.compose.runtime.mutableIntStateOf(initialSection) }
    // 顶部胶囊点选：只改 shell 状态，这里统一负责动画过去。
    LaunchedEffect(sectionPager) {
        snapshotFlow { homeSection.value }.collectLatest { section ->
            if (section == syncedSection) return@collectLatest
            val target = channels.indexOfFirst { it.ordinal == section }.coerceAtLeast(0)
            if (sectionPager.currentPage != target || sectionPager.currentPageOffsetFraction != 0f) {
                programmatic = true
                try {
                    if (kotlin.math.abs(target - sectionPager.currentPage) > 1) {
                        // 跨多个频道（如推荐→影视）直接到位：animateScrollToPage 会逐页经过，
                        // 途中把每个中间频道都组合出来并触发它们的首次加载，是顶栏点选卡顿的主因；
                        // 相邻频道仍走动画，保持原有的弹性观感。
                        sectionPager.scrollToPage(target)
                    } else {
                        // 和小米文件管理同一条：350ms 三次方减速，点 tab 与手滑一致。
                        sectionPager.animateScrollToPage(
                            target,
                            animationSpec = TeakPageSwitchSpec(),
                        )
                    }
                } finally {
                    programmatic = false
                }
            }
            syncedSection = section
        }
    }
    // 松手落页后才把选中态同步回 shell：拖动中途不触发整壳重组。
    LaunchedEffect(sectionPager) {
        snapshotFlow { sectionPager.settledPage }.collect { page ->
            val id = channels[page].ordinal
            if (!programmatic && id != homeSection.value) {
                syncedSection = id
                latestOnSectionChange(id)
            }
        }
    }
    // 顶栏分段要跟手指走：官方与经典布局都逐帧回写连续位置，
    // 只等落页再由弹簧去追会明显慢半拍，快速连滑还容易被回写打断。
    LaunchedEffect(sectionPager) {
        snapshotFlow {
            (sectionPager.currentPage + sectionPager.currentPageOffsetFraction).coerceIn(0f, channels.lastIndex.toFloat())
        }.collect { latestOnPositionChange(it) }
    }
    HorizontalPager(
        state = sectionPager,
        modifier = Modifier.fillMaxSize(),
        // 相邻分段保活，切换分段不重建列表。
        beyondViewportPageCount = 1,
        overscrollEffect = null,
    ) { page ->
        val section = channels[page].ordinal
        // 只有当前落定页可交互：横滑过程中停掉自动播放与曝光。
        val interactive = sectionPager.settledPage == page && !sectionPager.isScrollInProgress
        HomeSectionContent(section, homeFeed, session, settings, topBarHeight, interactive, context, homeAutoPlay)
    }
}

/** 页面切换统一使用文件管理同款弹簧；保留常量给动态页引用。 */
internal const val MainPageTransitionMs = 400

@Composable
private fun HomeSectionContent(
    section: Int,
    homeFeed: app.islet.client.feature.home.presentation.HomeFeedState,
    session: UserProfile?, settings: SettingsBindings, topBarHeight: androidx.compose.ui.unit.Dp,
    interactive: Boolean, context: android.content.Context,
    homeAutoPlay: app.islet.client.feature.home.presentation.HomeLargeCardAutoPlay,
) {
    when (section) {
        1 -> app.islet.client.presentation.live.LivePage(
            state = AppGraph.livePageState,
            loggedIn = session != null,
            topBarHeight = topBarHeight,
        )
        2 -> app.islet.client.presentation.popular.PopularPage(
            state = AppGraph.popularPageState,
            topBarHeight = topBarHeight,
        )
        3 -> app.islet.client.presentation.pgc.BangumiPage(
            state = AppGraph.bangumiPageState,
            topBarHeight = topBarHeight,
        )
        4 -> app.islet.client.presentation.pgc.CinemaPage(
            state = AppGraph.cinemaPageState,
            topBarHeight = topBarHeight,
        )
        else -> HomeScreenRoute(
            state = homeFeed,
            onOpenVideo = { navigateToVideo(context, it) },
            cardStyle = settings.homeCardStyle,
            interactive = interactive,
            topBarHeight = topBarHeight,
            autoPlay = homeAutoPlay,
        )
    }
}

@Composable
private fun MainMineTab(session: UserProfile?, settings: SettingsBindings, mineList: androidx.compose.foundation.lazy.LazyListState) {
    val context = androidx.compose.ui.platform.LocalContext.current
    MineScreen(
        app.islet.client.ui.MineScreenRequest(session, settings.sentHistoryEntry, AppGraph.session.identity.revision,
            AppGraph.session.refreshing, AppGraph.session.identity.mid != null),
        app.islet.client.ui.MineNavigation(
            { navigateToLogin(context) }, { navigateToSettings(context) },
            { navigateToLibrary(context) }, { navigateToHistory(context) },
            { navigateToWatchLater(context) }, { navigateToCache(context) },
            { navigateToSubscribedSeasons(context) },
            { navigateToMySent(context) }, { navigateToSpace(context, it) },
            { mid, fans -> RelationActivity.open(context, mid, fans) }, { navigateToVideo(context, it) },
        ),
        AppGraph.mineDependencies, mineList,
    )
}
