package app.islet.client.feature.video.presentation

import app.islet.client.core.domain.collectionStartIndex
import app.islet.client.core.domain.videoPlaybackPages
import app.islet.client.core.model.video.*
import app.islet.client.feature.video.application.*

data class VideoPlayerContent(
    val video: VideoItem, val detail: VideoDetail?, val playInfo: PlayInfo?, val quality: Quality?,
    val danmaku: List<DanmakuItem>, val selection: VideoPlaybackSelection,
    val interaction: VideoInteractionState, val metadata: VideoMetadataState, val loggedIn: Boolean,
    val danmakuCid: Long = 0L,
    /** 合集订阅状态（null = 未登录/非合集/未读到），播放器合集面板据此显示订阅按钮。 */
    val seasonFav: Boolean? = null,
    /** 相关推荐（全屏右侧抽屉用）。 */
    val related: List<VideoItem> = emptyList(),
)
data class VideoPlayerFlags(val fullscreen: Boolean, val immersiveStatusBar: Boolean, val pictureInPicture: Boolean)
data class VideoPlayerAssembly(val media: VideoMediaInput, val presentation: VideoPlayerPresentation)

/** 将应用状态投影为现有播放器入参，不改变封面/标题回退与自动清晰度文案。 */
fun assembleVideoPlayer(content: VideoPlayerContent, flags: VideoPlayerFlags): VideoPlayerAssembly {
    val detail = content.detail
    val video = content.video
    val media = VideoMediaInput(content.selection.bvid, content.playInfo, content.quality, content.selection.autoQuality,
        detail?.cover ?: video.cover, detail?.title ?: video.title, detail?.ownerName ?: video.ownerName, content.danmaku,
        danmakuCid = content.danmakuCid,
        // 多 P 按分 P 数；番剧 / UGC 合集按单集数。
        cacheEpisodeCount = detail?.let { if (it.pages.size > 1) it.pages.size else it.episodes.size } ?: 0)
    return VideoPlayerAssembly(media, VideoPlayerPresentation(
        fullscreenInfo = fullscreenPlayerInfo(content), fullscreen = flags.fullscreen,
        resumePositionMs = content.selection.resumePositionMs, immersiveStatusBar = flags.immersiveStatusBar,
        pictureInPicture = flags.pictureInPicture,
        related = content.related,
    ))
}

private fun fullscreenPlayerInfo(content: VideoPlayerContent): FullscreenPlayerInfo {
    val detail = content.detail
    val video = content.video
    val state = content.interaction
    val metadata = content.metadata
    return FullscreenPlayerInfo(
        video = FullscreenVideoInfo(
            title = detail?.title ?: video.title,
            author = detail?.ownerName ?: video.ownerName,
            authorFace = detail?.ownerFace ?: video.ownerFace,
            onlineText = metadata.onlineText,
            onlineCount = metadata.onlineCount,
            cover = detail?.cover ?: video.cover,
        ),
        interaction = FullscreenInteractionInfo(
            followed = state.followed,
            liked = state.liked,
            likeCount = state.likeCount,
            replyCount = detail?.reply ?: 0L,
            favorited = state.favorited,
            favoriteCount = state.favoriteCount,
            shareCount = state.shareCount,
            folders = state.folders,
            folderIds = state.folderIds,
            loggedIn = content.loggedIn,
        ),
        media = FullscreenMediaInfo(
            qualityLabel = if (content.selection.autoQuality) "自动" else content.quality?.label ?: "",
            pages = detail?.let(::videoPlaybackPages).orEmpty(),
            ownPageCids = detail?.pages?.map { it.cid }?.toSet().orEmpty(),
            collectionStartIndex = detail?.let(::collectionStartIndex) ?: -1,
            currentCid = content.selection.cid,
            subtitles = metadata.subtitles,
            selectedSubtitle = metadata.selectedSubtitle,
            subtitleCues = metadata.subtitleCues,
            danmakuItems = content.danmaku,
            // 评论身份跟详情页评论 tab 同源：PGC 用当前集 aid，UGC 用稿件 aid。
            comments = FullscreenCommentIdentity(
                aid = detail?.aid ?: 0L,
                bvid = detail?.bvid ?: content.selection.bvid,
                upMid = if (detail?.isPgc == true) 0L else detail?.ownerMid ?: 0L,
            ),
            // 订阅按钮只对 UGC 合集有意义：详情层已经把「未登录/非合集」折算成 null。
            collectionTotal = detail?.episodes?.size ?: 0,
            collectionTitle = detail?.takeIf { it.hasUgcSeason }?.seasonTitle.orEmpty(),
            seasonFav = content.seasonFav,
        ),
    )
}
