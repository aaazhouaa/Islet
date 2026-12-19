package app.islet.client.ui
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.islet.client.AppGraph
import app.islet.client.core.common.messageOr
import app.islet.client.core.domain.DynamicTabPolicy
import app.islet.client.core.model.feed.FeedItem
import app.islet.client.core.model.video.VideoItem
import app.islet.client.feature.home.presentation.PullRefreshSession
import app.islet.client.feature.home.presentation.PullRefreshSettleEffect
import app.islet.client.feature.settings.presentation.LocalSettingsBindings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * 动态页：和首页完全同一套结构——顶栏胶囊 + HorizontalPager。
 *
 * 每个分类拥有独立 [FeedState]（列表/滚动/分页/下拉互不影响），
 * 手指左右滑动与顶栏点选共用同一个 pager 状态，选中态写回 shell 供顶栏使用。
 *
 * 选中某个 UP 后进入「UP 模式」：顶部 pager 锁住，横向滑动改为切换上一个/下一个 UP，
 * 返回键、点顶部分段、点「全部动态」都会退出。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FeedScreen(
    loggedIn: Boolean, onNeedLogin: () -> Unit,
    onOpenVideo: (VideoItem) -> Unit, onOpenFeed: (FeedItem) -> Unit, refreshTick: Int = 0,
    initialTab: String = "all",
    tabClickTick: Int = 0,
    onTabChange: (String) -> Unit = {},
    onTabPositionChange: (Float) -> Unit = {},
    /** UP 页一镜到底进度：主壳顶部「全部/视频/番剧」分段要跟同一条时间线淡出。 */
    onUpProgress: (Float) -> Unit = {},
) {
    val settings = LocalSettingsBindings.current
    val tabs = remember(settings.dynamicFeedTabs, settings.dynamicFeedTabOrder) {
        DynamicTabPolicy.ordered(settings.dynamicFeedTabs, settings.dynamicFeedTabOrder)
    }
    if (tabs.isEmpty()) return
    val initialIndex = tabs.indexOfFirst { it.key == initialTab }.coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = initialIndex, pageCount = { tabs.size })
    val currentKey = tabs.getOrNull(pager.currentPage)?.key ?: tabs.first().key
    val upFocus = AppGraph.dynamicFeedStateFor(currentKey).filterMid != null
    FeedPagerSync(pager, tabs, initialTab, tabClickTick, loggedIn, onTabChange, onTabPositionChange)
    HorizontalPager(
        state = pager,
        modifier = Modifier.fillMaxSize(),
        beyondViewportPageCount = 0,
        // UP 模式下横向滑动归头像栏（切上一个/下一个 UP），不再切顶部分类。
        userScrollEnabled = !upFocus,
        overscrollEffect = null,
    ) { page ->
        val tab = tabs.getOrNull(page) ?: return@HorizontalPager
        androidx.compose.runtime.key(tab.key) {
            FeedTabPage(
                tabKey = tab.key,
                state = AppGraph.dynamicFeedStateFor(tab.key),
                loggedIn = loggedIn,
                onNeedLogin = onNeedLogin,
                onOpenVideo = onOpenVideo,
                onOpenFeed = onOpenFeed,
                refreshTick = refreshTick,
                onUpProgress = onUpProgress,
                active = pager.settledPage == page && !pager.isScrollInProgress,
            )
        }
    }
}

