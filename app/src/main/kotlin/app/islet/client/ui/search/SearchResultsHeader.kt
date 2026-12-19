package app.islet.client.ui
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import app.islet.client.core.domain.SearchFilterState
import com.aritxonly.teak.common.chrome.TeakTopOverlayButton
import com.aritxonly.teak.common.icons.AppGlyph
import com.aritxonly.teak.common.navigation.TeakMorphMenuAnchor
import com.aritxonly.teak.common.navigation.TeakMorphMenuState
import com.aritxonly.teak.common.navigation.TeakPagerTabs
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.basic.*
import top.yukonga.miuix.kmp.icon.extended.*
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 搜索结果顶栏。
 *
 * [alignToSearchField] 为 true 时（窄屏：header 画在顶栏下的独立 Popup 里）整行缩进到搜索框范围：
 * 漏斗图标左缘压住搜索框左缘，Tabs 在搜索框宽度内居中，右端不超出框缘。
 * 宽屏单行搜索时 header 已经挂在搜索框右侧的动作区里，保持原来的靠右布局，不要再偏移一次。
 */
@Composable
internal fun ResultsTabHeader(
    tab: Int,
    onTabChange: (Int) -> Unit,
    position: State<Float>,
    filterMenu: SearchFilterMenuController,
    filters: SearchFilterState,
    onFiltersChange: (SearchFilterState) -> Unit,
    onApplyFilters: (SearchFilterState) -> Unit,
    modifier: Modifier = Modifier,
    alignToSearchField: Boolean = true,
) {
    val actionSize = com.aritxonly.teak.common.chrome.teakTopBarActionSize()
    val wide = with(LocalDensity.current) {
        LocalWindowInfo.current.containerSize.width.toDp()
    } >= 600.dp
    val (searchStart, searchWidth) = homeSearchFieldBounds()
    // 图标在按钮里居中，向左让出半个差值，图标左缘正好压在搜索框左缘上。
    val glyphInset = (actionSize - 22.dp) * 0.5f
    Box(
        modifier = modifier.height(42.dp),
    ) {
        if (alignToSearchField) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = searchStart)
                    .width(searchWidth.coerceAtLeast(0.dp)),
                contentAlignment = if (wide) Alignment.CenterEnd else Alignment.Center,
            ) {
                SearchResultTabs(
                    tab, onTabChange, position,
                    // 经典样式的 Tabs 会铺满整行，给漏斗留出一个按钮位，避免胶囊压到图标上。
                    if (com.aritxonly.teak.common.theme.TeakUiStyle.isClassic) {
                        Modifier.padding(start = actionSize)
                    } else {
                        Modifier
                    },
                )
            }
            FilterMenuAnchor(
                state = filterMenu.state,
                onClick = filterMenu::requestOpen,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = searchStart - glyphInset),
            )
        } else {
            SearchResultTabs(
                tab, onTabChange, position,
                Modifier.align(if (wide) Alignment.CenterEnd else Alignment.Center)
                    .padding(end = if (wide) 12.dp else 0.dp),
            )
            FilterMenuAnchor(
                state = filterMenu.state,
                onClick = filterMenu::requestOpen,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 12.dp),
            )
        }
    }
}

@Composable
private fun SearchResultTabs(
    tab: Int, onTabChange: (Int) -> Unit, position: State<Float>, modifier: Modifier = Modifier,
) {
    TeakPagerTabs(
        options = listOf("视频", "番剧", "影视", "用户"),
        selected = tab,
        onSelect = onTabChange,
        itemWidth = 58.dp,
        position = position,
        modifier = modifier,
    )
}

@Composable
private fun FilterMenuAnchor(
    state: TeakMorphMenuState, onClick: () -> Unit, modifier: Modifier,
) {
    TeakMorphMenuAnchor(
        state = state,
        modifier = modifier,
        onClick = onClick,
        // 打开交给外部状态 effect：宿主窗口要先组合好，形变起点才有效。
        autoOpen = false,
    ) { open ->
        // 与返回键同一套顶栏按钮：紧凑竖屏 44dp、普通 40dp，经典样式只留图标。
        TeakTopOverlayButton(onClick = open) { FunnelGlyph() }
    }
}

@Composable
internal fun FunnelGlyph() {
    // 顶栏动作图标统一 22dp，视觉尺寸与返回箭头一致。
    AppGlyph(MiuixIcons.Filter, MiuixTheme.colorScheme.onBackgroundVariant, size = 22.dp)
}