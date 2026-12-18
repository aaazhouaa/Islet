package app.islet.client.ui
import com.aritxonly.teak.common.interaction.blockTouches


import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aritxonly.teak.common.material.TeakGlassRecipes
import com.aritxonly.teak.common.material.LocalTeakBackdrop
import com.aritxonly.teak.common.material.LocalTeakMaterialSpec


val HomeTopBarHeight: Dp = 64.dp
/** 顶栏左右内边距：返回键、搜索框和搜索结果 Tab 行共用。 */
internal val HomeTopBarRowPadding: Dp = 12.dp
/** 返回键和搜索框之间的间距。 */
internal val HomeTopBarSearchGap: Dp = 10.dp

/**
 * 搜索框在顶栏里的水平范围：左缘与宽度。
 * 搜索结果 Tab 行按它缩进，避免和顶栏各算一套边距。
 */
@Composable
internal fun homeSearchFieldBounds(): Pair<Dp, Dp> {
    val windowWidth = with(androidx.compose.ui.platform.LocalDensity.current) {
        androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width.toDp()
    }
    val start = HomeTopBarRowPadding +
        com.aritxonly.teak.common.chrome.teakTopBarActionSize() + HomeTopBarSearchGap
    val width = if (windowWidth >= 600.dp) {
        (windowWidth * 0.45f).coerceIn(280.dp, 480.dp)
    } else {
        windowWidth - start - HomeTopBarRowPadding
    }
    return start to width
}

/** 经典风格下，频道分段条单独占的一行。 */
val HomeTopBarTabsHeight: Dp = 40.dp
val HomeTopBarHeightWithTabs: Dp = HomeTopBarHeight + HomeTopBarTabsHeight

/** 各页统一的顶栏高度：只有经典风格多一行分段条，官方是单行。 */
@Composable
fun homeTopBarHeight(interfaceStyle: Int): Dp =
    if (interfaceStyle == 1) HomeTopBarHeightWithTabs else HomeTopBarHeight

@Composable
internal fun HomeTopBar(content: HomeTopBarContent, search: HomeTopBarSearch, actions: HomeTopBarActions,
    tabs: HomeTopBarTabs? = null,
    tabsCollapseProgress: () -> Float = { 0f },
    resultActions: (@Composable () -> Unit)? = null,
    officialIcons: Boolean = false,
    modifier: Modifier = Modifier) {
    val windowSize = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
    val density = androidx.compose.ui.platform.LocalDensity.current
    val wide = with(density) { windowSize.width.toDp() >= 600.dp }
    val searchWidth = with(density) { (windowSize.width.toDp() * 0.45f).coerceIn(280.dp, 480.dp) }
    val advancedMaterial = LocalTeakMaterialSpec.current
    val recipe = TeakGlassRecipes.floatingNavigation(advancedMaterial.fineTuning)
    val backdrop = LocalTeakBackdrop.current
    val searchInteraction = remember { MutableInteractionSource() }
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val classic = com.aritxonly.teak.common.theme.TeakUiStyle.isClassic
    val material = remember(wide, searchWidth, recipe, backdrop, searchInteraction, classic) {
        HomeTopBarMaterial(wide, searchWidth, recipe, backdrop, searchInteraction, classic)
    }
    if (resultActions != null) {
        HomeTopBarSearchRow(content, search, actions, material, resultActions)
        return
    }
    // 搜索展开时让出高度：结果页从顶栏下沿开始，不会被分段条盖住。
    val visibleTabs = tabs.takeUnless { search.active }
    val tabsBelowSearch = visibleTabs?.belowSearch == true
    // 分段条高度固定，收起只做淡出+轻微上移：高度收缩 + clipToBounds 会在顶栏底部留下一条硬切线。
    val totalHeight = HomeTopBarHeight + if (tabsBelowSearch) HomeTopBarTabsHeight else 0.dp
    Box(modifier = modifier.fillMaxWidth().height(totalHeight + statusBarTop)) {
        HomeTopBarBackground(classic)
        Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
            if (search.active) {
                HomeTopBarSearchRow(content, search, actions, material)
            } else if (officialIcons && visibleTabs != null) {
                // 官方风格：没有头像和搜索框，整行只放频道、搜索图标、消息图标。
                HomeTopBarOfficialRow(content, search, actions, visibleTabs, material)
            } else if (wide && visibleTabs != null && !tabsBelowSearch) {
                HomeTopBarWideTabsRow(content, search, actions, visibleTabs, material)
            } else {
                HomeTopBarMainRow(content, search, actions, visibleTabs, material, wide, tabsBelowSearch)
            }
            if (visibleTabs != null && tabsBelowSearch) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(HomeTopBarTabsHeight)
                        .graphicsLayer {
                            val tabsAway = tabsCollapseProgress().coerceIn(0f, 1f)
                            translationY = -12.dp.toPx() * tabsAway
                            alpha = 1f - tabsAway
                        },
                ) { HomeTopBarTabsBelow(visibleTabs) }
            }
        }
    }
}

/**
 * 官方风格的首页顶栏：没有头像、没有搜索框，整行依次是「频道 + 搜索图标 + 消息图标」。
 * 频道平铺均分图标左侧的剩余宽度，不再横向滑动，选中项始终完整可见。
 */
