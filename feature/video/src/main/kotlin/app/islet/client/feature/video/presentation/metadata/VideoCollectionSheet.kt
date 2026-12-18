package app.islet.client.feature.video.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aritxonly.teak.common.icons.AppGlyph
import com.aritxonly.teak.common.icons.LucideIcons
import com.aritxonly.teak.common.modal.MiuixBottomSheet
import com.aritxonly.teak.common.modal.SheetHeight
import com.aritxonly.teak.common.theme.teakAccentTextColor
import app.islet.client.core.common.formatDuration
import app.islet.client.core.domain.collectionEpisodeIndex
import app.islet.client.core.model.video.VideoEpisode
import app.islet.client.core.model.video.VideoPage
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.glass.NotificationFill
import top.yukonga.miuix.kmp.icon.glass.NotificationOutline
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 合集选集面板（PiliPlus EpisodePanel 同款）：底部 sheet 整表列出合集单集，
 * 打开时定位到当前集并居中，顶部提供回顶/回底/定位三个按钮。
 */
@Composable
internal fun VideoCollectionSheet(
    show: Boolean,
    title: String,
    episodes: List<VideoEpisode>,
    currentCid: Long,
    currentBvid: String,
    onDismiss: () -> Unit,
    onSelect: (VideoEpisode) -> Unit,
    cover: @Composable (String, Modifier) -> Unit,
    maxBodyHeight: androidx.compose.ui.unit.Dp,
    /** 合集订阅状态：null 表示未登录 / 非 UGC 合集 / 还没读到，不显示按钮。 */
    seasonFav: Boolean? = null,
    onToggleSeasonFav: () -> Unit = {},
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val currentIndex = collectionEpisodeIndex(episodes, currentCid, currentBvid)
    // 打开时直接落在当前集附近，和分 P 面板同一套定位行为。
    LaunchedEffect(show, currentIndex) {
        if (show && episodes.isNotEmpty() && currentIndex >= 0) {
            listState.scrollToItem(currentIndex)
        }
    }
    val rows = episodes.size.coerceAtLeast(1)
    val listHeight = 79.dp * rows + 8.dp * (rows - 1)
    // 56dp 内置标题条（title 置空但占位）+ 自绘标题两行 ≈ 50dp + 列表 + 底部留白。
    // 标题换行时多占的高度由可滚动的列表吸收，不把 sheet 撑高。
    val contentHeight = 112.dp + listHeight + 32.dp
    MiuixBottomSheet(
        show = show,
        // 标题改到 headerContent 自绘：内置标题是居中的，长合集名换行后与右侧滚动按钮挤在一起。
        title = null,
        onDismissRequest = onDismiss,
        sheetHeight = SheetHeight.MEDIUM,
        maxBodyHeight = minOf(contentHeight, maxBodyHeight),
        // 订阅图标进内置标题栏最左侧：那里左内边距是 20dp，与右侧三个滚动按钮同一水平线，
        // 也正好和下方自绘的「合集 · 标题」左边缘对齐。
        startAction = if (seasonFav != null) {
            {
                CollectionHeaderButton(
                    // 未订阅：灰色空心铃铛；已订阅：主题色实心铃铛，并在右侧跟「已订阅」。
                    icon = if (seasonFav) MiuixIcons.Glass.NotificationFill else MiuixIcons.Glass.NotificationOutline,
                    tint = if (seasonFav) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onBackgroundVariant,
                    label = if (seasonFav) "已订阅" else null,
                    description = if (seasonFav) "取消订阅合集" else "订阅合集",
                    onClick = onToggleSeasonFav,
                )
            }
        } else null,
        endAction = {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                CollectionScrollButton(LucideIcons.ArrowUpToLine) { scope.launch { listState.animateScrollToItem(0) } }
                CollectionScrollButton(LucideIcons.ArrowDownToLine) {
                    scope.launch { listState.animateScrollToItem(episodes.lastIndex.coerceAtLeast(0)) }
                }
                CollectionScrollButton(LucideIcons.LocateFixedFilled) {
                    if (currentIndex >= 0) scope.launch { listState.animateScrollToItem(currentIndex) }
                }
            }
        },
        headerContent = {
            CollectionSheetHeader(
                title = title,
                currentIndex = currentIndex,
            )
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = padding,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(episodes, key = { index, episode -> "$index:${episode.cid}" }) { index, episode ->
                VideoCollectionSheetRow(
                    episode = episode,
                    index = index,
                    active = index == currentIndex,
                    onClick = { onSelect(episode) },
                    coverSlot = cover,
                )
            }
        }
    }
}

/**
 * 标题靠最左边缘、换行左对齐；独占一整行宽度，不会与右上角的滚动按钮抢位置。
 */
@Composable
private fun CollectionSheetHeader(
    title: String,
    currentIndex: Int,
) {
    val colors = MiuixTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
    ) {
        Text(
            text = "合集 · $title",
            color = colors.onSurface,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Start,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        // 当前稿件不在合集里时不猜序号：宁可只显示合集名，也不谎报「第1集」。
        if (currentIndex >= 0) {
            Text(
                text = "当前第${currentIndex + 1}集",
                color = colors.primary,
                fontSize = 11.5.sp,
                textAlign = TextAlign.Start,
                maxLines = 1,
            )
        }
    }
}

/**
 * 标题栏左侧按钮：与右侧「回顶/回底/定位」同尺寸（36dp 圆 + 22dp 图形），
 * 保证同一水平线上四个按钮的视觉重量一致。
 * 已订阅时在图形右侧跟一段「已订阅」，点击热区覆盖整组。
 */
@Composable
private fun CollectionHeaderButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    description: String,
    onClick: () -> Unit,
    label: String? = null,
) {
    Row(
        modifier = Modifier
            .height(36.dp)
            .clip(CircleShape)
            .clickable(interactionSource = null, indication = null, onClick = onClick)
            .padding(end = if (label != null) 10.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.Center) {
            AppGlyph(icon, tint, size = CollectionIconSize, contentDescription = description)
        }
        if (label != null) {
            Text(
                text = label,
                color = tint,
                fontSize = 13.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CollectionScrollButton(icon: Int, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(interactionSource = null, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // 与合集横栏、列表图标同一尺寸常量，避免标题行按钮与横栏图标大小不一致。
        AppGlyph(icon, MiuixTheme.colorScheme.onBackgroundVariant, size = CollectionIconSize)
    }
}

/** 左边封面，右侧标题 + 主题色序号·时长。 */
@Composable
private fun VideoCollectionSheetRow(
    episode: VideoEpisode,
    index: Int,
    active: Boolean,
    onClick: () -> Unit,
    coverSlot: @Composable (String, Modifier) -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (active) {
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.primary.copy(alpha = 0.10f))
                } else Modifier,
            )
            .clickable(interactionSource = null, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        coverSlot(
            episode.cover,
            Modifier
                .width(112.dp)
                .height(63.dp)
                .clip(RoundedCornerShape(8.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = episode.title,
                color = if (active) colors.primary else colors.onBackground,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = teakAccentTextColor())) { append("${index + 1}") }
                    if (episode.duration > 0) {
                        append("·${formatDuration(episode.duration)}")
                    }
                },
                color = colors.onBackgroundVariant,
                fontSize = 11.5.sp,
                maxLines = 1,
            )
        }
    }
}


/** 供详情尾部调用：把合集单集转成分页模型走统一选集回调。 */
internal fun VideoEpisode.toVideoPage(index: Int): VideoPage = VideoPage(
    cid = cid,
    page = index + 1,
    part = title,
    duration = duration,
)
