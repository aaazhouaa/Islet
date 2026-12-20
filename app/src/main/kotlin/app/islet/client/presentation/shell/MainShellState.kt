package app.islet.client
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aritxonly.teak.common.navigation.TeakFloatingTabItem

internal class MainShellUiStateHolder {
    var dynamicRefreshTick by mutableIntStateOf(0)
    // 首页顶部分段：0 推荐 / 1 直播 / 2 番剧 / 3 热门 / 4 影视。
    // 放在 shell 而不是 feature:home，是因为顶栏（shell chrome）和页面内容（pager）分属两层，
    // 中间隔了一次组合，没有共同的父级可以提升状态。
    val homeSectionState = mutableIntStateOf(0)
    var homeSection: Int
        get() = homeSectionState.intValue
        set(value) { homeSectionState.intValue = value }
    /** 首页内部分页的连续位置（0.0 推荐，1.0 直播，2.0 番剧）；顶栏指示器跟手指走。 */
    val homeSectionPosition = mutableFloatStateOf(0f)
    // 动态页顶部分类：shell 顶栏和 pager 内容同样分属两层，状态放这里。
    // 空串表示尚未初始化，由 shell 按用户排序落到第一个可见分类。
    var dynamicTab by mutableStateOf("")
    /** 顶部分段被点了一次（含点当前项）：动态页据此退出 UP 模式。 */
    var dynamicTabClickTick by mutableIntStateOf(0)
    /** 用户主动点过底栏动态项：横滑经过动态页不算「进入」，不清未读角标。 */
    var dynamicTabRequested by mutableStateOf(false)
    /**
     * UP 页一镜到底的实时进度：0 = 动态页，1 = UP 页完整在场。
     *
     * 动态页内容、下拉退出手势和主壳的「全部/视频/番剧」分段必须共用这一份进度，
     * 否则下拉时内容在动、顶部 segment 却停在原地。正常进出和手指拖拽都写这里。
     */
    val dynamicUpProgress = mutableFloatStateOf(0f)
    val dynamicTabPosition = mutableFloatStateOf(0f)
}
internal data class MainShellNavigation(
    val pager: androidx.compose.foundation.pager.PagerState, val destinations: List<Destination>,
    val items: List<TeakFloatingTabItem>, val scope: kotlinx.coroutines.CoroutineScope,
)
internal data class MainShellChrome(
    val home: com.aritxonly.teak.common.chrome.TeakPageScrollState,
    val live: com.aritxonly.teak.common.chrome.TeakPageScrollState,
    val bangumi: com.aritxonly.teak.common.chrome.TeakPageScrollState,
    val cinema: com.aritxonly.teak.common.chrome.TeakPageScrollState,
    val popular: com.aritxonly.teak.common.chrome.TeakPageScrollState,
    val dynamic: com.aritxonly.teak.common.chrome.TeakPageScrollState,
    val mine: com.aritxonly.teak.common.chrome.TeakPageScrollState,
    val mineList: androidx.compose.foundation.lazy.LazyListState,
)
internal data class MainShellFeeds(
    val session: app.islet.client.core.model.user.UserProfile?,
    val home: app.islet.client.feature.home.presentation.HomeFeedState,
    val dynamic: app.islet.client.feature.feed.presentation.FeedState,
    val unreadMessageCount: Int,
)
internal data class MainShellBackdrops(
    val main: top.yukonga.miuix.kmp.blur.LayerBackdrop,
    val wideNavigation: Boolean,
)
internal data class MainShellState(
    val ui: MainShellUiStateHolder, val navigation: MainShellNavigation, val chrome: MainShellChrome,
    val feeds: MainShellFeeds, val backdrops: MainShellBackdrops,
)