/** pager 与顶栏、shell 之间的双向同步；单独拆出来避免主函数超过尺寸门槛。 */
@Composable
private fun FeedPagerSync(
    pager: PagerState,
    tabs: List<app.islet.client.core.domain.DynamicFeedTab>,
    initialTab: String,
    tabClickTick: Int,
    loggedIn: Boolean,
    onTabChange: (String) -> Unit,
    onPositionChange: (Float) -> Unit,
) {
    // 顶栏点选：只改 shell 状态，这里统一负责动画过去。
    var programmatic by remember { mutableStateOf(false) }
    // shell 的选中分类有一部分是从 pager 落页回写的。那份回写会再次触发下面这个
    // snapshotFlow，如果拿它反向驱动 pager，落页那一刻就会和手指/回弹抢同一个
    // scroll 会话，快速连续横滑会被打断。记下最后一次由 pager 回写的分类，跳过这一跳。
    var syncedKey by remember { mutableStateOf<String?>(null) }
    val latestTabs by rememberUpdatedState(tabs)
    LaunchedEffect(initialTab, tabs) {
        if (initialTab == syncedKey) {
            syncedKey = null
            return@LaunchedEffect
        }
        val target = latestTabs.indexOfFirst { it.key == initialTab }.coerceAtLeast(0)
        // 换分段前先退出上一段的 UP 模式，回来时是干净的列表。
        val leaving = latestTabs.getOrNull(pager.currentPage)?.key
        if (leaving != null && leaving != initialTab) {
            AppGraph.dynamicFeedStateFor(leaving).exitUpFocus(leaving, loggedIn)
        }
        // 切顶部分类时菜单挂在主壳上，不会跟着列表离开，先收掉。
        leaving?.let { AppGraph.dynamicFeedStateFor(it).dismissMenu() }
        if (pager.currentPage != target || pager.currentPageOffsetFraction != 0f) {
            programmatic = true
            try {
                pager.animateScrollToPage(
                    target,
                    animationSpec = com.aritxonly.teak.common.navigation.TeakPageSwitchSpec(),
                )
            } finally {
                programmatic = false
            }
        }
    }
    // 点顶部分段（包括已经选中的那一段）= 退出 UP 模式。
    var lastTabClick by remember { mutableIntStateOf(tabClickTick) }
    LaunchedEffect(tabClickTick) {
        if (tabClickTick == lastTabClick) return@LaunchedEffect
        lastTabClick = tabClickTick
        val key = latestTabs.getOrNull(pager.currentPage)?.key ?: return@LaunchedEffect
        AppGraph.dynamicFeedStateFor(key).exitUpFocus(key, loggedIn)
    }
    // 手指松手落页后才把分类写回 shell（顶栏、回到顶部、刷新入口都读它）：
    // 拖动中途就回写会让 shell 在横滑半程重组，也会把新分类当成一次外部点选。
    val latestOnTabChange by rememberUpdatedState(onTabChange)
    LaunchedEffect(pager, tabs) {
        snapshotFlow { pager.settledPage }.collect { page ->
            val tab = latestTabs.getOrNull(page) ?: return@collect
            if (programmatic) return@collect
            syncedKey = tab.key
            latestOnTabChange(tab.key)
        }
    }
    val latestOnPositionChange by rememberUpdatedState(onPositionChange)
    LaunchedEffect(pager, tabs) {
        snapshotFlow {
            (pager.currentPage + pager.currentPageOffsetFraction)
                .coerceIn(0f, latestTabs.lastIndex.toFloat())
        }.collect { latestOnPositionChange(it) }
    }
}

@Composable
private fun FeedTabPage(
    tabKey: String,
    state: FeedState, loggedIn: Boolean, onNeedLogin: () -> Unit,
    onOpenVideo: (VideoItem) -> Unit, onOpenFeed: (FeedItem) -> Unit, refreshTick: Int,
    onUpProgress: (Float) -> Unit,
    active: Boolean,
) {
    val scope = rememberFeedTaskScope(state)
    val context = LocalContext.current
    val pullUi = rememberFeedPullUi(state, loggedIn)
    val emotes = LocalRichTextDependencies.current.emotes
    LaunchedEffect(Unit) { emotes.ensure() }
    FeedRefreshEffect(state, loggedIn, refreshTick, pullUi.session)
    val statusTop = rememberStatusBarTop()
    FeedPaginationEffects(state, loggedIn)
    // 省略号/长按共用一份页面级菜单锚点；宿主挂在主壳采样树外的 MainFeedChrome。
    val menuUi = remember(state) { FeedCardMenuUi() }
    val actions = rememberFeedActions(
        state, scope, context, loggedIn, menuUi, onOpenVideo, onOpenFeed,
    )
    // 环放在页面级持有：头像卡片是懒列表第一项，滚出屏幕会被回收；状态挂在卡片里会丢。
    val ring = remember { FeedAvatarRingState() }
    val media = rememberFeedMedia(state, active && loggedIn)
    val up = rememberFeedUpTransition(state, tabKey, loggedIn, scope, onUpProgress)
    // 作者点击统一落到 filterTo，会把 filterMid 写成选中的 UP。
    // 非「全部」分类的 UP 头像共享「全部」分类的 portal，只清本页 holder 的 authors 不够，
    // 这里再同步清一次 portal 的小点，避免在其它分类选过作者后红点残留。
    val selectedUpMid = state.filterMid
    LaunchedEffect(selectedUpMid) {
        if (selectedUpMid != null) AppGraph.dynamicFeedStateFor("all").markSeen(selectedUpMid)
    }
    Box(Modifier.fillMaxSize()) {
        FeedCardMenuAnchorHost(menuUi)
        if (!loggedIn) {
            EmptyHint(
                title = "动态",
                subtitle = "登录后可查看关注 UP 主的动态",
                action = "登录",
                onAction = onNeedLogin,
            )
        } else {
            // 底层列表 + UP 页两层的转场（退让 / 上移 / 淡入）都在 FeedUpTransition.kt。
            FeedUpLayers(state, statusTop, pullUi, actions, media, ring, up, loggedIn)
            FeedIndicators(state, statusTop)
        }
        FeedReportHost(state, scope, context)
    }
}

