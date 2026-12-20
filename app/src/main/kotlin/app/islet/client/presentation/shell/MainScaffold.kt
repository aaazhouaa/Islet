package app.islet.client
import com.aritxonly.teak.common.chrome.TeakChromeDefaults
import com.aritxonly.teak.common.chrome.isWideFoldTopBar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.islet.client.ui.ScrollTopButton
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.graphicsLayer
import com.aritxonly.teak.common.search.teakSearchUnderlay
import com.aritxonly.teak.common.navigation.TeakFloatingTabBarDefaults
import app.islet.client.feature.settings.presentation.SettingsBindings
import com.aritxonly.teak.common.material.teakBackdropRecording

@Composable
internal fun MainScaffold(settings: SettingsBindings, shell: MainShellState, dark: Boolean, background: Color) {
    MainDockScrollScope(settings, shell) { modifier ->
        MainScaffoldContent(settings, shell, dark, background, modifier)
    }
}

@Composable
private fun MainScaffoldContent(settings: SettingsBindings, shell: MainShellState, dark: Boolean, background: Color, modifier: Modifier) {
    val ui = shell.ui
    val homeFeed = shell.feeds.home
    val tabPagerState = shell.navigation.pager
    val backdrop = shell.backdrops.main
    val wideNavigation = shell.backdrops.wideNavigation
    val floatingBottomSpacing = if (isWideFoldTopBar()) 0.dp else 4.dp
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(background),
    ) {
        Box(Modifier.fillMaxSize()) {
            // 录制正文已经上移和模糊后的画面，顶栏和屏幕正文使用同一份变换。
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .teakBackdropRecording(backdrop),
            ) {
                // 三个 tab：横向相连的 pager（只由底栏点击切换，切换是同一套非线性动画）。
                MainTabPager(tabPagerState, homeFeed, shell.feeds.session, settings, ui.dynamicRefreshTick,
                    shell.chrome.mineList,
                    homeSection = ui.homeSectionState,
                    onHomeSectionChange = remember(ui) { { section: Int -> ui.homeSection = section } },
                    onHomeSectionPositionChange = remember(ui) { { value: Float -> ui.homeSectionPosition.floatValue = value } },
                    dynamic = DynamicTabPagerBindings(
                        tab = ui.dynamicTab,
                        clickTick = ui.dynamicTabClickTick,
                        onTabChange = { ui.dynamicTab = it },
                        onPositionChange = { ui.dynamicTabPosition.floatValue = it },
                    ),
                    onDynamicUpProgress = { ui.dynamicUpProgress.floatValue = it },
                )

            }

            Box(Modifier.fillMaxSize()) {
                ScrollTopButton(
                    settings,
                    bottomObstruction = TeakFloatingTabBarDefaults.CurrentHeight + when {
                        wideNavigation -> MainWideNavigationEdgePadding
                        settings.bottomBarRaise -> floatingBottomSpacing + TeakChromeDefaults.RaisedBottomBarExtra
                        else -> floatingBottomSpacing
                    },
                )
            }
        }
        // 点顶栏回顶：常开。画在顶栏之前（下面），搜索框 / 分段 / 图标照常优先拿到点击。
        MainStatusBarScrollToTop(shell)
        MainPagerChrome(settings, shell)

        MainShellNavigation(settings, shell, dark)
    }
}


@Composable
private fun androidx.compose.foundation.layout.BoxScope.MainPagerChrome(
    settings: SettingsBindings,
    shell: MainShellState,
) {
    val pager = shell.navigation.pager
    val pageFloat = remember(pager) {
        { (pager.currentPage + pager.currentPageOffsetFraction).coerceAtLeast(0f) }
    }
    MainHomeChrome(settings, shell, pageFloat)
    MainMineChrome(shell, pageFloat)
    MainFeedChrome(shell, pageFloat)
}

/**
 * 点顶栏回顶：取当前可见页自己的滚动容器。
 * 只铺状态栏 + 顶栏高度，并且画在顶栏按钮之前，点击优先级不变。
 */
@Composable
private fun MainStatusBarScrollToTop(shell: MainShellState) {
    val ui = shell.ui
    val page = shell.navigation.pager.currentPage
    // 动态页进入 UP 页后，原分类顶栏已经让位，肩膀以下就是头像行：
    // 回顶的点击区只能留在状态栏里，不然会把头像的点击吃掉。
    val upPage = page == 1 && AppGraph.dynamicFeedStateFor(ui.dynamicTab).filterMid != null
    com.aritxonly.teak.common.chrome.TeakStatusBarScrollToTop(
        pageState = when {
            page == 1 -> shell.chrome.dynamic
            page == 2 -> shell.chrome.mine
            // 首页每一段都有自己的列表：漏掉一段就会回落到首页的滚动状态，状态栏点了像没反应。
            ui.homeSection == 1 -> shell.chrome.live
            ui.homeSection == 2 -> shell.chrome.popular
            ui.homeSection == 3 -> shell.chrome.bangumi
            ui.homeSection == 4 -> shell.chrome.cinema
            else -> shell.chrome.home
        },
        belowStatusBar = if (upPage) 0.dp else TeakChromeDefaults.TopBarHeight,
    )
}
