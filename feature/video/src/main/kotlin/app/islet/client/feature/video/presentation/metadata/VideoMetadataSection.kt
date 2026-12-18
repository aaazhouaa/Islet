package app.islet.client.feature.video.presentation

import com.aritxonly.teak.common.chrome.rememberManualProgress

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.islet.client.core.model.video.VideoDetail
import app.islet.client.core.model.video.VideoItem
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

data class VideoMetadataContent(
    val detail: VideoDetail?, val video: VideoItem, val metaReady: Boolean,
    val upFollowers: Long, val upVideos: Long, val onlineCount: Long, val onlineText: String,
    val tags: List<app.islet.client.core.model.video.VideoTag> = emptyList(),
    /** 详情已经加载失败（稿件不可见/已失效等）：此时不再显示转圈，错误文案由尾部列表给出。 */
    val loadFailed: Boolean = false,
)
class VideoMetadataActions(
    val toggleFollow: () -> Unit, val toggleLike: () -> Unit, val toggleDislike: () -> Unit,
    val giveCoin: () -> Unit, val toggleFavorite: () -> Unit, val shareVideo: () -> Unit,
    val tripleAction: () -> Unit, val onOpenSpace: () -> Unit,
    /** 互动栏的「下载」与「稍后再看」原先在播放器「更多」面板里。 */
    val download: () -> Unit, val addWatchLater: () -> Unit,
)
class VideoDescriptionStateHolder {
    var expanded by mutableStateOf(false)
    var expandable by mutableStateOf(false)
    private var lastToggleAt = 0L

    /**
     * 多个点击入口可能收到同一次抬手；50ms 内只接受一次，
     * 否则会“展开后立刻收起”，表现成点了没反应。窗口不能再大，
     * 否则用户紧接着的第二次点击（想收起）会被吞掉。
     */
    fun toggle() {
        val now = System.currentTimeMillis()
        if (now - lastToggleAt < 50L) return
        lastToggleAt = now
        if (expandable) expanded = !expanded
    }

    fun reset() { expanded = false; expandable = false; lastToggleAt = 0L }
}

@Composable
fun VideoMetadataSection(
    content: VideoMetadataContent,
    interaction: app.islet.client.feature.video.application.VideoInteractionState,
    description: VideoDescriptionStateHolder, actions: VideoMetadataActions,
    appearance: VideoMetadataAppearance, slots: VideoMetadataSlots,
) {
    // 加载中：图标放在「播放器下方」靠上的位置，而不是剩余区域的几何中点（那样会显得偏低）。
    if (!content.metaReady) {
        // 详情请求已经失败：不要停在一个永远转的加载条上，错误信息由尾部列表展示。
        if (content.loadFailed) return
        val window = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
        val density = androidx.compose.ui.platform.LocalDensity.current
        val screenHeight = with(density) { window.height.toDp() }
        val screenWidth = with(density) { window.width.toDp() }
        val statusTop = androidx.compose.foundation.layout.WindowInsets.statusBars
            .asPaddingValues().calculateTopPadding()
        // 竖屏播放器按 16:9 占满宽度，播放器底边以下的可见区域就是剩余高度。
        val playerBottom = statusTop + screenWidth * 9f / 16f
        // 目标：图标落在约 45% 屏高处，既在播放器下方，也不至于低到接近评论条。
        val areaHeight = (screenHeight * 0.9f - playerBottom * 2f)
            .coerceAtLeast(160.dp)
        androidx.compose.foundation.layout.Box(
            Modifier.fillMaxWidth().height(areaHeight),
            contentAlignment = androidx.compose.ui.Alignment.Center,
        ) {
            com.aritxonly.teak.common.chrome.TeakLoadingIndicator(label = "正在加载…")
        }
        return
    }
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
        VideoMetadataAuthor(content, interaction, actions, appearance, slots)
        Spacer(Modifier.height(10.dp))
        VideoMetadataTitle(content, description)
        Spacer(Modifier.height(4.dp))
        VideoMetadataStatistics(content, slots)
        val descText = content.detail?.desc?.takeIf { it.isNotBlank() }
        val descProgress = rememberManualProgress(
            if (description.expanded) 1f else 0f,
            durationMs = 420f,
        )
        Spacer(Modifier.height(2.dp))
        VideoMetadataIdentifier(content, description, descText, descProgress, slots)
        VideoMetadataDescription(descText, description, slots, content.tags)
        Spacer(Modifier.height(8.dp))
        VideoMetadataInteractions(interaction, actions, appearance, slots)
    }
}
