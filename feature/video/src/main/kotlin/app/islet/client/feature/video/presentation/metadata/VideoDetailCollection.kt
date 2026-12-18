package app.islet.client.feature.video.presentation

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.islet.client.core.domain.collectionEpisodeIndex
import app.islet.client.core.model.video.VideoDetail
import app.islet.client.core.model.video.VideoPage

/**
 * 合集区（PiliPlus SeasonPanel 方案）：详情内只留一条紧凑横栏，
 * 点击弹出整表选集面板；不再内嵌展开列表。
 */
internal fun androidx.compose.foundation.lazy.LazyListScope.videoDetailCollection(
    detail: VideoDetail?, seasonFav: Boolean?, metaReady: Boolean, currentCid: Long, currentBvid: String,
    onToggleSeasonFav: () -> Unit, onPage: (VideoPage) -> Unit,
    slots: VideoDetailTailSlots, maxSheetHeight: androidx.compose.ui.unit.Dp,
) {
    // 首屏加载统一由元信息区的一个加载图标承担，这里不再重复出现。
    if (detail == null || !metaReady) {
        return
    }
    if (detail.episodes.size > 1) {
        item(key = "collection-card") {
            var open by remember { mutableStateOf(false) }
            // 多 P 集与本地合集对不上 cid，匹配不到时还要靠 bvid 认出当前集。
            val currentIndex = collectionEpisodeIndex(detail.episodes, currentCid, currentBvid)
            androidx.compose.foundation.layout.Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp),
            ) {
                VideoCollectionBar(
                    title = detail.seasonTitle.ifBlank { detail.title },
                    count = detail.episodes.size,
                    currentIndex = currentIndex,
                    onClick = { open = true },
                )
            }
            VideoCollectionSheet(
                show = open,
                title = detail.seasonTitle.ifBlank { detail.title },
                episodes = detail.episodes,
                currentCid = currentCid,
                currentBvid = currentBvid,
                onDismiss = { open = false },
                onSelect = { episode ->
                    open = false
                    val index = detail.episodes.indexOf(episode).coerceAtLeast(0)
                    onPage(episode.toVideoPage(index))
                },
                cover = slots.cover,
                maxBodyHeight = maxSheetHeight,
                seasonFav = seasonFav,
                onToggleSeasonFav = onToggleSeasonFav,
            )
        }
    }
}
