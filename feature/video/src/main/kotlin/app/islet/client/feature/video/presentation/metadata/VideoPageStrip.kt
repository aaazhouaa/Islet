package app.islet.client.feature.video.presentation

import com.aritxonly.teak.common.chrome.rememberManualProgress

import com.aritxonly.teak.common.theme.LocalTeakContentColors
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.islet.client.core.model.video.VideoPage
import com.aritxonly.teak.common.theme.teakAccentTextColor
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
fun VideoPageStrip(
    pages: List<app.islet.client.core.model.video.VideoPage>,
    currentCid: Long,
    onSelect: (app.islet.client.core.model.video.VideoPage) -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val stripState = rememberLazyListState()
    // 首次进入（含续播直达某 P）时把当前 P 滚到可视区，避免总停在第一 P 还要手动左滑。
    LaunchedEffect(pages, currentCid) {
        val index = pages.indexOfFirst { it.cid == currentCid }
        if (index >= 0) stripState.scrollToItem(index)
    }
    val leftAlpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (stripState.canScrollBackward) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(180),
        label = "pageStripLeftMask",
    )
    val rightAlpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (stripState.canScrollForward) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(180),
        label = "pageStripRightMask",
    )
    Box(modifier = Modifier.fillMaxWidth()) {
        LazyRow(
            state = stripState,
            modifier = Modifier.fillMaxWidth(),
            // 外层已经有 16dp；这里不再加，让第一个 P 的左边和合集圆角卡片左边缘对齐。
            contentPadding = PaddingValues(horizontal = 0.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(items = pages, key = { _, page -> page.cid }) { index, page ->
                val active = page.cid == currentCid
                // 卡片只有 150x54dp，标题占两行，「第 3P」会把标题挤成一字一行；
                // 这里只放纯序号，位置与 sheet 行一致（右下角）。
                val accent = teakAccentTextColor()
                Box(
                    modifier = Modifier
                        .width(150.dp)
                        .height(54.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(LocalTeakContentColors.current.groupedBackground)
                        .clickable(interactionSource = null, indication = null) { onSelect(page) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = page.part.ifBlank { "P${page.page}" },
                        color = if (active) colors.primary else colors.onBackground,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        // 给右下角的序号留出 14dp，标题不会压到序号上。
                        modifier = Modifier.align(Alignment.CenterStart).padding(end = 14.dp),
                    )
                    Text(
                        text = "${index + 1}",
                        color = accent,
                        fontSize = 10.sp,
                        lineHeight = 11.sp,
                        maxLines = 1,
                        modifier = Modifier.align(Alignment.BottomEnd),
                    )
                }
            }
        }
        // 左右各 6dp 渐变，提示这里还能横向滑动；到最左/最右才淡出。
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(6.dp)
                .height(54.dp)
                .graphicsLayer { alpha = leftAlpha }
                .background(
                    Brush.horizontalGradient(
                        listOf(LocalTeakContentColors.current.background, LocalTeakContentColors.current.background.copy(alpha = 0f)),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(6.dp)
                .height(54.dp)
                .graphicsLayer { alpha = rightAlpha }
                .background(
                    Brush.horizontalGradient(
                        listOf(LocalTeakContentColors.current.background.copy(alpha = 0f), LocalTeakContentColors.current.background),
                    ),
                ),
        )
    }
}

/**
 * 播放器下方内容按从上到下依次浮出。
 * 用户反馈原来上浮拖沓：这里把错开间隔和单段时长都砍半
 * （60ms / 120ms → 30ms / 60ms），保留层次但整体更快。
 */
@Composable
fun rememberStaggerProgress(ready: Boolean, order: Int): Float {
    var target by remember { mutableStateOf(0f) }
    LaunchedEffect(ready, order) {
        if (!ready) {
            target = 0f
        } else {
            kotlinx.coroutines.delay(order * 30L)
            target = 1f
        }
    }
    return rememberManualProgress(target, 60f)
}
