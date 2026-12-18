package app.islet.client
import app.islet.client.navigateToMessages
import app.islet.client.navigateToLogin
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.islet.client.feature.settings.presentation.SettingsBindings
import app.islet.client.ui.HomeTopBar
import app.islet.client.ui.HomeTopBarContent
import app.islet.client.ui.HomeTopBarSearch
import app.islet.client.ui.HomeTopBarActions
import app.islet.client.ui.HomeTopBarTabs
import app.islet.client.ui.rememberTeakHaptics
import kotlinx.coroutines.launch

@Composable
internal fun MainHomeBarContent(settings: SettingsBindings, shell: MainShellState, tabsCollapseProgress: () -> Float = { 0f }) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val ui = shell.ui
    val channels = app.islet.client.core.domain.HomeChannelPolicy.ordered(settings.homeChannels, settings.homeChannelOrder)
    val channelIndex = channels.indexOfFirst { it.ordinal == ui.homeSection }.coerceAtLeast(0)
    val session = shell.feeds.session
    val tabPagerState = shell.navigation.pager
    val appScope = shell.navigation.scope
    val haptics = rememberTeakHaptics()
    val tabs = homeBarTabs(
        settings = settings, channels = channels, channelIndex = channelIndex,
        position = ui.homeSectionPosition,
    ) { haptics.tap(); ui.homeSection = channels[it].ordinal }
    HomeTopBar(
        content = HomeTopBarContent(
            profile = session,
            unreadCount = shell.feeds.unreadMessageCount,
        ),
        search = HomeTopBarSearch(),
        actions = HomeTopBarActions(
            onSearch = { openSearchPage(context) },
            onOpenMessages = { haptics.tap(); navigateToMessages(context) },
            onOpenProfile = {
            if (session == null) navigateToLogin(context) else appScope.launch {
                tabPagerState.animateScrollToPage(
                    2,
                    animationSpec = com.aritxonly.teak.common.navigation.TeakPageSwitchSpec(),
                )
            }
        },
        ),
        tabs = tabs,
        tabsCollapseProgress = tabsCollapseProgress,
        officialIcons = settings.interfaceStyle == 0,
        modifier = Modifier,
    )
}

/**
 * 两种界面风格的顶栏分段：
 * - 官方（0）：单行，频道平铺在搜索图标左侧，不再单独占一行；
 * - 经典（1）：搜索框保留，分段跟在它下面一行。
 */
private fun homeBarTabs(
    settings: SettingsBindings,
    channels: List<app.islet.client.core.model.home.HomeChannel>,
    channelIndex: Int,
    position: androidx.compose.runtime.State<Float>,
    onSelect: (Int) -> Unit,
): HomeTopBarTabs? = when {
    // 哔哩哔哩（官方）布局：与搜索图标同处一行，所以不再走 belowSearch；
    // 也不绑 pager 连续位置，交给控件用和底栏同款的弹簧追选中项，切换时才有弹性。
    settings.interfaceStyle == 0 -> HomeTopBarTabs(
        options = channels.map { it.title }, selected = channelIndex, onSelect = onSelect,
    )
    // 经典布局保持原来的连续位置跟随（下划线指示器）。
    settings.interfaceStyle == 1 -> HomeTopBarTabs(
        options = channels.map { it.title }, selected = channelIndex, position = position,
        belowSearch = true, onSelect = onSelect,
    )
    else -> null
}
