package app.islet.client.feature.home.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.islet.client.core.domain.homeLargeCardColumns
import app.islet.client.core.model.video.VideoItem
import com.aritxonly.teak.common.theme.TeakStyle
import com.aritxonly.teak.common.theme.TeakUiStyle

@Composable
internal fun HomeVideoGrid(
    state: HomeFeedState, largeCards: Boolean, autoPlay: HomeLargeCardAutoPlay,
    width: Dp, height: Dp, statusBarTop: Dp,
    ui: HomePresentationStateHolder, refreshConnection: NestedScrollConnection,
    scope: kotlinx.coroutines.CoroutineScope, onOpenVideo: (VideoItem) -> Unit, host: HomePresentationHost,
) {
    // 哔哩哔哩布局的分段 Tab 和首行卡片之间再多留 5dp，和原版间距对齐。
    val sectionGap = if (TeakUiStyle.current == TeakStyle.Official) 5.dp else 0.dp
    val smallestWidthDp = LocalConfiguration.current.smallestScreenWidthDp
    // 列定义与内边距只在宽度/样式变化时重建，避免每次重组都让整张网格重新测量。
    val columns = remember(width, height, largeCards, smallestWidthDp, host) {
        when {
            // 大卡：大型设备横屏 4 列、中型横屏 2 列，竖屏和手机始终 1 列（规则见 core:domain）。
            largeCards -> GridCells.Fixed(
                homeLargeCardColumns(width.value, height.value, smallestWidthDp),
            )
            width >= 600.dp -> host.gridCells(180.dp, 260.dp)
            else -> GridCells.Fixed(2)
        }
    }
    val contentPadding = remember(host, statusBarTop, sectionGap) {
        PaddingValues(
            start = 12.dp,
            top = host.topBarHeight + statusBarTop + 3.dp + sectionGap * 0.5f,
            end = 12.dp,
            // 让最后一排卡片能滚出悬浮底栏
            bottom = 104.dp,
        )
    }
    LazyVerticalGrid(
        columns = columns,
        state = state.gridState,
        modifier = Modifier
            .fillMaxSize()
            // 下拉位移只改绘制层：用 offset{} 会让整张 LazyGrid 每帧重新测量/摆放。
            .graphicsLayer { translationY = ui.pullOffset }
            .nestedScroll(refreshConnection),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.loading && state.videos.isEmpty()) {
            // contentPadding.top 会让加载项整体下移，这里把同样的距离补回给高度计算，
            // 让加载图标重新回到屏幕正中。
            homeFeedSkeletonItems(
                extraTopInset = host.topBarHeight + statusBarTop + 6.dp + sectionGap,
            )
        }
        // 在「最新内容」与「旧内容」之间插一条「上次浏览到这里」分割线。
        // 锚点是本次新增块的最后一条，所以分割线插在它之后（不是之前）。
        // 用 bvid 求下标：用户「不感兴趣」会删卡片，存下标会漂移。
        // 列表先取局部变量：重组期间若快照变化，split 和两次 subList 必须基于同一份列表，
        // 否则可能越界。
        val videos = state.videos
        val refreshMarker = state.refreshMarker
        val markerIndex = if (refreshMarker == null) -1 else videos.indexOfFirst { it.bvid == refreshMarker }
        // markerIndex < 0：锚点卡片已被删，分割线随之消失；
        // markerIndex == size - 1：后面已经没有旧内容，无处可画。
        if (markerIndex >= 0 && markerIndex < videos.size - 1) {
            val split = markerIndex + 1
            // subList 是视图，但 uiState 的列表整体替换、从不原地修改，视图内容不会漂移，
            // 也避免每次重组都复制一份新 List。
            homeVideoItems(state, largeCards, autoPlay, ui, onOpenVideo, host, videos.subList(0, split))
            item(key = "refresh_marker", span = { GridItemSpan(maxLineSpan) }) { HomeRefreshDivider() }
            homeVideoItems(state, largeCards, autoPlay, ui, onOpenVideo, host, videos.subList(split, videos.size))
        } else {
            homeVideoItems(state, largeCards, autoPlay, ui, onOpenVideo, host, videos)
        }
        if (state.videos.isNotEmpty()) {
            item(key = "footer", span = { GridItemSpan(maxLineSpan) }) { HomeFeedFooter(state, scope) }
        }
    }

}