/** 长按锚点先组合一帧，再让形变面板从手指位置展开（和首页同一时序）。 */
@Composable
private fun FeedCardMenuAnchorHost(menuUi: FeedCardMenuUi) {
    if (menuUi.point != androidx.compose.ui.geometry.Offset.Zero) {
        com.aritxonly.teak.common.navigation.TeakMorphPointAnchor(
            menuUi.pointMenu,
            menuUi.point,
        )
    }
    LaunchedEffect(menuUi.pendingOpen) {
        if (menuUi.pendingOpen) {
            withFrameNanos { }
            withFrameNanos { }
            menuUi.pointMenu.openWithAnchorCopy(false)
            menuUi.pendingOpen = false
        }
    }
}

/** 举报弹窗：菜单收起后仍由页面持有目标，独立于菜单宿主。 */
@Composable
private fun FeedReportHost(state: FeedState, scope: CoroutineScope, context: android.content.Context) {
    val item = state.reportItem ?: return
    DynamicReportDialog(
        item = item,
        onDismiss = { state.reportItem = null },
        onSubmit = { reason ->
            scope.launch {
                when (val result = state.reportDynamic(item, reason)) {
                    is app.islet.client.core.common.Outcome.Success ->
                        context.showToast("举报已提交")
                    is app.islet.client.core.common.Outcome.Failure ->
                        context.showToast(result.error.messageOr("举报失败"))
                    null -> Unit
                }
                state.reportItem = null
            }
        },
    )
}

internal class FeedPullUi(
    val pull: FeedPullStateHolder,
    val session: PullRefreshSession,
    val connection: NestedScrollConnection,
)

/** 下拉刷新与首页三段共用同一个会话实现（阈值/阻尼/缓动完全一致）。 */
@Composable
private fun rememberFeedPullUi(state: FeedState, loggedIn: Boolean): FeedPullUi {
    val density = LocalDensity.current
    val pull = remember(state) { FeedPullStateHolder() }
    val pullHaptic = app.islet.client.feature.home.presentation.rememberPullRefreshHaptic()
    val session = PullRefreshSession(
        thresholdPx = with(density) { FeedPullThreshold.toPx() },
        maxPullPx = with(density) { FeedPullMax.toPx() },
        density = density,
        onThreshold = pullHaptic,
        currentOffset = { pull.pull },
        onPull = { px, _, fraction ->
            pull.pull = px
            state.pullFraction = fraction
        },
        canScrollBackward = { state.listState.canScrollBackward },
        isRefreshing = { state.refreshing },
        onRefresh = {
            state.pullFraction = 1f
            state.refresh(loggedIn)
        },
        onCanceled = { state.pullFraction = 0f },
    )
    PullRefreshSettleEffect(
        refreshing = state.refreshing,
        currentOffset = { pull.pull },
        onSettledStart = { state.pullFraction = 0f },
        animatePull = { target, duration -> session.animatePullTo(target, duration) },
    )
    val connection = remember(state) { session.connection() }
    return FeedPullUi(pull, session, connection)
}