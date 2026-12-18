package app.islet.client
import com.aritxonly.teak.common.chrome.TeakPageChrome

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

@Composable
internal fun MainShellEffects(shell: MainShellState) {
    val tabPagerState = shell.navigation.pager
    val selected = tabPagerState.currentPage
    // 首页根返回由 MainActivity 的 OnBackPressedCallback 统一处理（收到后台而不是 finish）。
    // 当前页面标识：用于页面过渡动画 + 返回键状态复位
    val pageKey = "tab$selected"
    LaunchedEffect(pageKey) { TeakPageChrome.reset() }

}
