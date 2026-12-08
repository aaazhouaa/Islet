package app.islet.client.feature.video.presentation

import app.islet.client.core.model.video.*

data class VideoMediaInput(
    val bvid: String, val info: PlayInfo?, val quality: Quality?, val autoQuality: Boolean,
    val cover: String, val title: String, val author: String, val danmaku: List<DanmakuItem>,
    /** [danmaku] 的归属 cid；渲染层只接受与当前播放 cid 一致的列表。 */
    val danmakuCid: Long = 0L,
    /** 可缓存的总集数（多 P / 合集单集）；≤1 时不显示“缓存全部”。 */
    val cacheEpisodeCount: Int = 0,
)
data class VideoPlayerPresentation(
    val fullscreenInfo: FullscreenPlayerInfo, val fullscreen: Boolean,
    val resumePositionMs: Long, val immersiveStatusBar: Boolean, val pictureInPicture: Boolean,
    val related: List<VideoItem> = emptyList(),
)
class VideoTransportActions(
    val onPlayStateChanged: (Boolean) -> Unit, val onPageSelected: (VideoPage) -> Unit,
    val onSubtitleSelected: (SubtitleTrack?) -> Unit, val onQualitySelected: (Int) -> Unit,
    val onCacheVideo: (Quality) -> Unit,
    /** 选集缓存：一次把当前视频的全部分 P / 合集单集加入队列。 */
    val onCacheAll: (Quality) -> Unit = {},
    /** 播放已结束（不同于用户暂停），播完后退回半屏用「重新播放」。 */
    val onPlaybackEnded: (Boolean) -> Unit = {},
    /** 播放地址过期（403）时重新拉取播放地址并在原进度续播。 */
    val onRefreshSourceExpired: () -> Unit = {},
)
class VideoInteractionActions(
    val onLikeClick: () -> Unit, val onCommentClick: () -> Unit,
    val onShareClick: () -> Unit, val onOpenSpaceClick: () -> Unit,
    val onCommandFollow: () -> Unit = {}, val onCommandCoin: () -> Unit = {}, val onCommandFavorite: () -> Unit = {},
    val onToggleFolder: (Long) -> Unit, val onRequestFavorites: () -> Unit, val onAddWatchLater: () -> Unit,
    /** 合集订阅：状态与回滚在详情层，播放器面板只负责把点击传下去。 */
    val onToggleSeasonFav: () -> Unit = {},
)
class VideoNavigationActions(
    val onToggleFullscreen: () -> Unit, val onBackClick: () -> Unit, val onHomeClick: () -> Unit,
    /** 打开相关推荐；返回 true 表示已接管转场。 */
    val onRelatedClick: (VideoItem) -> Boolean = { false },
)
class VideoPlayerActions(
    val transport: VideoTransportActions, val interaction: VideoInteractionActions, val navigation: VideoNavigationActions,
)