@Composable
private fun HomeTopBarOfficialRow(
    content: HomeTopBarContent, search: HomeTopBarSearch, actions: HomeTopBarActions,
    tabs: HomeTopBarTabs, material: HomeTopBarMaterial,
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .height(HomeTopBarHeight)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f)) {
            // 玻璃分段控件本身不会均分，项宽要按可用宽度除出来；
            // 胶囊内部留 4dp×2 padding，所以先减掉再分，否则整栏会溢出。
            val itemWidth = ((maxWidth - 8.dp) / tabs.options.size.coerceAtLeast(1))
                .coerceAtLeast(1.dp)
            TeakSegmentedBar(
                options = tabs.options,
                scrollable = false,
                maxVisibleItems = tabs.options.size,
                selected = tabs.selected.coerceIn(0, tabs.options.lastIndex),
                itemWidth = itemWidth,
                onSelect = tabs.onSelect,
                position = tabs.position,
            )
        }
        Spacer(Modifier.width(8.dp))
        HomeTopBarSearchIcon(actions, material)
        Spacer(Modifier.width(6.dp))
        HomeTopBarRight(content, search, actions, material)
    }
}

/** 官方风格横屏：分段条相对整行真正居中，不再被左右图标宽度带偏。 */
@Composable
private fun HomeTopBarWideTabsRow(
    content: HomeTopBarContent, search: HomeTopBarSearch, actions: HomeTopBarActions,
    tabs: HomeTopBarTabs, material: HomeTopBarMaterial,
) {
    Box(
        modifier = Modifier.fillMaxWidth()
            .height(HomeTopBarHeight)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Box(Modifier.align(Alignment.CenterStart)) {
            HomeTopBarLeft(content, search, actions)
        }
        TeakSegmentedBar(
            options = tabs.options,
            scrollable = androidx.compose.ui.platform.LocalConfiguration.current.smallestScreenWidthDp < 600,
            maxVisibleItems = 3,
            selected = tabs.selected.coerceIn(0, tabs.options.lastIndex),
            itemWidth = 64.dp,
            onSelect = tabs.onSelect,
            position = tabs.position,
            modifier = Modifier.align(Alignment.Center),
        )
        Box(Modifier.align(Alignment.CenterEnd)) {
            HomeTopBarRight(content, search, actions, material)
        }
    }
}

@Composable
private fun HomeTopBarMainRow(
    content: HomeTopBarContent, search: HomeTopBarSearch, actions: HomeTopBarActions,
    tabs: HomeTopBarTabs?, material: HomeTopBarMaterial, wide: Boolean, tabsBelowSearch: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .height(HomeTopBarHeight)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HomeTopBarLeft(content, search, actions)
        Spacer(Modifier.width(10.dp))
        if (tabs != null && !tabsBelowSearch) {
            // 官方风格：首页搜索框跟随手指收起，中间位置让给和动态页同款的分段控件。
            // 用居中容器而不是 weight，避免左右图标宽度变化时 tab 跟着抖。
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                TeakSegmentedBar(
                    options = tabs.options,
                    scrollable = androidx.compose.ui.platform.LocalConfiguration.current.smallestScreenWidthDp < 600,
                    maxVisibleItems = 3,
                    selected = tabs.selected.coerceIn(0, tabs.options.lastIndex),
                    itemWidth = 64.dp,
                    onSelect = tabs.onSelect,
                    position = tabs.position,
                )
            }
        } else if (wide) {
            // 横屏搜索页：搜索框相对整行居中，不再贴左/靠右。
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HomeSearchSurface(search, actions, material)
                }
            }
        } else {
            HomeSearchSurface(search, actions, material)
        }
        Spacer(Modifier.width(10.dp))
        HomeTopBarRight(content, search, actions, material)
    }
}

/** 经典风格：搜索框保持原位，分段条放在它下面一行。 */
@Composable
private fun HomeTopBarTabsBelow(tabs: HomeTopBarTabs) {
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier = Modifier.fillMaxWidth().height(HomeTopBarTabsHeight),
        contentAlignment = Alignment.Center,
    ) {
        // 与同一行搜索框同宽：窄屏 = 窗宽 - 左侧头像/间距/右侧消息/页面边距；
        // 宽屏沿用 HomeTopBarSearch 的 45% 夹 280..480dp。
        val searchWidth = if (maxWidth >= 600.dp) {
            (maxWidth * 0.45f).coerceIn(280.dp, 480.dp)
        } else {
            (maxWidth - 122.dp).coerceAtLeast(180.dp)
        }
        // 直接平铺：所有频道均分整条搜索框宽度，不使用横向滑动的 ScrollableSegment。
        val itemWidth = ((searchWidth - 8.dp) / tabs.options.size.coerceAtLeast(1))
            .coerceAtLeast(1.dp)
        Box(modifier = Modifier.width(searchWidth), contentAlignment = Alignment.Center) {
            TeakSegmentedBar(
                options = tabs.options,
                scrollable = false,
                maxVisibleItems = tabs.options.size,
                selected = tabs.selected.coerceIn(0, tabs.options.lastIndex),
                itemWidth = itemWidth,
                onSelect = tabs.onSelect,
                position = tabs.position,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun HomeTopBarSearchRow(
    content: HomeTopBarContent, search: HomeTopBarSearch,
    actions: HomeTopBarActions, material: HomeTopBarMaterial,
    resultActions: (@Composable () -> Unit)? = null,
) {
    Row(Modifier.fillMaxWidth().height(HomeTopBarHeight).padding(horizontal = HomeTopBarRowPadding),
        verticalAlignment = Alignment.CenterVertically) {
        HomeTopBarLeft(content, search, actions)
        Spacer(Modifier.width(HomeTopBarSearchGap))
        HomeSearchSurface(search, actions, material)
        if (resultActions != null) {
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f)) { resultActions() }
        }
    }
}
