package app.islet.client.ui
import android.content.Context
import app.islet.client.core.application.DownloadQueueStateHolder
import app.islet.client.core.application.PlaybackQueueStateHolder
import app.islet.client.core.domain.PlaybackProgressRepository
import app.islet.client.core.domain.SentHistoryRepository
import app.islet.client.feature.video.application.VideoStateFactory
import app.islet.client.feature.video.presentation.VideoPlaybackPlatform

/**
 * 视频页全屏/半屏在跳转链上的交接。
 *
 * 入口决定新页的初始状态（全屏推荐把全屏带进新页）；新页随后切换的状态写回这里，
 * 返回上一个视频页时套用同一个值，两页不会一个全屏、一个半屏。
 */
internal class VideoFullscreenHandoff {
    /** 最近一次视频页发布的全屏状态；null 表示还没有页面发布过。 */
    var last: Boolean? = null
    /** 打开当前视频页的那个视频页；只有它返回时才套用 [last]，中间隔了其他页面就不跟随。 */
    var openedFrom: Any? = null
}

/** 原生接缝由app组装，页面只使用当前显式依赖；延迟读取保持原初始化时机。 */
internal class VideoPageDependencies(
    val controllers: VideoStateFactory,
    val progress: PlaybackProgressRepository,
    private val downloadsProvider: () -> DownloadQueueStateHolder,
    private val sentHistoryProvider: () -> SentHistoryRepository,
    val background: BackgroundPlaybackStateHolder,
    val queue: PlaybackQueueStateHolder,
    val localCollection: app.islet.client.core.application.LocalVideoCollectionStateHolder,
    val createPlayback: (Context, Int) -> VideoPlaybackPlatform,
    val log: (String, String) -> Unit,
    val comments: CommentDependencies,
    /** 分段弹幕窗口：播放推进时按需补齐当前段前后。 */
    val danmakuFeed: app.islet.client.core.application.DanmakuSegmentFeed,
) {
    val fullscreenHandoff = VideoFullscreenHandoff()
    val downloads get() = downloadsProvider()
    val sentHistory get() = sentHistoryProvider()
}
